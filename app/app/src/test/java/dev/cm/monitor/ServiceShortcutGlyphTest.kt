package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ServiceShortcutGlyphTest {
    @Test fun allIconsHaveDistinctRoles() {
        assertEquals(3, ServiceShortcutGlyph.entries.size)
        assertEquals(3, ServiceShortcutGlyph.entries.map { it.contentLabel }.distinct().size)
    }

    @Test fun sshIconDoesNotImplyConnectionIsActive() {
        assertEquals("SSH-подключение", ServiceShortcutGlyph.SSH.contentLabel)
        assertNotEquals("Подключено", ServiceShortcutGlyph.SSH.contentLabel)
    }

    @Test fun backupAndJournalAreDifferentActions() {
        assertNotEquals(ServiceShortcutGlyph.BACKUP, ServiceShortcutGlyph.JOURNAL)
        assertEquals("Журнал операций", ServiceShortcutGlyph.JOURNAL.contentLabel)
    }
}
