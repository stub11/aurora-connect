package dev.cm.monitor

import org.json.JSONObject

/**
 * Хвост журнала агента.
 *
 * Агент пишет лог с ротацией, поэтому после сбоя есть что прочитать, а файл
 * не растёт бесконечно. Приложение показывает только последние строки.
 */
internal object AgentLogParser {
    fun parse(body: String): List<String> {
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<String>(data.length())
        for (i in 0 until data.length()) {
            val line = data.optString(i).trim()
            if (line.isNotEmpty()) out += line
        }
        return out
    }
}

internal object AgentLogDisplay {
    /** Длинные строки лога обрезаются: экран не должен превращаться в стену текста. */
    fun line(text: String, limit: Int = 200): String =
        if (text.length <= limit) text else text.take(limit - 1) + "…"

    fun summary(lines: Int): String =
        if (lines == 0) "Записей нет" else "Строк: $lines"

    /** Строка лога начинается с даты и времени — их и показываем отдельно. */
    fun timeOf(line: String): String? {
        val parts = line.split(' ')
        if (parts.size < 3) return null
        val date = parts[0]
        val time = parts[1]
        if (!date.contains('/') || !time.contains(':')) return null
        return "$date $time"
    }

    fun messageOf(line: String): String {
        val time = timeOf(line) ?: return line
        return line.removePrefix(time).trim()
    }
}

/** Состояние карточки журнала ошибок. */
internal data class AgentLogState(
    val lines: List<String> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val fetchedAt: String? = null,
    val available: Boolean = true
) {
    fun statusLabel(): String = when {
        loading -> "Запрос…"
        error != null -> "Ошибка"
        !available -> "Только агент"
        lines.isEmpty() -> "Пусто"
        else -> "Строк: ${lines.size}"
    }

    fun forTransport(agentMode: Boolean): AgentLogState =
        if (available == agentMode) this else copy(available = agentMode)
}
