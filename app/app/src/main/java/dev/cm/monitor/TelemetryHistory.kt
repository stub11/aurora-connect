package dev.cm.monitor

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import kotlin.math.pow
import kotlin.math.floor
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.MaterialTheme

/** Keeps no sensitive data: only bounded in-memory samples while CM is open. */
internal data class TelemetryPoint(
    val cpu: Double?,
    val ram: Double?,
    val load1: Double?,
    val temp: Double?,
    val rxBps: Double?,
    val txBps: Double?
)

internal object TelemetryHistory {
    const val CAPACITY = 180
    fun <T> append(previous: List<T>, point: T): List<T> =
        if (previous.size >= CAPACITY) previous.drop(previous.size - CAPACITY + 1) + point
        else previous + point
}

@Composable
internal fun MiniMetric(
    title: String,
    value: String,
    points: List<Double?>,
    modifier: Modifier = Modifier,
    note: String = "",
    percentScale: Boolean = false
) {
    val accent = when {
        title.startsWith("Процессор") || title == "CPU" -> Color(0xFF39DE97)
        title.startsWith("Память") -> Color(0xFFB77DFF)
        title.startsWith("Темп") -> Color(0xFF3FE7AC)
        title.startsWith("Нагрузка") -> Color(0xFF70B8FF)
        title.startsWith("Приём") -> Color(0xFF2EC9FF)
        title.startsWith("Отдача") -> Color(0xFFC77BFB)
        else -> Color(0xFF38DDF5)
    }
    Card(
        modifier = modifier.height(
            if (androidx.compose.ui.platform.LocalConfiguration.current.fontScale >= 1.3f)
                105.dp else 78.dp),
        colors = CardDefaults.cardColors(containerColor = Color(AuroraPalette.surface), contentColor = Color.White),
        border = BorderStroke(1.dp, Color(AuroraPalette.outline)),
        shape = RoundedCornerShape(17.dp)
    ) {
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(
                    listOf(Color(AuroraPalette.surfaceRaised), Color(AuroraPalette.surfaceInset))))
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricVectorIcon(title, accent)
                Text(title, color = Color(0xFFC2D0E4),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(value, color = accent, fontWeight = FontWeight.Bold,
                fontSize = 18.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, softWrap = false)
            Row(Modifier.fillMaxWidth().height(16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (note.isNotBlank()) {
                    Text(note, color = Color(AuroraPalette.secondary),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                }
                if (points.count { it != null && it.isFinite() } >= 3) {
                    Sparkline(points, accent,
                        modifier = Modifier.weight(if (note.isBlank()) 1f else 0.8f)
                            .fillMaxHeight(),
                        percentScale = percentScale)
                } else if (note.isBlank()) {
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

/**
 * Use coarse, human-friendly ceiling bands (1/2/5 × powers of ten) so
 * tiny telemetry changes do not rescale the chart on every SSH sample.
 */
internal object SparklineScale {
    fun ceiling(value: Double): Double {
        if (!value.isFinite() || value <= 0.0) return 1.0
        val order = 10.0.pow(floor(kotlin.math.log10(value)))
        val unit = (value / order).coerceAtLeast(1.0)
        val step = when {
            unit <= 1.0 -> 1.0
            unit <= 2.0 -> 2.0
            unit <= 5.0 -> 5.0
            else -> 10.0
        }
        return (step * order).coerceAtLeast(0.1)
    }

    fun shouldUpdate(current: Double, required: Double, maximum: Double): Boolean =
        current <= 0.0 || required > current || maximum < current * 0.25
}

@Composable
internal fun Sparkline(
    points: List<Double?>, color: Color, modifier: Modifier = Modifier,
    percentScale: Boolean = false
) {
    val maximum = points.filterNotNull().filter { it.isFinite() }.maxOrNull() ?: 0.0
    val required = SparklineScale.ceiling(maximum)
    var retainedHigh by remember { mutableDoubleStateOf(0.0) }
    // Expand immediately for peaks; shrink only after all retained samples
    // fall below a quarter of the current axis. Prevents one-poll zoom jitter.
    LaunchedEffect(required, maximum, percentScale) {
        if (!percentScale && SparklineScale.shouldUpdate(retainedHigh, required, maximum)) {
            retainedHigh = required
        }
    }
    Canvas(modifier) {
        if (points.size < 3) return@Canvas
        if (points.count { it != null && it.isFinite() } < 3) return@Canvas
        val low = 0.0
        val high = if (percentScale) 100.0 else retainedHigh.coerceAtLeast(required)
        val span = high.coerceAtLeast(0.1)
        val path = Path()
        var active = false
        points.forEachIndexed { index, value ->
            if (value == null || !value.isFinite()) {
                active = false
            } else {
                // A fresh session uses a minimum 12-sample display window.
                // It keeps x positions stable from one poll to the next without
                // hiding the first samples in the last 2% of a 180-sample chart.
                val visibleSlots = points.size.coerceAtLeast(12).coerceAtMost(TelemetryHistory.CAPACITY)
                val firstVisible = (points.size - visibleSlots).coerceAtLeast(0)
                val x = size.width * (index - firstVisible).coerceAtLeast(0) /
                    (visibleSlots - 1).toFloat()
                val y = size.height * (1f - ((value - low) / span).toFloat().coerceIn(0f, 1f))
                if (!active) path.moveTo(x, y) else path.lineTo(x, y)
                active = true
            }
        }
        drawPath(path, color = color, style = Stroke(width = 2.dp.toPx()))
    }
}

/** Local vector geometry: consistent stroke weight at every Android density. */
@Composable
private fun MetricVectorIcon(title: String, tint: Color) {
    Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        fun line(x: Float, y: Float, x2: Float, y2: Float) =
            drawLine(tint, androidx.compose.ui.geometry.Offset(w*x, h*y),
                androidx.compose.ui.geometry.Offset(w*x2, h*y2), stroke)
        when {
            title == "Аптайм" -> {
                drawCircle(tint, w*.39f, style = Stroke(stroke))
                line(.5f,.25f,.5f,.5f); line(.5f,.5f,.7f,.62f)
            }
            title.startsWith("Темп") -> {
                drawRoundRect(tint, androidx.compose.ui.geometry.Offset(w*.4f,h*.08f),
                    androidx.compose.ui.geometry.Size(w*.2f,h*.65f),
                    androidx.compose.ui.geometry.CornerRadius(w*.1f), style = Stroke(stroke))
                drawCircle(tint,w*.2f,androidx.compose.ui.geometry.Offset(w*.5f,h*.75f))
                line(.75f,.25f,.9f,.25f); line(.75f,.43f,.9f,.43f)
            }
            title.startsWith("Приём") || title.startsWith("Отдача") -> {
                val down = title.startsWith("Приём")
                val tip = if(down) .85f else .15f
                val wing = if(down) .6f else .4f
                line(.5f,.15f,.5f,.85f); line(.2f,wing,.5f,tip); line(.8f,wing,.5f,tip)
            }
            title.startsWith("Память") -> {
                for (y in listOf(.15f,.6f)) {
                    drawRect(tint, androidx.compose.ui.geometry.Offset(w*.12f,h*y),
                        androidx.compose.ui.geometry.Size(w*.76f,h*.25f), style = Stroke(stroke))
                    line(.25f,y+.12f,.35f,y+.12f)
                }
            }
            else -> {
                drawRect(tint, androidx.compose.ui.geometry.Offset(w*.25f,h*.25f),
                    androidx.compose.ui.geometry.Size(w*.5f,h*.5f), style = Stroke(stroke))
                for (p in listOf(.35f,.65f)) {
                    line(p,.08f,p,.25f); line(p,.75f,p,.92f)
                    line(.08f,p,.25f,p); line(.75f,p,.92f,p)
                }
            }
        }
    }
}