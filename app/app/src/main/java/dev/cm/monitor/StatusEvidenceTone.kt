package dev.cm.monitor

/** Absence of a poll is not evidence of a failed connection. */
internal enum class StatusEvidenceTone {
    HEALTHY, FAILURE, UNKNOWN;

    companion object {
        fun fromConnection(hasFreshSnapshot: Boolean, failures: Int): StatusEvidenceTone =
            when {
                hasFreshSnapshot -> HEALTHY
                failures > 0 -> FAILURE
                else -> UNKNOWN
            }
    }
}
