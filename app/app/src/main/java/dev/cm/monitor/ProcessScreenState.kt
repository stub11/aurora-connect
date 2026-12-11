package dev.cm.monitor

/**
 * Состояние экрана процессов.
 *
 * Отдельный тип, а не десяток параметров: экран целиком описывается одним
 * значением, и его легко проверить в юнит-тестах без Android.
 */
internal data class ProcessScreenState(
    val entries: List<ProcessEntry> = emptyList(),
    val cpuPercents: Map<Int, Double> = emptyMap(),
    /** Общая RAM роутера, нужна для доли памяти; 0 — объём неизвестен. */
    val totalRamKb: Long = 0L,
    val loading: Boolean = false,
    val error: String? = null,
    val fetchedAt: String? = null,
    /** false — текущий транспорт не умеет отдавать процессы (локальный SSH). */
    val available: Boolean = true,
    /** Замер есть, но процентов нет: нужен второй замер для разницы. */
    val needsSecondSample: Boolean = false
) {
    val hasEntries: Boolean get() = entries.isNotEmpty()

    /** Экран должен знать, умеет ли текущий транспорт отдавать процессы. */
    fun forTransport(agentMode: Boolean): ProcessScreenState =
        if (available == agentMode) this else copy(available = agentMode)

    /** Текст под заголовком: что именно сейчас показано. */
    fun statusLabel(): String = when {
        loading -> "Замер…"
        error != null -> "Ошибка"
        !available -> "Только агент"
        hasEntries -> "Данные агента"
        else -> "Нет данных"
    }
}
