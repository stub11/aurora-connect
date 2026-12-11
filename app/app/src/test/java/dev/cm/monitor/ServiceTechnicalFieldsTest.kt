package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceTechnicalFieldsTest {
    @Test fun missingServiceMeasurementsNeverImplySuccess() {
        val fields = ServiceTechnicalFields.fromPoll(null, null, stale = false)
        assertEquals("PID: —", fields.pid)
        assertEquals("Init: нет данных", fields.init)
        assertEquals("Автозапуск: нет данных", fields.autostart)
        assertEquals("Работа: нет данных", fields.uptime)
    }

    @Test fun stalePollHidesEvenPreviouslyVerifiedValues() {
        val fields = ServiceTechnicalFields.fromPoll(5756, true, true, true, 172800)
        assertEquals("PID: —", fields.pid)
        assertEquals("Init: нет данных", fields.init)
        assertEquals("Автозапуск: нет данных", fields.autostart)
        assertEquals("Работа: нет данных", fields.uptime)
    }

    @Test fun actualAutostartEvidenceDistinguishesBothStates() {
        assertEquals("Автозапуск: вкл",
            ServiceTechnicalFields.fromPoll(null, null, false, true).autostart)
        assertEquals("Автозапуск: выкл",
            ServiceTechnicalFields.fromPoll(null, null, false, false).autostart)
    }

    @Test fun uptimeOnlyAppearsIfExplicitlyProvided() {
        assertEquals("Работа: 2д 3ч",
            ServiceTechnicalFields.fromPoll(5756, true, false, null, 183600).uptime)
        assertEquals("Работа: нет данных",
            ServiceTechnicalFields.fromPoll(5756, true, false, null, -1).uptime)
    }

    @Test fun executableScriptIsNotProofOfBootAutostart() {
        val fields = ServiceTechnicalFields.fromPoll(
            null, true, false, initExecutable = true
        )
        org.junit.Assert.assertTrue(fields.autostart.contains("не проверен"))
        org.junit.Assert.assertTrue(fields.autostart.contains("скрипт исп."))
    }

    @Test fun staleExecutableHintIsIgnored() {
        val fields = ServiceTechnicalFields.fromPoll(
            500, true, true, initExecutable = true, serviceUptimeSeconds = 180
        )
        assertEquals("Автозапуск: нет данных", fields.autostart)
        assertEquals("Работа: нет данных", fields.uptime)
    }

    @Test fun evidenceFromVerifiedPidAndInitIsPreserved() {
        val fields = ServiceTechnicalFields.fromPoll(5756, false, false)
        assertEquals("PID: 5756", fields.pid)
        assertEquals("Init: отсутствует", fields.init)
        assertEquals("Автозапуск: нет данных", fields.autostart)
    }
}
