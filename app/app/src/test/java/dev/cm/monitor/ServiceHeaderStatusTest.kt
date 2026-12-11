package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceHeaderStatusTest {
    @Test fun emptyPollIsUnknownNotSuccessful() {
        val v = ServiceHeaderStatus.fromEvidence("", false, 0)
        assertEquals("Нет данных", v.connectionLabel)
        assertEquals("Роутер не выбран", v.routerLabel)
        assertFalse(v.verifiedConnection)
    }

    @Test fun failedPollCannotShowSuccessEvenWithSnapshot() {
        val v = ServiceHeaderStatus.fromEvidence("  Cudy  ", true, 1)
        assertEquals("Нет связи", v.connectionLabel)
        assertEquals("Cudy", v.routerLabel)
        assertFalse(v.verifiedConnection)
    }

    @Test fun successfulPollOnlyConfirmsSsh() {
        val v = ServiceHeaderStatus.fromEvidence("Test device", true, 0)
        assertEquals("SSH доступен", v.connectionLabel)
        assertTrue(v.verifiedConnection)
    }

    @Test fun routerNameIsBoundedWithoutChangingSavedValue() {
        val value = "a".repeat(60)
        val v = ServiceHeaderStatus.fromEvidence(value, false, 0)
        assertEquals(45, v.routerLabel.length)
        assertEquals(60, value.length)
    }
}
