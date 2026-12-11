package dev.cm.monitor

import java.util.Locale

/**
 * Хранилище `/opt` на роутере.
 *
 * Свободное место — необязательное поле ответа. Пока агент его не прислал,
 * «занято / всего» и процент не считаются: неизвестное не превращается в
 * «X / X» и «100 %». Настоящий ноль (места действительно нет) показывается
 * нулём.
 */
internal object StorageDisplay {
    /** «4.0 / 16.0 ГБ» или «Нет данных», если объём неизвестен. */
    fun usage(totalKb: Long, availableKb: Long, known: Boolean): String {
        if (!known || totalKb <= 0L) return "Нет данных"
        val used = usedKb(totalKb, availableKb)
        // Обе величины печатаются в одной единице, чтобы их можно было сравнить.
        val unit = when {
            totalKb < 1024L -> 1.0 to "КБ"
            totalKb < 1024L * 1024L -> 1.0 / 1024.0 to "МБ"
            else -> 1.0 / (1024.0 * 1024.0) to "ГБ"
        }
        val digits = if (unit.second == "КБ") "%.0f" else "%.1f"
        return String.format(Locale.US, "$digits / $digits %s",
            used * unit.first, totalKb * unit.first, unit.second)
    }

    /** «43.5%» занято или «Нет данных», если объём неизвестен. */
    fun usedPercent(totalKb: Long, availableKb: Long, known: Boolean): String {
        if (!known || totalKb <= 0L) return "Нет данных"
        val used = usedKb(totalKb, availableKb)
        return String.format(Locale.US, "%.1f%%", 100.0 * used / totalKb)
    }

    private fun usedKb(totalKb: Long, availableKb: Long): Long =
        (totalKb - availableKb).coerceIn(0L, totalKb)

    /** Кибибайты в читаемый размер; 0 КБ — настоящий ноль. */
    fun size(kb: Long): String {
        val safe = kb.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe КБ"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f МБ", safe / 1024.0)
            else -> String.format(Locale.US, "%.1f ГБ", safe / (1024.0 * 1024.0))
        }
    }
}
