package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentLogTest {

    private val body = """
        {"schema_version":1,"data":[
         "2026/12/11 12:45:46 ошибка обработчика: open /opt/etc/init.d: no such file",
         "2026/12/11 12:45:47 aurora-agent 0.3.4 слушает 127.0.0.1:18080"]}
    """.trimIndent()

    @Test
    fun parsesLines() {
        val lines = AgentLogParser.parse(body)
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("ошибка обработчика"))
    }

    @Test
    fun emptyDataMeansEmptyList() {
        assertEquals(emptyList<String>(), AgentLogParser.parse("""{"schema_version":1}"""))
    }

    @Test
    fun rejectsNonJson() {
        try {
            AgentLogParser.parse("<html>502</html>")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
    }

    @Test
    fun blankLinesAreSkipped() {
        val withBlank = """{"data":["", "  ", "строка"]}"""
        assertEquals(listOf("строка"), AgentLogParser.parse(withBlank))
    }

    @Test
    fun longLineIsTruncated() {
        val long = "x".repeat(500)
        val shown = AgentLogDisplay.line(long, limit = 100)
        assertEquals(100, shown.length)
        assertTrue(shown.endsWith("…"))
    }

    @Test
    fun shortLineIsKeptAsIs() {
        assertEquals("короткая строка", AgentLogDisplay.line("короткая строка"))
    }

    @Test
    fun timeIsExtractedFromPrefix() {
        val line = "2026/12/11 12:45:46 aurora-agent слушает 127.0.0.1:18080"
        assertEquals("2026/12/11 12:45:46", AgentLogDisplay.timeOf(line))
        assertEquals("aurora-agent слушает 127.0.0.1:18080",
            AgentLogDisplay.messageOf(line))
    }

    @Test
    fun lineWithoutTimeIsShownWhole() {
        val line = "просто текст без даты"
        assertNull(AgentLogDisplay.timeOf(line))
        assertEquals(line, AgentLogDisplay.messageOf(line))
    }

    @Test
    fun summaryIsExplicit() {
        assertEquals("Записей нет", AgentLogDisplay.summary(0))
        assertEquals("Строк: 2", AgentLogDisplay.summary(2))
    }

    @Test
    fun stateStartsEmpty() {
        val state = AgentLogState()
        assertEquals("Пусто", state.statusLabel())
        assertTrue(state.available)
    }

    @Test
    fun stateStatusCoversEveryCase() {
        assertEquals("Запрос…", AgentLogState(loading = true).statusLabel())
        assertEquals("Ошибка", AgentLogState(error = "нет связи").statusLabel())
        assertEquals("Только агент", AgentLogState(available = false).statusLabel())
        assertEquals("Строк: 2",
            AgentLogState(lines = AgentLogParser.parse(body)).statusLabel())
    }

    @Test
    fun transportSwitchOnlyTouchesAvailability() {
        val state = AgentLogState(lines = AgentLogParser.parse(body))
        assertFalse(state.forTransport(agentMode = false).available)
        assertTrue(state.forTransport(agentMode = false).lines.isNotEmpty())
    }
}
