package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeMiniMetricSpecTest {
    @Test fun compactNormalUsesFourMetricsInOneRow() {
        assertEquals(4, HomeMiniMetricSpec.columns(1f, 393))
        assertEquals(65, HomeMiniMetricSpec.cardHeightDp(1f, 393))
        assertEquals(4, HomeMiniMetricSpec.order.distinct().size)
    }

    @Test fun largeTextUsesTwoColumnsWithoutCramping() {
        assertEquals(2, HomeMiniMetricSpec.columns(1.6f, 393))
        assertEquals(85, HomeMiniMetricSpec.cardHeightDp(1.6f, 393))
        assertEquals(2, HomeMiniMetricSpec.columns(1f, 350))
    }

    @Test fun unavailableMetricsCannotSuggestActivity() {
        assertFalse(HomeMiniMetricSpec.accentVisible(false))
        assertTrue(HomeMiniMetricSpec.accentVisible(true))
    }
}
