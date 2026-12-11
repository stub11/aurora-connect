package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceDetailTest {

    private val body = """
        {"schema_version":1,"sampled_at":"2026-12-08T14:00:00Z",
         "meta":{"cpu_total_ticks":987654},
         "data":{"name":"d2k","script":"/opt/etc/init.d/S99d2k","enabled":true,
                 "running":true,"pids":[24521,24522],"main_pid":24521,
                 "rss_kb":15264,"cpu_ticks":201069,"uptime_seconds":5400,
                 "log_path":"/opt/var/log/d2k.log",
                 "log_tail":["started","listening on 5353"]}}
    """.trimIndent()

    @Test
    fun parsesEveryField() {
        val detail = ServiceDetailParser.parse(body)
        assertEquals("d2k", detail.name)
        assertEquals("/opt/etc/init.d/S99d2k", detail.script)
        assertTrue(detail.enabled)
        assertTrue(detail.running)
        assertEquals(listOf(24521, 24522), detail.pids)
        assertEquals(24521, detail.mainPid)
        assertEquals(15264L, detail.rssKb)
        assertEquals(201069L, detail.cpuTicks)
        assertEquals(5400L, detail.uptimeSeconds)
        assertEquals("/opt/var/log/d2k.log", detail.logPath)
        assertEquals(listOf("started", "listening on 5353"), detail.logTail)
        assertEquals(987654L, detail.totalCpuTicks)
    }

    @Test
    fun stoppedServiceHasNoPid() {
        val stopped = """
            {"data":{"name":"doqd","enabled":false,"running":false,"pids":[],
                     "main_pid":0,"rss_kb":0,"cpu_ticks":0,"uptime_seconds":0,
                     "log_path":"","log_tail":[]}}
        """.trimIndent()
        val detail = ServiceDetailParser.parse(stopped)
        assertNull(detail.mainPid)
        assertNull(detail.logPath)
        assertTrue(detail.logTail.isEmpty())
        assertTrue(!detail.running)
    }

    @Test
    fun missingMetaMeansUnknownCpu() {
        val noMeta = """{"data":{"name":"d2k","running":true,"pids":[1],"main_pid":1}}"""
        assertNull(ServiceDetailParser.parse(noMeta).totalCpuTicks)
    }

    @Test
    fun missingRssIsUnknownNotZeroKilobytes() {
        val noRss = """{"data":{"name":"d2k","running":true,"pids":[1],"main_pid":1}}"""
        val detail = ServiceDetailParser.parse(noRss)
        assertNull(detail.rssKb)
        assertEquals("—", ServiceDetailDisplay.memory(detail.rssKb))
    }

    @Test
    fun realZeroRssStaysZeroKilobytes() {
        val zero =
            """{"data":{"name":"d2k","running":true,"pids":[1],"main_pid":1,"rss_kb":0}}"""
        val detail = ServiceDetailParser.parse(zero)
        assertEquals(0L, detail.rssKb)
        assertEquals("0 КБ", ServiceDetailDisplay.memory(detail.rssKb))
    }

    @Test
    fun rejectsNonJson() {
        try {
            ServiceDetailParser.parse("<html>502</html>")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
    }

    @Test
    fun rejectsResponseWithoutData() {
        try {
            ServiceDetailParser.parse("""{"error":"служба не найдена"}""")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
    }

    @Test
    fun serviceCpuComesFromTwoSamples() {
        val before = ServiceDetailParser.parse(body)
        val afterBody = body
            .replace("\"cpu_ticks\":201069", "\"cpu_ticks\":201269")
            .replace("\"cpu_total_ticks\":987654", "\"cpu_total_ticks\":988654")
        val after = ServiceDetailParser.parse(afterBody)
        val percent = ProcessCpu.percent(before.cpuTicks, after.cpuTicks,
            before.totalCpuTicks, after.totalCpuTicks)
        // 200 тиков из 1000 = 20 %.
        assertEquals(20.0, percent ?: -1.0, 0.0001)
    }

    @Test
    fun displayFormatsStateAndAutostart() {
        assertEquals("Работает", ServiceDetailDisplay.state(true))
        assertEquals("Не найден", ServiceDetailDisplay.state(false))
        assertEquals("Включён", ServiceDetailDisplay.autostart(true))
        assertEquals("Выключен", ServiceDetailDisplay.autostart(false))
    }

    @Test
    fun displayFormatsPidsAndUptime() {
        assertEquals("—", ServiceDetailDisplay.pids(emptyList()))
        assertEquals("24521, 24522", ServiceDetailDisplay.pids(listOf(24521, 24522)))
        assertEquals("—", ServiceDetailDisplay.uptime(0))
        assertEquals("—", ServiceDetailDisplay.pidLabel(null, 0))
        assertEquals("PID 24521", ServiceDetailDisplay.pidLabel(24521, 1))
        assertEquals("PID 24521 · всего 3", ServiceDetailDisplay.pidLabel(24521, 3))
    }

    @Test
    fun logSummaryDistinguishesMissingLog() {
        assertEquals("Лог не найден", ServiceDetailDisplay.logSummary(0))
        assertEquals("Последние строки: 4", ServiceDetailDisplay.logSummary(4))
    }

    @Test
    fun stateStartsUnloadedAndSaysSo() {
        val state = ServiceDetailState()
        assertEquals("Нет данных", state.statusLabel())
        assertEquals("D2K", state.target.label)
        assertTrue(state.available)
    }

    @Test
    fun stateStatusCoversEveryCase() {
        assertEquals("Запрос…", ServiceDetailState(loading = true).statusLabel())
        assertEquals("Ошибка", ServiceDetailState(error = "нет связи").statusLabel())
        assertEquals("Только агент", ServiceDetailState(available = false).statusLabel())
        val loaded = ServiceDetailState(
            detail = ServiceDetailParser.parse(body))
        assertEquals("Данные агента", loaded.statusLabel())
    }

    @Test
    fun selectingAnotherServiceResetsMeasurement() {
        val loaded = ServiceDetailState(
            detail = ServiceDetailParser.parse(body),
            cpuPercent = 12.0,
            fetchedAt = "14:00:00"
        )
        val switched = loaded.selectTarget(ServiceTargets.byKey("doq"))
        assertEquals("doq", switched.target.key)
        assertNull(switched.detail)
        assertNull(switched.cpuPercent)
        assertNull(switched.fetchedAt)
    }

    @Test
    fun selectingSameServiceKeepsMeasurement() {
        val loaded = ServiceDetailState(
            detail = ServiceDetailParser.parse(body), cpuPercent = 12.0)
        val same = loaded.selectTarget(ServiceTargets.byKey("d2k"))
        assertEquals(12.0, same.cpuPercent ?: -1.0, 0.0001)
    }

    @Test
    fun unknownServiceKeyFallsBackToFirstTarget() {
        assertEquals("d2k", ServiceTargets.byKey("нет-такой").key)
    }

    @Test
    fun transportSwitchOnlyTouchesAvailability() {
        val state = ServiceDetailState()
        assertTrue(!state.forTransport(agentMode = false).available)
        assertTrue(state.forTransport(agentMode = true).available)
    }
}
