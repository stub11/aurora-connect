package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditLogTest {

    private val body = """
        {"schema_version":1,"data":[
         {"at":"2026-12-11T08:46:32Z","action":"access_revoke","result":"ok"},
         {"at":"2026-12-11T08:40:00Z","action":"auth_fail","result":"denied",
          "detail":"/api/status"},
         {"at":"2026-12-11T08:30:00Z","action":"token_rotate","result":"ok"}]}
    """.trimIndent()

    @Test
    fun parsesEntries() {
        val entries = AuditParser.parse(body)
        assertEquals(3, entries.size)
        assertEquals("access_revoke", entries[0].action)
        assertEquals("/api/status", entries[1].detail)
        assertNull(entries[2].detail)
    }

    @Test
    fun skipsEntriesWithoutAction() {
        val broken = """{"data":[{"at":"x","result":"ok"},{"action":"auth_fail"}]}"""
        assertEquals(1, AuditParser.parse(broken).size)
    }

    @Test
    fun missingDataMeansEmpty() {
        assertEquals(emptyList<AuditEntry>(), AuditParser.parse("""{"schema_version":1}"""))
    }

    @Test
    fun rejectsNonJson() {
        try {
            AuditParser.parse("<html>502</html>")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
    }

    @Test
    fun actionsAreNamedInRussian() {
        assertEquals("Неудачный вход", AuditDisplay.actionLabel("auth_fail"))
        assertEquals("Сработал лимит", AuditDisplay.actionLabel("rate_limit"))
        assertEquals("Смена токена", AuditDisplay.actionLabel("token_rotate"))
        assertEquals("Отзыв доступа", AuditDisplay.actionLabel("access_revoke"))
        // Неизвестное действие показываем как есть, а не выдумываем перевод.
        assertEquals("new_action", AuditDisplay.actionLabel("new_action"))
    }

    @Test
    fun resultsAreNamedInRussian() {
        assertEquals("выполнено", AuditDisplay.resultLabel("ok"))
        assertEquals("отклонено", AuditDisplay.resultLabel("denied"))
    }

    @Test
    fun describeIncludesDetailWhenPresent() {
        val entries = AuditParser.parse(body)
        assertEquals("Неудачный вход · отклонено · /api/status", AuditDisplay.describe(entries[1]))
        assertEquals("Смена токена · выполнено", AuditDisplay.describe(entries[2]))
    }

    @Test
    fun timeIsFormattedOrKeptAsIs() {
        // Метка разбирается и показывается в местной зоне.
        assertTrue(AuditDisplay.time("2026-12-11T08:46:32Z").contains(":"))
        // Неразборчивая метка не теряется.
        assertEquals("когда-то", AuditDisplay.time("когда-то"))
        assertEquals("—", AuditDisplay.time(""))
    }

    @Test
    fun summaryIsExplicit() {
        assertEquals("Операций не зафиксировано", AuditDisplay.summary(emptyList()))
        assertEquals("Записей: 3", AuditDisplay.summary(AuditParser.parse(body)))
    }

    @Test
    fun stateStartsEmpty() {
        val state = AuditScreenState()
        assertEquals("Пусто", state.statusLabel())
        assertTrue(state.available)
    }

    @Test
    fun stateStatusCoversEveryCase() {
        assertEquals("Запрос…", AuditScreenState(loading = true).statusLabel())
        assertEquals("Ошибка", AuditScreenState(error = "нет связи").statusLabel())
        assertEquals("Только агент", AuditScreenState(available = false).statusLabel())
        assertEquals("Записей: 3",
            AuditScreenState(entries = AuditParser.parse(body)).statusLabel())
    }

    @Test
    fun transportSwitchOnlyTouchesAvailability() {
        val state = AuditScreenState(entries = AuditParser.parse(body))
        assertFalse(state.forTransport(agentMode = false).available)
        assertTrue(state.forTransport(agentMode = false).entries.isNotEmpty())
    }

    @Test
    fun revokeNeedsAgentModeAndToken() {
        assertFalse(SecurityScreenState().canRevoke)
        assertFalse(SecurityScreenState(agentMode = true, hasToken = false).canRevoke)
        assertTrue(SecurityScreenState(agentMode = true, hasToken = true).canRevoke)
    }

    @Test
    fun revokeIsBlockedAfterRevocation() {
        val revoked = SecurityScreenState(agentMode = true, hasToken = true, revoked = true)
        assertFalse(revoked.canRevoke)
        assertFalse(revoked.canRotate)
    }

    @Test
    fun revokeIsBlockedWhileBusy() {
        assertFalse(SecurityScreenState(agentMode = true, hasToken = true, revoking = true).canRevoke)
        assertFalse(SecurityScreenState(agentMode = true, hasToken = true, rotating = true).canRevoke)
    }
}
