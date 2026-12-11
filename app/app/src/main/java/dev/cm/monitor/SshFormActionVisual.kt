package dev.cm.monitor

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * SSH actions are rectangular, as in approved 8488.png.
 * Geometry is independent of connection/credential state.
 */
internal object SshFormActionVisual {
    const val cornerDp = 10
    fun heightDp(fontScale: Float): Int = if (fontScale >= 1.3f) 68 else 52
    enum class Kind(val accessibleName: String) {
        CONNECT("Подключиться или обновить SSH"),
        DELETE("Удалить сохранённое подключение")
    }
}

/** Original path-based vectors; never uses font/emoji icons or a network side effect. */
@Composable
internal fun SshFormActionIcon(
    kind: SshFormActionVisual.Kind,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val d = min(size.width, size.height)
        val x0 = (size.width - d) / 2f
        val y0 = (size.height - d) / 2f
        fun xy(x: Float, y: Float) = Offset(x0 + x*d, y0 + y*d)
        val thickness = 2.dp.toPx()
        when (kind) {
            SshFormActionVisual.Kind.CONNECT -> {
                val play = Path().apply {
                    moveTo(xy(.26f,.14f).x,xy(.26f,.14f).y)
                    lineTo(xy(.82f,.50f).x,xy(.82f,.50f).y)
                    lineTo(xy(.26f,.86f).x,xy(.26f,.86f).y)
                    close()
                }
                drawPath(play,color,style=Stroke(width=thickness))
            }
            SshFormActionVisual.Kind.DELETE -> {
                drawLine(color,xy(.20f,.25f),xy(.80f,.25f),
                    strokeWidth=thickness,cap=StrokeCap.Round)
                drawLine(color,xy(.40f,.13f),xy(.60f,.13f),
                    strokeWidth=thickness,cap=StrokeCap.Round)
                val bin = Path().apply {
                    moveTo(xy(.27f,.34f).x,xy(.27f,.34f).y)
                    lineTo(xy(.31f,.85f).x,xy(.31f,.85f).y)
                    lineTo(xy(.69f,.85f).x,xy(.69f,.85f).y)
                    lineTo(xy(.73f,.34f).x,xy(.73f,.34f).y)
                }
                drawPath(bin,color,style=Stroke(width=thickness))
                drawLine(color,xy(.43f,.43f),xy(.43f,.75f),
                    strokeWidth=thickness,cap=StrokeCap.Round)
                drawLine(color,xy(.57f,.43f),xy(.57f,.75f),
                    strokeWidth=thickness,cap=StrokeCap.Round)
            }
        }
    }
}
