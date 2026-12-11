package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageDisplayTest {
    private val mb = 1024L

    @Test fun unknownFreeSpaceIsNeverReportedAsFull() {
        assertEquals("Нет данных", StorageDisplay.usage(16_384L * mb, 0L, known = false))
        assertEquals("Нет данных", StorageDisplay.usedPercent(16_384L * mb, 0L, known = false))
        assertEquals("Нет данных", StorageDisplay.usage(0L, 0L, known = true))
    }

    @Test fun knownValuesShowUsedAndTotal() {
        assertEquals("4.0 / 16.0 ГБ", StorageDisplay.usage(16_384L * mb, 12_288L * mb, true))
        assertEquals("25.0%", StorageDisplay.usedPercent(16_384L * mb, 12_288L * mb, true))
    }

    @Test fun reallyFullStorageShowsZeroFree() {
        assertEquals("16.0 / 16.0 ГБ", StorageDisplay.usage(16_384L * mb, 0L, known = true))
        assertEquals("100.0%", StorageDisplay.usedPercent(16_384L * mb, 0L, known = true))
    }

    @Test fun smallVolumesStayInKilobytes() {
        assertEquals("0 / 512 КБ", StorageDisplay.usage(512L, 512L, known = true))
    }

    @Test fun sizeUsesReadableUnits() {
        assertEquals("0 КБ", StorageDisplay.size(0L))
        assertEquals("512 КБ", StorageDisplay.size(512L))
        assertEquals("1.5 МБ", StorageDisplay.size(1536L))
        assertEquals("2.0 ГБ", StorageDisplay.size(2L * 1024L * 1024L))
    }
}
