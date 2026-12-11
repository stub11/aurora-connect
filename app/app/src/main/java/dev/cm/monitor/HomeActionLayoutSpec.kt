package dev.cm.monitor

/** A stable and testable layout policy for Home actions on small/large-text screens. */
internal object HomeActionLayoutSpec {
    val actionKeys = listOf("D2K", "DoQ", "SSH", "BACKUPS")
    fun columns(fontScale: Float, widthDp: Int): Int =
        if (fontScale >= 1.3f || widthDp < 360) 2 else 4

    fun actionHeightDp(fontScale: Float, widthDp: Int): Int =
        if (columns(fontScale, widthDp) == 2) 92 else 53

    fun rows(fontScale: Float, widthDp: Int): List<List<String>> =
        actionKeys.chunked(columns(fontScale, widthDp))
}
