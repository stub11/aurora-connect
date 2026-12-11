package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class ProcessDisplayTest {

    @Test
    fun unknownPercentIsDash() {
        assertEquals("—", ProcessDisplay.cpu(null))
        assertEquals("—", ProcessDisplay.cpu(Double.NaN))
        assertEquals("—", ProcessDisplay.cpu(-1.0))
    }

    @Test
    fun realZeroIsShownAsZero() {
        assertEquals("0.0%", ProcessDisplay.cpu(0.0))
    }

    @Test
    fun percentHasOneDecimal() {
        assertEquals("12.3%", ProcessDisplay.cpu(12.34))
    }

    @Test
    fun rssUsesKilobytesBelowMegabyte() {
        assertEquals("768 КБ", ProcessDisplay.rss(768L))
        assertEquals("0 КБ", ProcessDisplay.rss(0L))
    }

    @Test
    fun rssUsesMegabytesAbove() {
        assertEquals("14.9 МБ", ProcessDisplay.rss(15264L))
        assertEquals("1.0 МБ", ProcessDisplay.rss(1024L))
    }

    @Test
    fun negativeRssIsUnknown() {
        assertEquals("—", ProcessDisplay.rss(-1L))
    }

    @Test
    fun shareIsRoundedToWholePercent() {
        assertEquals("48%", ProcessDisplay.share(48.4))
        assertEquals("—", ProcessDisplay.share(null))
    }

    @Test
    fun sortLabelsSwitchForCompactLayout() {
        assertEquals("RAM", ProcessDisplay.sortLabel(ProcessSortKey.MEMORY, compact = true))
        assertEquals("Память", ProcessDisplay.sortLabel(ProcessSortKey.MEMORY, compact = false))
        assertEquals("CPU", ProcessDisplay.sortLabel(ProcessSortKey.CPU, compact = false))
        assertEquals("PID", ProcessDisplay.sortLabel(ProcessSortKey.PID, compact = true))
    }

    @Test
    fun directionLabelsAreShortWhenCompact() {
        assertEquals("↓", ProcessDisplay.directionLabel(ProcessSortDirection.DESC, compact = true))
        assertEquals("↑", ProcessDisplay.directionLabel(ProcessSortDirection.ASC, compact = true))
        assertEquals("↓ больше сверху",
            ProcessDisplay.directionLabel(ProcessSortDirection.DESC, compact = false))
    }
}
