package dev.cm.monitor

/** Stable, font-independent actions in the Home service overview. */
internal enum class HomeServiceActionIcon(val actionLabel: String) {
    RESTART("План перезапуска"),
    STOP("План остановки"),
    DETAILS("Открыть подробности")
}
