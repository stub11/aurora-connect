package dev.cm.monitor

import java.io.IOException
import java.io.Reader

internal class SshTelemetryFrameException(val reason: Reason, val frameStarted: Boolean) :
    IOException("SSH telemetry frame: ${reason.name}") {
    enum class Reason { INCOMPLETE, TOO_LARGE, INVALID_MARKERS }
}

/** Bounds allocation before a newline arrives, including preamble/PTY handshake. */
internal class SshTelemetryReader(
    private val reader: Reader,
    private val maxCharacters: Int = 65_536,
    private val maxLineCharacters: Int = 8_192
) {
    private var consumed = 0
    @Volatile var frameStarted = false
        private set

    init { require(maxCharacters > 0 && maxLineCharacters > 0) }

    fun readLine(): String? {
        val line = StringBuilder()
        while (true) {
            val next = try { reader.read() } catch (e: IOException) {
                throw SshTelemetryFrameException(SshTelemetryFrameException.Reason.INCOMPLETE, frameStarted).also { it.initCause(e) }
            }
            if (next == -1) return line.toString().takeIf { it.isNotEmpty() }
            consumed++
            if (consumed > maxCharacters) fail(SshTelemetryFrameException.Reason.TOO_LARGE)
            if (next == '\n'.code) return line.toString()
            if (line.length >= maxLineCharacters) fail(SshTelemetryFrameException.Reason.TOO_LARGE)
            line.append(next.toChar())
        }
    }

    fun readFrame(start: String, end: String, allowPromptPrefix: Boolean = false): String {
        val output = StringBuilder()
        fun matches(line: String, marker: String): Boolean =
            if (allowPromptPrefix) line.endsWith(marker) && !line.contains("printf") else line == marker
        while (true) {
            val line = readLine() ?: fail(SshTelemetryFrameException.Reason.INCOMPLETE)
            val clean = line.replace("\r", "").replace("\\r", "").trim()
            if (matches(clean, start)) {
                if (frameStarted) fail(SshTelemetryFrameException.Reason.INVALID_MARKERS)
                frameStarted = true
            } else if (matches(clean, end)) {
                if (!frameStarted) fail(SshTelemetryFrameException.Reason.INVALID_MARKERS)
                return output.toString()
            } else if (frameStarted) output.append(line).append('\n')
        }
    }

    private fun fail(reason: SshTelemetryFrameException.Reason): Nothing =
        throw SshTelemetryFrameException(reason, frameStarted)

    companion object {
        fun failedAfterStart(error: Throwable): Boolean {
            var current: Throwable? = error
            val visited = HashSet<Throwable>()
            while (current != null && visited.add(current)) {
                if (current is SshTelemetryFrameException && current.frameStarted ||
                    current is SshShellTimeout && current.frameStarted) return true
                current = current.cause
            }
            return false
        }
    }
}
