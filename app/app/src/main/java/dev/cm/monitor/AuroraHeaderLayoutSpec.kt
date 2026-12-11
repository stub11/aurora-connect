package dev.cm.monitor

/**
 * Approved Aurora header: retain the real refresh/settings controls at every size.
 * Narrow screens show the version below the title instead of consuming a third action slot.
 */
internal object AuroraHeaderLayoutSpec {
    fun compact(widthDp: Int, fontScale: Float): Boolean =
        widthDp < 380 || fontScale >= 1.3f

    fun showVersionBadge(widthDp: Int, fontScale: Float): Boolean =
        !compact(widthDp, fontScale)

    fun showSubtitle(widthDp: Int, fontScale: Float): Boolean =
        !compact(widthDp, fontScale)

    fun logoDp(widthDp: Int, fontScale: Float): Int =
        if (compact(widthDp, fontScale)) 33 else 40
}
