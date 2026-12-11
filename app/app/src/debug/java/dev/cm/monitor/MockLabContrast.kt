package dev.cm.monitor

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/** Debug-only contrast palette. Never included in the production release source set. */
internal object MockLabContrast {
    const val surfaceRgb: Int = 0x172B42
    const val foregroundRgb: Int = 0xF4F8FF
    const val actionRgb: Int = 0x39E6BB

    val surface = Color(0xFF172B42)
    val foreground = Color(0xFFF4F8FF)
    val action = Color(0xFF39E6BB)

    fun stackedHeader(fontScale: Float, widthDp: Int): Boolean =
        fontScale >= 1.3f || widthDp < 360

    private fun linear(c: Int): Double {
        val value = c / 255.0
        return if (value <= 0.04045) value / 12.92
        else ((value + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(rgb: Int): Double =
        0.2126 * linear(rgb shr 16 and 255) +
        0.7152 * linear(rgb shr 8 and 255) +
        0.0722 * linear(rgb and 255)

    fun contrastRatio(a: Int, b: Int): Double {
        val light = maxOf(luminance(a), luminance(b))
        val dark = minOf(luminance(a), luminance(b))
        return (light + 0.05) / (dark + 0.05)
    }
}
