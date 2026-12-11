package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class MonitoringMetricGridSpecTest {
    @Test fun wideNormalFontMatchesReferenceDensity() {
        assertEquals(3, MonitoringMetricGridSpec.columns(393, 1.0f))
        assertEquals(3, MonitoringMetricGridSpec.columns(380, 1.15f))
    }

    @Test fun narrowAndLargeFontPreserveReadableCards() {
        assertEquals(2, MonitoringMetricGridSpec.columns(360, 1.0f))
        assertEquals(2, MonitoringMetricGridSpec.columns(393, 1.3f))
        assertEquals(2, MonitoringMetricGridSpec.columns(393, 1.6f))
        assertEquals(2, MonitoringMetricGridSpec.columns(393, Float.NaN))
    }
}
