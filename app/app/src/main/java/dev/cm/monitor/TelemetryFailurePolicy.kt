package dev.cm.monitor

import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException

/**
 * A temporary network/SSH outage is an expected operating condition, not a
 * software defect. Never submit diagnostic material automatically for these.
 * Other exceptions still use the existing private error reporting path.
 */
internal object TelemetryFailurePolicy {
    fun isExpectedConnectivityFailure(error: Throwable): Boolean {
        var cause: Throwable? = error
        val seen = HashSet<Throwable>()
        while (cause != null && seen.add(cause)) {
            if (cause is InterruptedException || cause is RouterTelemetryException || cause is SshShellTimeout || cause is IOException || cause is SocketException ||
                cause is SocketTimeoutException ||
                cause is java.util.concurrent.TimeoutException) return true
            cause = cause.cause
        }
        return false
    }
}
