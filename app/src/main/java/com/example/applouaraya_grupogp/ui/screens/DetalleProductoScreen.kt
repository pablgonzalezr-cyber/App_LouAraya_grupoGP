package com.example.applouaraya_grupogp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.applouaraya_grupogp.viewmodel.DolarViewModel
import java.time.format.DateTimeFormatter
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.applouaraya_grupogp.model.Producto
import com.example.applouaraya_grupogp.ui.adaptive.AdaptiveSurface
import com.example.applouaraya_grupogp.ui.components.ImagenProducto
import com.example.applouaraya_grupogp.ui.design.*
import java.text.NumberFormat
import java.util.Locale

@Composable
private fun PrecioReferencialUsd(precioClp: Int, vm: DolarViewModel = viewModel()) {
    val estado by vm.estado.collectAsState()
    LaunchedEffect(Unit) { vm.cargar() }
    Column {
        estado.consulta.indicador?.let { dolar ->
            val formato = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-CL")).apply {
                minimumFractionDigits = 2
                maximumFractionDigits = 2
            }
            val monto = formato.format(dolar.convertir(precioClp))
            Text("≈ USD $monto · Referencial", color = LouColors.Cafe)
            Text("Dólar observado del ${dolar.fecha.format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))}",
                style = MaterialTheme.typography.bodySmall)
            Text("1 USD = ${formato.format(dolar.pesosPorDolar)} CLP", style = MaterialTheme.typography.bodySmall)
            Text(buildAnnotatedString {
                append("Fuente: ")
                withLink(LinkAnnotation.Url("https://indicadores.cl/api/")) { append("indicadores.cl") }
            }, style = MaterialTheme.typography.bodySmall)
        }
        estado.consulta.error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (estado.cargando) Text("Consultando dólar observado…", style = MaterialTheme.typography.bodySmall)
        else TextButton(onClick = { vm.cargar(true) }) { Text("Actualizar dólar") }
    }
}

@Composable
fun DetalleProductoScreen(producto: Producto, esFavorito: Boolean, permitirFavorito: Boolean,
                          onVolver: () -> Unit, onFavorito: () -> Unit) {
    val precio = NumberFormat.getIntegerInstance(Locale("es", "CL"))
    AdaptiveSurface {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            LouBackButton(onVolver, "← Volver al catálogo")
            ImagenProducto(producto, Modifier.align(Alignment.CenterHorizontally)
                .widthIn(max = 600.dp).fillMaxWidth().aspectRatio(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LouEyebrow(producto.categoria)
                LouBadge(if (producto.disponible) "Disponible" else "Fabricación a pedido", producto.disponible)
            }
            LouPageHeading(producto.nombre, "Diseño artesanal Lou Araya")
            Text("$${precio.format(producto.precio)} CLP", style = MaterialTheme.typography.headlineSmall,
                color = LouColors.Terracota, fontWeight = FontWeight.Bold)
            PrecioReferencialUsd(producto.precio)
            LouSectionTitle("Detalles de la pieza")
            LouPanel(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Material", color = LouColors.TextoSecundario)
                    Text(producto.material, color = LouColors.Cafe, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = LouColors.Arena)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Dimensiones", color = LouColors.TextoSecundario)
                    Text("${producto.anchoCm} × ${producto.largoCm} cm", color = LouColors.Cafe)
                }
                HorizontalDivider(color = LouColors.Arena)
                Text(producto.descripcion, color = LouColors.Cafe)
            }
            LouPrimaryButton(if (esFavorito) "Quitar de favoritos" else "Agregar a favoritos",
                onFavorito, Modifier.fillMaxWidth(), enabled = permitirFavorito)
            Text("Los precios son referenciales. Puedes solicitar un diseño personalizado en Cotizaciones.",
                color = LouColors.TextoSecundario, style = MaterialTheme.typography.bodySmall)
        }
    }
}
