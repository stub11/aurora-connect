package dev.cm.monitor

/** Debug-only bounded local lab history; never includes secrets or router credentials. */
internal object MockLabHistory {
    const val LIMIT = 20
    fun append(previous: List<String>, entry: String): List<String> =
        (listOf(entry.replace("\n", " ").replace("\r", " ").take(160)) + previous)
            .filter { it.isNotBlank() }
            .take(LIMIT)
}
