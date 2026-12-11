package dev.cm.monitor

import org.junit.Assert.*
import org.junit.Test

class MalformedTelemetryTest {
    private val core = "UPTIME=7200\nMEMTOTAL=1000\nCPU=1000,500\n"
    private fun reject(raw: String, field: String) {
        try { RouterSnapshotParser.parse(raw); fail("Accepted malformed $field") }
        catch (e: RouterTelemetryException) { assertTrue(e.missingFields.contains(field)) }
    }
    @Test fun nonFiniteUptimeIsRejected() {
        for (value in listOf("NaN", "Infinity", "-Infinity"))
            reject(core.replace("UPTIME=7200", "UPTIME=$value"), "UPTIME")
    }
    @Test fun repeatedRequiredFieldsNeverChooseLastValue() {
        for ((key, value) in listOf("UPTIME" to "7200", "MEMTOTAL" to "1000", "CPU" to "1000,500")) {
            reject(core + "$key=$value\n", key)
            reject(core + "$key=invalid\n", key)
        }
    }
    @Test fun missingCpuIsRejectedEvenWithValidOtherFields() {
        reject("UPTIME=7200\nMEMTOTAL=1000\n", "CPU")
    }
    @Test fun malformedPayloadDoesNotTriggerAutomaticBugReport() {
        val error = RouterTelemetryException(listOf("CPU"))
        assertTrue(TelemetryFailurePolicy.isExpectedConnectivityFailure(error))
        assertTrue(TelemetryFailurePolicy.isExpectedConnectivityFailure(IllegalStateException("worker", error)))
    }
    @Test fun malformedPayloadHasPlainMessageWithoutRawFields() {
        assertEquals("Роутер вернул неполные или некорректные данные. Повтори опрос.",
            ConnectionErrorMessage.forUser(IllegalStateException("raw-private-host", RouterTelemetryException(listOf("CPU")))))
    }
    @Test fun ownTimeoutHasTimeoutMessage() {
        assertEquals("Роутер не ответил вовремя. Проверь связь и повтори.",
            ConnectionErrorMessage.forUser(IllegalStateException("worker", SshShellTimeout("SSH_EXEC_MODE"))))
    }
}
