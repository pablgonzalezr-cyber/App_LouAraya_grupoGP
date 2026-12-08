package com.example.applouaraya_grupogp.repository

import java.math.BigDecimal
import java.math.RoundingMode
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import java.util.logging.Logger
import javax.net.ssl.SSLHandshakeException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

internal data class DolarDto(
    val indicador: String?,
    val unidad: String?,
    val fecha: String?,
    val valor: BigDecimal?
)

internal interface IndicadoresApi {
    @GET("api/v1/dolar.json") suspend fun dolar(): DolarDto
}

data class DolarObservado(val pesosPorDolar: BigDecimal, val fecha: LocalDate) {
    init { require(pesosPorDolar.signum() > 0) }
    fun convertir(precioClp: Int): BigDecimal =
        precioClp.toBigDecimal().divide(pesosPorDolar, 2, RoundingMode.HALF_UP)
}

data class ConsultaDolar(val indicador: DolarObservado? = null, val error: String? = null)

internal class IndicadoresRepository(
    private val api: IndicadoresApi,
    private val relojMs: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    private val mutex = Mutex()
    private var ultimoIntento: Long? = null
    private var falloDeConexion = false
    private var resultado = ConsultaDolar()

    suspend fun obtener(actualizar: Boolean = false): ConsultaDolar = mutex.withLock {
        val intervalo = if (actualizar || resultado.error != null) 30_000L else 3_600_000L
        val reintentoManual = actualizar && falloDeConexion
        if (!reintentoManual && ultimoIntento?.let { relojMs() - it < intervalo } == true) {
            log.info("cache manual=$actualizar")
            return@withLock resultado
        }
        log.info("GET /api/v1/dolar.json manual=$actualizar")
        var etapa = "Retrofit"
        try {
            val d = api.dolar()
            etapa = "indicador"
            require(d.indicador == "dolar")
            etapa = "unidad"
            require(d.unidad == "pesos")
            etapa = "fecha"
            val dia = LocalDate.parse(requireNotNull(d.fecha))
            etapa = "valor"
            resultado = ConsultaDolar(DolarObservado(requireNotNull(d.valor), dia))
            falloDeConexion = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.warning("fallo etapa=$etapa causas=" + generateSequence<Throwable>(e) { it.cause }
                .take(6).joinToString(" / ") { it.javaClass.name })
            falloDeConexion = e is UnknownHostException || e is SocketException ||
                e is SocketTimeoutException || e is SSLHandshakeException
            resultado = resultado.copy(error = when (e) {
                is UnknownHostException -> "No se pudo resolver indicadores.cl. Revisa la conexión y pulsa Actualizar dólar."
                is SSLHandshakeException -> "No se pudo establecer una conexión segura con indicadores.cl. Pulsa Actualizar dólar para reintentar."
                else -> "No se pudo actualizar el dólar observado."
            })
        }
        ultimoIntento = relojMs()
        resultado
    }

    companion object {
        private val log = Logger.getLogger("LouIndicador")
        val compartido by lazy { IndicadoresRepository(servicio()) }

        internal fun servicio(url: String = "https://indicadores.cl/"): IndicadoresApi = Retrofit.Builder().baseUrl(url)
            .client(OkHttpClient.Builder().followSslRedirects(false).addNetworkInterceptor { chain ->
                log.info("enviando GET /api/v1/dolar.json")
                chain.proceed(chain.request()).also { log.info("HTTP " + it.code()) }
            }.build())
            .addConverterFactory(GsonConverterFactory.create()).build().create(IndicadoresApi::class.java)
    }
}
