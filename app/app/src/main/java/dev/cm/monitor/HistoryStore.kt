package dev.cm.monitor

import java.io.File

/**
 * Файл истории замеров на телефоне.
 *
 * Пишется построчно: одна точка в минуту, поэтому обычная запись — несколько
 * десятков байт. Файл уплотняется при чтении, когда в нём накопились старые
 * записи: тогда он перезаписывается целиком и не растёт бесконечно.
 *
 * Хранилище не знает ни адреса роутера, ни токена: только числа замеров.
 */
internal class HistoryStore(
    private val file: File,
    private val retentionMs: Long = HistoryBuckets.RETENTION_MS
) {
    /** Дописывает одну точку. Создаёт файл только при первом вызове. */
    fun append(record: HistoryRecord) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        file.appendText(HistoryCodec.encode(record) + "\n", Charsets.UTF_8)
    }

    /**
     * Читает историю, отбрасывая всё старше суток с запасом.
     *
     * Если старые строки были, файл сразу уплотняется: иначе он рос бы
     * до бесконечности, хотя пользователю нужны только последние сутки.
     */
    fun load(nowMillis: Long): List<HistoryRecord> {
        if (!file.exists()) return emptyList()
        val lines = try {
            file.readLines(Charsets.UTF_8)
        } catch (_: Exception) {
            return emptyList()
        }
        val records = ArrayList<HistoryRecord>(lines.size)
        for (line in lines) {
            if (line.isBlank()) continue
            val record = HistoryCodec.decode(line) ?: continue
            if (record.atMillis <= nowMillis - retentionMs) continue
            records += record
        }
        val sorted = records.sortedBy { it.atMillis }
        val kept = if (sorted.size == lines.count { it.isNotBlank() }) sorted else {
            rewrite(sorted)
            sorted
        }
        return kept
    }

    /** Полная очистка: файл удаляется, история больше не занимает места. */
    fun clear() {
        runCatching { if (file.exists()) file.delete() }
    }

    fun exists(): Boolean = file.exists()

    private fun rewrite(records: List<HistoryRecord>) {
        val temp = File(file.parentFile, file.name + ".tmp")
        runCatching {
            temp.writeText(records.joinToString("") { HistoryCodec.encode(it) + "\n" },
                Charsets.UTF_8)
            if (file.exists() && !file.delete()) return@runCatching
            temp.renameTo(file)
        }
    }
}
