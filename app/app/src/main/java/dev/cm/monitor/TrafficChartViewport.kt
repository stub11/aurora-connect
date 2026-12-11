package dev.cm.monitor

/** Select only recorded measurements; never invent time buckets or fill outage gaps. */
internal object TrafficChartViewport {
    val windows = listOf(30, 90, 180)
    fun select(history: List<TelemetryPoint>, requested: Int): List<TelemetryPoint> =
        history.takeLast(if (requested in windows) requested else TelemetryHistory.CAPACITY)

    /** Scale marks are derived from the actual shared RX/TX scale. */
    fun tickLabel(top: Double, fraction: Double): String {
        if (!top.isFinite() || top < 0.0 || fraction !in 0.0..1.0) return "—"
        return MonitoringDisplay.compactRate(top * fraction)
    }

    fun ceiling(rx: List<Double?>, tx: List<Double?>): Double {
        val peak = (rx + tx).filterNotNull().filter { it.isFinite() && it >= 0.0 }
            .maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        return SparklineScale.ceiling(peak).takeIf { it.isFinite() && it >= peak } ?: peak
    }
}