package dev.cm.monitor

import java.util.Locale

/**
 * Один замер в истории: то же, что видно на экране мониторинга, но с меткой времени.
 *
 * Пишется только на телефон. В сеть не уходит и в отчёты не попадает.
 */
internal data class HistoryRecord(
    val atMillis: Long,
    val cpu: Double? = null,
    val ram: Double? = null,
    val temp: Double? = null,
    val load1: Double? = null,
    val rxBps: Double? = null,
    val txBps: Double? = null
)

/** Окна истории, которые видит пользователь. */
internal enum class HistoryWindow(val millis: Long, val label: String, val compactLabel: String) {
    HOUR(3_600_000L, "1 час", "1 ч"),
    SIX_HOURS(21_600_000L, "6 часов", "6 ч"),
    DAY(86_400_000L, "24 часа", "24 ч")
}

/** Формат строки файла истории: `метка,cpu,ram,temp,load1,rx,tx`, пусто = нет данных. */
internal object HistoryCodec {
    fun encode(record: HistoryRecord): String = listOf(
        record.atMillis.toString(),
        number(record.cpu),
        number(record.ram),
        number(record.temp),
        number(record.load1),
        number(record.rxBps),
        number(record.txBps)
    ).joinToString(",")

    fun decode(line: String): HistoryRecord? {
        val parts = line.trim().split(',')
        if (parts.size < 7) return null
        val at = parts[0].toLongOrNull() ?: return null
        if (at <= 0L) return null
        return HistoryRecord(
            atMillis = at,
            cpu = value(parts[1]),
            ram = value(parts[2]),
            temp = value(parts[3]),
            load1 = value(parts[4]),
            rxBps = value(parts[5]),
            txBps = value(parts[6])
        )
    }

    private fun number(value: Double?): String =
        value?.takeIf { it.isFinite() }?.let { String.format(Locale.US, "%.3f", it) } ?: ""

    private fun value(text: String): Double? =
        text.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
}

internal object HistoryBuckets {
    /** Одна точка в минуту: 1440 точек за сутки — достаточно для окон 1/6/24 ч. */
    const val BUCKET_MS = 60_000L

    /** Храним сутки с запасом, чтобы окно «24 часа» всегда было полным. */
    const val RETENTION_MS = 25 * 60 * 60 * 1000L

    /**
     * Добавляет замер в историю.
     *
     * Внутри минуты остаётся максимум по каждому показателю: усреднение
     * спрятало бы короткие пики нагрузки, из-за которых и открывают историю.
     * Записи старше суток с запасом отбрасываются — файл не растёт бесконечно.
     */
    fun add(
        existing: List<HistoryRecord>,
        record: HistoryRecord,
        retentionMs: Long = RETENTION_MS
    ): List<HistoryRecord> {
        val fresh = existing.filter { it.atMillis > record.atMillis - retentionMs }
        val last = fresh.lastOrNull()
        if (last == null) return listOf(record)
        // Часы перевели назад: не дописываем запись в прошлое.
        if (record.atMillis < last.atMillis) return fresh
        if (bucket(record.atMillis) == bucket(last.atMillis)) {
            return fresh.dropLast(1) + merge(last, record)
        }
        return fresh + record
    }

    fun bucket(atMillis: Long): Long = atMillis / BUCKET_MS

    /** Точки, попадающие в окно, от старых к новым. */
    fun window(
        records: List<HistoryRecord>,
        window: HistoryWindow,
        nowMillis: Long
    ): List<HistoryRecord> {
        val from = nowMillis - window.millis
        return records.filter { it.atMillis in from..nowMillis }
    }

    private fun merge(a: HistoryRecord, b: HistoryRecord): HistoryRecord = HistoryRecord(
        atMillis = maxOf(a.atMillis, b.atMillis),
        cpu = maxNullable(a.cpu, b.cpu),
        ram = maxNullable(a.ram, b.ram),
        temp = maxNullable(a.temp, b.temp),
        load1 = maxNullable(a.load1, b.load1),
        rxBps = maxNullable(a.rxBps, b.rxBps),
        txBps = maxNullable(a.txBps, b.txBps)
    )

    private fun maxNullable(a: Double?, b: Double?): Double? = when {
        a == null -> b
        b == null -> a
        else -> if (a >= b) a else b
    }
}
