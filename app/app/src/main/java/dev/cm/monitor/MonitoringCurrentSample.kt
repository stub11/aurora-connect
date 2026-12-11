package dev.cm.monitor

/** History stays visible after disconnection, but cannot masquerade as a current reading. */
internal object MonitoringCurrentSample {
    fun current(history: List<TelemetryPoint>, connected: Boolean): TelemetryPoint? =
        if (connected) history.lastOrNull() else null
}