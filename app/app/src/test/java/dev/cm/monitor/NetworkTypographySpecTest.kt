package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkTypographySpecTest {
    @Test fun normalLabelsMatchApprovedLayout() {
        assertEquals("Сеть и подключения", NetworkTypographySpec.header(1f, 393))
        assertEquals("WAN и резервный канал",
            NetworkTypographySpec.label("WAN и резервный канал", 1f, 393))
        assertEquals(1, NetworkTypographySpec.valueLines(1f, 393))
    }

    @Test fun largeFontUsesShortVisualLabelsWithoutHidingValues() {
        assertTrue(NetworkTypographySpec.isCompact(1.6f, 393))
        assertEquals("Сеть", NetworkTypographySpec.header(1.6f, 393))
        assertEquals("WAN · резерв",
            NetworkTypographySpec.label("WAN и резервный канал", 1.6f, 393))
        assertEquals(2, NetworkTypographySpec.valueLines(1.6f, 393))
    }

    @Test fun narrowDisplayBehavesLikeLargeFont() {
        assertTrue(NetworkTypographySpec.isCompact(1f, 320))
        assertEquals("Сеть", NetworkTypographySpec.header(1f, 320))
    }

    @Test fun unrelatedLabelsAndStandardModeRemainIntact() {
        assertFalse(NetworkTypographySpec.isCompact(1f, 393))
        assertEquals("DNS / DoQ", NetworkTypographySpec.label("DNS / DoQ", 1.6f, 320))
        assertEquals("Маршрутизатор",
            NetworkTypographySpec.label("Маршрутизатор", 1.6f, 320))
    }
}
