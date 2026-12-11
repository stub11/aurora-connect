package dev.cm.monitor

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** Original vector navigation icons, avoiding font-specific Unicode glyphs. */
@Composable
internal fun AuroraNavIcon(index: Int, active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val color = if (active) Color(0xFF35CFFF) else Color(0xFFB5C7E2)
        val d = min(size.width, size.height)
        val left = (size.width - d) / 2f
        val top = (size.height - d) / 2f
        fun point(x: Float, y: Float) = Offset(left + d*x, top + d*y)
        fun stroke(points: List<Pair<Float,Float>>) {
            val p = Path()
            points.forEachIndexed { k, xy ->
                val pt = point(xy.first, xy.second)
                if (k == 0) p.moveTo(pt.x,pt.y) else p.lineTo(pt.x,pt.y)
            }
            drawPath(p,color,style=Stroke(width=2.dp.toPx(),cap=StrokeCap.Round,
                join=StrokeJoin.Round))
        }
        when(index) {
            0 -> {
                stroke(listOf(.10f to .45f,.50f to .12f,.90f to .45f))
                stroke(listOf(.20f to .38f,.20f to .89f,.80f to .89f,.80f to .38f))
                stroke(listOf(.42f to .88f,.42f to .61f,.58f to .61f,.58f to .88f))
            }
            1 -> {
                stroke(listOf(.10f to .32f,.50f to .11f,.90f to .32f,.50f to .54f,.10f to .32f))
                stroke(listOf(.10f to .49f,.50f to .72f,.90f to .49f))
                stroke(listOf(.10f to .67f,.50f to .90f,.90f to .67f))
            }
            2 -> {
                stroke(listOf(.07f to .55f,.28f to .55f,.38f to .27f,
                    .48f to .79f,.58f to .37f,.66f to .55f,.93f to .55f))
            }
            3 -> {
                drawOval(color, topLeft = point(.22f,.12f),
                    size = androidx.compose.ui.geometry.Size(d*.56f,d*.20f),
                    style=Stroke(width=2.dp.toPx()))
                stroke(listOf(.22f to .22f,.22f to .77f))
                stroke(listOf(.78f to .22f,.78f to .77f))
                val p=Path().apply {
                    moveTo(point(.22f,.47f).x,point(.22f,.47f).y)
                    cubicTo(point(.42f,.62f).x,point(.42f,.62f).y,
                        point(.64f,.62f).x,point(.64f,.62f).y,
                        point(.78f,.47f).x,point(.78f,.47f).y)
                }
                drawPath(p,color,style=Stroke(width=2.dp.toPx()))
                drawArc(color,0f,180f,false,
                    topLeft=point(.22f,.67f),
                    size=androidx.compose.ui.geometry.Size(d*.56f,d*.20f),
                    style=Stroke(width=2.dp.toPx()))
            }
            else -> {
                drawCircle(color,radius=d*.21f,center=point(.5f,.5f),
                    style=Stroke(width=2.dp.toPx()))
                listOf(0f,45f,90f,135f,180f,225f,270f,315f).forEach { deg ->
                    val rad = Math.toRadians(deg.toDouble())
                    val x = kotlin.math.cos(rad).toFloat()
                    val y = kotlin.math.sin(rad).toFloat()
                    drawLine(color,point(.5f+x*.29f,.5f+y*.29f),
                        point(.5f+x*.40f,.5f+y*.40f),
                        strokeWidth=2.dp.toPx(),cap=StrokeCap.Round)
                }
                drawCircle(color,radius=d*.065f,center=point(.5f,.5f))
            }
        }
    }
}
