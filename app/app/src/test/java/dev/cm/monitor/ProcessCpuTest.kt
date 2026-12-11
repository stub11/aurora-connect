package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessCpuTest {

    private fun entry(pid: Int, name: String, ticks: Long, rssKb: Long = 0L) =
        ProcessEntry(pid = pid, name = name, cpuTicks = ticks, rssKb = rssKb)

    private fun sample(total: Long?, vararg entries: ProcessEntry) =
        ProcessSample(entries.toList(), total)

    @Test
    fun firstSampleGivesNoPercents() {
        val current = sample(1000L, entry(1, "a", 100L))
        assertTrue(ProcessCpu.percents(null, current).isEmpty())
    }

    @Test
    fun percentIsShareOfTotalDelta() {
        val before = sample(1000L, entry(1, "a", 100L), entry(2, "b", 50L))
        val after = sample(2000L, entry(1, "a", 400L), entry(2, "b", 100L))
        val percents = ProcessCpu.percents(before, after)
        // a: 300 из 1000 тиков = 30 %, b: 50 из 1000 = 5 %.
        assertEquals(30.0, percents.getValue(1), 0.0001)
        assertEquals(5.0, percents.getValue(2), 0.0001)
    }

    @Test
    fun missingTotalMeansUnknown() {
        val before = sample(null, entry(1, "a", 100L))
        val after = sample(null, entry(1, "a", 200L))
        assertTrue(ProcessCpu.percents(before, after).isEmpty())
    }

    @Test
    fun stalledCounterGivesNoDivision() {
        val before = sample(500L, entry(1, "a", 100L))
        val after = sample(500L, entry(1, "a", 150L))
        assertTrue(ProcessCpu.percents(before, after).isEmpty())
    }

    @Test
    fun newProcessHasNoPercent() {
        val before = sample(1000L, entry(1, "a", 100L))
        val after = sample(2000L, entry(1, "a", 200L), entry(7, "new", 900L))
        val percents = ProcessCpu.percents(before, after)
        assertTrue(percents.containsKey(1))
        assertTrue(!percents.containsKey(7))
    }

    @Test
    fun vanishedProcessIsNotReported() {
        val before = sample(1000L, entry(1, "a", 100L), entry(2, "gone", 10L))
        val after = sample(2000L, entry(1, "a", 200L))
        assertEquals(setOf(1), ProcessCpu.percents(before, after).keys)
    }

    @Test
    fun restartedPidIsZeroNotNegative() {
        val before = sample(1000L, entry(1, "a", 500L))
        val after = sample(2000L, entry(1, "a", 20L))
        assertEquals(0.0, ProcessCpu.percents(before, after).getValue(1), 0.0001)
    }

    @Test
    fun percentNeverExceedsHundred() {
        val before = sample(1000L, entry(1, "a", 0L))
        // Невозможный, но возможный при гонке случай: прирост процесса больше
        // общего. Экран не должен показать 900 %.
        val after = sample(1100L, entry(1, "a", 900L))
        assertEquals(100.0, ProcessCpu.percents(before, after).getValue(1), 0.0001)
    }

    @Test
    fun aggregatesSumGroupByPrefix() {
        val entries = listOf(
            entry(10, "d2kc", 0L, 15264L),
            entry(11, "d2k-worker", 0L, 4096L),
            entry(12, "ndm", 0L, 37772L)
        )
        val percents = mapOf(10 to 4.0, 11 to 1.5, 12 to 9.0)
        val group = ProcessAggregates.byPrefix(entries, percents, "d2k")
        assertEquals(2, group.count)
        assertEquals(19360L, group.rssKb)
        assertEquals(5.5, group.cpuPercent ?: -1.0, 0.0001)
    }

    @Test
    fun groupPercentUnknownWhenAnyMemberUnmeasured() {
        val entries = listOf(entry(10, "doqd", 0L), entry(11, "doq-helper", 0L))
        val group = ProcessAggregates.byPrefix(entries, mapOf(10 to 2.0), "doq")
        assertNull(group.cpuPercent)
    }

    @Test
    fun emptyGroupIsReportedAsEmpty() {
        val group = ProcessAggregates.byPrefix(emptyList(), emptyMap(), "d2k")
        assertEquals(0, group.count)
        assertEquals(0L, group.rssKb)
        assertNull(group.cpuPercent)
    }

    @Test
    fun memoryShareNeedsTotal() {
        assertEquals(50.0, ProcessAggregates.memorySharePercent(50_000L, 100_000L) ?: -1.0, 0.0001)
        assertNull(ProcessAggregates.memorySharePercent(50_000L, 0L))
    }

    @Test
    fun totalRssSumsEveryEntry() {
        val entries = listOf(entry(1, "a", 0L, 100L), entry(2, "b", 0L, 250L))
        assertEquals(350L, ProcessAggregates.totalRssKb(entries))
    }
}
