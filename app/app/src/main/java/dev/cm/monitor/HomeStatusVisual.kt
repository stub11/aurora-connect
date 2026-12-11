package dev.cm.monitor

/** Pure UI mapping. A working SSH connection is not equivalent to overall health. */
internal enum class HomeStatusGlyph { SHIELD, NETWORK, STACK, CLOUD }

internal data class HomeStatusTile(
    val title: String,
    val value: String,
    val healthy: Boolean,
    val glyph: HomeStatusGlyph
)

internal object HomeStatusVisual {
    fun tiles(summary: HomeEvidenceSummary): List<HomeStatusTile> = listOf(
        HomeStatusTile(
            "Система",
            if (summary.sshVerified) "SSH доступен" else summary.ssh,
            summary.sshVerified,
            HomeStatusGlyph.SHIELD
        ),
        HomeStatusTile("Сеть", summary.internet, false, HomeStatusGlyph.NETWORK),
        HomeStatusTile(
            "Службы", summary.services, summary.bothServicesRunning, HomeStatusGlyph.STACK
        ),
        HomeStatusTile("Бэкапы", summary.backup, false, HomeStatusGlyph.CLOUD)
    )
}
