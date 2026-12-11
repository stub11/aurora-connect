package dev.cm.monitor

import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Cancellation must close the channel: interrupt alone need not unblock stream IO. */
internal object SshReadDeadline {
    fun <T> await(future: Future<T>, timeoutMillis: Long, stage: () -> String,
                  frameStarted: () -> Boolean, cancelRead: () -> Unit): T {
        try {
            return future.get(timeoutMillis, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            val error = SshShellTimeout(stage(), frameStarted())
            error.initCause(e)
            future.cancel(true)
            try { cancelRead() } catch (closeError: Exception) { error.addSuppressed(closeError) }
            throw error
        } catch (e: InterruptedException) {
            future.cancel(true)
            try { cancelRead() } catch (closeError: Exception) { e.addSuppressed(closeError) }
            Thread.currentThread().interrupt()
            throw e
        }
    }

    /** Best effort, bounded cleanup; false is not a guarantee that a worker exited. */
    fun shutdown(executor: ExecutorService): Boolean {
        executor.shutdownNow()
        return try { executor.awaitTermination(1, TimeUnit.SECONDS) }
        catch (_: InterruptedException) { Thread.currentThread().interrupt(); false }
    }
}
