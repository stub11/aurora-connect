package dev.cm.monitor

import org.junit.Assert.assertTrue
import org.junit.Test

class MockLabContrastTest {
    @Test fun headingContrastExceedsNormalTextAA() {
        assertTrue(MockLabContrast.contrastRatio(
            MockLabContrast.foregroundRgb, MockLabContrast.surfaceRgb) >= 4.5)
    }

    @Test fun toggleActionContrastExceedsNormalTextAA() {
        assertTrue(MockLabContrast.contrastRatio(
            MockLabContrast.actionRgb, MockLabContrast.surfaceRgb) >= 4.5)
    }

    @Test fun largeFontUsesFullWidthLabTitle() {
        assertTrue(MockLabContrast.stackedHeader(1.6f, 393))
        assertTrue(MockLabContrast.stackedHeader(1.0f, 320))
        assertTrue(!MockLabContrast.stackedHeader(1.0f, 393))
    }

    @Test fun foregroundAndActionAreDistinct() {
        assertTrue(MockLabContrast.foregroundRgb != MockLabContrast.actionRgb)
    }
}
