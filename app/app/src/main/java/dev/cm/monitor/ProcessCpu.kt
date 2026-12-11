package dev.cm.monitor

/**
 * Нагрузка CPU по каждому процессу, посчитанная как разница двух замеров.
 *
 * Накопленные тики из `/proc/<pid>/stat` сами по себе ничего не говорят о текущей
 * нагрузке: они только растут. Процент считается так же, как в `top` — прирост
 * тиков процесса, делённый на прирост суммарных тиков CPU за тот же интервал.
 * Поэтому процент не может превысить 100 даже на многоядерном роутере.
 */
internal object ProcessCpu {
    /**
     * Процент CPU по одному счётчику: прирост тиков делён на прирост суммарных
     * тиков за тот же интервал. null — измерить нечем (нет одного из замеров
     * или счётчик не сдвинулся).
     */
    fun percent(
        previousTicks: Long?,
        currentTicks: Long?,
        previousTotalTicks: Long?,
        currentTotalTicks: Long?
    ): Double? {
        val before = previousTicks ?: return null
        val now = currentTicks ?: return null
        val totalBefore = previousTotalTicks ?: return null
        val totalNow = currentTotalTicks ?: return null
        val totalDelta = totalNow - totalBefore
        if (totalDelta <= 0L) return null
        val delta = now - before
        // Отрицательный прирост означает переиспользованный PID: процесс
        // перезапущен, его счётчик начался заново.
        if (delta < 0L) return 0.0
        return (100.0 * delta / totalDelta).coerceIn(0.0, 100.0)
    }

    /**
     * Процент CPU для каждого процесса, который был в обоих замерах.
     *
     * Пустая карта — честный ответ «измерить нечем»: нет предыдущего замера,
     * агент не сообщил суммарные тики, или счётчик CPU не сдвинулся.
     * Процесс, которого не было в прошлом замере, тоже остаётся без процента:
     * его тики накопились до запуска приложения, и делить их не на что.
     */
    fun percents(previous: ProcessSample?, current: ProcessSample): Map<Int, Double> {
        val before = previous ?: return emptyMap()
        val old = HashMap<Int, Long>(before.entries.size)
        for (entry in before.entries) old[entry.pid] = entry.cpuTicks
        val out = HashMap<Int, Double>(current.entries.size)
        for (entry in current.entries) {
            val was = old[entry.pid] ?: continue
            val value = percent(was, entry.cpuTicks,
                before.totalCpuTicks, current.totalCpuTicks) ?: continue
            out[entry.pid] = value
        }
        return out
    }
}
