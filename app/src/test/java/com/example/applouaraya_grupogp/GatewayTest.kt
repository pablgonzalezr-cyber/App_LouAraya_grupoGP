package com.example.applouaraya_grupogp

import com.example.applouaraya_grupogp.repository.*
import com.example.applouaraya_grupogp.viewmodel.prefijoSeguimiento
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.UUID

internal fun MockWebServer.repositorioCotizaciones() = CotizacionesRemotasRepository {
    Retrofit.Builder().baseUrl(url("/cotizaciones/")).addConverterFactory(GsonConverterFactory.create())
        .build().create(CotizacionesApi::class.java)
}

class GatewayTest {
    @Test fun seguimientoRecuperaElEstadoAnteriorSoloParaLaMismaCuentaYSolicitud() {
        val valores = mutableMapOf("http://127.0.0.1:8096/|7|cuenta/9/23" to "PENDIENTE")
        val url = "http://127.0.0.1:8080/cotizaciones/"
        val clave = prefijoSeguimiento(url, 7) + "cuenta/9/23"
        assertEquals("PENDIENTE", valores[clave])
        valores[clave] = "EN_REVISION"
        assertEquals("EN_REVISION", valores["http://127.0.0.1:8096/|7|cuenta/9/23"])
        assertNull(valores[prefijoSeguimiento(url, 8) + "cuenta/9/23"])
        assertNull(valores[prefijoSeguimiento(url, 7) + "otra/9/23"])
        assertNull(valores[prefijoSeguimiento("https://otro.example/cotizaciones/", 7) + "cuenta/9/23"])
    }

    @Test fun restringeTransporteYPrefijos() {
        for (servicio in listOf("catalogo", "cotizaciones")) {
            val ruta = "/$servicio/"
            val demo = GatewayRetrofit.basePermitida("http://127.0.0.1:8080$ruta", servicio)
            assertEquals(BuildConfig.DEMO_HTTP_LOCAL, demo != null)
            assertNotNull(GatewayRetrofit.basePermitida("https://gateway.example$ruta", servicio))
            for (url in listOf("http://example.org:8080$ruta", "http://10.0.2.2:8080$ruta",
                "http://127.0.0.1:8096$ruta", "http://127.0.0.1:8080$ruta$servicio/")) {
                assertNull(GatewayRetrofit.basePermitida(url, servicio))
            }
        }
    }

    @Test fun cotizacionAutenticadaContraGatewayAislado() {
        assumeTrue(System.getenv("LOU_PRUEBA_GATEWAY_AISLADO") == "true")
        val repo = CotizacionesRemotasRepository()
        val correo = "prueba-${UUID.randomUUID()}@example.test"
        val clave = UUID.randomUUID().toString()
        runBlocking {
            repo.registrar(correo, clave)
            val cliente = repo.iniciarSesionCliente(correo, clave)
            val solicitud = NuevaCotizacion(UUID.randomUUID().toString(), "Prueba Retrofit", "Interiores",
                "Algodón", 12.toBigDecimal(), 23.toBigDecimal(), 1, null, null, null)
            val creada = repo.crear(cliente, solicitud)
            assertEquals(creada.id, repo.propia(cliente, creada.id).id)
            assertTrue(repo.historial(cliente).any { it.id == creada.id })
            assertEquals(403, assertThrows(ErrorCotizaciones::class.java) {
                runBlocking { repo.solicitudes(cliente) }
            }.codigo)
            assertEquals(401, assertThrows(ErrorCotizaciones::class.java) {
                runBlocking { repo.iniciarSesionCliente(correo, UUID.randomUUID().toString()) }
            }.codigo)
        }
    }
}
