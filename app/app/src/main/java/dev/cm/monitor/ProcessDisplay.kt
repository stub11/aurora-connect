package dev.cm.monitor

import java.util.Locale

/**
 * Текстовые значения для экрана процессов.
 *
 * Правило пустых состояний: «—» только там, где значение действительно
 * неизвестно. Настоящий ноль показывается нулём.
 */
internal object ProcessDisplay {
    fun cpu(percent: Double?): String =
        percent?.takeIf { it.isFinite() && it >= 0.0 }
            ?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—"

    /** RSS процесса: до мегабайта — килобайты, дальше — одна десятая мегабайта. */
    fun rss(rssKb: Long): String = when {
        rssKb < 0L -> "—"
        rssKb < 1024L -> "$rssKb КБ"
        else -> String.format(Locale.US, "%.1f МБ", rssKb / 1024.0)
    }

    fun share(percent: Double?): String =
        percent?.takeIf { it.isFinite() && it >= 0.0 }
            ?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—"

    fun sortLabel(key: ProcessSortKey, compact: Boolean): String = when (key) {
        ProcessSortKey.CPU -> "CPU"
        ProcessSortKey.MEMORY -> if (compact) "RAM" else "Память"
        ProcessSortKey.NAME -> "Имя"
        ProcessSortKey.PID -> "PID"
    }

    fun directionLabel(direction: ProcessSortDirection, compact: Boolean): String =
        when (direction) {
            ProcessSortDirection.DESC -> if (compact) "↓" else "↓ больше сверху"
            ProcessSortDirection.ASC -> if (compact) "↑" else "↑ меньше сверху"
        }
}
