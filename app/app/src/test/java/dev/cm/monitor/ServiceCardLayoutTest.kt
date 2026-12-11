package dev.cm.monitor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceCardLayoutTest {
    @Test fun compactLargeFontPreservesFullDescription() {
        assertTrue(ServiceCardLayout.useTwoRowHeader(1.6f, 393))
        assertTrue(ServiceCardLayout.useTwoRowHeader(1.3f, 439))
    }

    @Test fun normalFontRetainsSingleRowHeader() {
        assertFalse(ServiceCardLayout.useTwoRowHeader(1.0f, 393))
        assertFalse(ServiceCardLayout.useTwoRowHeader(1.2f, 393))
    }

    @Test fun metadataKeepsCompactOneLineAtNormalScale() {
        assertFalse(ServiceCardLayout.stackMetadata(1.0f, 393))
        assertTrue(ServiceCardLayout.metadataLines(1.0f, 393) == 1)
    }

    @Test fun metadataStacksAt160Percent() {
        assertTrue(ServiceCardLayout.stackMetadata(1.6f, 393))
        assertTrue(ServiceCardLayout.metadataLines(1.6f, 393) == 2)
    }

    @Test fun metadataStacksOnNarrowScreens() {
        assertTrue(ServiceCardLayout.stackMetadata(1.0f, 320))
        assertFalse(ServiceCardLayout.stackMetadata(1.0f, 360))
    }

    @Test fun wideLargeFontStillKeepsMetadataReadable() {
        assertTrue(ServiceCardLayout.stackMetadata(1.6f, 600))
    }

    @Test fun normalPreviewActionsRetainOriginalCompactHeight() {
        assertTrue(ServiceCardLayout.previewActionHeightDp(false) == 50)
    }

    @Test fun largeTextPreviewActionsKeepCaptionsReadable() {
        assertTrue(ServiceCardLayout.previewActionHeightDp(true) >= 72)
    }

    @Test fun compactMetadataPreservesAllFieldsAndWideStatusRows() {
        val rows = ServiceCardLayout.compactMetadataRows
        assertTrue(rows == listOf(listOf(0, 3), listOf(2), listOf(1)))
        assertTrue(rows.flatten().sorted() == listOf(0, 1, 2, 3))
    }

    @Test fun compactButtonsRemainLargerThanTouchTargetMinimum() {
        assertTrue(ServiceCardLayout.previewActionHeightDp(true) >= 48)
        assertTrue(ServiceCardLayout.previewActionHeightDp(false) >= 48)
    }

    @Test fun wideScreenAvoidsUnnecessaryVerticalExpansion() {
        assertFalse(ServiceCardLayout.useTwoRowHeader(1.6f, 440))
        assertFalse(ServiceCardLayout.useTwoRowHeader(1.6f, 600))
    }
}
