package com.example.applouaraya_grupogp

import com.example.applouaraya_grupogp.repository.*
import java.time.LocalDate
import kotlinx.coroutines.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.*
import org.junit.Assert.*

class IndicadoresRetrofitTest {
    private val servidor = MockWebServer()
    private var ahora = 0L
    private lateinit var repo: IndicadoresRepository
    private val valido = """{"indicador":"dolar","nombre":"Dólar observado","unidad":"pesos","fecha":"2026-11-20","valor":1000.00,"serie":[{"fecha":"2026-11-19","valor":980}]}"""

    @Before fun iniciar() {
        servidor.start()
        repo = IndicadoresRepository(IndicadoresRepository.servicio(servidor.url("/").toString())) { ahora }
    }
    @After fun cerrar() = servidor.shutdown()

    @Test fun cotizacionYRedondeoHalfUp() = runBlocking {
        servidor.enqueue(MockResponse().setBody(valido))
        val dolar = requireNotNull(repo.obtener().indicador)
        assertEquals(LocalDate.of(2026, 11, 20), dolar.fecha)
        assertEquals("24.99", dolar.convertir(24990).toPlainString())
        assertEquals("1.01", dolar.convertir(1005).toPlainString())
        assertEquals("0.00", dolar.convertir(0).toPlainString())
        val peticion = servidor.takeRequest()
        assertEquals("GET", peticion.method)
        assertEquals("/api/v1/dolar.json", peticion.path)
        assertNull(peticion.getHeader("Authorization"))
    }

    @Test fun concurrenciaCacheCaducidadYReintento() = runBlocking {
        servidor.enqueue(MockResponse().setBody(valido))
        val datos = (1..6).map { async { repo.obtener() } }.awaitAll()
        assertTrue(datos.all { it == datos.first() })
        repo.obtener(actualizar = true)
        ahora += 59 * 60_000
        repo.obtener()
        assertEquals(1, servidor.requestCount)
        ahora += 60_000
        servidor.enqueue(MockResponse().setResponseCode(503))
        val antigua = repo.obtener()
        assertNotNull(antigua.error)
        assertEquals(datos.first().indicador, antigua.indicador)
        repo.obtener(true)
        assertEquals(2, servidor.requestCount)
        ahora += 30_000
        servidor.enqueue(MockResponse().setBody(valido.replace("1000.00", "900")))
        assertNull(repo.obtener(true).error)
        assertEquals(3, servidor.requestCount)
    }

    @Test fun jsonInvalidoNulosYValoresNoPositivos() = runBlocking {
        for (body in listOf("{}", "null", "malformado", valido.replace("1000.00","null"),
                valido.replace("1000.00","0"), valido.replace("1000.00","-2"),
                valido.replace("2026-11-20","2026-02-30"), valido.replace("pesos","dólares"),
                valido.replace("\"indicador\":\"dolar\"", "\"indicador\":\"euro\""))) {
            servidor.enqueue(MockResponse().setBody(body))
            val resultado = repo.obtener(true)
            assertNull(resultado.indicador)
            assertNotNull(resultado.error)
            ahora += 31_000
        }
    }

    @Test fun sinConexionNoInventaPrecio() = runBlocking {
        servidor.shutdown()
        val resultado = repo.obtener()
        assertNull(resultado.indicador)
        assertNotNull(resultado.error)
    }

    @Test fun actualizarTrasFalloDnsReintentaSinEsperar() = runBlocking {
        var intentos = 0
        val apiLocal = IndicadoresRepository.servicio(servidor.url("/").toString())
        val api = object : IndicadoresApi {
            override suspend fun dolar(): DolarDto {
                if (++intentos == 1) throw java.net.UnknownHostException("indicadores.cl")
                return apiLocal.dolar()
            }
        }
        val consulta = IndicadoresRepository(api) { ahora }
        val fallo = consulta.obtener()
        assertTrue(fallo.error.orEmpty().contains("indicadores.cl"))
        assertNull(fallo.indicador)
        assertEquals(fallo, consulta.obtener())
        assertEquals(1, intentos)

        servidor.enqueue(MockResponse().setBody(valido))
        val recuperada = consulta.obtener(actualizar = true)
        assertNull(recuperada.error)
        assertNotNull(recuperada.indicador)
        assertEquals(recuperada, consulta.obtener(actualizar = true))
        assertEquals(2, intentos)
    }

    @Test fun actualizarTrasConexionRechazadaHaceOtraPeticion() = runBlocking {
        java.net.Socket().use { puertoSinServicio ->
            puertoSinServicio.bind(java.net.InetSocketAddress("127.0.0.1", 0))
            val sinServicio = IndicadoresRepository.servicio("http://127.0.0.1:${puertoSinServicio.localPort}/")
            val disponible = IndicadoresRepository.servicio(servidor.url("/").toString())
            var api = sinServicio
            val consulta = IndicadoresRepository(object : IndicadoresApi {
                override suspend fun dolar() = api.dolar()
            }) { ahora }
            assertNotNull(consulta.obtener().error)
            api = disponible
            servidor.enqueue(MockResponse().setBody(valido))
            assertNotNull(consulta.obtener(actualizar = true).indicador)
            assertEquals(1, servidor.requestCount)
        }
    }

    @Test fun cierreDuranteTlsPermiteReintentoManualInmediato() = runBlocking {
        var intentos = 0
        val disponible = IndicadoresRepository.servicio(servidor.url("/").toString())
        val consulta = IndicadoresRepository(object : IndicadoresApi {
            override suspend fun dolar(): DolarDto {
                if (++intentos == 1) {
                    throw javax.net.ssl.SSLHandshakeException("connection closed")
                        .apply { initCause(java.io.EOFException()) }
                }
                return disponible.dolar()
            }
        }) { ahora }
        val fallo = consulta.obtener()
        assertTrue(fallo.error.orEmpty().contains("conexión segura"))
        assertEquals(fallo, consulta.obtener())
        assertEquals(1, intentos)

        servidor.enqueue(MockResponse().setBody(valido))
        val recuperada = consulta.obtener(actualizar = true)
        assertNull(recuperada.error)
        assertNotNull(recuperada.indicador)
        assertEquals(recuperada, consulta.obtener(actualizar = true))
        assertEquals(2, intentos)
    }
}
