package dev.cm.monitor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeoutException

class TelemetryFailurePolicyTest {
    @Test fun socketTimeoutDoesNotTriggerRemoteErrorReport() {
        assertTrue(TelemetryFailurePolicy.isExpectedConnectivityFailure(
            SocketTimeoutException("read timed out")))
    }
    @Test fun ioFailureDoesNotTriggerRemoteErrorReport() {
        assertTrue(TelemetryFailurePolicy.isExpectedConnectivityFailure(
            IOException("connection reset")))
    }
    @Test fun wrappedTimeoutDoesNotTriggerRemoteErrorReport() {
        assertTrue(TelemetryFailurePolicy.isExpectedConnectivityFailure(
            IllegalStateException("sshj failure", TimeoutException("channel timed out"))))
    }
    @Test fun applicationBugRemainsReportable() {
        assertFalse(TelemetryFailurePolicy.isExpectedConnectivityFailure(
            IllegalStateException("state invalid")))
    }
    @Test fun shellStageTimeoutIsExpectedDirectlyAndWhenWrapped() {
        val timeout = SshShellTimeout("SSH_EXEC_MODE")
        assertTrue(TelemetryFailurePolicy.isExpectedConnectivityFailure(timeout))
        assertTrue(TelemetryFailurePolicy.isExpectedConnectivityFailure(
            IllegalStateException("worker failed", timeout)))
    }
}
