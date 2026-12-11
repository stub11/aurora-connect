package dev.cm.monitor

/**
 * Display-only labels for compact Home network diagnostics.
 * Accessibility and telemetry keep the original unabridged values.
 */
internal object NetworkTypographySpec {
    fun isCompact(fontScale: Float, widthDp: Int): Boolean =
        fontScale >= 1.3f || widthDp < 360

    fun header(fontScale: Float, widthDp: Int): String =
        if (isCompact(fontScale, widthDp)) "Сеть" else "Сеть и подключения"

    fun label(name: String, fontScale: Float, widthDp: Int): String =
        if (isCompact(fontScale, widthDp) && name == "WAN и резервный канал")
            "WAN · резерв"
        else name

    fun valueLines(fontScale: Float, widthDp: Int): Int =
        if (isCompact(fontScale, widthDp)) 2 else 1
}
