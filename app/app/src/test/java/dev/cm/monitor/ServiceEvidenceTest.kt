package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceEvidenceTest {
    @Test fun successfulReadOnlyPollDoesNotClaimUnverifiedPrivileges() {
        val state = ServiceEvidence.fromPoll(snapshotPresent = true, failedPolls = 0)
        assertTrue(state.connection)
        assertTrue(state.reading)
        assertNull(state.rootPermissions)
        assertNull(state.safeMode)
        assertNull(state.backupAvailable)
    }

    @Test fun failedPollInvalidatesCachedConnectionAndReadState() {
        val state = ServiceEvidence.fromPoll(snapshotPresent = true, failedPolls = 1)
        assertFalse(state.connection)
        assertFalse(state.reading)
        assertNull(state.rootPermissions)
        assertNull(state.safeMode)
        assertNull(state.backupAvailable)
    }

    @Test fun absentSnapshotIsNotSuccessful() {
        val state = ServiceEvidence.fromPoll(snapshotPresent = false, failedPolls = 0)
        assertEquals(false, state.connection)
        assertEquals(false, state.reading)
        assertNull(state.backupAvailable)
    }
}
