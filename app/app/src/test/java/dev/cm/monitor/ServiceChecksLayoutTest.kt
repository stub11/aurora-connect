package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceChecksLayoutTest {
    @Test fun regularModeRetainsOriginalFiveAcross() {
        assertEquals(5, ServiceChecksLayout.columns(1f, 393))
        assertEquals(listOf(listOf(0,1,2,3,4)), ServiceChecksLayout.rows(1f,393))
    }

    @Test fun largeTextWrapsThreeThenTwo() {
        assertEquals(3, ServiceChecksLayout.columns(1.6f, 393))
        assertEquals(listOf(listOf(0,1,2), listOf(3,4)),
            ServiceChecksLayout.rows(1.6f,393))
    }

    @Test fun narrowWidthAlsoWrapsWithoutChangingOrder() {
        assertEquals(3, ServiceChecksLayout.columns(1f, 320))
        assertEquals(listOf(0,1,2,3,4),
            ServiceChecksLayout.rows(1f,320).flatten())
    }

    @Test fun largeTextCardsHaveRoomAndLabelsNeverDisappear() {
        assertTrue(ServiceChecksLayout.minHeightDp(1.6f, 393) >= 64)
        assertEquals(5, ServiceChecksLayout.labels.distinct().size)
        assertEquals("Бэкапы", ServiceChecksLayout.labels.last())
    }
}
