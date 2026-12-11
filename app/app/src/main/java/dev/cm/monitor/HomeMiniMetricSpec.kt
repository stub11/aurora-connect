package dev.cm.monitor

/** Geometry and evidence policy for the four Home telemetry tiles. */
internal object HomeMiniMetricSpec {
    enum class Kind { CPU, RAM, TEMPERATURE, TRAFFIC }

    val order = listOf(Kind.CPU, Kind.RAM, Kind.TEMPERATURE, Kind.TRAFFIC)

    fun columns(fontScale: Float, widthDp: Int): Int =
        if (fontScale >= 1.3f || widthDp < 360) 2 else 4

    fun cardHeightDp(fontScale: Float, widthDp: Int): Int =
        if (columns(fontScale, widthDp) == 2) 85 else 65

    fun accentVisible(measurementAvailable: Boolean): Boolean = measurementAvailable
}
