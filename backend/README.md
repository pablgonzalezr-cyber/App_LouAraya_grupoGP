# Registro local de servicios de Lou Araya

| Carpeta desde la raíz | Función | Puerto |
|---|---|---:|
| `app/` | Android usa Retrofit para acceder a las API por Gateway | |
| `backend/eureka-server/` | Dashboard y registro Eureka en memoria | 8761 |
| `backend/api-gateway/` | Entrada WebFlux a las API mediante Eureka y LoadBalancer | 8080 |
| `backend/ms-catalogo/` | Productos y campañas | 8095 |
| `backend/ms-cotizaciones/` | Clientes y cotizaciones | 8096 |
| `backend/ms-colecciones/` | Colecciones y asociaciones con productos | 8097 |

Al iniciar, cada cliente publica su nombre, dirección y puerto en `http://localhost:8761/eureka/` y renueva periódicamente su registro. Al cerrar de forma ordenada, cancela su inscripción. El servidor escucha en loopback y mantiene su propio registro. Gateway consulta ese registro para elegir una instancia por nombre. Colecciones consulta el registro para validar los identificadores de productos y obtener sus datos públicos desde Catálogo. Android utiliza Gateway en 8080. Los puertos internos 8095, 8096 y 8097 siguen disponibles para comprobaciones locales.

