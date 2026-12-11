package dev.cm.monitor

import org.json.JSONObject
import java.util.Locale

/**
 * Детали одной службы роутера.
 *
 * Всё, что видно на экране, приходит из одного ответа агента: состояние, PID,
 * время работы, память, тики CPU, автозапуск и хвост лога.
 */
internal data class ServiceDetail(
    val name: String,
    val script: String,
    val enabled: Boolean,
    val running: Boolean,
    val pids: List<Int>,
    val mainPid: Int?,
    /** Память процесса; null — агент поле не прислал, это не «0 КБ». */
    val rssKb: Long?,
    val cpuTicks: Long,
    val uptimeSeconds: Long,
    val logPath: String?,
    val logTail: List<String>,
    val totalCpuTicks: Long?
)

internal object ServiceDetailParser {
    fun parse(body: String): ServiceDetail {
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONObject("data")
            ?: throw AgentApiException("В ответе агента нет поля data")
        val name = data.optString("name").trim()
        if (name.isEmpty()) throw AgentApiException("Агент не назвал службу")
        val pids = ArrayList<Int>()
        data.optJSONArray("pids")?.let { array ->
            for (i in 0 until array.length()) {
                val pid = array.optInt(i, 0)
                if (pid > 0) pids += pid
            }
        }
        val logTail = ArrayList<String>()
        data.optJSONArray("log_tail")?.let { array ->
            for (i in 0 until array.length()) {
                val line = array.optString(i)
                if (line.isNotBlank()) logTail += line
            }
        }
        val meta = root.optJSONObject("meta")
        val total = meta?.optLong("cpu_total_ticks", 0L) ?: 0L
        return ServiceDetail(
            name = name,
            script = data.optString("script"),
            enabled = data.optBoolean("enabled"),
            running = data.optBoolean("running"),
            pids = pids,
            mainPid = data.optInt("main_pid", 0).takeIf { it > 0 },
            rssKb = data.optLong("rss_kb", 0L).coerceAtLeast(0L)
                .takeIf { data.has("rss_kb") },
            cpuTicks = data.optLong("cpu_ticks", 0L).coerceAtLeast(0L),
            uptimeSeconds = data.optLong("uptime_seconds", 0L).coerceAtLeast(0L),
            logPath = data.optString("log_path").takeIf { it.isNotBlank() },
            logTail = logTail,
            totalCpuTicks = total.takeIf { it > 0L }
        )
    }
}

/** Текстовые значения карточки деталей. */
internal object ServiceDetailDisplay {    fun state(running: Boolean): String = if (running) "Работает" else "Не найден"

    fun autostart(enabled: Boolean): String = if (enabled) "Включён" else "Выключен"

    fun pids(list: List<Int>): String =
        if (list.isEmpty()) "—" else list.joinToString(", ")

    fun uptime(seconds: Long): String =
        if (seconds <= 0L) "—" else formatCompactUptime(seconds.toDouble())

    fun memory(rssKb: Long?): String =
        rssKb?.let { ProcessDisplay.rss(it) } ?: "—"

    fun cpu(percent: Double?): String = ProcessDisplay.cpu(percent)

    fun logSummary(lines: Int): String =
        if (lines == 0) "Лог не найден" else "Последние строки: $lines"

    fun pidLabel(mainPid: Int?, count: Int): String = when {
        mainPid == null -> "—"
        count > 1 -> "PID $mainPid · всего $count"
        else -> "PID $mainPid"
    }

    fun number(value: Long): String = String.format(Locale.US, "%d", value)
}

/** Служба, детали которой можно запросить у агента. */
internal data class ServiceTarget(val key: String, val label: String, val description: String)

internal object ServiceTargets {
    val all = listOf(
        ServiceTarget("d2k", "D2K", "Smart DNS"),
        ServiceTarget("doq", "DoQ", "DNS-over-QUIC")
    )

    fun byKey(key: String): ServiceTarget = all.firstOrNull { it.key == key } ?: all.first()
}

/**
 * Состояние карточки деталей службы.
 *
 * Одна служба за раз: пользователь выбирает D2K или DoQ, и карточка показывает
 * ровно один ответ агента — без смешивания полей двух служб.
 */
internal data class ServiceDetailState(
    val target: ServiceTarget = ServiceTargets.all.first(),
    val detail: ServiceDetail? = null,
    val cpuPercent: Double? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val fetchedAt: String? = null,
    val available: Boolean = true,
    /** Замер есть, но процентов нет: нужен второй замер для разницы. */
    val needsSecondSample: Boolean = false
) {
    fun statusLabel(): String = when {
        loading -> "Запрос…"
        error != null -> "Ошибка"
        !available -> "Только агент"
        detail != null -> "Данные агента"
        else -> "Нет данных"
    }

    fun forTransport(agentMode: Boolean): ServiceDetailState =
        if (available == agentMode) this else copy(available = agentMode)

    /** Смена службы сбрасывает чужой замер: иначе поля смешаются. */
    fun selectTarget(next: ServiceTarget): ServiceDetailState =
        if (next.key == target.key) this
        else copy(target = next, detail = null, cpuPercent = null,
            error = null, fetchedAt = null, needsSecondSample = false)
}
