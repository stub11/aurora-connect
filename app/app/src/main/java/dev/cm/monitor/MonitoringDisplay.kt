package dev.cm.monitor

import java.util.Locale

/** Read-only presentation of actual SSH observations. */
internal object MonitoringDisplay {
    fun percent(value: Double?): String =
        value?.takeIf { it.isFinite() && it in 0.0..100.0 }
            ?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—"

    fun temperature(value: Double?): String =
        value?.takeIf { it.isFinite() && it in -40.0..150.0 }
            ?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—"

    fun load(value: Double?): String =
        value?.takeIf { it.isFinite() && it >= 0.0 }
            ?.let { String.format(Locale.US, "%.2f", it) } ?: "—"

    /**
     * Первое число средней нагрузки из строки агента.
     *
     * Пустая строка — это «агент не сообщил нагрузку», а не ноль: печатаем «—»,
     * иначе пользователь увидит выдуманный нуль. Настоящее значение, в том
     * числе «0.00», показывается как есть.
     */
    fun loadLabel(raw: String?): String {
        val first = raw?.trim()?.split(Regex("\\s+"))
            ?.firstOrNull { it.isNotBlank() } ?: return "—"
        val value = first.toDoubleOrNull() ?: return "—"
        return if (value.isFinite() && value >= 0.0)
            String.format(Locale.US, "%.2f", value) else "—"
    }

    /** Short labels for fontScale >= 1.3, units defined by k/M suffix. */
    fun compactRate(value: Double?): String =
        value?.takeIf { it.isFinite() && it >= 0.0 }
            ?.let { if (it < 1000.0)
                String.format(Locale.US, "%.0fb", it)
                else CompactNetworkRate.format(it)
            } ?: "—"

    fun rate(value: Double?): String =
        value?.takeIf { it.isFinite() && it >= 0.0 }
            ?.let {
                if (it < 1000.0) String.format(Locale.US, "%.0f бит/с", it)
                else CompactNetworkRate.format(it).replace("k", " к")
                    .replace("M", " М").replace("G", " Г").replace("T", " Т")
                    .replace("P", " П").replace("E", " Э") + "бит/с"
            } ?: "—"
}
