package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class MonitoringStatusTest {
    @Test fun connectionDoesNotClaimSuccessAfterFailedPolls() {
        assertEquals("Нет подключения", MonitoringStatus.connectionLabel(false, 0))
        assertEquals("Подключён", MonitoringStatus.connectionLabel(true, 0))
        assertEquals("Связь нестабильна", MonitoringStatus.connectionLabel(true, 1))
        assertEquals("Связь нестабильна", MonitoringStatus.connectionLabel(true, 4))
    }

    @Test fun cachedRunningStateMustNotClaimFreshHealth() {
        assertEquals("Работает", MonitoringStatus.serviceLabel(true, false))
        assertEquals("Не найден", MonitoringStatus.serviceLabel(false, false))
        assertEquals("Нет данных", MonitoringStatus.serviceLabel(null, false))
        assertEquals("Нет свежих данных", MonitoringStatus.serviceLabel(true, true))
        assertEquals("Нет свежих данных", MonitoringStatus.serviceLabel(false, true))
        assertEquals("работал", MonitoringStatus.lastKnownLabel(true))
        assertEquals("не обнаружен", MonitoringStatus.lastKnownLabel(false))
    }
}
