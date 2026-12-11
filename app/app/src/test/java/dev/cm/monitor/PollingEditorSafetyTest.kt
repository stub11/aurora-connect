package dev.cm.monitor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PollingEditorSafetyTest {
    @Test fun neverPollWhileConnectionEditorIsOpen() {
        assertFalse(PollingPolicy.canAutoPoll(true, true, true, false, true))
    }
    @Test fun resumeAfterReturningToOverview() {
        assertTrue(PollingPolicy.canAutoPoll(true, true, true, false, false))
    }
    @Test fun idleAppAndBusyRequestCannotPoll() {
        assertFalse(PollingPolicy.canAutoPoll(false, true, true, false, false))
        assertFalse(PollingPolicy.canAutoPoll(true, true, true, true, false))
        assertFalse(PollingPolicy.canAutoPoll(true, false, true, false, false))
        assertFalse(PollingPolicy.canAutoPoll(true, true, false, false, false))
    }
}
