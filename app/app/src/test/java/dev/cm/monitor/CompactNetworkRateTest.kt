package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class CompactNetworkRateTest {
    @Test fun displaysShortKilobitAndMegabitLabels() {
        assertEquals("578k", CompactNetworkRate.format(578_000.0))
        assertEquals("1.5M", CompactNetworkRate.format(1_500_000.0))
    }

    @Test fun doesNotDisplayNonsenseForMissingOrInvalidTelemetry() {
        assertEquals("—", CompactNetworkRate.format(Double.NaN))
        assertEquals("—", CompactNetworkRate.format(Double.POSITIVE_INFINITY))
        assertEquals("—", CompactNetworkRate.format(-50.0))
    }
    @Test fun scalesLargeRatesWithoutMillionDigitMegabitLabels() {
        assertEquals("1.0G", CompactNetworkRate.format(1_000_000_000.0))
        assertEquals("2.5T", CompactNetworkRate.format(2_500_000_000_000.0))
        assertEquals("1.0P", CompactNetworkRate.format(1e15))
        assertEquals("1.0E", CompactNetworkRate.format(1e18))
        assertEquals("2.5 Тбит/с", MonitoringDisplay.rate(2_500_000_000_000.0))
        assertEquals("1.0 Гбит/с", MonitoringDisplay.rate(1_000_000_000.0))
    }
    @Test fun largestFiniteRateRemainsBoundedAndNeverInfinity() {
        val label = CompactNetworkRate.format(Double.MAX_VALUE)
        org.junit.Assert.assertTrue(label.length <= 14)
        org.junit.Assert.assertFalse(label.contains("Infinity"))
        assertEquals("0 бит/с", MonitoringDisplay.rate(0.0))
    }
}
