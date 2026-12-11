package dev.cm.monitor

/** Pure layout policy for readable service cards on narrow large-font screens. */
internal object ServiceCardLayout {
    fun useTwoRowHeader(fontScale: Float, screenWidthDp: Int): Boolean =
        fontScale >= 1.3f && screenWidthDp < 440

    /** PID and init must remain individually legible at 160% and narrow widths. */
    fun stackMetadata(fontScale: Float, screenWidthDp: Int): Boolean =
        fontScale >= 1.3f || screenWidthDp < 360

    fun metadataLines(fontScale: Float, screenWidthDp: Int): Int =
        if (stackMetadata(fontScale, screenWidthDp)) 2 else 1

    /** Indices: PID, Init, Autostart, Uptime. Full width for long evidence. */
    val compactMetadataRows: List<List<Int>> =
        listOf(listOf(0, 3), listOf(2), listOf(1))

    /** Preserve both icon and caption with Android's 160% font scaling. */
    fun previewActionHeightDp(compact: Boolean): Int = if (compact) 72 else 50
}
