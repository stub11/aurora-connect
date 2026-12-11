package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SparklineScaleTest {
    @Test fun axesUseStableNiceBands() {
        assertEquals(1.0, SparklineScale.ceiling(0.0), 0.0)
        assertEquals(1.0, SparklineScale.ceiling(Double.NaN), 0.0)
        assertEquals(100.0, SparklineScale.ceiling(92.0), 0.0)
        assertEquals(100.0, SparklineScale.ceiling(97.0), 0.0)
        assertEquals(200.0, SparklineScale.ceiling(101.0), 0.0)
        assertEquals(500000.0, SparklineScale.ceiling(425000.0), 0.0)
    }

    @Test fun axisDoesNotShrinkOnSmallVariations() {
        assertFalse(SparklineScale.shouldUpdate(100.0, 50.0, 48.0))
        assertFalse(SparklineScale.shouldUpdate(100.0, 50.0, 25.0))
        assertTrue(SparklineScale.shouldUpdate(100.0, 20.0, 19.0))
        assertTrue(SparklineScale.shouldUpdate(100.0, 200.0, 110.0))
        assertTrue(SparklineScale.shouldUpdate(0.0, 100.0, 56.0))
    }
}
