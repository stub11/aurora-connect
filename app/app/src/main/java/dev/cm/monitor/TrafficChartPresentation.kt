package dev.cm.monitor

/** Keep an empty chart informative without consuming real-plot screen space. */
internal object TrafficChartPresentation {
    fun plotHeightDp(samples: Int, anyValid: Boolean, expanded: Boolean): Int =
        if (expanded) 220 else if (samples < 2 || !anyValid) 64 else 102
}
