package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusEvidenceToneTest {
    @Test fun initialStateIsUnknownNotFailed() {
        assertEquals(StatusEvidenceTone.UNKNOWN, StatusEvidenceTone.fromConnection(false, 0))
    }

    @Test fun actualFailuresAndFreshDataAreDistinct() {
        assertEquals(StatusEvidenceTone.FAILURE, StatusEvidenceTone.fromConnection(false, 1))
        assertEquals(StatusEvidenceTone.HEALTHY, StatusEvidenceTone.fromConnection(true, 0))
        assertEquals(StatusEvidenceTone.HEALTHY, StatusEvidenceTone.fromConnection(true, 2))
    }
}
