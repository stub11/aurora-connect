package dev.cm.monitor

/** Что случилось и о чём стоит сообщить. */
internal enum class AlertKind { TEMPERATURE, D2K_DOWN, DOQ_DOWN, CONNECTION_LOST }

internal data class Alert(
    val kind: AlertKind,
    val title: String,
    val text: String
)

/**
 * Тихие часы: интервал может переходить через полночь.
 *
 * По умолчанию выключены — владелец сам решает, будить его ночью или нет.
 */
internal data class QuietHours(
    val enabled: Boolean = false,
    val startHour: Int = 23,
    val endHour: Int = 8
)

/**
 * Настройки уведомлений.
 *
 * По умолчанию включены все три правила: владелец должен узнать о перегреве,
 * упавшей службе и потере связи, а выключить каждое может отдельно.
 */
internal data class AlertSettings(
    val temperature: Boolean = true,
    val temperatureLimitC: Double = 80.0,
    val serviceDown: Boolean = true,
    val connectionLost: Boolean = true,
    val quietHours: QuietHours = QuietHours(),
    val perHourLimit: Int = 6
) {
    companion object {
        /** Разумные границы порога: ниже 50 °C шум, выше 110 °C уже поздно. */
        const val MIN_LIMIT_C = 50.0
        const val MAX_LIMIT_C = 110.0
        const val DEFAULT_LIMIT_C = 80.0
        const val DEFAULT_PER_HOUR = 6

        fun normalizeLimit(value: Double): Double =
            if (!value.isFinite()) DEFAULT_LIMIT_C else value.coerceIn(MIN_LIMIT_C, MAX_LIMIT_C)

        fun normalizePerHour(value: Int): Int = value.coerceIn(1, 60)
    }
}

/** Расписание: тихие часы и лимит уведомлений в час. */
internal object AlertSchedule {
    /** Попадает ли час в тихий интервал; интервал может идти через полночь. */
    fun isQuiet(hourOfDay: Int, quiet: QuietHours): Boolean {
        if (!quiet.enabled) return false
        val hour = hourOfDay.coerceIn(0, 23)
        val start = quiet.startHour.coerceIn(0, 23)
        val end = quiet.endHour.coerceIn(0, 23)
        // Одинаковые границы означают «тихих часов нет», а не «всегда тихо».
        if (start == end) return false
        return if (start < end) hour in start until end else hour >= start || hour < end
    }

    /** Сколько уведомлений уже ушло за последний час. */
    fun sentLastHour(sentAt: List<Long>, nowMs: Long): Int =
        sentAt.count { it in (nowMs - HOUR_MS)..nowMs }

    /** Можно ли отправить ещё одно, не превысив лимит. */
    fun withinLimit(sentAt: List<Long>, nowMs: Long, perHourLimit: Int): Boolean =
        sentLastHour(sentAt, nowMs) < AlertSettings.normalizePerHour(perHourLimit)

    const val HOUR_MS = 3_600_000L
}

/**
 * Решает, когда показать уведомление.
 *
 * Правила не повторяют одно и то же: после срабатывания правило «взводится»
 * заново только когда состояние вернулось в норму. Плюс общий кулдаун, чтобы
 * одно и то же событие не сыпалось каждые несколько секунд.
 */
internal class AlertEngine(private val cooldownMs: Long = 10 * 60_000L) {
    private val lastFiredAt = mutableMapOf<AlertKind, Long>()
    private val armed = mutableMapOf(
        AlertKind.TEMPERATURE to true,
        AlertKind.D2K_DOWN to true,
        AlertKind.DOQ_DOWN to true,
        AlertKind.CONNECTION_LOST to true
    )

    fun evaluate(
        settings: AlertSettings,
        snapshot: RouterSnapshot?,
        failures: Int,
        nowMs: Long
    ): List<Alert> {
        val out = ArrayList<Alert>(3)
        if (settings.temperature) {
            temperatureAlert(settings, snapshot, nowMs)?.let { out += it }
        }
        if (settings.serviceDown && snapshot != null) {
            serviceAlert(AlertKind.D2K_DOWN, snapshot.d2kRunning, "D2K", "Smart DNS", nowMs)
                ?.let { out += it }
            serviceAlert(AlertKind.DOQ_DOWN, snapshot.doqRunning, "DoQ", "DNS-over-QUIC", nowMs)
                ?.let { out += it }
        }
        if (settings.connectionLost) {
            connectionAlert(failures, nowMs)?.let { out += it }
        }
        return out
    }

    private fun temperatureAlert(
        settings: AlertSettings,
        snapshot: RouterSnapshot?,
        nowMs: Long
    ): Alert? {
        val temp = snapshot?.temperatureC ?: return null
        val limit = AlertSettings.normalizeLimit(settings.temperatureLimitC)
        if (temp < limit) {
            // Вернулось в норму с запасом — правило снова готово сработать.
            if (temp <= limit - 5.0) armed[AlertKind.TEMPERATURE] = true
            return null
        }
        if (!isArmed(AlertKind.TEMPERATURE)) return null
        disarm(AlertKind.TEMPERATURE)
        if (!passesCooldown(AlertKind.TEMPERATURE, nowMs)) return null
        return Alert(
            kind = AlertKind.TEMPERATURE,
            title = "Роутер перегревается",
            text = "Температура ${temp.toInt()} °C при пороге ${limit.toInt()} °C. " +
                "Проверьте вентиляцию и нагрузку."
        )
    }

    private fun serviceAlert(
        kind: AlertKind,
        running: Boolean,
        shortName: String,
        description: String,
        nowMs: Long
    ): Alert? {
        if (running) {
            armed[kind] = true
            return null
        }
        if (!isArmed(kind)) return null
        disarm(kind)
        if (!passesCooldown(kind, nowMs)) return null
        return Alert(
            kind = kind,
            title = "Служба $shortName остановлена",
            text = "$description не отвечает. Проверьте состояние службы на роутере."
        )
    }

    private fun connectionAlert(failures: Int, nowMs: Long): Alert? {
        if (failures < CONNECTION_FAILURES) {
            if (failures == 0) armed[AlertKind.CONNECTION_LOST] = true
            return null
        }
        if (!isArmed(AlertKind.CONNECTION_LOST)) return null
        disarm(AlertKind.CONNECTION_LOST)
        if (!passesCooldown(AlertKind.CONNECTION_LOST, nowMs)) return null
        return Alert(
            kind = AlertKind.CONNECTION_LOST,
            title = "Нет связи с роутером",
            text = "Не удалось получить данные $failures раза подряд. " +
                "Проверьте питание роутера и туннель."
        )
    }

    private fun isArmed(kind: AlertKind): Boolean = armed[kind] != false

    private fun disarm(kind: AlertKind) {
        armed[kind] = false
    }

    private fun passesCooldown(kind: AlertKind, nowMs: Long): Boolean {
        val last = lastFiredAt[kind]
        if (last != null && nowMs - last < cooldownMs) return false
        // Время запоминается и при первом срабатывании: иначе кулдаун
        // не действовал бы до второго события.
        lastFiredAt[kind] = nowMs
        return true
    }

    companion object {
        /** Сколько неудачных опросов подряд считаем потерей связи. */
        const val CONNECTION_FAILURES = 3
    }
}
