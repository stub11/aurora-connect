package dev.cm.monitor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.max

/**
 * Traffic from actual SSH counter deltas. Both RX/TX use one shared y-axis;
 * the filled area is derived from the same measured points (no fake history).
 */
@Composable
internal fun AuroraTrafficChart(
    rxBytesPerSecond: List<Double?>,
    txBytesPerSecond: List<Double?>,
    modifier: Modifier = Modifier,
    showAxes: Boolean = false,
    expanded: Boolean = false
) {
    val samples = max(rxBytesPerSecond.size, txBytesPerSecond.size)
    val anyValid = (rxBytesPerSecond + txBytesPerSecond).any {
        it != null && it.isFinite() && it >= 0.0
    }
    val plotHeightDp = TrafficChartPresentation.plotHeightDp(
        samples, anyValid, expanded).dp
    Column(modifier.fillMaxWidth()) {
    if (showAxes && samples >= 2 && anyValid) {
        val top = TrafficChartViewport.ceiling(rxBytesPerSecond, txBytesPerSecond)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0", color = Color(AuroraPalette.secondary), style = MaterialTheme.typography.labelSmall)
            Text("Шкала до ${MonitoringDisplay.rate(top)}", color = Color(AuroraPalette.secondary),
                style = MaterialTheme.typography.labelSmall)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showAxes && samples >= 2 && anyValid) {
            val axisTop = TrafficChartViewport.ceiling(rxBytesPerSecond, txBytesPerSecond)
            Column(Modifier.width(63.dp).height(plotHeightDp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End) {
                TrafficAxisLabel(TrafficChartViewport.tickLabel(axisTop, 1.0))
                TrafficAxisLabel(TrafficChartViewport.tickLabel(axisTop, 0.5))
                TrafficAxisLabel(TrafficChartViewport.tickLabel(axisTop, 0.0))
            }
        }
        Box(Modifier.height(plotHeightDp).weight(1f).semantics {
            contentDescription = TrafficChartAccessibility.description(rxBytesPerSecond, txBytesPerSecond)
        }) {
            if (samples < 2 || !anyValid) {
                Text(
                    "Собираем историю трафика",
                    color = Color(0xFF8EA9C9),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    val top = TrafficChartViewport.ceiling(rxBytesPerSecond, txBytesPerSecond)
                    val pad = 3.dp.toPx()
                    val plotHeight = size.height - 2 * pad
                    val step = 12
                    // Progressive 12-sample warmup avoids a 2%-width first graph.
                    val slots = if (showAxes) max(samples, 2) else max(samples, step)
                    for (i in 1..3) {
                        val y = pad + plotHeight * i / 4f
                        drawLine(Color(0xFF30445F).copy(alpha = .65f),
                            Offset(0f, y), Offset(size.width, y),
                            strokeWidth = 1.dp.toPx())
                    }
                    for (i in 1..3) {
                        val x = size.width * i / 4f
                        drawLine(Color(0xFF30445F).copy(alpha = .42f),
                            Offset(x, pad), Offset(x, size.height - pad),
                            strokeWidth = 1.dp.toPx())
                    }
                    drawTrafficSeries(rxBytesPerSecond, slots, top,
                        Color(0xFF21C8FF), pad, plotHeight)
                    drawTrafficSeries(txBytesPerSecond, slots, top,
                        Color(0xFFC16AFF), pad, plotHeight)
                }
            }
        }
    }
    if (showAxes && samples >= 2 && anyValid) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Начало окна", modifier = Modifier.weight(1f), maxLines = 2,
                color = Color(AuroraPalette.secondary), style = MaterialTheme.typography.labelSmall)
            Text("Последний замер", modifier = Modifier.weight(1f), maxLines = 2,
                textAlign = TextAlign.End,
                color = Color(AuroraPalette.secondary), style = MaterialTheme.typography.labelSmall)
        }
    }
    }
}

@Composable
private fun TrafficAxisLabel(value: String) {
    Text(value, color = Color(AuroraPalette.secondary),
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1, softWrap = false,
        textAlign = TextAlign.End)
}

private fun DrawScope.drawTrafficSeries(
    values: List<Double?>,
    slots: Int,
    top: Double,
    color: Color,
    padding: Float,
    plotHeight: Float
) {
    if (values.isEmpty()) return
    val line = Path()
    val fill = Path()
    val displayStart = (values.size - slots).coerceAtLeast(0)
    var segmentStarted = false
    var segmentEndX = 0f

    fun flush() {
        if (!segmentStarted) return
        fill.lineTo(segmentEndX, padding + plotHeight)
        fill.close()
        drawPath(fill, brush = Brush.verticalGradient(
            colors = listOf(color.copy(alpha = .27f), color.copy(alpha = 0f)),
            startY = padding, endY = padding + plotHeight
        ))
        drawPath(line, color, style = Stroke(width = 2.dp.toPx(),
            cap = StrokeCap.Round))
        line.reset()
        fill.reset()
        segmentStarted = false
    }

    values.forEachIndexed { index, v ->
        if (v == null || !v.isFinite() || v < 0.0 || index < displayStart) {
            flush()
        } else {
            val x = size.width * (index - displayStart) / (slots - 1).toFloat()
            val y = padding + plotHeight *
                (1f - (v / top).toFloat().coerceIn(0f, 1f))
            if (!segmentStarted) {
                line.moveTo(x, y)
                fill.moveTo(x, padding + plotHeight)
                fill.lineTo(x, y)
                segmentStarted = true
            } else {
                line.lineTo(x, y)
                fill.lineTo(x, y)
            }
            segmentEndX = x
        }
    }
    flush()
}
