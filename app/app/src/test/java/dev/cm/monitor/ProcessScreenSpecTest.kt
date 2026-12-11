package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessScreenSpecTest {

    @Test
    fun wideScreenWithNormalFontUsesFullRow() {
        assertFalse(ProcessScreenSpec.compactRow(411, 1.0f))
    }

    @Test
    fun narrowScreenUsesCompactRow() {
        assertTrue(ProcessScreenSpec.compactRow(360, 1.0f))
    }

    @Test
    fun largeFontUsesCompactRow() {
        assertTrue(ProcessScreenSpec.compactRow(411, 1.3f))
    }

    @Test
    fun nonFiniteFontScaleFallsBackToFullRow() {
        assertFalse(ProcessScreenSpec.compactRow(411, Float.NaN))
    }

    @Test
    fun collapsedRowsShrinkWithDensity() {
        assertEquals(8, ProcessScreenSpec.collapsedRows(compact = true))
        assertEquals(12, ProcessScreenSpec.collapsedRows(compact = false))
    }

    @Test
    fun expandedRowsNeverBelowCollapsed() {
        assertEquals(12, ProcessScreenSpec.expandedRows(entries = 3, collapsed = 12))
        assertEquals(40, ProcessScreenSpec.expandedRows(entries = 40, collapsed = 12))
    }

    @Test
    fun statusLabelCoversEveryState() {
        assertEquals("Замер…", ProcessScreenState(loading = true).statusLabel())
        assertEquals("Ошибка", ProcessScreenState(error = "нет связи").statusLabel())
        assertEquals("Только агент", ProcessScreenState(available = false).statusLabel())
        assertEquals("Нет данных", ProcessScreenState().statusLabel())
        assertEquals("Данные агента", ProcessScreenState(entries = listOf(
            ProcessEntry(1, "ndm", 10L, 20L))).statusLabel())
    }

    @Test
    fun transportSwitchOnlyTouchesAvailability() {
        val state = ProcessScreenState(entries = listOf(ProcessEntry(1, "ndm", 1L, 1L)))
        assertFalse(state.forTransport(agentMode = false).available)
        assertTrue(state.forTransport(agentMode = false).hasEntries)
        assertTrue(state.forTransport(agentMode = true).available)
    }
}
