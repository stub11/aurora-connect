package dev.cm.monitor

import org.json.JSONObject

/** Один процесс роутера в момент замера. cpuTicks — суммарные тики utime+stime. */
internal data class ProcessEntry(
    val pid: Int,
    val name: String,
    val cpuTicks: Long,
    val rssKb: Long
)

/** Как сортировать список процессов на экране. */
internal enum class ProcessSortKey { CPU, MEMORY, NAME, PID }

internal enum class ProcessSortDirection { DESC, ASC }

/**
 * Один замер списка процессов: сами процессы и суммарные тики CPU на этот момент.
 *
 * Тики нужны, чтобы посчитать честный процент CPU по разнице двух замеров.
 * Без них приложение может показать только накопленные тики, а не нагрузку.
 */
internal data class ProcessSample(
    val entries: List<ProcessEntry>,
    val totalCpuTicks: Long?
)

/**
 * Разбор ответа агента и сортировка списка процессов.
 *
 * Держится отдельно от UI: без Android-зависимостей, поэтому проверяется
 * обычными юнит-тестами, а не только на устройстве.
 */
internal object ProcessList {
    fun parse(body: String): List<ProcessEntry> = parseSample(body).entries

    fun parseSample(body: String): ProcessSample {
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONArray("data")
            ?: return ProcessSample(emptyList(), totalTicks(root))
        val out = ArrayList<ProcessEntry>(data.length())
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val pid = item.optInt("pid", 0)
            val name = item.optString("name").trim()
            if (pid <= 0 || name.isEmpty()) continue
            out += ProcessEntry(
                pid = pid,
                name = name,
                cpuTicks = item.optLong("cpu_ticks", 0L).coerceAtLeast(0L),
                rssKb = item.optLong("rss_kb", 0L).coerceAtLeast(0L)
            )
        }
        return ProcessSample(out, totalTicks(root))
    }

    /** Агент 0.3.0 и новее сообщает суммарные тики в meta; старый — нет. */
    private fun totalTicks(root: JSONObject): Long? {
        val meta = root.optJSONObject("meta") ?: return null
        if (!meta.has("cpu_total_ticks")) return null
        val total = meta.optLong("cpu_total_ticks", 0L)
        return total.takeIf { it > 0L }
    }

    fun sort(
        entries: List<ProcessEntry>,
        key: ProcessSortKey,
        direction: ProcessSortDirection
    ): List<ProcessEntry> {
        val base = when (key) {
            ProcessSortKey.CPU -> entries.sortedBy { it.cpuTicks }
            ProcessSortKey.MEMORY -> entries.sortedBy { it.rssKb }
            ProcessSortKey.NAME -> entries.sortedBy { it.name.lowercase() }
            ProcessSortKey.PID -> entries.sortedBy { it.pid }
        }
        return if (direction == ProcessSortDirection.DESC) base.asReversed() else base
    }
}
