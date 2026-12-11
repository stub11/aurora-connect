package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentDeepLinkTest {

    private val token = "AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcd"
    private val url = "https://router.example.ts.net"

    private fun link(url: String = this.url, token: String = this.token, name: String? = null) =
        AgentDeepLink.build(url, token, name)

    @Test
    fun parsesOwnLink() {
        val result = AgentDeepLink.parse(link())
        assertTrue(result is DeepLinkResult.Ready)
        val target = (result as DeepLinkResult.Ready).target
        assertEquals(url, target.url)
        assertEquals(token, target.token)
    }

    @Test
    fun roundTripKeepsValues() {
        val built = link(name = "Домашний роутер")
        val target = (AgentDeepLink.parse(built) as DeepLinkResult.Ready).target
        assertEquals("Домашний роутер", target.name)
        assertEquals(url, target.url)
        assertEquals(token, target.token)
    }

    @Test
    fun plainLaunchIsNotOurs() {
        assertEquals(DeepLinkResult.NotOurs, AgentDeepLink.parse(null))
        assertEquals(DeepLinkResult.NotOurs, AgentDeepLink.parse(""))
        assertEquals(DeepLinkResult.NotOurs, AgentDeepLink.parse("https://example.com"))
    }

    @Test
    fun wrongHostIsRejected() {
        val result = AgentDeepLink.parse("cm-aurora://other?url=$url&token=$token")
        assertEquals(DeepLinkResult.Invalid("Ссылка не для подключения к агенту"), result)
    }

    @Test
    fun missingAddressIsRejected() {
        val result = AgentDeepLink.parse("cm-aurora://connect?token=$token")
        assertTrue(result is DeepLinkResult.Invalid)
        assertEquals("В ссылке нет адреса агента", (result as DeepLinkResult.Invalid).reason)
    }

    @Test
    fun openHttpCannotBeSmuggledThroughLink() {
        // Ссылка проверяется теми же правилами, что и ручной ввод.
        val result = AgentDeepLink.parse(link(url = "http://example.com"))
        assertTrue(result is DeepLinkResult.Invalid)
        assertEquals(
            "Агент доступен только по https:// — открытый http приложение не разрешает",
            (result as DeepLinkResult.Invalid).reason)
    }

    @Test
    fun shortTokenIsRejected() {
        val result = AgentDeepLink.parse(link(token = "короткий"))
        assertTrue(result is DeepLinkResult.Invalid)
        assertTrue((result as DeepLinkResult.Invalid).reason.contains("от 24 до 200"))
    }

    @Test
    fun missingTokenIsRejected() {
        val result = AgentDeepLink.parse("cm-aurora://connect?url=$url")
        assertEquals("В ссылке нет токена агента", (result as DeepLinkResult.Invalid).reason)
    }

    @Test
    fun urlEncodedValuesAreDecoded() {
        val encoded = "cm-aurora://connect?url=https%3A%2F%2Fexample.com&token=$token"
        val target = (AgentDeepLink.parse(encoded) as DeepLinkResult.Ready).target
        assertEquals("https://example.com", target.url)
    }

    @Test
    fun nameIsTrimmedToSixtyCharacters() {
        val long = "р".repeat(200)
        val target = (AgentDeepLink.parse(link(name = long)) as DeepLinkResult.Ready).target
        assertEquals(60, target.name?.length ?: 0)
    }

    @Test
    fun brokenUriIsNotOurs() {
        assertEquals(DeepLinkResult.NotOurs, AgentDeepLink.parse("cm-aurora://"))
    }

    @Test
    fun builtLinkStartsWithScheme() {
        assertTrue(link().startsWith("cm-aurora://connect?"))
    }
}
