package dev.cm.monitor

/**
 * Evidence-only footer for the approved Home layout. Never infer internet
 * connectivity, system health or a successful backup from an SSH poll.
 */
internal data class HomeEvidenceSummary(
    val ssh: String,
    val internet: String,
    val services: String,
    val backup: String,
    val sshVerified: Boolean,
    val bothServicesRunning: Boolean
) {
    companion object {
        fun fromPoll(
            snapshotPresent: Boolean,
            failedPolls: Int,
            d2kRunning: Boolean?,
            doqRunning: Boolean?
        ): HomeEvidenceSummary {
            val fresh = snapshotPresent && failedPolls == 0
            return HomeEvidenceSummary(
                ssh = if (fresh) "Доступен" else if (failedPolls > 0) "Нет связи" else "Нет данных",
                internet = "Нет данных",
                services = if (fresh && d2kRunning != null && doqRunning != null)
                    "${listOf(d2kRunning, doqRunning).count { it }}/2" else "Нет данных",
                backup = "Нет данных",
                sshVerified = fresh,
                bothServicesRunning = fresh && d2kRunning == true && doqRunning == true
            )
        }
    }
}
