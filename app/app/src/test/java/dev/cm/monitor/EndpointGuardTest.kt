package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EndpointGuardTest {

    private val url = "https://router.example.ts.net"

    @Test
    fun firstConnectionNeedsNoConfirmation() {
        assertFalse(EndpointGuard.needsConfirmation(null, url))
    }

    @Test
    fun sameAddressNeedsNoConfirmation() {
        assertTrue(!EndpointGuard.needsConfirmation(url, url))
        // Хвостовой слэш и регистр не считаются сменой адреса.
        assertFalse(EndpointGuard.needsConfirmation(url, "HTTPS://Router.Example.ts.net/"))
    }

    @Test
    fun changedAddressNeedsConfirmation() {
        assertTrue(EndpointGuard.needsConfirmation(url, "https://evil.example.ts.net"))
    }

    @Test
    fun emptyAddressNeedsNoConfirmation() {
        // Пустой адрес отсекается обычной валидацией формы, не этой проверкой.
        assertFalse(EndpointGuard.needsConfirmation(url, "   "))
        assertFalse(EndpointGuard.needsConfirmation("", url))
    }

    @Test
    fun reasonNamesBothAddresses() {
        val text = EndpointGuard.reason(url, "https://other.example.ts.net")
        assertTrue(text.contains("router.example.ts.net"))
        assertTrue(text.contains("other.example.ts.net"))
        // Токена в тексте быть не может по построению.
        assertFalse(text.contains("token="))
    }

    @Test
    fun normalizeKeepsSchemeAndStripsSlash() {
        assertEquals("https://router.example.ts.net",
            EndpointGuard.normalize("  https://router.example.ts.net/  "))
        assertEquals("http://192.168.2.1:18080",
            EndpointGuard.normalize("HTTP://192.168.2.1:18080/"))
    }

    @Test
    fun normalizeWithoutSchemeLowercases() {
        assertEquals("router.example.ts.net", EndpointGuard.normalize("Router.Example.ts.net"))
    }

    @Test
    fun rememberNormalizesBeforeSaving() {
        assertEquals("https://router.example.ts.net",
            EndpointGuard.remember("https://router.example.ts.net/"))
    }
}
