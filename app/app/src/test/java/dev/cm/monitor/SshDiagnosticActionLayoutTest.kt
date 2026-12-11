package dev.cm.monitor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SshDiagnosticActionLayoutTest {
    @Test fun normalWidthsUseTwoCompactActions() {
        assertFalse(SshDiagnosticActionLayout.stackButtons(1.0f, 393))
        assertFalse(SshDiagnosticActionLayout.stackButtons(1.2f, 400))
    }

    @Test fun largeFontAndNarrowLayoutsStackButtons() {
        assertTrue(SshDiagnosticActionLayout.stackButtons(1.6f, 393))
        assertTrue(SshDiagnosticActionLayout.stackButtons(1.3f, 440))
        assertTrue(SshDiagnosticActionLayout.stackButtons(1.0f, 320))
        assertTrue(SshDiagnosticActionLayout.stackButtons(Float.NaN, 393))
    }
}
