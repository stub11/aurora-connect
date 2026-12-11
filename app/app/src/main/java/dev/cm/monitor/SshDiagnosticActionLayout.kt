package dev.cm.monitor

/** Keep both SSH actions reachable without truncating their captions. */
internal object SshDiagnosticActionLayout {
    fun stackButtons(fontScale: Float, screenWidthDp: Int): Boolean =
        !fontScale.isFinite() || fontScale >= 1.3f || screenWidthDp < 360
}
