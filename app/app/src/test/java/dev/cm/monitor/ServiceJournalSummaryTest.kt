package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceJournalSummaryTest {
    @Test fun recentSshPollShowsActualTimestampOnly() {
        assertEquals("Последний SSH-опрос: 12:34",
            ServiceJournalSummary.pollCaption("12:34", true))
    }

    @Test fun missingSampleIsNeverPresentedAsSuccessfulOperation() {
        assertEquals("Последний SSH-опрос: нет актуальных данных",
            ServiceJournalSummary.pollCaption(null, true))
    }

    @Test fun staleSampleTimeIsNotAdvertisedAsFresh() {
        assertEquals("Последний SSH-опрос: нет актуальных данных",
            ServiceJournalSummary.pollCaption("12:34", false))
    }
}
