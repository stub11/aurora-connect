package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentSecurityTest {

    @Test
    fun httpsAddressIsAccepted() {
        assertNull(AgentEndpointPolicy.validate("https://router.example.ts.net"))
        assertNull(AgentEndpointPolicy.validate("https://example.com:8443"))
        assertNull(AgentEndpointPolicy.validate("  https://example.com  "))
    }

    @Test
    fun publicHttpIsRejected() {
        // По открытому http токен ушёл бы открытым текстом.
        assertEquals("Агент доступен только по https:// — открытый http приложение не разрешает",
            AgentEndpointPolicy.validate("http://example.com"))
    }

    @Test
    fun localHttpIsRejectedToo() {
        // Манифест запрещает cleartext целиком, поэтому исключений нет:
        // политика и платформа говорят одно и то же.
        assertEquals("Агент доступен только по https:// — открытый http приложение не разрешает",
            AgentEndpointPolicy.validate("http://127.0.0.1:18080"))
        assertEquals("Агент доступен только по https:// — открытый http приложение не разрешает",
            AgentEndpointPolicy.validate("http://192.168.1.1:18080"))
    }

    @Test
    fun emptyAndSpacedAddressesAreRejected() {
        assertEquals("Введите адрес агента", AgentEndpointPolicy.validate("   "))
        assertEquals("В адресе не должно быть пробелов",
            AgentEndpointPolicy.validate("https://example .com"))
    }

    @Test
    fun schemeIsRequired() {
        assertEquals("Адрес агента должен начинаться с http:// или https://",
            AgentEndpointPolicy.validate("example.com"))
        assertEquals("Адрес агента должен начинаться с http:// или https://",
            AgentEndpointPolicy.validate("ftp://example.com"))
    }

    @Test
    fun missingHostIsRejected() {
        assertEquals("В адресе нет имени хоста", AgentEndpointPolicy.validate("https://"))
        assertEquals("В адресе нет имени хоста", AgentEndpointPolicy.validate("https:///api"))
    }

    @Test
    fun hostIsParsedWithoutPortOrBrackets() {
        assertEquals("example.com", AgentEndpointPolicy.hostOf("https://example.com:8443/api"))
        assertEquals("::1", AgentEndpointPolicy.hostOf("http://[::1]:18080"))
        assertEquals("example.com", AgentEndpointPolicy.hostOf("https://example.com"))
        assertNull(AgentEndpointPolicy.hostOf("https://"))
    }

    @Test
    fun httpsIsRecognised() {
        assertTrue(AgentEndpointPolicy.isHttps("https://example.com"))
        assertFalse(AgentEndpointPolicy.isHttps("http://example.com"))
    }

    @Test
    fun generatedTokenIsLongAndValid() {
        val token = AgentToken.generate()
        assertEquals(43, token.length) // 32 байта в base64url без выравнивания
        assertTrue(AgentToken.isValid(token))
    }

    @Test
    fun generatedTokensDiffer() {
        val first = AgentToken.generate()
        val second = AgentToken.generate()
        assertFalse(first == second)
    }

    @Test
    fun tokenValidationMatchesAgentRules() {
        assertTrue(AgentToken.isValid("a".repeat(24)))
        assertTrue(AgentToken.isValid("b".repeat(200)))
        assertFalse(AgentToken.isValid("c".repeat(23)))
        assertFalse(AgentToken.isValid("d".repeat(201)))
        assertFalse(AgentToken.isValid("e".repeat(20) + " f g"))
        assertFalse(AgentToken.isValid("ё".repeat(30)))
        assertFalse(AgentToken.isValid(""))
    }

    @Test
    fun rotationNeedsAgentModeAndToken() {
        assertFalse(SecurityScreenState().canRotate)
        assertFalse(SecurityScreenState(agentMode = true, hasToken = false).canRotate)
        assertFalse(SecurityScreenState(agentMode = false, hasToken = true).canRotate)
        assertTrue(SecurityScreenState(agentMode = true, hasToken = true).canRotate)
    }

    @Test
    fun rotationIsBlockedWhileRunning() {
        val busy = SecurityScreenState(agentMode = true, hasToken = true, rotating = true)
        assertFalse(busy.canRotate)
    }
}
