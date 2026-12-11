package dev.cm.monitor

import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.*
import org.junit.Test

class SshReadDeadlineTest {
    @Test fun successDoesNotCloseHealthyChannel() {
        val future = FutureTask { 42 }.apply { run() }
        var closed = false
        assertEquals(42, SshReadDeadline.await(future, 100, { "EXEC" }, { false }) { closed = true })
        assertFalse(closed)
    }
    @Test fun timeoutClosesInterruptResistantReadAndStopsWorker() {
        val executor = Executors.newSingleThreadExecutor()
        val entered = CountDownLatch(1)
        val close = CountDownLatch(1)
        val progress = AtomicBoolean(true)
        var closed = 0
        try {
            val future = executor.submit<String> {
                entered.countDown()
                while (close.count != 0L) {
                    try { close.await() } catch (_: InterruptedException) { /* models blocked IO */ }
                }
                "closed"
            }
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            try {
                SshReadDeadline.await(future, 30, { "EXEC" }, { progress.get() }) {
                    progress.set(false); closed++; close.countDown()
                }
                fail("Accepted stalled read")
            } catch (e: SshShellTimeout) {
                assertEquals("EXEC", e.stage)
                assertTrue(e.frameStarted)
                assertTrue(future.isCancelled)
                assertEquals(1, closed)
            }
        } finally {
            close.countDown()
            assertTrue(SshReadDeadline.shutdown(executor))
        }
    }
    @Test fun closeFailureDoesNotReplaceTimeout() {
        val future = FutureTask { 1 }
        try {
            SshReadDeadline.await(future, 1, { "PTY" }, { true }) { throw java.io.IOException("synthetic close failure") }
            fail("Accepted unstarted task")
        } catch (e: SshShellTimeout) {
            assertTrue(e.frameStarted)
            assertEquals(1, e.suppressed.size)
            assertTrue(e.cause is TimeoutException)
        }
    }
    @Test fun interruptedWaitClosesAndPreservesCallerInterrupt() {
        val future = FutureTask { 1 }
        var closed = false
        try {
            Thread.currentThread().interrupt()
            try {
                SshReadDeadline.await(future, 100, { "EXEC" }, { false }) { closed = true }
                fail("Ignored interruption")
            } catch (e: InterruptedException) {
                assertTrue(Thread.currentThread().isInterrupted)
                assertTrue(closed)
                assertTrue(future.isCancelled)
                assertTrue(TelemetryFailurePolicy.isExpectedConnectivityFailure(e))
            }
        } finally { Thread.interrupted() }
    }
    @Test fun wrappedStartedTimeoutPreventsUnnecessaryModeProbe() {
        assertTrue(SshTelemetryReader.failedAfterStart(ExecutionException(SshShellTimeout("EXEC", true))))
        assertFalse(SshTelemetryReader.failedAfterStart(SshShellTimeout("EXEC")))
    }
}
