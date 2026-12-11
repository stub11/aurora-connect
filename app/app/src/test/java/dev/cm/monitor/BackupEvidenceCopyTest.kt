package dev.cm.monitor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupEvidenceCopyTest {
    @Test fun unknownRouterStateIsNotClaimedAsDisabled() {
        assertTrue(BackupEvidenceCopy.UNVERIFIED_ROUTER_BACKUP.contains("не проверено"))
        assertTrue(BackupEvidenceCopy.UNVERIFIED_ROUTER_ARCHIVES.contains("не проверены"))
        assertFalse(BackupEvidenceCopy.UNVERIFIED_ROUTER_BACKUP.contains("не настроен"))
    }
}
