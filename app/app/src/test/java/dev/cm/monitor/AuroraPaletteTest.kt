package dev.cm.monitor

import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraPaletteTest {
    @Test fun secondaryTextIsReadableOnEverySharedSurface() {
        for (surface in listOf(AuroraPalette.background, AuroraPalette.surface,
            AuroraPalette.surfaceRaised, AuroraPalette.surfaceInset)) {
            assertTrue(MockLabContrast.contrastRatio(AuroraPalette.secondary.toInt(), surface.toInt()) >= 4.5)
        }
    }
    @Test fun refreshActionIsReadableOnHeaderBackground() {
        assertTrue(MockLabContrast.contrastRatio(AuroraPalette.accent.toInt(),
            AuroraPalette.background.toInt()) >= 4.5)
    }
}