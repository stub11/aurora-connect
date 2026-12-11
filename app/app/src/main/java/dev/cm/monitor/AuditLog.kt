package dev.cm.monitor

import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Запись аудита агента: что произошло и когда.
 *
 * Содержимого запросов здесь нет: только действие, результат и, где нужно,
 * короткий путь. Токены и тела запросов в аудит не попадают.
 */
internal data class AuditEntry(
    val at: String,
    val action: String,
    val result: String,
    val detail: String?
)

internal object AuditParser {
    fun parse(body: String): List<AuditEntry> {
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<AuditEntry>(data.length())
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val action = item.optString("action").trim()
            if (action.isEmpty()) continue
            out += AuditEntry(
                at = item.optString("at"),
                action = action,
                result = item.optString("result"),
                detail = item.optString("detail").takeIf { it.isNotBlank() }
            )
        }
        return out
    }
}

internal object AuditDisplay {
    fun actionLabel(action: String): String = when (action) {
        "auth_fail" -> "Неудачный вход"
        "rate_limit" -> "Сработал лимит"
        "token_rotate" -> "Смена токена"
        "access_revoke" -> "Отзыв доступа"
        else -> action
    }

    fun resultLabel(result: String): String = when (result) {
        "ok" -> "выполнено"
        "denied" -> "отклонено"
        else -> result
    }

    /** Время в местной зоне; если метка не разобралась — показываем как есть. */
    fun time(at: String): String {
        if (at.isBlank()) return "—"
        return try {
            val instant = Instant.parse(at)
            DateTimeFormatter.ofPattern("dd.MM HH:mm:ss")
                .withZone(ZoneId.systemDefault())
                .format(instant)
        } catch (_: Exception) {
            at
        }
    }

    fun describe(entry: AuditEntry): String {
        val base = "${actionLabel(entry.action)} · ${resultLabel(entry.result)}"
        return entry.detail?.let { "$base · $it" } ?: base
    }

    fun summary(entries: List<AuditEntry>): String =
        if (entries.isEmpty()) "Операций не зафиксировано" else "Записей: ${entries.size}"
}

/**
 * Состояние журнала операций.
 *
 * Журнал ведёт агент: приложение только показывает записи и не может их
 * подделать или стереть.
 */
internal data class AuditScreenState(
    val entries: List<AuditEntry> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val fetchedAt: String? = null,
    val available: Boolean = true
) {
    fun statusLabel(): String = when {
        loading -> "Запрос…"
        error != null -> "Ошибка"
        !available -> "Только агент"
        entries.isEmpty() -> "Пусто"
        else -> "Записей: ${entries.size}"
    }

    fun forTransport(agentMode: Boolean): AuditScreenState =
        if (available == agentMode) this else copy(available = agentMode)
}
