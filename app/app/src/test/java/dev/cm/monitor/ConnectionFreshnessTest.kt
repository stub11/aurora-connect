package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionFreshnessTest {
    @Test fun successfulSampleIsLive() {
        assertTrue(ConnectionFreshness.isLive(true, 0))
        assertEquals("Подключён", ConnectionFreshness.label(true, 0))
    }

    @Test fun failedPollCannotClaimConnectedDespiteCachedSnapshot() {
        assertFalse(ConnectionFreshness.isLive(true, 1))
        assertEquals("Связь потеряна · данные предыдущего замера", ConnectionFreshness.label(true, 1))
    }

    @Test fun repeatedFailuresRemainOffline() {
        assertFalse(ConnectionFreshness.isLive(true, 4))
        assertFalse(ConnectionFreshness.isLive(false, 4))
    }

    @Test fun noSnapshotIsUnknown() {
        assertFalse(ConnectionFreshness.isLive(false, 0))
        assertEquals("Нет данных", ConnectionFreshness.label(false, 0))
    }

    @Test fun recoveryRequiresSuccessfulPoll() {
        assertFalse(ConnectionFreshness.isLive(true, 2))
        assertTrue(ConnectionFreshness.isLive(true, 0))
    }
}
