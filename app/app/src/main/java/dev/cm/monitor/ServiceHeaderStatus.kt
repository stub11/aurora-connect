package dev.cm.monitor

/** A UI representation of read-only SSH evidence, not a health check of internet or backups. */
internal data class ServiceHeaderStatus(
    val connectionLabel: String,
    val verifiedConnection: Boolean,
    val routerLabel: String
) {
    companion object {
        fun fromEvidence(
            savedName: String,
            snapshotPresent: Boolean,
            failedPolls: Int
        ): ServiceHeaderStatus {
            val verified = snapshotPresent && failedPolls == 0
            return ServiceHeaderStatus(
                connectionLabel = when {
                    verified -> "SSH доступен"
                    failedPolls > 0 -> "Нет связи"
                    else -> "Нет данных"
                },
                verifiedConnection = verified,
                routerLabel = savedName.trim().take(45).ifBlank { "Роутер не выбран" }
            )
        }
    }
}
