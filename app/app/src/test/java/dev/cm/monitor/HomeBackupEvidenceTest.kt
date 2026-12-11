package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeBackupEvidenceTest {
    @Test fun missingArchiveIsNotSuccessful() {
        val result = HomeBackupEvidence.fromVerifiedArchive(null)
        assertEquals("Нет подтверждённой копии", result.subtitle)
        assertFalse(result.verified)
    }

    @Test fun emptyArchiveTimestampIsNotSuccessful() {
        assertFalse(HomeBackupEvidence.fromVerifiedArchive("  ").verified)
    }

    @Test fun explicitlyVerifiedArchiveCanShowItsTime() {
        val result = HomeBackupEvidence.fromVerifiedArchive("2026-11-08 17:04")
        assertEquals("Последняя копия: 2026-11-08 17:04", result.subtitle)
        assertTrue(result.verified)
    }
}
