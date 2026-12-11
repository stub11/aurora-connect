package dev.cm.monitor

/**
 * Last successful sample is historical evidence, not proof of a live SSH connection.
 */
internal object ConnectionFreshness {
    fun isLive(snapshotPresent: Boolean, consecutiveFailures: Int): Boolean =
        snapshotPresent && consecutiveFailures == 0

    fun label(snapshotPresent: Boolean, consecutiveFailures: Int): String = when {
        consecutiveFailures > 0 -> "Связь потеряна · данные предыдущего замера"
        snapshotPresent -> "Подключён"
        else -> "Нет данных"
    }
}
