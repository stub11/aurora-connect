package dev.cm.monitor

/** Density follows the six-metric reference without clipping accessible text. */
internal object MonitoringMetricGridSpec {
    fun columns(screenWidthDp: Int, fontScale: Float): Int =
        if (screenWidthDp >= 380 && fontScale.isFinite() && fontScale <= 1.15f) 3 else 2
}
