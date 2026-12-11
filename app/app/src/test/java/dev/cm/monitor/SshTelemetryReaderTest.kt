package dev.cm.monitor

import java.io.Reader
import java.io.StringReader
import java.util.concurrent.ExecutionException
import org.junit.Assert.*
import org.junit.Test

class SshTelemetryReaderTest {
    private fun rejected(wire: String, reason: SshTelemetryFrameException.Reason, started: Boolean, total: Int = 65536, line: Int = 8192) {
        try { SshTelemetryReader(StringReader(wire), total, line).readFrame("BEGIN", "END"); fail("Accepted invalid frame") }
        catch (e: SshTelemetryFrameException) { assertEquals(reason, e.reason); assertEquals(started, e.frameStarted) }
    }
    @Test fun completeFrameAllowsBannerAndCrLf() {
        assertTrue(SshTelemetryReader(StringReader("banner\r\nBEGIN\r\nUPTIME=10\r\nEND\r\n"))
            .readFrame("BEGIN", "END").contains("UPTIME=10"))
    }
    @Test fun ptyEchoAndPromptRemainCompatible() {
        assertEquals("UPTIME=10\nprintf 'END'\n", SshTelemetryReader(StringReader("printf 'BEGIN'\nrouter# BEGIN\nUPTIME=10\nprintf 'END'\nrouter# END\n"))
            .readFrame("BEGIN", "END", true))
    }
    @Test fun eofAfterBeginNeverReturnsPartialPayload() {
        rejected("BEGIN\nUPTIME=10\n", SshTelemetryFrameException.Reason.INCOMPLETE, true)
    }
    @Test fun eofBeforeBeginRetainsFallbackEligibility() {
        rejected("exec unsupported\n", SshTelemetryFrameException.Reason.INCOMPLETE, false)
    }
    @Test fun prematureEndIsRejected() {
        rejected("END\nBEGIN\n", SshTelemetryFrameException.Reason.INVALID_MARKERS, false)
    }
    @Test fun nestedBeginIsNotConcatenatedWithAnotherSnapshot() {
        rejected("BEGIN\nUPTIME=1\nBEGIN\nUPTIME=2\nEND\n", SshTelemetryFrameException.Reason.INVALID_MARKERS, true)
    }
    @Test fun manyShortLinesConsumeOneTotalBudget() {
        rejected("BEGIN\n" + "x\n".repeat(100), SshTelemetryFrameException.Reason.TOO_LARGE, true, 32, 8)
    }
    @Test fun newlineFreeStreamStopsWithoutReadingItsEntireLine() {
        var reads = 0
        val prefix = "BEGIN\n"
        val reader = object : Reader() {
            override fun read(buffer: CharArray, offset: Int, length: Int): Int {
                buffer[offset] = if (reads < prefix.length) prefix[reads] else 'x'
                reads++
                return 1
            }
            override fun close() = Unit
        }
        try { SshTelemetryReader(reader, 64, 8).readFrame("BEGIN", "END"); fail("Accepted infinite line") }
        catch (e: SshTelemetryFrameException) { assertEquals(SshTelemetryFrameException.Reason.TOO_LARGE, e.reason); assertTrue(e.frameStarted) }
        assertTrue(reads <= prefix.length + 9)
    }
    @Test fun preambleIsAlsoBounded() {
        rejected("x".repeat(100), SshTelemetryFrameException.Reason.TOO_LARGE, false, 32, 8)
    }
    @Test fun exactTotalBudgetAndEndWithoutNewlineAreAccepted() {
        val wire = "BEGIN\nx\nEND"
        assertEquals("x\n", SshTelemetryReader(StringReader(wire), wire.length, 8).readFrame("BEGIN", "END"))
    }
    @Test fun wrappedFrameFailureIsExpectedAndKeepsSafeUserMessage() {
        val error = ExecutionException(SshTelemetryFrameException(SshTelemetryFrameException.Reason.INCOMPLETE, true))
        assertTrue(SshTelemetryReader.failedAfterStart(error))
        assertTrue(TelemetryFailurePolicy.isExpectedConnectivityFailure(error))
        assertEquals("SSH вернул неполный или слишком большой ответ. Повтори опрос.", ConnectionErrorMessage.forUser(error))
        assertFalse(SshTelemetryReader.failedAfterStart(SshTelemetryFrameException(SshTelemetryFrameException.Reason.INCOMPLETE, false)))
    }
    @Test fun ioInterruptionPreservesReceivedFrameContext() {
        var offset = 0
        val prefix = "BEGIN\n"
        val reader = object : Reader() {
            override fun read(buffer: CharArray, start: Int, length: Int): Int {
                if (offset == prefix.length) throw java.io.IOException("synthetic reset")
                buffer[start] = prefix[offset++]
                return 1
            }
            override fun close() = Unit
        }
        try { SshTelemetryReader(reader).readFrame("BEGIN", "END"); fail("Accepted interrupted frame") }
        catch (e: SshTelemetryFrameException) {
            assertTrue(e.frameStarted)
            assertTrue(e.cause is java.io.IOException)
            assertTrue(SshTelemetryReader.failedAfterStart(ExecutionException(e)))
        }
    }
}
