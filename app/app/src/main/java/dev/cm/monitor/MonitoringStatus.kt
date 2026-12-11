package dev.cm.monitor

/** UI-only state: a cached snapshot is not evidence of a currently healthy SSH link. */
internal object MonitoringStatus {
    fun connectionLabel(hasSnapshot: Boolean, consecutiveFailures: Int): String = when {
        !hasSnapshot -> "Нет подключения"
        consecutiveFailures > 0 -> "Связь нестабильна"
        else -> "Подключён"
    }

    fun serviceLabel(running: Boolean?, stale: Boolean): String = when {
        stale && running != null -> "Нет свежих данных"
        running == true -> "Работает"
        running == false -> "Не найден"
        else -> "Нет данных"
    }

    fun lastKnownLabel(running: Boolean?): String = when (running) {
        true -> "работал"
        false -> "не обнаружен"
        null -> "нет данных"
    }
}
