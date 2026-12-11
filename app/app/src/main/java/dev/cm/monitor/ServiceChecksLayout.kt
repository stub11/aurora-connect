package dev.cm.monitor

/** Responsive presentation only: never modifies actual SSH diagnostic evidence. */
internal object ServiceChecksLayout {
    val labels = listOf("Связь", "Чтение", "Права", "Режим", "Бэкапы")

    fun columns(fontScale: Float, widthDp: Int): Int =
        if (fontScale >= 1.3f || widthDp < 360) 3 else 5

    fun rows(fontScale: Float, widthDp: Int): List<List<Int>> =
        labels.indices.toList().chunked(columns(fontScale, widthDp))

    fun minHeightDp(fontScale: Float, widthDp: Int): Int =
        if (columns(fontScale, widthDp) == 3) 66 else 50
}
