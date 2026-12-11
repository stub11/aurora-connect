package dev.cm.monitor

/**
 * Displays only facts actually established by the latest successful read-only SSH poll.
 * A telemetry fetch never proves root permissions, safe mode or backups.
 */
internal data class ServiceEvidence(
    val connection: Boolean,
    val reading: Boolean,
    val rootPermissions: Boolean?,
    val safeMode: Boolean?,
    val backupAvailable: Boolean?
) {
    companion object {
        fun fromPoll(snapshotPresent: Boolean, failedPolls: Int): ServiceEvidence {
            val verified = snapshotPresent && failedPolls == 0
            return ServiceEvidence(
                connection = verified,
                reading = verified,
                rootPermissions = null,
                safeMode = null,
                backupAvailable = null
            )
        }
    }
}
