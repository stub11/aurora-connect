package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTrafficMetricDisplayTest {
    @Test fun displaysDirectionsInBothResponsiveLayouts() {
        assertEquals("↓ 3.2 Мб/с", HomeTrafficMetricDisplay.receive(3_200_000.0, 2))
        assertEquals("↑ 850 Кб/с", HomeTrafficMetricDisplay.transmit(850_000.0, 2))
        assertEquals("↓ 3.2M", HomeTrafficMetricDisplay.receive(3_200_000.0, 4))
        assertEquals("↑ 850k", HomeTrafficMetricDisplay.transmit(850_000.0, 4))
    }

    @Test fun unavailableAndInvalidNeverAppearAsTraffic() {
        assertEquals("—", HomeTrafficMetricDisplay.receive(null, 2))
        assertEquals("", HomeTrafficMetricDisplay.transmit(null, 2))
        assertEquals("—", HomeTrafficMetricDisplay.receive(Double.NaN, 4))
        assertEquals("", HomeTrafficMetricDisplay.transmit(Double.POSITIVE_INFINITY, 4))
        assertEquals("—", HomeTrafficMetricDisplay.receive(-10.0, 4))
    }
}
