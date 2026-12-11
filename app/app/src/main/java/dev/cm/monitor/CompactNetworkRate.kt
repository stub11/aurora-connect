package dev.cm.monitor

import java.util.Locale

/** Decimal bit-rate units; callers provide bits per second. */
internal object CompactNetworkRate {
    fun format(bitsPerSecond: Double): String {
        if (!bitsPerSecond.isFinite() || bitsPerSecond < 0.0) return "—"
        val units = listOf("k", "M", "G", "T", "P", "E")
        var scaled = bitsPerSecond / 1_000.0
        var unit = 0
        while (scaled >= 1_000.0 && unit < units.lastIndex) {
            scaled /= 1_000.0
            unit++
        }
        val precision = if (scaled >= 1_000.0) "%.1e" else if (unit == 0) "%.0f" else "%.1f"
        return String.format(Locale.US, precision, scaled) + units[unit]
    }
}
