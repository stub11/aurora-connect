package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessListTest {

    private val body = """
        {"schema_version":1,"data":[
         {"pid":24521,"name":"d2kc","cpu_ticks":201069,"rss_kb":15264},
         {"pid":420,"name":"ndm","cpu_ticks":124869,"rss_kb":37772},
         {"pid":1032,"name":"doqd","cpu_ticks":2891,"rss_kb":11640}]}
    """.trimIndent()

    private val bodyWithMeta = """
        {"schema_version":1,"meta":{"cpu_total_ticks":98765432},"data":[
         {"pid":24521,"name":"d2kc","cpu_ticks":201069,"rss_kb":15264}]}
    """.trimIndent()

    @Test
    fun parsesEntries() {
        val list = ProcessList.parse(body)
        assertEquals(3, list.size)
        assertEquals("d2kc", list[0].name)
        assertEquals(201069L, list[0].cpuTicks)
    }

    @Test
    fun sortsByCpuDescending() {
        val list = ProcessList.sort(ProcessList.parse(body), ProcessSortKey.CPU, ProcessSortDirection.DESC)
        assertEquals(listOf("d2kc", "ndm", "doqd"), list.map { it.name })
    }

    @Test
    fun sortsByCpuAscending() {
        val list = ProcessList.sort(ProcessList.parse(body), ProcessSortKey.CPU, ProcessSortDirection.ASC)
        assertEquals(listOf("doqd", "ndm", "d2kc"), list.map { it.name })
    }

    @Test
    fun sortsByMemoryDescending() {
        val list = ProcessList.sort(ProcessList.parse(body), ProcessSortKey.MEMORY, ProcessSortDirection.DESC)
        assertEquals("ndm", list.first().name)
    }

    @Test
    fun sortsByPidDescending() {
        val list = ProcessList.sort(ProcessList.parse(body), ProcessSortKey.PID, ProcessSortDirection.DESC)
        assertEquals(listOf(24521, 1032, 420), list.map { it.pid })
    }

    @Test
    fun sortsByNameAscending() {
        val list = ProcessList.sort(ProcessList.parse(body), ProcessSortKey.NAME, ProcessSortDirection.ASC)
        assertEquals(listOf("d2kc", "doqd", "ndm"), list.map { it.name })
    }

    @Test
    fun skipsBrokenEntries() {
        val broken = """{"data":[{"pid":0,"name":"x"},{"pid":5,"name":""},{"pid":7,"name":"ok"}]}"""
        val list = ProcessList.parse(broken)
        assertEquals(1, list.size)
        assertEquals(7, list.single().pid)
    }

    @Test
    fun rejectsNonJson() {
        try {
            ProcessList.parse("<html>502</html>")
            org.junit.Assert.fail("ожидали AgentApiException")
        } catch (_: AgentApiException) {
        }
    }

    @Test
    fun readsTotalTicksFromMeta() {
        val sample = ProcessList.parseSample(bodyWithMeta)
        assertEquals(98765432L, sample.totalCpuTicks)
        assertEquals(1, sample.entries.size)
    }

    @Test
    fun missingMetaMeansUnknownTotal() {
        // Старый агент не присылает meta: процент CPU посчитать нельзя, и это
        // должно быть видно как «неизвестно», а не как ноль.
        assertEquals(null, ProcessList.parseSample(body).totalCpuTicks)
    }

    @Test
    fun clampsNegativeCountersToZero() {
        val odd = """{"data":[{"pid":9,"name":"x","cpu_ticks":-5,"rss_kb":-7}]}"""
        val entry = ProcessList.parse(odd).single()
        assertEquals(0L, entry.cpuTicks)
        assertEquals(0L, entry.rssKb)
    }

    @Test
    fun sortingKeepsEveryEntry() {
        val sorted = ProcessList.sort(ProcessList.parse(body), ProcessSortKey.MEMORY,
            ProcessSortDirection.ASC)
        assertTrue(sorted.size == 3)
    }
}
