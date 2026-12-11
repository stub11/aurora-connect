package dev.cm.monitor

/** Read-only disclosure. SSH sampling does not constitute an operation log. */
internal object ServiceJournalSummary {
    fun pollCaption(lastSampleTime: String?, fresh: Boolean): String =
        if (fresh && !lastSampleTime.isNullOrBlank())
            "Последний SSH-опрос: $lastSampleTime"
        else "Последний SSH-опрос: нет актуальных данных"
}
