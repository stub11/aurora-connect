package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class HistoryStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun store(retentionMs: Long = HistoryBuckets.RETENTION_MS): Pair<HistoryStore, File> {
        val file = File(folder.root, "history/telemetry.csv")
        return HistoryStore(file, retentionMs) to file
    }

    @Test
    fun appendCreatesFileAndLoadReturnsRecord() {
        val (store, file) = store()
        assertFalse(file.exists())
        val at = 1_700_000_000_000L
        store.append(HistoryRecord(atMillis = at, cpu = 10.0, ram = 50.0))
        assertTrue(file.exists())
        val loaded = store.load(at + 1_000)
        assertEquals(1, loaded.size)
        assertEquals(10.0, loaded.single().cpu ?: -1.0, 0.0001)
    }

    @Test
    fun loadOnMissingFileIsEmptyNotFailure() {
        val (store, _) = store()
        assertEquals(emptyList<HistoryRecord>(), store.load(System.currentTimeMillis()))
    }

    @Test
    fun loadSortsByTime() {
        val (store, _) = store()
        val at = 1_700_000_000_000L
        store.append(HistoryRecord(atMillis = at + 60_000, cpu = 2.0))
        store.append(HistoryRecord(atMillis = at, cpu = 1.0))
        val loaded = store.load(at + 120_000)
        assertEquals(listOf(at, at + 60_000), loaded.map { it.atMillis })
    }

    @Test
    fun loadDropsExpiredRecordsAndCompactsFile() {
        val (store, file) = store(retentionMs = 60_000L)
        val at = 1_700_000_000_000L
        store.append(HistoryRecord(atMillis = at, cpu = 1.0))
        store.append(HistoryRecord(atMillis = at + 60_000, cpu = 2.0))
        store.append(HistoryRecord(atMillis = at + 120_000, cpu = 3.0))
        val before = file.readLines().count { it.isNotBlank() }
        assertEquals(3, before)
        val loaded = store.load(at + 130_000)
        // Всё, что старше минуты хранения, отброшено — осталась последняя точка.
        assertEquals(1, loaded.size)
        assertEquals(at + 120_000, loaded.single().atMillis)
        val after = file.readLines().count { it.isNotBlank() }
        assertEquals(1, after)
    }

    @Test
    fun malformedLinesAreSkippedAndFileRewritten() {
        val (store, file) = store()
        val at = 1_700_000_000_000L
        file.parentFile.mkdirs()
        file.writeText("мусор\n" + HistoryCodec.encode(HistoryRecord(atMillis = at, cpu = 1.0)) + "\n")
        val loaded = store.load(at + 1_000)
        assertEquals(1, loaded.size)
        assertEquals(1, file.readLines().count { it.isNotBlank() })
    }

    @Test
    fun clearRemovesFile() {
        val (store, file) = store()
        store.append(HistoryRecord(atMillis = 1_700_000_000_000L, cpu = 1.0))
        assertTrue(store.exists())
        store.clear()
        assertFalse(store.exists())
        assertFalse(file.exists())
        assertEquals(emptyList<HistoryRecord>(), store.load(System.currentTimeMillis()))
    }

    @Test
    fun nothingIsWrittenUntilFirstAppend() {
        val (store, file) = store()
        store.load(System.currentTimeMillis())
        assertFalse(file.exists())
    }
}
