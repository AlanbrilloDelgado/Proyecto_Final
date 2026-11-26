package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.Business
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

/**
 * Cuadro con el mapa del negocio usando OpenStreetMap (osmdroid): es gratuito y no
 * necesita clave de API, a diferencia de Google Maps.
 * Al tocar el cuadro se abre la ubicación en la app de mapas del teléfono
 * (Google Maps, OsmAnd, Waze, etc.) o, si no hay ninguna, en openstreetmap.org.
 */
@Composable
fun BusinessMapCard(business: Business, modifier: Modifier = Modifier) {
    val lat = business.latitude ?: return
    val lng = business.longitude ?: return
    val context = LocalContext.current

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .clickable { openLocation(context, lat, lng, business.name) }
            .testTag("business_map_card")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            ) {
                OsmMapPreview(lat, lng, business.name)

                // Capa transparente encima del mapa: el mapa no se mueve con el dedo
                // (para no pelear con el scroll de la pantalla) y cualquier toque abre la ubicación
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable { openLocation(context, lat, lng, business.name) }
                )

                // Atribución obligatoria de OpenStreetMap
                Text(
                    "© OpenStreetMap contributors",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .background(Color.White.copy(alpha = 0.8f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }

            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.LocationOn, contentDescription = null,
                    tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Ubicación", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (business.address.isNotBlank()) {
                        Text(business.address, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Toca para abrir en tu app de mapas", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary)
                }
                Icon(
                    Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Abrir ubicación",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/** Mapa de OpenStreetMap con un pin en la ubicación del negocio. */
@Composable
private fun OsmMapPreview(lat: Double, lng: Double, title: String) {
    AndroidView(
        factory = { ctx ->
            configureOsmdroid(ctx)
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(false)
                zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(17.0)
                val point = GeoPoint(lat, lng)
                controller.setCenter(point)
                overlays.add(
                    Marker(this).apply {
                        position = point
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        this.title = title
                    }
                )
            }
        },
        update = { map ->
            // Si cambia el negocio, se mueve el mapa y el pin
            val point = GeoPoint(lat, lng)
            map.controller.setCenter(point)
            (map.overlays.firstOrNull { it is Marker } as? Marker)?.position = point
            map.invalidate()
        },
        onRelease = { map -> map.onDetach() },
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * Configuración que pide OpenStreetMap:
 * - User-Agent propio (la política de uso de OSM lo exige).
 * - Caché de mosaicos dentro de la app, para no necesitar permiso de almacenamiento.
 */
private fun configureOsmdroid(context: Context) {
    val config = Configuration.getInstance()
    config.userAgentValue = context.packageName
    val base = File(context.cacheDir, "osmdroid")
    config.osmdroidBasePath = base
    config.osmdroidTileCache = File(base, "tiles")
}

/**
 * Abre la ubicación en la app de mapas instalada (geo: es un estándar de Android).
 * Si no hay ninguna app de mapas, se abre openstreetmap.org en el navegador.
 */
fun openLocation(context: Context, lat: Double, lng: Double, label: String) {
    val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        val web = Uri.parse("https://www.openstreetmap.org/?mlat=$lat&mlon=$lng#map=18/$lat/$lng")
        context.startActivity(Intent(Intent.ACTION_VIEW, web).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
