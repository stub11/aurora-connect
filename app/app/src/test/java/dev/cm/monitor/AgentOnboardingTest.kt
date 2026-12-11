package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentOnboardingTest {

    private val token = "AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcd"

    @Test
    fun installCommandCarriesTokenAndChecksum() {
        val command = AgentOnboarding.installCommand(token, "abc123")
        assertTrue(command.startsWith("sh install.sh"))
        assertTrue(command.contains("--token '$token'"))
        assertTrue(command.contains("--sha256 abc123"))
    }

    @Test
    fun installCommandWithoutChecksumHasPlaceholder() {
        // Пользователь видит, что хеш нужно подставить из сборки, а не выдумывать.
        assertTrue(AgentOnboarding.installCommand(token).contains("ХЕШ_ИЗ_СБОРКИ"))
    }

    @Test
    fun tokenCommandReplacesOnlyTheTokenFile() {
        val command = AgentOnboarding.tokenCommand(token)
        assertTrue(command.contains("agent.token"))
        assertTrue(command.contains("chmod 600"))
        assertTrue(command.contains(token))
        assertFalse(command.contains("install.sh"))
    }

    @Test
    fun maskHidesMostOfTheToken() {
        val masked = AgentOnboarding.masked(token)
        assertEquals("AbCd…abcd", masked)
        assertFalse(masked.contains("EfGhIjKl"))
    }

    @Test
    fun shortTokenIsFullyMasked() {
        assertEquals("••••", AgentOnboarding.masked("abcd"))
    }

    @Test
    fun checkRequiresValidAddressAndToken() {
        assertEquals("Введите адрес агента", AgentOnboarding.readyToCheck("", token))
        assertEquals(
            "Агент доступен только по https:// — открытый http приложение не разрешает",
            AgentOnboarding.readyToCheck("http://example.com", token))
        assertEquals("Введите или сгенерируйте токен агента",
            AgentOnboarding.readyToCheck("https://example.com", ""))
        assertEquals(
            "Токен должен быть от 24 до 200 печатных символов без пробелов",
            AgentOnboarding.readyToCheck("https://example.com", "короткий"))
        assertNull(AgentOnboarding.readyToCheck("https://example.com", token))
    }

    @Test
    fun checkStateStartsIdle() {
        val state = AgentCheckState()
        assertEquals("Проверка ещё не выполнялась", state.describe())
        assertNull(state.ok)
    }

    @Test
    fun checkStateDescribesProgress() {
        assertEquals("Проверяем адрес и токен…", AgentCheckState(running = true).describe())
    }

    @Test
    fun checkStateShowsAgentIdentityOnSuccess() {
        val state = AgentCheckState(ok = true, agentVersion = "0.3.1", hostname = "Test_Router")
        assertEquals("Ключ и адрес верны · агент 0.3.1 · Test_Router", state.describe())
    }

    @Test
    fun checkStateSuccessWithoutDetailsIsStillClear() {
        assertEquals("Ключ и адрес верны", AgentCheckState(ok = true).describe())
    }

    @Test
    fun checkStateShowsFailureMessage() {
        val state = AgentCheckState(ok = false, message = "Агент отклонил токен")
        assertEquals("Агент отклонил токен", state.describe())
    }

    @Test
    fun checkStateFailureWithoutMessageHasFallback() {
        assertEquals("Проверка не удалась", AgentCheckState(ok = false).describe())
    }

    @Test
    fun statusParserReadsVersionAndHostname() {
        val info = AgentInfoParser.parse(
            """{"schema_version":1,"data":{"agent_version":"0.3.1","hostname":"Test_Router"}}""")
        assertEquals("0.3.1", info.version)
        assertEquals("Test_Router", info.hostname)
    }

    @Test
    fun statusParserToleratesMissingFields() {
        val info = AgentInfoParser.parse("""{"data":{}}""")
        assertNull(info.version)
        assertNull(info.hostname)
    }

    @Test
    fun statusParserRejectsHtml() {
        // Ответ не от агента: сообщение должно говорить именно об этом.
        try {
            AgentInfoParser.parse("<html>502 Bad Gateway</html>")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (e: AgentApiException) {
            assertEquals("Ответ агента не является JSON", e.message)
            assertNull(e.status)
        }
    }

    @Test
    fun statusParserRejectsResponseWithoutData() {
        try {
            AgentInfoParser.parse("""{"error":"unauthorized"}""")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (e: AgentApiException) {
            assertEquals("В ответе агента нет поля data", e.message)
        }
    }

    @Test
    fun unauthorizedKeepsItsStatusSoTheMessageIsAboutTheToken() {
        // 401 обязан дойти до экрана как 401: иначе пользователь ищет проблему
        // в адресе вместо токена.
        val error = AgentApiException("Агент ответил 401", 401)
        assertEquals(401, error.status)
        assertEquals("Агент отклонил токен. Сверь токен с agent.token на роутере.",
            ConnectionErrorMessage.forUser(error))
    }
}
