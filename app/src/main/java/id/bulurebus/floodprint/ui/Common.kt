package id.bulurebus.floodprint.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.bulurebus.floodprint.data.Level
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

// Warna diambil dari logo (sama dengan web).
val Blue = Color(0xFF0B5AA8)
val Sky = Color(0xFF1A97DC)
val Navy = Color(0xFF072F5F)
val Tint = Color(0xFFE9F4FC)
val Ink = Color(0xFF0D2138)
val Muted = Color(0xFF55687D)
val Line = Color(0xFFD8E6F2)
val Danger = Color(0xFFC62828)

val Level.color: Color
    get() = when (this) {
        Level.GREEN -> Color(0xFF1F7A3D)
        Level.YELLOW -> Color(0xFFF2AE00)
        Level.RED -> Danger
    }
val Level.onColor: Color get() = if (this == Level.YELLOW) Ink else Color.White

@Composable
fun FloodprintTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Blue,
            onPrimary = Color.White,
            primaryContainer = Tint,
            onPrimaryContainer = Navy,
            secondaryContainer = Tint,
            onSecondaryContainer = Blue,
            background = Color(0xFFF6FAFD),
            surface = Color(0xFFF6FAFD),
            surfaceContainer = Color.White,
            onSurface = Ink,
            onSurfaceVariant = Muted,
            outlineVariant = Line,
            error = Danger,
        ),
        typography = base.copy(
            headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
        ),
        content = content,
    )
}

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, highlighted: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val colors = CardDefaults.cardColors(containerColor = Color.White)
    val border = BorderStroke(if (highlighted) 2.dp else 1.dp, if (highlighted) Blue else Line)
    val body: @Composable ColumnScope.() -> Unit = { Column(Modifier.padding(14.dp), content = content) }
    if (onClick == null) {
        Card(modifier.fillMaxWidth(), shape = shape, colors = colors, border = border, content = body)
    } else {
        Card(onClick, modifier.fillMaxWidth(), shape = shape, colors = colors, border = border, content = body)
    }
}

/** Garis ombak dari logo, dipakai sebagai pemisah. */
@Composable
fun Wave() {
    Canvas(Modifier.fillMaxWidth().height(26.dp)) {
        val w = size.width
        val h = size.height
        val curve = Path().apply {
            moveTo(0f, h * 0.8f)
            cubicTo(w * 0.28f, -h * 0.1f, w * 0.52f, h * 0.9f, w * 0.72f, h * 0.6f)
            cubicTo(w * 0.86f, h * 0.4f, w * 0.94f, h * 0.2f, w, h * 0.15f)
        }
        val fill = Path().apply {
            addPath(curve)
            lineTo(w, 0f)
            lineTo(0f, 0f)
            close()
        }
        drawPath(fill, Tint)
        drawPath(curve, Blue, style = Stroke(3.dp.toPx()))
    }
}

@Composable
fun Badge(text: String, color: Color, onColor: Color) {
    Text(
        text,
        color = onColor,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 12.dp, vertical = 2.dp),
    )
}

@Composable
fun LevelBadge(level: Level) = Badge(level.label, level.color, level.onColor)

@Composable
fun Hint(text: String) = Text(text, color = Muted, style = MaterialTheme.typography.bodyMedium)

@Composable
fun Heading(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall)

fun formatTime(millis: Long?): String =
    if (millis == null || millis == 0L) "Waktu tidak diketahui"
    else SimpleDateFormat("d MMM yyyy, HH.mm", Locale.forLanguageTag("id-ID")).format(Date(millis))

fun cm(value: Double): String = String.format(Locale.forLanguageTag("id-ID"), "%.1f", value)

/** Jam yang diperbarui tiap 2 detik, untuk status sambungan alat. */
@Composable
fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(2000)
            value = System.currentTimeMillis()
        }
    }
    return now
}
