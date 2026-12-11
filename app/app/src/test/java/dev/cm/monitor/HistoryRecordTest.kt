package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryRecordTest {

    private val minute = 60_000L

    private fun record(at: Long, cpu: Double? = null, ram: Double? = null) =
        HistoryRecord(atMillis = at, cpu = cpu, ram = ram)

    @Test
    fun codecRoundTripKeepsValues() {
        val original = HistoryRecord(
            atMillis = 1_700_000_000_000L,
            cpu = 12.5, ram = 34.25, temp = 41.0, load1 = 0.75,
            rxBps = 1_000_000.0, txBps = 250_000.0)
        val restored = HistoryCodec.decode(HistoryCodec.encode(original))
        assertEquals(original, restored)
    }

    @Test
    fun codecKeepsNullsAsEmptyFields() {
        val line = HistoryCodec.encode(HistoryRecord(atMillis = 5L))
        assertEquals("5,,,,,,", line)
        val restored = HistoryCodec.decode(line)
        assertEquals(5L, restored?.atMillis)
        assertNull(restored?.cpu)
        assertNull(restored?.temp)
    }

    @Test
    fun codecRejectsBrokenLines() {
        assertNull(HistoryCodec.decode(""))
        assertNull(HistoryCodec.decode("не число,1,2,3,4,5,6"))
        assertNull(HistoryCodec.decode("10,1,2"))
        assertNull(HistoryCodec.decode("0,1,2,3,4,5,6"))
    }

    @Test
    fun firstRecordStartsHistory() {
        val list = HistoryBuckets.add(emptyList(), record(0, cpu = 5.0))
        assertEquals(1, list.size)
        assertEquals(5.0, list.single().cpu ?: -1.0, 0.0001)
    }

    @Test
    fun sameMinuteKeepsMaximumPerField() {
        val start = 10 * minute
        var list = HistoryBuckets.add(emptyList(), record(start, cpu = 10.0, ram = 40.0))
        list = HistoryBuckets.add(list, record(start + 20_000, cpu = 30.0, ram = 20.0))
        assertEquals(1, list.size)
        // Пик важнее среднего: история не должна скрывать всплеск.
        assertEquals(30.0, list.single().cpu ?: -1.0, 0.0001)
        assertEquals(40.0, list.single().ram ?: -1.0, 0.0001)
        assertEquals(start + 20_000, list.single().atMillis)
    }

    @Test
    fun nullDoesNotOverwriteMeasuredValue() {
        val start = 5 * minute
        var list = HistoryBuckets.add(emptyList(), record(start, cpu = 7.0))
        list = HistoryBuckets.add(list, record(start + 1_000, cpu = null))
        assertEquals(7.0, list.single().cpu ?: -1.0, 0.0001)
    }

    @Test
    fun nextMinuteAppendsPoint() {
        var list = HistoryBuckets.add(emptyList(), record(0, cpu = 1.0))
        list = HistoryBuckets.add(list, record(minute + 1, cpu = 2.0))
        assertEquals(2, list.size)
    }

    @Test
    fun recordsOlderThanRetentionAreDropped() {
        val old = 1_000L
        val start = listOf(record(old, cpu = 1.0), record(old + minute, cpu = 2.0))
        val later = old + HistoryBuckets.RETENTION_MS + minute
        val list = HistoryBuckets.add(start, record(later, cpu = 3.0))
        assertTrue(list.none { it.atMillis <= old })
        assertEquals(later, list.last().atMillis)
    }

    @Test
    fun clockGoingBackwardsDoesNotWriteIntoThePast() {
        val start = listOf(record(10 * minute, cpu = 5.0))
        val list = HistoryBuckets.add(start, record(2 * minute, cpu = 9.0))
        assertEquals(1, list.size)
        assertEquals(5.0, list.single().cpu ?: -1.0, 0.0001)
    }

    @Test
    fun windowKeepsOnlyRequestedPeriod() {
        val now = 100 * minute
        val records = listOf(
            record(now - 90 * minute, cpu = 1.0),
            record(now - 30 * minute, cpu = 2.0),
            record(now - 5 * minute, cpu = 3.0)
        )
        // За час попадают точки за последние 30 и 5 минут, запись 90-минутной
        // давности — уже нет.
        assertEquals(2, HistoryBuckets.window(records, HistoryWindow.HOUR, now).size)
        assertEquals(3, HistoryBuckets.window(records, HistoryWindow.SIX_HOURS, now).size)
        assertEquals(3, HistoryBuckets.window(records, HistoryWindow.DAY, now).size)
    }

    @Test
    fun windowExcludesFutureRecords() {
        val now = 10 * minute
        val records = listOf(record(now + minute, cpu = 1.0), record(now, cpu = 2.0))
        assertEquals(1, HistoryBuckets.window(records, HistoryWindow.HOUR, now).size)
    }

    @Test
    fun windowsCoverOneSixAndTwentyFourHours() {
        assertEquals(3_600_000L, HistoryWindow.HOUR.millis)
        assertEquals(21_600_000L, HistoryWindow.SIX_HOURS.millis)
        assertEquals(86_400_000L, HistoryWindow.DAY.millis)
        assertEquals(3, HistoryWindow.values().size)
    }
}
