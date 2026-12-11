package dev.cm.monitor

/**
 * UI-only interpretation of one SSH service poll. Stale/absent evidence must
 * never expose PID or init-script information as if it were current.
 */
internal data class ServiceCardEvidence(
    val pidLabel: String,
    val initLabel: String,
    val verified: Boolean
) {
    companion object {
        fun fromPoll(pid: Int?, initPresent: Boolean?, stale: Boolean): ServiceCardEvidence {
            if (stale) return ServiceCardEvidence("PID: —", "Init: нет данных", false)
            return ServiceCardEvidence(
                pidLabel = if (pid != null && pid > 0) "PID: $pid" else "PID: —",
                initLabel = when (initPresent) {
                    true -> "Init: найден"
                    false -> "Init: отсутствует"
                    null -> "Init: нет данных"
                },
                verified = pid != null && pid > 0 || initPresent != null
            )
        }
    }
}
