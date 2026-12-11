package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkInfoTest {

    private val networkBody = """
        {"schema_version":1,"data":{
          "interfaces":[
            {"name":"lo","up":true,"loopback":true,"mac":"00:00:00:00:00:00",
             "addresses":["127.0.0.1/8"]},
            {"name":"eth2.4","up":true,"loopback":false,"mac":"aa:bb:cc:dd:ee:ff",
             "addresses":["10.2.0.1/24"]},
            {"name":"br0","up":true,"loopback":false,"mac":"11:22:33:44:55:66",
             "addresses":["192.168.2.1/24"]},
            {"name":"wlan0","up":false,"loopback":false,"mac":"","addresses":[]}
          ],
          "default_gateway":"10.2.0.1",
          "default_interface":"eth2.4"}}
    """.trimIndent()

    private val clientsBody = """
        {"schema_version":1,"data":[
         {"ip":"192.168.2.10","mac":"aa:bb:cc:dd:ee:01","device":"br0","flags":"0x2",
          "name":"phone"},
         {"ip":"192.168.2.11","mac":"aa:bb:cc:dd:ee:02","device":"br0","flags":"0x2"},
         {"ip":"","mac":"","device":"","flags":""}]}
    """.trimIndent()

    @Test
    fun parsesInterfacesAndRoute() {
        val info = NetworkInfoParser.parse(networkBody)
        assertEquals(4, info.interfaces.size)
        assertEquals("eth2.4", info.defaultInterface)
        assertEquals("10.2.0.1", info.defaultGateway)
        assertEquals(listOf("192.168.2.1/24"), info.interfaces.first { it.name == "br0" }.addresses)
        assertTrue(info.interfaces.first { it.name == "lo" }.loopback)
        assertFalse(info.interfaces.first { it.name == "wlan0" }.up)
    }

    @Test
    fun wanShowsInterfaceAndGateway() {
        assertEquals("eth2.4 · шлюз 10.2.0.1",
            NetworkDisplay.wan(NetworkInfoParser.parse(networkBody)))
    }

    @Test
    fun wanWithoutRouteIsHonest() {
        val info = NetworkInfo(emptyList(), null, null)
        assertEquals("Не определён", NetworkDisplay.wan(info))
        assertEquals("Нет данных", NetworkDisplay.wan(null))
    }

    @Test
    fun lanIsTheHomeInterfaceNotTheWan() {
        val lan = NetworkDisplay.lan(NetworkInfoParser.parse(networkBody))
        assertTrue(lan.startsWith("br0"))
        assertTrue(lan.contains("192.168.2.1"))
        assertFalse(lan.contains("10.2.0.1"))
    }

    @Test
    fun lanIgnoresLoopback() {
        val onlyLoopback = NetworkInfo(
            interfaces = listOf(
                RouterInterface("lo", up = true, loopback = true, addresses = listOf("127.0.0.1/8"))),
            defaultGateway = null,
            defaultInterface = null
        )
        assertEquals("Не определён", NetworkDisplay.lan(onlyLoopback))
    }

    @Test
    fun parsesClientsWithAndWithoutNames() {
        val clients = NetworkClientsParser.parse(clientsBody)
        assertEquals(2, clients.size)
        assertEquals("phone", clients[0].name)
        assertEquals(null, clients[1].name)
        assertEquals("192.168.2.11", clients[1].ip)
    }

    @Test
    fun clientWithoutNameIsLabelledHonestly() {
        val clients = NetworkClientsParser.parse(clientsBody)
        assertEquals("phone", NetworkDisplay.clientName(clients[0]))
        assertEquals("Имя неизвестно", NetworkDisplay.clientName(clients[1]))
    }

    @Test
    fun clientCountIsExplicit() {
        assertEquals("Клиентов не найдено", NetworkDisplay.clientCount(emptyList()))
        assertEquals("Устройств: 2", NetworkDisplay.clientCount(
            NetworkClientsParser.parse(clientsBody)))
    }

    @Test
    fun clientOnlineDependsOnInterface() {
        val clients = NetworkClientsParser.parse(clientsBody)
        assertTrue(clients[0].online)
    }

    @Test
    fun summaryCountsActiveInterfaces() {
        assertEquals("Интерфейсов: 4 · активных: 2",
            NetworkDisplay.summary(NetworkInfoParser.parse(networkBody)))
    }

    @Test
    fun parsersRejectNonJson() {
        try {
            NetworkInfoParser.parse("<html>502</html>")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
        try {
            NetworkClientsParser.parse("<html>502</html>")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
    }

    @Test
    fun clientsAreReadFromTheEnvelope() {
        // Агент отдаёт конверт {schema_version, data}: список на верхнем уровне
        // означал бы другой формат и ломал экран.
        val clients = NetworkClientsParser.parse(clientsBody)
        assertEquals(2, clients.size)
        assertEquals("phone", clients.first().name)
    }

    @Test
    fun clientsWithoutDataFieldAreEmpty() {
        assertEquals(emptyList<NetworkClient>(),
            NetworkClientsParser.parse("""{"schema_version":1}"""))
    }

    @Test
    fun networkStateStartsUnloaded() {
        val state = NetworkScreenState()
        assertEquals("Нет данных", state.statusLabel())
        assertFalse(state.hasData)
        assertTrue(state.available)
    }

    @Test
    fun networkStateStatusCoversEveryCase() {
        assertEquals("Запрос…", NetworkScreenState(loading = true).statusLabel())
        assertEquals("Ошибка", NetworkScreenState(error = "нет связи").statusLabel())
        assertEquals("Только агент", NetworkScreenState(available = false).statusLabel())
        assertEquals("Данные агента",
            NetworkScreenState(info = NetworkInfoParser.parse(networkBody)).statusLabel())
    }

    @Test
    fun transportSwitchOnlyTouchesAvailability() {
        val state = NetworkScreenState(info = NetworkInfoParser.parse(networkBody))
        assertFalse(state.forTransport(agentMode = false).available)
        assertTrue(state.forTransport(agentMode = false).hasData)
    }
}
