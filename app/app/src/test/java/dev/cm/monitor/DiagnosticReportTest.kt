package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportTest {
    private fun telemetry(vararg missing: String) = RouterTelemetryException(missing.toList())

    @Test fun titleCarriesOnlyTheErrorCode() {
        assertEquals("[CM auto-diagnostic] SSH_AUTH_FAILED",
            DiagnosticReport.title("SSH_AUTH_FAILED"))
    }

    @Test fun stageDependsOnErrorKind() {
        assertEquals(DiagnosticReport.STAGE_TELEMETRY,
            DiagnosticReport.stageOf(telemetry("UPTIME")))
        assertEquals(DiagnosticReport.STAGE_CONNECTION,
            DiagnosticReport.stageOf(IllegalStateException("сеть недоступна")))
    }

    @Test fun missingFieldsStayInsideTheAllowList() {
        assertEquals("UPTIME, CPU", DiagnosticReport.missingFieldsText(telemetry("UPTIME", "CPU")))
        // Поле вне списка не уходит даже если пришло из разбора.
        assertEquals("MEMTOTAL",
            DiagnosticReport.missingFieldsText(telemetry("MEMTOTAL", "SECRET_FIELD")))
        assertEquals("none", DiagnosticReport.missingFieldsText(telemetry()))
        assertEquals(DiagnosticReport.NO_MISSING_FIELDS,
            DiagnosticReport.missingFieldsText(IllegalStateException("нет связи")))
    }

    @Test fun bodyHasOnlyWhitelistedLines() {
        val body = DiagnosticReport.body(
            code = "SSH_TELEMETRY_TIMEOUT",
            appVersion = "0.1.154",
            sdkInt = 33,
            stage = DiagnosticReport.STAGE_CONNECTION,
            missingFields = DiagnosticReport.NO_MISSING_FIELDS
        )
        assertTrue(body.contains("Error code: `SSH_TELEMETRY_TIMEOUT`"))
        assertTrue(body.contains("App version: `0.1.154`"))
        assertTrue(body.contains("Android API: `33`"))
        assertTrue(body.contains("Stage: `SSH connection/authentication`"))
        assertTrue(body.contains("Missing fields (allowlisted): `not applicable`"))
        // Ничего, кроме перечисленного, в отчёте нет.
        for (forbidden in listOf("host", "password", "token", "192.168.", "user")) {
            assertFalse("в отчёте не должно быть '$forbidden'",
                body.lowercase().contains(forbidden))
        }
    }

    @Test fun previewShowsTemplateWithoutRealValues() {
        val preview = DiagnosticReport.preview()
        assertTrue(preview.contains("<код ошибки>"))
        assertTrue(preview.contains("<версия приложения>"))
        assertTrue(preview.contains("<версия Android>"))
        assertFalse(preview.contains("Error code: `SSH"))
    }
}
