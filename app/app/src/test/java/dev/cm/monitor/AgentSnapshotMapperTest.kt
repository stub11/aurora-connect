package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AgentSnapshotMapperTest {

    private val sample = """
        {"schema_version":1,"sampled_at":"2026-12-08T12:33:58Z","data":{
         "uptime_seconds":37965.41,"mem_total_kb":497680,"mem_available_kb":221716,
         "temp_c":62.224,"load":"0.46 0.43 0.48","cpu_total_ticks":7554634,"cpu_idle_ticks":6265427,
         "net_rx_bytes":12882684383,"net_tx_bytes":10022343001,"storage_total_kb":14788360,
         "storage_available_kb":13681448,"wan_interface":"eth2.4","wan_rx_bytes":3977646785,
         "wan_tx_bytes":849243037,"services":[
          {"name":"d2k","script":"/opt/etc/init.d/S99d2k","enabled":true,"running":true,"pids":[23933,24521]},
          {"name":"doqd","script":"/opt/etc/init.d/S56doqd","enabled":true,"running":false,"pids":[]}]}}
    """.trimIndent()

    @Test
    fun parsesFullSnapshot() {
        val snapshot = AgentSnapshotMapper.parse(sample)
        assertEquals(37965.41, snapshot.uptimeSeconds, 0.01)
        assertEquals(497680L, snapshot.memoryTotalKb)
        assertEquals(221716L, snapshot.memoryAvailableKb)
        assertEquals(62.224, snapshot.temperatureC!!, 0.01)
        assertEquals("0.46 0.43 0.48", snapshot.loadAverage)
        assertEquals(7554634L, snapshot.cpuTotalTicks)
        assertEquals(6265427L, snapshot.cpuIdleTicks)
        assertTrue(snapshot.d2kRunning)
        assertFalse(snapshot.doqRunning)
        assertEquals(23933, snapshot.d2kPid)
        assertEquals("eth2.4", snapshot.wanInterface)
        assertEquals(14788360L, snapshot.storageTotalKb)
    }

    @Test
    fun rejectsResponseWithoutData() {
        try {
            AgentSnapshotMapper.parse("""{"schema_version":1}""")
            fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
    }

    @Test
    fun rejectsNonJson() {
        try {
            AgentSnapshotMapper.parse("<html>502</html>")
            fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
    }

    @Test
    fun rejectsBrokenCpuTicks() {
        val broken = sample.replace("\"cpu_total_ticks\":7554634", "\"cpu_total_ticks\":0")
        try {
            AgentSnapshotMapper.parse(broken)
            fail("ожидали RouterTelemetryException")
        } catch (_: RouterTelemetryException) {
        }
    }

    @Test
    fun toleratesMissingOptionalFields() {
        val minimal = """
            {"schema_version":1,"data":{"uptime_seconds":10.0,"mem_total_kb":1000,
             "mem_available_kb":500,"cpu_total_ticks":100,"cpu_idle_ticks":50}}
        """.trimIndent()
        val snapshot = AgentSnapshotMapper.parse(minimal)
        assertEquals(null, snapshot.temperatureC)
        assertEquals("", snapshot.loadAverage)
        assertFalse(snapshot.d2kRunning)
        assertEquals(null, snapshot.d2kPid)
    }

    @Test
    fun missingMemAvailableIsNotReportedAsKnown() {
        // Без поля занятую память посчитать нельзя: «100 %» было бы выдумкой.
        val minimal = """
            {"schema_version":1,"data":{"uptime_seconds":10.0,"mem_total_kb":1000,
             "cpu_total_ticks":100,"cpu_idle_ticks":50}}
        """.trimIndent()
        val snapshot = AgentSnapshotMapper.parse(minimal)
        assertFalse(snapshot.memoryAvailableKnown)
        assertEquals(0L, snapshot.memoryAvailableKb)
    }

    @Test
    fun missingWanCountersStayUnknownInsteadOfZeroBytes() {
        val minimal = """
            {"schema_version":1,"data":{"uptime_seconds":10.0,"mem_total_kb":1000,
             "mem_available_kb":500,"cpu_total_ticks":100,"cpu_idle_ticks":50}}
        """.trimIndent()
        val snapshot = AgentSnapshotMapper.parse(minimal)
        assertEquals(null, snapshot.wanRxBytes)
        assertEquals(null, snapshot.wanTxBytes)
        assertEquals(null, snapshot.wanInterface)
    }

    @Test
    fun realZeroWanCounterIsKeptAsZero() {
        val zero = sample
            .replace("\"wan_rx_bytes\":3977646785", "\"wan_rx_bytes\":0")
            .replace("\"wan_tx_bytes\":849243037", "\"wan_tx_bytes\":0")
        val snapshot = AgentSnapshotMapper.parse(zero)
        assertEquals(0L, snapshot.wanRxBytes)
        assertEquals(0L, snapshot.wanTxBytes)
    }

    @Test
    fun storageWithoutFreeSpaceIsNotCountedAsFull() {
        val noFree = sample.replace("\"storage_available_kb\":13681448,", "")
        val snapshot = AgentSnapshotMapper.parse(noFree)
        assertEquals(14788360L, snapshot.storageTotalKb)
        assertFalse(snapshot.storageAvailableKnown)
    }
}
