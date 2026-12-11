package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ServiceControlReadinessTest {
    @Test fun missingOrStaleConnectionBlocksActions() {
        assertEquals(ServiceControlReadiness.State.NO_CONNECTION,
            ServiceControlReadiness.evaluate(false, false, true))
        assertEquals(ServiceControlReadiness.State.STALE_CONNECTION,
            ServiceControlReadiness.evaluate(true, true, true))
    }

    @Test fun runningProcessDoesNotImplyManageability() {
        assertEquals(ServiceControlReadiness.State.MISSING_INIT_SCRIPT,
            ServiceControlReadiness.evaluate(true, false, false))
        assertEquals(ServiceControlReadiness.State.UNKNOWN_INIT_SCRIPT,
            ServiceControlReadiness.evaluate(true, false, null))
        assertEquals(ServiceControlReadiness.State.COMMANDS_UNVERIFIED,
            ServiceControlReadiness.evaluate(true, false, true))
    }

    @Test fun everyDiscoveryStateFailsClosedUntilCommandsAreVerified() {
        ServiceControlReadiness.State.entries.forEach { state ->
            assertFalse(ServiceControlReadiness.executionEnabled(state))
            assert(ServiceControlReadiness.description(state).isNotBlank())
        }
    }
}
