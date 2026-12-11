package dev.cm.monitor

/** Сумма по группе процессов с общим началом имени: D2K — это четыре демона. */
internal data class ProcessGroup(
    val prefix: String,
    val count: Int,
    val rssKb: Long,
    val cpuPercent: Double?
)

internal object ProcessAggregates {
    /**
     * Собирает группу по началу имени без учёта регистра.
     *
     * Процент CPU группы равен null, если хотя бы у одного процесса группы
     * процент не измерен: складывать измеренное с неизвестным нельзя, иначе
     * экран покажет заниженную нагрузку как точную.
     */
    fun byPrefix(
        entries: List<ProcessEntry>,
        percents: Map<Int, Double>,
        prefix: String
    ): ProcessGroup {
        val needle = prefix.lowercase()
        val matched = entries.filter { it.name.lowercase().startsWith(needle) }
        var measured = true
        var cpu = 0.0
        for (entry in matched) {
            val value = percents[entry.pid]
            if (value == null) {
                measured = false
                continue
            }
            cpu += value
        }
        return ProcessGroup(
            prefix = prefix,
            count = matched.size,
            rssKb = matched.sumOf { it.rssKb },
            cpuPercent = if (measured && matched.isNotEmpty()) cpu else null
        )
    }

    /** Суммарная память процессов из списка (не путать с общей RAM роутера). */
    fun totalRssKb(entries: List<ProcessEntry>): Long = entries.sumOf { it.rssKb }

    /**
     * Доля памяти от всей RAM роутера в процентах.
     *
     * null, если общий объём неизвестен: показывать 0 % вместо «нет данных»
     * значит утверждать, что процессы не занимают память.
     */
    fun memorySharePercent(rssKb: Long, totalRamKb: Long): Double? {
        if (totalRamKb <= 0L || rssKb < 0L) return null
        return (100.0 * rssKb / totalRamKb).coerceIn(0.0, 100.0)
    }
}
