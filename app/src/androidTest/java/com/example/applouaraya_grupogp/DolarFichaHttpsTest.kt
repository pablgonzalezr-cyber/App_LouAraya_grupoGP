package com.example.applouaraya_grupogp

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.applouaraya_grupogp.data.AppDatabase
import com.example.applouaraya_grupogp.repository.*
import com.example.applouaraya_grupogp.ui.screens.CatalogoScreen
import com.example.applouaraya_grupogp.ui.screens.DetalleProductoScreen
import com.example.applouaraya_grupogp.viewmodel.DolarViewModel
import android.os.SystemClock
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Opt-in: requiere el catálogo HTTPS de la demo y acceso real a Indicadores.cl. */
class DolarFichaHttpsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun botonReintentaTrasConexionRechazadaYConvierteConElValorReal() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("probarDolarEnLinea") == "true")
        val producto = ProductosDemo.productos.first()
        val intentos = AtomicInteger()
        Socket().use { puertoSinServicio ->
            puertoSinServicio.bind(InetSocketAddress("127.0.0.1", 0))
            val sinServicio = IndicadoresRepository.servicio("http://127.0.0.1:${puertoSinServicio.localPort}/")
            val enLinea = IndicadoresRepository.servicio()
            var falloEn = 0L
            var reintentoEn = 0L
            var tasa: BigDecimal? = null
            val api = object : IndicadoresApi {
                override suspend fun dolar(): DolarDto {
                    if (intentos.incrementAndGet() == 1) {
                        try {
                            return sinServicio.dolar()
                        } catch (e: java.net.ConnectException) {
                            falloEn = SystemClock.elapsedRealtime()
                            throw e
                        }
                    }
                    reintentoEn = SystemClock.elapsedRealtime()
                    return enLinea.dolar().also { tasa = it.valor }
                }
            }
            val factory = viewModelFactory { initializer { DolarViewModel(IndicadoresRepository(api)) } }
            compose.runOnUiThread { ViewModelProvider(compose.activity, factory)[DolarViewModel::class.java] }
            compose.setContent { DetalleProductoScreen(producto, false, false, {}, {}) }
            val error = "No se pudo actualizar el dólar observado."
            compose.waitUntil(15000) { compose.onAllNodesWithText(error).fetchSemanticsNodes().isNotEmpty() }
            assertTrue("El primer intento debe fallar por conexión rechazada", falloEn > 0)
            compose.onNodeWithText("Actualizar dólar").performScrollTo().performClick()
            compose.waitUntil(25000) { compose.onAllNodesWithText("≈ USD", substring = true).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(2, intentos.get())
            val demora = reintentoEn - falloEn
            assertTrue("El reintento tardó ${demora} ms", demora in 0L until 30_000L)
            val usd = producto.precio.toBigDecimal().divide(requireNotNull(tasa), 2, RoundingMode.HALF_UP)
            val importe = usd.toPlainString().replace('.', ',')
            compose.onNodeWithText("≈ USD $importe · Referencial").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(error).assertDoesNotExist()
            android.util.Log.i("PruebaDolar", "Reintento en ${demora} ms. CLP=${producto.precio} tasa=$tasa USD=$usd")
        }
    }

    @Test fun fichaRemotaMuestraClpUsdYFecha() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("probarCatalogoHttps") == "true")
        val contexto = compose.activity.applicationContext
        val db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build()
        try {
            val remoto = ProductosRemotos(contexto.getSharedPreferences("lou_catalogo_fotos", 0), db.productoDao()::buscar)
            val repo = ProductosRepository(db, remoto)
            compose.setContent { CatalogoScreen(onVolver = {}, repositorio = repo, productoInicial = 1) }
            compose.waitUntil(25000) { compose.onAllNodesWithText("Tapiz Bohemio").fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasText(" CLP", substring = true) and !hasText("1 USD =", substring = true)).performScrollTo().assertIsDisplayed()
            compose.waitUntil(45000) { compose.onAllNodesWithText("≈ USD", substring = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Referencial", substring = true, ignoreCase = false).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Dólar observado del ", substring = true).assertExists()
            compose.onNodeWithText("Actualizar dólar").performClick()
        } finally {
            compose.activityRule.scenario.close()
            db.close()
        }
    }
}
