package dev.cm.monitor

import org.junit.Assert.*
import org.junit.Test

class TrafficChartAccessibilityTest {
    @Test fun emptyAndMissingAreNotZeroTraffic() {
        assertEquals(TrafficChartAccessibility.Evidence(0, 0, 0), TrafficChartAccessibility.evidence(emptyList()))
        assertEquals(TrafficChartAccessibility.Evidence(0, 2, 0), TrafficChartAccessibility.evidence(listOf(null, null)))
    }
    @Test fun zeroIsObservedAndInvalidRatesSplitSegments() {
        assertEquals(TrafficChartAccessibility.Evidence(3, 3, 3),
            TrafficChartAccessibility.evidence(listOf(0.0, Double.NaN, 2.0, -1.0, Double.POSITIVE_INFINITY, 3.0)))
    }
    @Test fun recoveryDoesNotEraseOutageInHistory() {
        val before = listOf(1.0, 2.0)
        assertEquals(1, TrafficChartAccessibility.evidence(before).segments)
        assertEquals(TrafficChartAccessibility.Evidence(2, 1, 1), TrafficChartAccessibility.evidence(before + null))
        assertEquals(TrafficChartAccessibility.Evidence(4, 1, 2), TrafficChartAccessibility.evidence(before + listOf(null, 3.0, 4.0)))
    }
    @Test fun directionsDescribeTheirOwnObservations() {
        val text = TrafficChartAccessibility.description(listOf(0.0, null), listOf(4.0, 5.0))
        assertTrue(text.contains("Приём: значений 1, пропусков 1, непрерывных участков 1"))
        assertTrue(text.contains("Отдача: значений 2, пропусков 0, непрерывных участков 1"))
    }
}
