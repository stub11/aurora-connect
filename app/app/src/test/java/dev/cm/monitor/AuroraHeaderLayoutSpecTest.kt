package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraHeaderLayoutSpecTest {
    @Test fun standardScreenDisplaysSubtitleAndVersionBadge() {
        assertTrue(AuroraHeaderLayoutSpec.showSubtitle(393, 1f))
        assertTrue(AuroraHeaderLayoutSpec.showVersionBadge(393, 1f))
        assertEquals(40, AuroraHeaderLayoutSpec.logoDp(393, 1f))
    }

    @Test fun largeFontPreservesSpaceForButtons() {
        assertTrue(AuroraHeaderLayoutSpec.compact(393, 1.6f))
        assertFalse(AuroraHeaderLayoutSpec.showSubtitle(393, 1.6f))
        assertFalse(AuroraHeaderLayoutSpec.showVersionBadge(393, 1.6f))
    }

    @Test fun narrowScreenUsesCompactHeader() {
        assertTrue(AuroraHeaderLayoutSpec.compact(320, 1f))
        assertFalse(AuroraHeaderLayoutSpec.showVersionBadge(320, 1f))
        assertEquals(33, AuroraHeaderLayoutSpec.logoDp(320, 1f))
    }

    @Test fun thresholdIsStable() {
        assertTrue(AuroraHeaderLayoutSpec.compact(379, 1f))
        assertFalse(AuroraHeaderLayoutSpec.compact(380, 1.0f))
        assertTrue(AuroraHeaderLayoutSpec.compact(430, 1.3f))
    }
}
