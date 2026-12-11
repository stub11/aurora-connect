package dev.cm.monitor

import org.junit.Assert.*
import org.junit.Test

class MonitoringCurrentSampleTest {
    private val point = TelemetryPoint(35.0, 51.0, .25, 61.0, 774000.0, 325000.0)
    @Test fun disconnectedHistoryCannotAppearCurrent() {
        assertNull(MonitoringCurrentSample.current(listOf(point), false))
    }
    @Test fun connectedEmptyHistoryHasNoInventedSample() {
        assertNull(MonitoringCurrentSample.current(emptyList(), true))
    }
    @Test fun connectedHistoryUsesLatestSample() {
        val latest = point.copy(cpu = 42.0)
        assertEquals(latest, MonitoringCurrentSample.current(listOf(point, latest), true))
    }
}