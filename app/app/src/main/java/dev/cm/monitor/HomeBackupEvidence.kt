package dev.cm.monitor

/** Read-only archive metadata on Home. SSH telemetry does not prove a router backup exists. */
internal data class HomeBackupEvidence(val subtitle: String, val verified: Boolean) {
    companion object {
        fun fromVerifiedArchive(timestamp: String?): HomeBackupEvidence {
            val value = timestamp?.trim().orEmpty()
            return if (value.isEmpty()) HomeBackupEvidence("Нет подтверждённой копии", false)
            else HomeBackupEvidence("Последняя копия: $value", true)
        }
    }
}
