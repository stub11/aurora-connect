package dev.cm.monitor

import java.util.Locale

/** Two explicitly directional Home rates; never describe missing data as activity. */
internal object HomeTrafficMetricDisplay {
    fun receive(bitsPerSecond: Double?, columns: Int): String =
        value(bitsPerSecond, columns)?.let { "↓ $it" } ?: "—"

    fun transmit(bitsPerSecond: Double?, columns: Int): String =
        value(bitsPerSecond, columns)?.let { "↑ $it" } ?: ""

    private fun value(bitsPerSecond: Double?, columns: Int): String? {
        val rate = bitsPerSecond?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
        return if (columns == 2) {
            if (rate >= 1_000_000.0) String.format(Locale.US, "%.1f Мб/с", rate / 1_000_000.0)
            else String.format(Locale.US, "%.0f Кб/с", rate / 1_000.0)
        } else CompactNetworkRate.format(rate)
    }
}