Los cinco proyectos Maven usan Java 17, Spring Boot 3.5.16 y el BOM `org.springframework.cloud:spring-cloud-dependencies:2025.0.3`. El servidor incorpora `spring-cloud-starter-netflix-eureka-server` y activa `@EnableEurekaServer`. Cada servicio de negocio incorpora `spring-cloud-starter-netflix-eureka-client`. El BOM selecciona Spring Cloud Netflix 4.3.3. El soporte abierto de esta línea finalizó el 30 de junio de 2026. [Anuncio de Spring](https://spring.io/blog/2026/06/11/spring-cloud-2025-0-3-aka-northfields-has-been-released/)

## Arranque con PowerShell

Abre cinco terminales en la raíz del repositorio. Ejecuta este bloque en cada una para seleccionar el JDK 17 portátil de Catálogo. Si ya tienes otro JDK 17, puedes usar su ruta en `JAVA_HOME`.

```powershell
$env:JAVA_HOME = (Resolve-Path '.\backend\ms-catalogo\.tools\jdk-17.0.20.1+1').Path
& "$env:JAVA_HOME\bin\java.exe" -version
```

**Terminal 1. Eureka**

```powershell
Set-Location .\backend\eureka-server
.\mvnw.cmd spring-boot:run
```

**Terminal 2. Catálogo**

```powershell
Set-Location .\backend\ms-catalogo
$cuenta = Get-Credential -Message 'Credenciales administrativas para este arranque de Catálogo'
$env:LOU_ADMIN_USUARIO = $cuenta.UserName
$env:LOU_ADMIN_CLAVE = $cuenta.GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run
```

**Terminal 3. Cotizaciones**

```powershell
Set-Location .\backend\ms-cotizaciones
$cuenta = Get-Credential -Message 'Credenciales administrativas para este arranque de Cotizaciones'
$env:LOU_COT_ADMIN_USUARIO = $cuenta.UserName
$env:LOU_COT_ADMIN_CLAVE = $cuenta.GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run
```

**Terminal 4. API Gateway**

```powershell
Set-Location .\backend\api-gateway
.\mvnw.cmd spring-boot:run
```

**Terminal 5. Colecciones**

Usa la misma cuenta administrativa que en Catálogo para validar las asociaciones con productos.

```powershell
Set-Location .\backend\ms-colecciones
$cuenta = Get-Credential -Message 'Cuenta administrativa de Catálogo'
$env:LOU_ADMIN_USUARIO = $cuenta.UserName
$env:LOU_ADMIN_CLAVE = $cuenta.GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run
```

Gateway acepta tanto `/colecciones/api/colecciones` como la ruta de Android `/catalogo/api/colecciones`, con sus variantes administrativas bajo `api/admin/colecciones`.

Los tres microservicios abren su archivo H2 existente desde `./data/` en el directorio del módulo. Para repetir la verificación sobre una copia, con el servicio detenido ejecuta este bloque en su terminal **antes** de `spring-boot:run`. Conserva la misma terminal y la misma copia para el segundo arranque.

```powershell
$nombre = @{ 'ms-catalogo' = 'lou-araya'; 'ms-cotizaciones' = 'lou-cotizaciones'; 'ms-colecciones' = 'lou-colecciones' }[(Get-Item .).Name]
$carpeta = New-Item -ItemType Directory -Path (Join-Path $env:TEMP ([guid]::NewGuid().ToString()))
Copy-Item -LiteralPath ".\data\$nombre.mv.db" -Destination $carpeta.FullName
$base = (Join-Path $carpeta.FullName $nombre).Replace('\','/')
$env:SPRING_DATASOURCE_URL = "jdbc:h2:file:$base;IFEXISTS=TRUE;DB_CLOSE_ON_EXIT=FALSE"
```

## Comprobaciones

Abre el [dashboard local](http://localhost:8761/). La tabla de instancias debe mostrar `API-GATEWAY`, `MS-CATALOGO`  , `MS-COTIZACIONES` y `MS-COLECCIONES` con estado `UP`. El registro puede tardar unos segundos en aparecer en la respuesta de la API. Desde otra terminal puedes consultar nombre, host, puerto y estado.

```powershell
$registro = Invoke-RestMethod 'http://localhost:8761/eureka/apps' -Headers @{Accept='application/json'}
$registro.applications.application.instance | Select-Object app, hostName, @{n='puerto';e={$_.port.'$'}}, status
curl.exe -s -o NUL -w "%{http_code}\n" http://127.0.0.1:8095/api/productos
Invoke-RestMethod http://127.0.0.1:8096/api/salud
curl.exe -s -o NUL -w "%{http_code}\n" http://127.0.0.1:8080/catalogo/api/productos
Invoke-RestMethod http://127.0.0.1:8080/cotizaciones/api/salud
curl.exe -s -o NUL -w "%{http_code}\n" http://127.0.0.1:8095/api/admin/productos
curl.exe -s -o NUL -w "%{http_code}\n" http://127.0.0.1:8096/api/admin/cotizaciones
```

Productos debe devolver 200 y salud debe indicar `servicio=cotizaciones`, `estado=OK`. Los dos listados administrativos deben devolver 401 sin credenciales. Para comprobar el registro desde cero, cierra con Ctrl+C primero los clientes y luego Eureka. Reinicia Eureka, confirma que el registro está vacío, inicia otra vez los clientes y repite las consultas.

Para compilar y probar, ejecuta `.\mvnw.cmd -B -ntp verify` desde cada módulo con Java 17. Las pruebas de negocio activan el perfil `test`, que usa H2 en memoria y desactiva el cliente Eureka.

## Resultado de la etapa 2 · 7 de diciembre de 2026

Eureka Server compiló y generó el JAR ejecutable. Maven aprobó las 20 pruebas de Catálogo y las 12 de Cotizaciones con Eureka apagado.

| Aplicación en el dashboard | Host y puerto publicados | Primer arranque | Tras reiniciar los tres procesos |
|---|---|---|---|
| MS-CATALOGO | 127.0.0.1:8095 | UP | UP |
| MS-COTIZACIONES | 127.0.0.1:8096 | UP | UP |

En ambos ciclos, el dashboard respondió 200, Productos devolvió 200 con ocho publicados y Salud devolvió 200 con estado OK. Los listados administrativos devolvieron 401 sin autenticación y 200 con credenciales temporales válidas. La ruta de cotizaciones propias devolvió 403 al usar el rol administrador. El endpoint de entorno de Actuator quedó inaccesible al público en los tres procesos.

Los arranques usaron copias de las bases de desarrollo con `IFEXISTS=TRUE`. El volcado lógico de cada copia conservó su SHA-256 después de ambos cierres. Los archivos H2 originales también conservaron sus SHA-256 iniciales.

## Rutas de API Gateway · etapa 3

| Petición a 127.0.0.1:8080 | Destino en Eureka | Ruta recibida por el servicio |
|---|---|---|
| `/catalogo/api/productos` | `lb://MS-CATALOGO` | `/api/productos` |
| `/cotizaciones/api/salud` | `lb://MS-COTIZACIONES` | `/api/salud` |

El módulo `api-gateway` usa los starters `spring-cloud-starter-gateway-server-webflux`, `spring-cloud-starter-netflix-eureka-client` y `spring-cloud-starter-loadbalancer`. Las rutas en `src/main/resources/application.yml` usan `spring.cloud.gateway.server.webflux.routes`. Los predicados limitan cada prefijo al árbol `api/**` del servicio. `StripPrefix=1` elimina el primer segmento y `RewriteResponseHeader` adapta las URI relativas `/api/...` en la cabecera `Location` al prefijo del cliente. [Propiedades de Gateway 4.3](https://docs.spring.io/spring-cloud-gateway/reference/4.3/appendix.html)

Gateway reenvía la cabecera HTTP Basic. El microservicio de destino autentica al usuario y aplica sus reglas de rol y propiedad. El descubrimiento automático de rutas está desactivado. Swagger y la consola Eureka se consultan en sus puertos directos. Si falta una instancia, la ruta devuelve 503. El mismo código cubre una conexión rechazada mientras Eureka aún conserva la dirección de una instancia detenida.

### Verificación del 7 de diciembre de 2026

Eureka registró `API-GATEWAY:8080`, `MS-CATALOGO:8095` y `MS-COTIZACIONES:8096` en 127.0.0.1 con estado UP. Gateway compiló con WebFlux 4.3.5. Maven aprobó las 20 pruebas de Catálogo y las 12 de Cotizaciones.

| Petición por Gateway | Resultado observado |
|---|---|
| GET de productos, colecciones, campañas y salud | 200 y el mismo JSON que en los puertos directos |
| GET de los listados administrativos | 401 sin credenciales y 200 con el administrador del servicio |
| Cliente en administración y administrador en cotizaciones propias | 403 en ambos casos |
| POST administrativo de producto y POST de cotización del cliente | 201. El detalle indicado por `Location` se pudo consultar por Gateway y por el puerto directo |
| Reenvío de la misma cotización | 200 con el mismo identificador |
| GET administrativo con `estado=PENDIENTE` y `estado=APROBADA` | Coincidieron los resultados filtrados directos y por Gateway |
| Rutas de diagnóstico, nombre automático de servicio y prefijo duplicado | 404 |
| Cotizaciones detenido y reiniciado | Salud devolvió 503 durante la parada. Catálogo siguió en 200. Tras la reinscripción, salud y la cotización de prueba volvieron a dar 200 por 8080 |

Las escrituras se hicieron en copias H2 con `IFEXISTS=TRUE`. Se comprobó el SHA-256 de los archivos originales antes y después.

## Android por Gateway · etapa 4

Arranca los cinco procesos con los comandos PowerShell de esta guía. En una sexta terminal, desde la raíz del proyecto, prepara la demo USB:

```powershell
$adb = "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
& $adb devices -l
& $adb -s R5CY42JVXMT reverse tcp:8080 tcp:8080
& $adb -s R5CY42JVXMT reverse --list
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

La propiedad `louGatewayUrl` proporciona el origen compartido. Gradle genera `http://127.0.0.1:8080/catalogo/` y `http://127.0.0.1:8080/cotizaciones/`. Las anotaciones Retrofit comienzan por `api/`. `GatewayRetrofit` valida el prefijo, la barra final y el transporte antes de construir el cliente. La excepción HTTP de debug requiere `louDemoHttpLocal=true`, el host 127.0.0.1 y el puerto 8080. Para release configura un origen HTTPS de confianza con `-PlouGatewayUrl=https://tu-servidor/`. Indicadores.cl utiliza su propio cliente HTTPS.

Para explicar el recorrido, muestra `GatewayRetrofit`, `ProductosRemotos`, `ContenidoRemoto`, `CotizacionesApi`, `CotizacionesRemotasRepository` y las dos rutas en `backend/api-gateway/src/main/resources/application.yml`. Los administradores y los clientes envían las mismas cabeceras Basic que antes. La identidad del servicio para `estados_cotizaciones_servidor` se conserva en `prefijoSeguimiento`: la URL USB del Gateway reutiliza las claves anteriores de 8096, con el mismo usuario local, cuenta remota e identificador de solicitud. Véanse `AppNavigation.kt`, `SolicitudesServidorViewModel.kt` y `GatewayTest.kt`.

**Verificación del 8 de diciembre de 2026.** Pasaron 101 pruebas JVM con los casos de integración activados y seis pruebas instrumentadas en el Samsung SM-A166M. El recorrido cliente → administrador → cliente creó una cotización, la llevó de PENDIENTE a EN_REVISION y APROBADA y comprobó los avisos e historial. Otras pruebas ejercitaron la ficha de producto y su conversión con Indicadores.cl, la lectura de novedades y las dos secciones del panel de contenido. Se emplearon cuentas de prueba, Room en memoria para los recorridos instrumentados y copias H2 para Spring Boot.

La actualización de la aplicación debug mediante `adb install -r` conservó el paquete, el firmante, los permisos y el versionCode 1. Coincidieron los volcados lógicos de las bases instaladas (Room 6 y favoritos 1) y las huellas de los archivos de preferencias antes y justo después de actualizar. El registro de acceso de Gateway documentó 56 peticiones durante los recorridos instrumentados con el único túnel USB `tcp:8080`.

En una sesión normal de cliente del Samsung, el catálogo, la ficha del producto 1, las colecciones y las campañas respondieron 200 por Gateway. La ficha mostró la fecha del dólar observado. Desde el formulario se envió una cotización con una cuenta remota temporal: Spring Boot respondió 201 y la pantalla confirmó el envío. El historial local conservó ocho cotizaciones, la base de favoritos mantuvo la misma huella y se conservaron los tres estados de seguimiento anteriores. El recuento de usuarios locales pasó de 35 tras actualizar a 36 tras la sesión normal; la comprobación no identifica el origen del alta.
