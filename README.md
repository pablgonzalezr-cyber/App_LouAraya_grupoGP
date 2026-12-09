Lou Araya Macramé
Aplicación móvil académica para la presentación y administración de productos artesanales de macramé. Incluye catálogo, favoritos, colecciones, campañas, solicitudes de cotización y funciones diferenciadas para clientes y administradores.
Asignatura: Desarrollo de Aplicaciones Móviles (DSY1105) · Duoc UC · Sección 005D  
Equipo: Pablo González y Gabriel Chodil  
Estado: MVP académico funcional, probado en un dispositivo Android físico. No corresponde a un despliegue de producción.
Funcionalidades principales
Registro e inicio de sesión de usuarios Android con roles CLIENTE y ADMINISTRADOR.
Catálogo de productos, búsqueda, filtros, fichas de detalle y favoritos por usuario.
Gestión administrativa de productos, visibilidad y archivo lógico.
Visualización y administración de campañas y colecciones publicadas.
Solicitudes de cotización locales y remotas, historial y seguimiento de estados.
Administración de cotizaciones: `PENDIENTE → EN_REVISION → APROBADA / RECHAZADA`.
Conversión referencial de precios CLP a USD mediante una API pública externa.
Lector de códigos QR, mapa, preferencias y avisos/notificaciones Android.
Almacenamiento local con Room e integración remota mediante Retrofit.
> **Cuentas distintas:** el acceso local a Android, la cuenta de cliente de MS Cotizaciones y las credenciales administrativas de Spring Boot son independientes.
Arquitectura
El frontend está desarrollado con Kotlin, Jetpack Compose y Material Design 3, siguiendo una organización MVVM (Screens/Composables, ViewModels, repositorios y modelos).
La aplicación se comunica con los servicios de negocio mediante API Gateway. Los servicios se registran en Eureka Server y mantienen bases de datos H2 independientes.
```text
                 ┌───────────────────────────────┐
                 │ Android · Kotlin · Compose    │
                 │ MVVM · Room · Retrofit        │
                 └───────────────┬───────────────┘
                                 │ HTTP local (debug)
                                 ▼
                       API Gateway :8080
                                 │
                 Descubrimiento: Eureka :8761
                                 │
                  ┌──────────────┼───────────────┐
                  ▼              ▼               ▼
             MS Catálogo    MS Cotizaciones  MS Colecciones
                :8095            :8096           :8097
             Productos        Clientes        Colecciones
             Campañas         Solicitudes     Asociaciones
                │               │               │
             H2 propia       H2 propia        H2 propia
```
MS Colecciones conserva los identificadores de los productos en su propia base y consulta MS Catálogo mediante REST/descubrimiento para validarlos y obtener información visible, sin compartir directamente la base de datos.
Componentes y puertos
Componente	Puerto	Responsabilidad
Eureka Server	`8761`	Registro y descubrimiento de servicios
API Gateway	`8080`	Entrada única y enrutamiento REST
MS Catálogo	`8095`	Productos y campañas
MS Cotizaciones	`8096`	Cuentas del servicio, solicitudes y estados
MS Colecciones	`8097`	Colecciones y asociaciones con productos
Nota: son 3 microservicios de negocio y 2 componentes de infraestructura. No existe un microservicio separado para campañas: permanecen en Catálogo.
Tecnologías
Capa	Herramientas
Aplicación Android	Kotlin, Jetpack Compose, Material 3, Navigation Compose
Arquitectura móvil	MVVM, ViewModel, StateFlow, repositorios
Datos locales	Room / SQLite
Networking	Retrofit, OkHttp, Gson
Recursos Android	CameraX, ML Kit, QR, notificaciones, mapa
Backend	Java 17, Spring Boot, Spring Data JPA, Spring Security
Infraestructura	Netflix Eureka, Spring Cloud Gateway
Bases de datos del backend	H2 persistente, una por microservicio
Documentación de API	OpenAPI / Swagger UI
Pruebas	JUnit, Maven, Gradle, pruebas instrumentadas Android
Estructura del repositorio
```text
AppLouAraya_grupoGP/
├── app/                        # Frontend Android
├── gradle/                     # Configuración Gradle
├── gradlew
├── gradlew.bat
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── backend/
    ├── eureka-server/          # 8761
    ├── api-gateway/            # 8080
    ├── ms-catalogo/            # 8095 · Productos y campañas
    ├── ms-cotizaciones/        # 8096 · Cotizaciones
    ├── ms-colecciones/         # 8097 · Colecciones
    └── README.md               # Instrucciones técnicas complementarias
```
Requisitos para ejecutar
Windows con PowerShell (entorno de desarrollo utilizado).
JDK 17 y los Maven Wrapper incluidos en los módulos.
Android Studio y Android SDK compatible con el proyecto (Android mínimo 8.0 / API 26).
Un dispositivo Android con depuración USB autorizada o un emulador compatible.
Acceso a Internet cuando sea necesario descargar dependencias y consultar el dólar.
Las contraseñas administrativas se suministran mediante variables de entorno: no se almacenan en este README ni deben subirse al repositorio.
Bases H2 antes del primer arranque
Cada servicio de negocio utiliza una base H2 persistente separada. Las bases `.mv.db` con datos reales o de demostración no deben subirse a GitHub.
> **Primera instalación:** comprobar las instrucciones de `backend/README.md` para preparar/inicializar las bases. Algunas configuraciones utilizan `IFEXISTS=TRUE`: si el archivo H2 esperado no existe, el servicio no arrancará hasta crear o preparar correctamente esa base. No borrar una base existente para «solucionar» errores de inicio.
Arranque de los cinco componentes
Abrir una terminal PowerShell por componente desde la raíz del proyecto, en este orden.
1. Eureka Server
```powershell
cd .\backend\eureka-server
.\mvnw.cmd spring-boot:run
```
2. MS Catálogo (en una segunda terminal; definir antes usuario y clave del administrador):
```powershell
$env:LOU_ADMIN_USUARIO = "admin-demo"
$clave = Read-Host "Clave administrativa (12 a 72 caracteres)" -AsSecureString
$env:LOU_ADMIN_CLAVE = [System.Net.NetworkCredential]::new("", $clave).Password
cd .\backend\ms-catalogo
.\mvnw.cmd spring-boot:run
```
3. MS Cotizaciones (tercera terminal):
```powershell
$env:LOU_COT_ADMIN_USUARIO = "admin-cotizaciones"
$clave = Read-Host "Clave administrativa de Cotizaciones" -AsSecureString
$env:LOU_COT_ADMIN_CLAVE = [System.Net.NetworkCredential]::new("", $clave).Password
cd .\backend\ms-cotizaciones
.\mvnw.cmd spring-boot:run
```
4. MS Colecciones (cuarta terminal; usar las mismas credenciales administrativas de Catálogo):
```powershell
$env:LOU_ADMIN_USUARIO = "admin-demo"
$clave = Read-Host "Misma clave administrativa de Catalogo" -AsSecureString
$env:LOU_ADMIN_CLAVE = [System.Net.NetworkCredential]::new("", $clave).Password
cd .\backend\ms-colecciones
.\mvnw.cmd spring-boot:run
```
5. API Gateway (quinta terminal):
```powershell
cd .\backend\api-gateway
.\mvnw.cmd spring-boot:run
```
Mantener cada terminal abierta mientras se utiliza la aplicación. Los ejemplos anteriores suponen que Java 17 está correctamente configurado y que las bases H2 ya fueron preparadas; para demos con copias aisladas y opciones adicionales, consultar `backend/README.md`.
Comprobar el backend
Eureka: http://localhost:8761/. Deben verse cuatro clientes en `UP`: Gateway y los tres microservicios.
Catálogo por Gateway: http://127.0.0.1:8080/catalogo/api/productos
Campañas por Gateway: http://127.0.0.1:8080/catalogo/api/campanias
Colecciones por Gateway: http://127.0.0.1:8080/catalogo/api/colecciones
Salud de Cotizaciones: http://127.0.0.1:8080/cotizaciones/api/salud
Ejemplo en PowerShell:
```powershell
curl.exe -i http://127.0.0.1:8080/catalogo/api/productos
curl.exe -i http://127.0.0.1:8080/catalogo/api/colecciones
curl.exe -i http://127.0.0.1:8080/cotizaciones/api/salud
```
La administración requiere credenciales y permisos; las respuestas 401 (no autenticado) y 403 (sin autorización) son comportamientos esperados en rutas protegidas.
Rutas REST principales
Función	Método	Ruta por Gateway
Productos publicados	GET	`/catalogo/api/productos`
Detalle de producto	GET	`/catalogo/api/productos/{id}`
Campañas publicadas	GET	`/catalogo/api/campanias`
Colecciones publicadas	GET	`/catalogo/api/colecciones`
Colecciones (ruta propia)	GET	`/colecciones/api/colecciones`
Crear colección (ADMIN)	POST	`/catalogo/api/admin/colecciones`
Registro de cliente del servicio	POST	`/cotizaciones/api/clientes/registro`
Crear cotización autenticada	POST	`/cotizaciones/api/cotizaciones`
Mis cotizaciones	GET	`/cotizaciones/api/cotizaciones/mias`
Cotizaciones administrativas	GET	`/cotizaciones/api/admin/cotizaciones`
Cambiar estado de cotización (ADMIN)	PATCH	`/cotizaciones/api/admin/cotizaciones/{id}/estado`
Compatibilidad: Gateway conserva las rutas históricas `/catalogo/api/colecciones...` usadas por Android, aunque las atiende MS Colecciones.
Swagger UI de cada servicio:
http://127.0.0.1:8095/swagger-ui/index.html — Catálogo
http://127.0.0.1:8096/swagger-ui/index.html — Cotizaciones
http://127.0.0.1:8097/swagger-ui/index.html — Colecciones
Los contratos OpenAPI están disponibles en `/v3/api-docs` en los respectivos puertos.
Ejecutar Android
Abrir la carpeta raíz del repositorio en Android Studio y sincronizar Gradle.
Para compilar la variante de depuración:
```powershell
.\gradlew.bat :app:assembleDebug
```
La configuración de demostración consume el Gateway local:
Catálogo, campañas y colecciones: `http://127.0.0.1:8080/catalogo/`
Cotizaciones: `http://127.0.0.1:8080/cotizaciones/`
En un teléfono conectado por USB, después de autorizar la depuración, ejecutar:
```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices -l
& $adb reverse tcp:8080 tcp:8080
& $adb reverse --list
```
Para proyectar el dispositivo en Windows, puede utilizarse scrcpy, si está instalado. Solo se requiere el túnel 8080 → 8080; no hacen falta túneles independientes a 8095, 8096 o 8097.
> **Seguridad y publicación:** la configuración HTTP por loopback se usa exclusivamente en la demostración/debug. Para uso real sin USB es necesario desplegar servicios accesibles con **HTTPS** y configurar las URLs de release. No publicar servicios de demostración ni credenciales administrativas en Internet.
API externa del dólar
La aplicación consulta una API de indicadores económicos:
https://indicadores.cl/api/v1/dolar.json
Muestra el valor y la fecha del dólar observado, con una conversión referencial del precio CLP a USD. El precio original en CLP no se modifica.
Pruebas y verificación
Resultados documentados de la ejecución final del 8 de diciembre de 2026:
Suite	Aprobadas	Fallidas	Omitidas
Android JVM	101	0	0
MS Catálogo	17	0	0
MS Cotizaciones	12	0	0
MS Colecciones	8	0	0
Pruebas instrumentadas en Samsung	7	0	0
Total	145	0	0
Además, se completaron 31 comprobaciones de HTTP y persistencia sobre bases de prueba aisladas. Eureka y Gateway finalizaron `mvn verify` correctamente; estos dos módulos no tenían pruebas propias en ese informe.
Ejecutar pruebas JVM Android desde la raíz:
```powershell
.\gradlew.bat :app:testDebugUnitTest --console=plain
```
Ejecutar pruebas de un microservicio desde su carpeta:
```powershell
cd .\backend\ms-cotizaciones
.\mvnw.cmd test
```
Para ejecutar las suites Maven de los cinco módulos, entrar por separado en cada carpeta y utilizar `.\mvnw.cmd verify`.
Los resultados anteriores reflejan una ejecución registrada, no una garantía de resultados idénticos en cualquier instalación o versión futura.
APK y entrega
Android Studio permite generar un APK firmado mediante Build → Generate Signed Bundle / APK. El almacén de claves (`.jks`) y sus contraseñas deben mantenerse fuera del repositorio público.

Alcance y limitaciones
MVP académico probado en entorno controlado; no es un servicio publicado para usuarios finales.
Las cuentas locales Android y las del servidor de Cotizaciones son independientes.
Los avisos asociados al seguimiento remoto se comprueban al consultar el historial; no equivalen a notificaciones push originadas en el servidor.
La demostración con `adb reverse` depende de mantener el teléfono conectado y los servicios activos.
---
Equipo: Pablo González · Gabriel Chodil  
Proyecto académico — Duoc UC, DSY1105
