package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficChartPresentationTest {
    @Test fun emptyAndInsufficientHistoryStayCompact() {
        assertEquals(64, TrafficChartPresentation.plotHeightDp(0, false, false))
        assertEquals(64, TrafficChartPresentation.plotHeightDp(1, true, false))
        assertEquals(64, TrafficChartPresentation.plotHeightDp(3, false, false))
    }

    @Test fun validHistoryRetainsFullChartAndExpandedHeight() {
        assertEquals(102, TrafficChartPresentation.plotHeightDp(2, true, false))
        assertEquals(102, TrafficChartPresentation.plotHeightDp(180, true, false))
        assertEquals(220, TrafficChartPresentation.plotHeightDp(0, false, true))
        assertEquals(220, TrafficChartPresentation.plotHeightDp(180, true, true))
    }
}
