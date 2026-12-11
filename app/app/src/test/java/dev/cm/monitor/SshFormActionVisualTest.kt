package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SshFormActionVisualTest {
    @Test fun normalControlHasConsistentRectangularGeometry() {
        assertEquals(10, SshFormActionVisual.cornerDp)
        assertEquals(52, SshFormActionVisual.heightDp(1f))
    }

    @Test fun font160PercentHasUnclippedTouchHeight() {
        assertTrue(SshFormActionVisual.heightDp(1.6f) >= 64)
        assertEquals(52, SshFormActionVisual.heightDp(1.2f))
    }

    @Test fun connectionAndDeletionAreSemanticallyDistinct() {
        assertEquals(2, SshFormActionVisual.Kind.entries.size)
        assertTrue(SshFormActionVisual.Kind.CONNECT.accessibleName !=
            SshFormActionVisual.Kind.DELETE.accessibleName)
    }
}
