package dev.cm.monitor

/** Recent real observations only. Never invent a trend from an unavailable metric. */
internal object HomeMetricTrend {
    private const val WINDOW = 24

    /** An all-null telemetry point marks a disconnect; never draw across the outage. */
    val disconnect = TelemetryPoint(null, null, null, null, null, null)

    fun samples(
        history: List<TelemetryPoint>,
        kind: HomeMiniMetricSpec.Kind,
        connected: Boolean
    ): List<Double?> {
        if (!connected || kind == HomeMiniMetricSpec.Kind.TRAFFIC) return emptyList()
        val lastDisconnect = history.indexOfLast { it == disconnect }
        val recent = history.drop(lastDisconnect + 1).takeLast(WINDOW)
        val points = recent.map {
            when (kind) {
                HomeMiniMetricSpec.Kind.CPU -> it.cpu?.takeIf { v -> v.isFinite() && v in 0.0..100.0 }
                HomeMiniMetricSpec.Kind.RAM -> it.ram?.takeIf { v -> v.isFinite() && v in 0.0..100.0 }
                HomeMiniMetricSpec.Kind.TEMPERATURE -> it.temp?.takeIf { v -> v.isFinite() && v in -40.0..150.0 }
                HomeMiniMetricSpec.Kind.TRAFFIC -> null
            }
        }
        // Make it visually obvious when there are too few fresh samples.
        return points.takeIf { it.size >= 3 && it.takeLast(3).all { v -> v != null } }
            ?: emptyList()
    }
}
