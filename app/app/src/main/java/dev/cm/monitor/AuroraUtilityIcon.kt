package dev.cm.monitor

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal enum class AuroraUtilityGlyph { BACKUP, RESTORE, FOLDER, VERIFY, REFRESH, SETTINGS, NETWORK, COMPUTER, CODE, WARNING, STATUS_OK, STATUS_UNKNOWN }

/** Decorative local geometry; the containing action owns semantics and enabled state. */
@Composable
internal fun AuroraUtilityIcon(glyph: AuroraUtilityGlyph, ink: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w=size.width
        val h=size.height
        val sw=1.7.dp.toPx()
        val stroke=Stroke(sw,cap=StrokeCap.Round,join=StrokeJoin.Round)
        fun pt(x:Float,y:Float)=Offset(w*x,h*y)
        fun line(x:Float,y:Float,x2:Float,y2:Float)=drawLine(ink,pt(x,y),pt(x2,y2),sw,cap=StrokeCap.Round)
        when(glyph) {
            AuroraUtilityGlyph.BACKUP -> {
                drawOval(ink,pt(.16f,.1f),Size(w*.68f,h*.23f),style=stroke)
                line(.16f,.22f,.16f,.79f);line(.84f,.22f,.84f,.79f)
                drawArc(ink,0f,180f,false,pt(.16f,.38f),Size(w*.68f,h*.23f),style=stroke)
                drawArc(ink,0f,180f,false,pt(.16f,.67f),Size(w*.68f,h*.23f),style=stroke)
            }
            AuroraUtilityGlyph.RESTORE -> {
                // Restore from archive: downward arrow entering a local tray.
                // Deliberately distinct from the circular REFRESH glyph.
                line(.50f,.12f,.50f,.64f)
                line(.30f,.46f,.50f,.66f)
                line(.70f,.46f,.50f,.66f)
                val tray=Path().apply {
                    moveTo(w*.13f,h*.66f)
                    lineTo(w*.13f,h*.88f)
                    lineTo(w*.87f,h*.88f)
                    lineTo(w*.87f,h*.66f)
                }
                drawPath(tray,ink,style=stroke)
            }
            AuroraUtilityGlyph.REFRESH -> {
                drawArc(ink,42f,282f,false,pt(.12f,.12f),Size(w*.76f,h*.76f),style=stroke)
                val p=Path().apply{moveTo(w*.58f,h*.05f);lineTo(w*.9f,h*.12f);lineTo(w*.84f,h*.43f)}
                drawPath(p,ink,style=stroke)
            }
            AuroraUtilityGlyph.FOLDER -> {
                val p=Path().apply{moveTo(w*.08f,h*.25f);lineTo(w*.4f,h*.25f);lineTo(w*.5f,h*.39f);lineTo(w*.92f,h*.39f);lineTo(w*.92f,h*.84f);lineTo(w*.08f,h*.84f);close()}
                drawPath(p,ink,style=stroke)
            }
            AuroraUtilityGlyph.VERIFY -> {
                val p=Path().apply{moveTo(w*.5f,h*.08f);lineTo(w*.86f,h*.24f);lineTo(w*.8f,h*.65f);quadraticTo(w*.68f,h*.86f,w*.5f,h*.94f);quadraticTo(w*.32f,h*.86f,w*.2f,h*.65f);lineTo(w*.14f,h*.24f);close()}
                drawPath(p,ink,style=stroke)
                line(.33f,.5f,.46f,.63f);line(.46f,.63f,.69f,.38f)
            }
            AuroraUtilityGlyph.SETTINGS -> {
                drawCircle(ink,w*.26f,style=stroke);drawCircle(ink,w*.07f)
                for(i in 0..7){val a=i*Math.PI/4;val x=kotlin.math.cos(a).toFloat();val y=kotlin.math.sin(a).toFloat();line(.5f+.33f*x,.5f+.33f*y,.5f+.45f*x,.5f+.45f*y)}
            }
            AuroraUtilityGlyph.NETWORK -> {
                for(r in listOf(.16f,.29f,.42f))drawArc(ink,215f,110f,false,pt(.5f-r,.83f-r),Size(w*r*2,h*r*2),style=stroke)
                drawCircle(ink,w*.045f,pt(.5f,.82f))
            }
            AuroraUtilityGlyph.COMPUTER -> {
                val screen=Path().apply {
                    moveTo(w*.10f,h*.15f);lineTo(w*.90f,h*.15f)
                    lineTo(w*.90f,h*.69f);lineTo(w*.10f,h*.69f);close()
                }
                drawPath(screen,ink,style=stroke)
                line(.5f,.69f,.5f,.84f)
                line(.29f,.85f,.71f,.85f)
            }
            AuroraUtilityGlyph.CODE -> {
                line(.39f,.25f,.18f,.50f);line(.18f,.50f,.39f,.75f)
                line(.61f,.25f,.82f,.50f);line(.82f,.50f,.61f,.75f)
                line(.55f,.18f,.45f,.82f)
            }
            AuroraUtilityGlyph.WARNING -> {
                val triangle=Path().apply {
                    moveTo(w*.50f,h*.10f)
                    lineTo(w*.94f,h*.87f)
                    lineTo(w*.06f,h*.87f)
                    close()
                }
                drawPath(triangle,ink,style=stroke)
                line(.50f,.38f,.50f,.63f)
                drawCircle(ink, radius=w*.035f, center=pt(.50f,.76f))
            }
            AuroraUtilityGlyph.STATUS_OK -> {
                drawCircle(ink,w*.42f,pt(.5f,.5f),style=stroke)
                line(.27f,.50f,.44f,.66f)
                line(.44f,.66f,.74f,.35f)
            }
            AuroraUtilityGlyph.STATUS_UNKNOWN -> {
                drawCircle(ink,w*.42f,pt(.5f,.5f),style=stroke)
                line(.50f,.26f,.50f,.52f)
                drawCircle(ink,radius=w*.032f,center=pt(.50f,.70f))
            }
        }
    }
}