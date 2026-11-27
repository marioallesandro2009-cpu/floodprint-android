package id.bulurebus.floodprint.ui

import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.sp
import id.bulurebus.floodprint.data.Cause
import id.bulurebus.floodprint.data.Level
import kotlin.math.sin
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import id.bulurebus.floodprint.data.Alert
import id.bulurebus.floodprint.data.Reading
import id.bulurebus.floodprint.data.Site
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker

// Jembatan USB mengirim tiap 5 detik; lewat 20 detik tanpa data berarti terputus.
private const val STALE_MS = 20_000L

private fun linkText(site: Site, now: Long): String {
    val at = site.readingAt ?: return "Belum ada data alat"
    val age = (now - at).coerceAtLeast(0)
    return if (age <= STALE_MS) "Alat tersambung · ${age / 1000} detik lalu" else "Alat terputus · data terakhir ${formatTime(at)}"
}

@Composable
fun MonitorScreen(sites: List<Site>?, alerts: List<Alert>) {
    var picked by rememberSaveable { mutableStateOf("") }
    val now = rememberNow()
    val context = LocalContext.current

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (sites == null) item { Text("Memuat pantauan…", Modifier.padding(20.dp)) }
        else if (sites.isEmpty()) item { Text("Belum ada titik pantau. Tambahkan di Admin.", Modifier.padding(20.dp)) }
        else {
            val ranked = sites.sortedByDescending { it.status.ordinal }
            val site = sites.firstOrNull { it.id == picked } ?: ranked.first()
            val alert = alerts.firstOrNull { it.isOpen && it.siteId == site.id }

            val online = site.readingAt != null && now - site.readingAt <= STALE_MS
            item { DrainHero(site, alert, linkText(site, now), site.reading?.etaSeconds?.takeIf { online }) }
            item { Wave() }
            item {
                Column(Modifier.padding(start = 20.dp, end = 48.dp, top = 8.dp, bottom = 12.dp)) {
                    Text("${sites.size} titik dipantau", color = Muted, fontSize = 13.sp)
                    Text(site.name, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold)
                    Hint(site.address.ifBlank { "Lokasi belum diatur" })
                    if (site.hasLocation) {
                        TextButton(
                            onClick = {
                                val url = "https://www.openstreetmap.org/?mlat=${site.lat}&mlon=${site.lng}#map=18/${site.lat}/${site.lng}"
                                context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                            },
                            contentPadding = PaddingValues(0.dp),
                        ) { Text("Buka di peta") }
                    }
                }
            }
            items(ranked.filter { it.id != site.id }, key = { it.id }) { s ->
                Row(
                    Modifier.fillMaxWidth().clickable { picked = s.id }.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (s.noData) Muted else s.status.color))
                    Spacer(Modifier.width(12.dp))
                    Text(s.name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Hint(if (s.noData) "belum ada data" else s.status.label)
                }
            }
            if (sites.any { it.hasLocation }) {
                // Peta menempel ke tepi kiri, menyisakan ruang di kanan.
                item { Box(Modifier.padding(end = 40.dp, top = 8.dp)) { SiteMap(sites, site) { picked = it } } }
            }
        }
    }
}

private fun why(site: Site, alert: Alert?) = when {
    site.noData -> "Alat belum mengirim data."
    alert?.cause == Cause.BLOCKAGE -> "Ada yang menahan air di antara dua sensor."
    alert?.cause == Cause.HIGH_FLOW -> "Air tinggi di kedua sisi, kemungkinan hujan."
    site.status == Level.GREEN -> "Air mengalir lancar."
    else -> "Pantau titik ini."
}

