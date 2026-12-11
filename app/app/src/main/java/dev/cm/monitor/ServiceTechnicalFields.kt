package dev.cm.monitor

/**
 * Presentation state for D2K/DoQ metadata shown in the approved Services layout.
 * Service auto-start and per-process uptime are not part of the current SSH poll,
 * so callers must explicitly supply evidence before the UI can display a value.
 */
internal data class ServiceTechnicalFields(
    val pid: String,
    val init: String,
    val autostart: String,
    val uptime: String
) {
    companion object {
        fun fromPoll(
            pid: Int?,
            initPresent: Boolean?,
            stale: Boolean,
            autostart: Boolean? = null,
            serviceUptimeSeconds: Long? = null,
            initExecutable: Boolean? = null
        ): ServiceTechnicalFields {
            val verified = ServiceCardEvidence.fromPoll(pid, initPresent, stale)
            return ServiceTechnicalFields(
                pid = verified.pidLabel,
                init = verified.initLabel,
                autostart = when {
                    stale -> "Автозапуск: нет данных"
                    autostart == true -> "Автозапуск: вкл"
                    autostart == false -> "Автозапуск: выкл"
                    initExecutable == true -> "Авто: не проверен (скрипт исп.)"
                    initExecutable == false -> "Авто: не проверен (скрипт неисп.)"
                    else -> "Автозапуск: нет данных"
                },
                uptime = when {
                    stale || serviceUptimeSeconds == null || serviceUptimeSeconds < 0 ->
                        "Работа: нет данных"
                    else -> "Работа: " + formatDuration(serviceUptimeSeconds)
                }
            )
        }

        private fun formatDuration(seconds: Long): String {
            val d = seconds / 86400
            val h = seconds % 86400 / 3600
            val m = seconds % 3600 / 60
            return if (d > 0) "${d}д ${h}ч" else if (h > 0) "${h}ч ${m}м" else "${m}м"
        }
    }
}
