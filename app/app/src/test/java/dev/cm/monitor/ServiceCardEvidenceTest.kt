package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceCardEvidenceTest {
    @Test fun stalePollHidesPreviousPidAndInitEvidence() {
        val evidence = ServiceCardEvidence.fromPoll(5756, true, true)
        assertEquals("PID: —", evidence.pidLabel)
        assertEquals("Init: нет данных", evidence.initLabel)
        assertFalse(evidence.verified)
    }

    @Test fun verifiedInitDoesNotInventPid() {
        val evidence = ServiceCardEvidence.fromPoll(null, true, false)
        assertEquals("PID: —", evidence.pidLabel)
        assertEquals("Init: найден", evidence.initLabel)
        assertTrue(evidence.verified)
    }

    @Test fun absentInitIsExplicitlyDistinguishedFromUnknown() {
        val absent = ServiceCardEvidence.fromPoll(null, false, false)
        val unknown = ServiceCardEvidence.fromPoll(null, null, false)
        assertEquals("Init: отсутствует", absent.initLabel)
        assertEquals("Init: нет данных", unknown.initLabel)
        assertFalse(unknown.verified)
    }

    @Test fun invalidPidIsNeverClaimedAsRunning() {
        val evidence = ServiceCardEvidence.fromPoll(0, null, false)
        assertEquals("PID: —", evidence.pidLabel)
        assertFalse(evidence.verified)
    }
}
