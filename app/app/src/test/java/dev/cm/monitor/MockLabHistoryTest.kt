package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockLabHistoryTest {
    @Test fun retainsExactlyTwentyNewestEntries() {
        var history = emptyList<String>()
        for (i in 1..27) {
            history = MockLabHistory.append(history, "Entry $i")
        }
        assertEquals(20, history.size)
        assertEquals("Entry 27", history.first())
        assertEquals("Entry 8", history.last())
        assertFalse(history.contains("Entry 7"))
    }

    @Test fun sanitizesEmbeddedLineBreaksAndLongEntries() {
        val history = MockLabHistory.append(emptyList(), "first\nsecond\rthird" + "x".repeat(500))
        assertEquals(1, history.size)
        assertFalse(history.first().contains("\n"))
        assertFalse(history.first().contains("\r"))
        assertTrue(history.first().length <= 160)
    }

    @Test fun ignoresBlankEntriesAndKeepsOrder() {
        val history = MockLabHistory.append(listOf("older"), "newer")
        assertEquals(listOf("newer", "older"), history)
        assertEquals(listOf("older"), MockLabHistory.append(listOf("older"), "   "))
    }
}
