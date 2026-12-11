package dev.cm.monitor

/**
 * Read-only WAN route evidence for Home. An interface selected from the Linux
 * default IPv4 route does not prove Internet access, ISP health, or backup WAN.
 */
internal data class HomeWanEvidence(
    val routeLabel: String,
    val backupLabel: String
) {
    companion object {
        fun fromPoll(snapshot: RouterSnapshot?, failedPolls: Int): HomeWanEvidence {
            val fresh = snapshot?.takeIf { failedPolls == 0 }
            val active = fresh?.let(WanTrafficSelection::from)
            return HomeWanEvidence(
                routeLabel = active?.let { "${it.interfaceName} · маршрут IPv4" }
                    ?: "Нет свежих данных",
                backupLabel = "Не проверен"
            )
        }
    }
}
