package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeEvidenceSummaryTest {
    @Test fun noPollNeverInventsHealthyStates() {
        val value = HomeEvidenceSummary.fromPoll(false, 0, null, null)
        assertEquals("Нет данных", value.ssh)
        assertEquals("Нет данных", value.services)
        assertEquals("Нет данных", value.internet)
        assertEquals("Нет данных", value.backup)
        assertFalse(value.sshVerified)
    }

    @Test fun failedPollInvalidatesPreviouslyObservedServiceState() {
        val value = HomeEvidenceSummary.fromPoll(true, 1, true, true)
        assertEquals("Нет связи", value.ssh)
        assertEquals("Нет данных", value.services)
        assertFalse(value.bothServicesRunning)
    }

    @Test fun freshPollReportsOnlyVerifiedServiceState() {
        val value = HomeEvidenceSummary.fromPoll(true, 0, true, false)
        assertEquals("1/2", value.services)
        assertTrue(value.sshVerified)
        assertFalse(value.bothServicesRunning)
        assertEquals("Нет данных", value.internet)
    }

    @Test fun bothServicesMayBeShownAsRunningButNoBackupIsInferred() {
        val value = HomeEvidenceSummary.fromPoll(true, 0, true, true)
        assertEquals("2/2", value.services)
        assertTrue(value.bothServicesRunning)
        assertEquals("Нет данных", value.backup)
    }
}