/** Status titik dan penampang salurannya, selebar layar; latarnya mengikuti status. */
@Composable
private fun DrainHero(site: Site, alert: Alert?, state: String, etaSeconds: Int?) {
    val level = site.status
    val onColor = if (level == Level.RED) Color.White else Navy
    Column(
        Modifier.fillMaxWidth().background(Tint).drawBehind {
            val h = 170.dp.toPx()
            if (level == Level.RED) {
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * 0.9f, 0f); lineTo(size.width * 0.7f, h); lineTo(0f, h); close() }, Danger)
            } else if (level == Level.YELLOW) {
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, h * 0.6f); lineTo(0f, h); close() }, Level.YELLOW.color)
            }
        },
    ) {
        Column(Modifier.padding(start = 20.dp, top = 18.dp).fillMaxWidth(0.68f).heightIn(min = 152.dp)) {
            Text(if (site.noData) "Belum ada data" else level.label, color = onColor, fontSize = if (site.noData) 34.sp else 52.sp, lineHeight = 54.sp, fontWeight = FontWeight.ExtraBold)
            Text(why(site, alert), color = onColor, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(state, color = onColor, fontSize = 12.sp)
            if (etaSeconds != null) {
                val left = if (etaSeconds < 90) "$etaSeconds detik" else "${(etaSeconds + 30) / 60} menit"
                Text("Perkiraan penuh ± $left lagi", color = onColor, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Drain(site.reading)
    }
}

@Composable
private fun Drain(reading: Reading?) {
    val full = reading?.let { maxOf(it.limit * 1.6, it.h1 * 1.5, it.h2 * 1.5, 1.0) } ?: 1.0
    val spec = tween<Float>(900)
    val h1 by animateFloatAsState(((reading?.h1 ?: 0.0) / full).toFloat().coerceIn(0f, 1f), spec, label = "hulu")
    val h2 by animateFloatAsState(((reading?.h2 ?: 0.0) / full).toFloat().coerceIn(0f, 1f), spec, label = "hilir")
    val phase by rememberInfiniteTransition(label = "ombak").animateFloat(
        0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "fase",
    )
    val limit = ((reading?.limit ?: 0.0) / full).toFloat()
    val description = reading?.let { "Air hulu ${cm(it.h1)} cm, hilir ${cm(it.h2)} cm, batas ${cm(it.limit)} cm" } ?: "Belum ada data air"

    BoxWithConstraints(Modifier.fillMaxWidth().height(250.dp).semantics { contentDescription = description }) {
        val total = maxHeight
        val width = maxWidth
        Canvas(Modifier.fillMaxSize()) {
            if (reading != null) {
                fun water(left: Float, right: Float, level: Float) {
                    val top = size.height * (1 - level)
                    val path = Path().apply {
                        moveTo(left, size.height)
                        var x = left
                        while (x < right) {
                            lineTo(x, top + sin(x / 40.dp.toPx() * Math.PI.toFloat() + phase) * 4.dp.toPx())
                            x += 4.dp.toPx()
                        }
                        lineTo(right, top)
                        lineTo(right, size.height)
                        close()
                    }
                    drawPath(path, Sky)
                }
                water(0f, size.width * 0.58f, h1)
                water(size.width * 0.60f, size.width, h2)
                val barrier = size.height * limit * 0.7f
                drawRect(Navy, Offset(size.width * 0.575f, size.height - barrier), Size(size.width * 0.03f, barrier))
                val y = size.height * (1 - limit)
                drawLine(Danger, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f)))
            }
            drawRect(Navy, Offset(0f, size.height - 5.dp.toPx()), Size(size.width, 5.dp.toPx()))
        }
        if (reading != null) {
            // Angka duduk tepat di atas permukaan air masing-masing sisi.
            WaterNumber("Hulu", reading.h1, 56, Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = total * h1 + 10.dp))
            WaterNumber("Hilir", reading.h2, 32, Modifier.align(Alignment.BottomStart).padding(start = width * 0.64f, bottom = total * h2 + 10.dp))
            Text("batas ${cm(reading.limit)} cm", color = Danger, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = total * limit + 2.dp))
        }
    }
}

@Composable
private fun WaterNumber(label: String, value: Double, size: Int, modifier: Modifier) {
    val shown by animateFloatAsState(value.toFloat(), tween(900), label = label)
    Column(modifier) {
        Text(label, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(cm(shown.toDouble()), color = Navy, fontSize = size.sp, lineHeight = size.sp, fontWeight = FontWeight.ExtraBold)
            Text(" cm", color = Navy, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SiteMap(sites: List<Site>, selected: Site, onSelect: (String) -> Unit) {
    val context = LocalContext.current
    val map = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(16.0)
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose {
            map.onPause()
            map.onDetach()
        }
    }
    // Kamera hanya dipindah saat titik yang dipilih atau lokasinya berubah.
    val centered = remember { arrayOf("") }
    AndroidView(
        factory = { map },
        modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)),
        update = { view ->
            view.overlays.clear()
            view.overlays.add(CopyrightOverlay(context))
            sites.filter { it.hasLocation }.forEach { site ->
                val size = if (site.id == selected.id) 64 else 46
                val dot = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    // Tetes air: tiga sudut bulat, satu lancip.
                    val r = size / 2f
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, r, r)
                    setColor(if (site.noData) 0xFF9AA5B1.toInt() else argb(site))
                    setStroke(6, 0xFFFFFFFF.toInt())
                    setSize(size, size)
                }
                view.overlays.add(
                    Marker(view).apply {
                        position = GeoPoint(site.lat, site.lng)
                        icon = dot
                        title = site.name
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        setOnMarkerClickListener { _, _ ->
                            onSelect(site.id)
                            true
                        }
                    },
                )
            }
            val target = if (selected.hasLocation) selected else sites.first { it.hasLocation }
            val key = "${target.id}:${target.lat},${target.lng}"
            if (centered[0] != key) {
                centered[0] = key
                view.controller.setCenter(GeoPoint(target.lat, target.lng))
            }
            view.invalidate()
        },
    )
}

private fun argb(site: Site): Int = when (site.status.ordinal) {
    0 -> 0xFF1F7A3D.toInt()
    1 -> 0xFFF2AE00.toInt()
    else -> 0xFFC62828.toInt()
}

