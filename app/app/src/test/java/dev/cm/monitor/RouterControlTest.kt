package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterControlTest {
    @Test fun acceptsRealDnsAddresses() {
        for (value in listOf("1.1.1.1", "8.8.8.8:53", "192.168.2.1:5354", "2606:4700:4700::1111")) {
            assertNull("должен приниматься: $value", RouterControl.problem(value))
            assertEquals(value, RouterControl.normalize(value))
        }
    }

    @Test fun trimsSurroundingSpaces() {
        assertEquals("1.1.1.1", RouterControl.normalize("  1.1.1.1  "))
    }

    @Test fun rejectsNamesAndGarbage() {
        for (value in listOf("", "   ", "dns.google", "1.1.1.1:0", "1.1.1.1:70000",
            "1.1.1.1 лишнее", "999.1.1.1")) {
            assertTrue("не должен приниматься: $value", RouterControl.problem(value) != null)
            assertNull(RouterControl.normalize(value))
        }
    }

    @Test fun localResolverCannotBeDeleted() {
        val local = DnsServerEntry("192.168.2.1:5354", local = true)
        val external = DnsServerEntry("1.1.1.1", local = false)
        assertTrue(RouterControl.deleteBlockedReason(local)!!.contains("локальный DNS"))
        assertNull(RouterControl.deleteBlockedReason(external))
    }

    @Test fun rebootNeedsExactPhrase() {
        assertTrue(RouterControl.rebootConfirmed("перезагрузить"))
        assertTrue(RouterControl.rebootConfirmed("  ПЕРЕЗАГРУЗИТЬ "))
        assertFalse(RouterControl.rebootConfirmed(""))
        assertFalse(RouterControl.rebootConfirmed("да"))
        assertFalse(RouterControl.rebootConfirmed("перезагрузить!"))

        val warning = RouterControl.rebootWarning("Дом")
        assertTrue(warning.contains("«Дом»"))
        assertTrue(warning.contains(RouterControl.REBOOT_PHRASE))
        assertTrue(RouterControl.rebootWarning("").contains("роутер"))
    }

    @Test fun statusLabelCoversEveryCase() {
        assertEquals("Только агент", RouterControlState(available = false).statusLabel())
        assertEquals("Ошибка", RouterControlState(error = "нет связи").statusLabel())
        assertEquals("Запрос…", RouterControlState(loading = true).statusLabel())
        assertEquals("Данные агента", RouterControlState(fetchedAt = "12:00:00").statusLabel())
        assertEquals("Нет данных", RouterControlState().statusLabel())
    }

    @Test fun transportSwitchOnlyTouchesAvailability() {
        val loaded = RouterControlState(
            servers = listOf(DnsServerEntry("1.1.1.1", false)),
            controlEnabled = true, fetchedAt = "12:00:00")
        val ssh = loaded.forTransport(agentMode = false)
        assertFalse(ssh.available)
        assertFalse(ssh.controlEnabled)
        // Загруженные данные не выдумываются и не стираются: раздел просто
        // говорит, что в режиме SSH управление недоступно.
        assertEquals("12:00:00", ssh.fetchedAt)
        assertEquals(1, ssh.servers.size)
        assertTrue(loaded.forTransport(agentMode = true).controlEnabled)
    }

    @Test fun parsesAgentResponse() {
        val body = """
            {"schema_version":1,"data":{"servers":[
              {"address":"192.168.2.1:5354","local":true},
              {"address":"1.1.1.1","local":false}],
              "doh_supported":false,"doh_enabled":false,"control_enabled":true}}
        """.trimIndent()
        val state = RouterControlParser.parse(body)
        assertEquals(2, state.servers.size)
        assertTrue(state.servers[0].local)
        assertFalse(state.servers[1].local)
        assertTrue(state.controlEnabled)
        assertFalse(state.dohSupported)
    }

    @Test fun rejectsResponseWithoutData() {
        try {
            RouterControlParser.parse("""{"error":"unauthorized"}""")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
    }

    @Test fun parsesCapabilities() {
        val body = """
            {"schema_version":1,"data":{"agent_version":"0.5.0","platform":"ndms",
             "control_level":"config",
             "capabilities":{"read":true,"dns":true,"doh":false,"reboot":false,
                             "audit":true,"logs":true,"services":false}}}
        """.trimIndent()
        val caps = AgentCapabilitiesParser.parse(body)
        assertEquals("0.5.0", caps.agentVersion)
        assertEquals("ndms", caps.platform)
        assertTrue(caps.canDns)
        assertFalse(caps.canDoh)
        assertFalse(caps.canReboot)
        assertTrue(caps.has("audit"))
        assertFalse(caps.has("unknown"))
        assertEquals("настройки (DNS)", caps.controlLevelLabel())
    }

    @Test fun readonlyCapabilitiesHideEveryControl() {
        val caps = AgentCapabilitiesParser.parse(
            """{"data":{"agent_version":"0.5.0","platform":"ndms","control_level":"readonly",
                "capabilities":{"read":true,"dns":false,"doh":false,"reboot":false}}}""")
        assertFalse(caps.canDns)
        assertFalse(caps.canDoh)
        assertFalse(caps.canReboot)
        assertEquals("только чтение", caps.controlLevelLabel())
        assertFalse(AgentCapabilities.readonly().canDns)
    }

    @Test fun fullCapabilitiesEnableReboot() {
        val caps = AgentCapabilitiesParser.parse(
            """{"data":{"agent_version":"0.5.0","platform":"ndms","control_level":"full",
                "capabilities":{"dns":true,"doh":false,"reboot":true}}}""")
        assertTrue(caps.canReboot)
        assertTrue(caps.canDns)
        assertEquals("полное управление", caps.controlLevelLabel())
    }
}
