package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRulesTest {

    private val minute = 60_000L

    private fun snapshot(
        temp: Double? = 60.0,
        d2k: Boolean = true,
        doq: Boolean = true
    ) = RouterSnapshot(
        uptimeSeconds = 1000.0,
        memoryTotalKb = 500_000,
        memoryAvailableKb = 200_000,
        temperatureC = temp,
        loadAverage = "0.1 0.1 0.1",
        d2kRunning = d2k,
        doqRunning = doq,
        cpuTotalTicks = 100,
        cpuIdleTicks = 50,
        networkRxBytes = 0,
        networkTxBytes = 0,
        storageTotalKb = 0,
        storageAvailableKb = 0,
        raw = "{}"
    )

    private val settings = AlertSettings()

    @Test
    fun nothingHappensWhenEverythingIsFine() {
        val engine = AlertEngine()
        assertTrue(engine.evaluate(settings, snapshot(), 0, 0L).isEmpty())
    }

    @Test
    fun temperatureAboveLimitFiresOnce() {
        val engine = AlertEngine()
        val hot = snapshot(temp = 85.0)
        val first = engine.evaluate(settings, hot, 0, 0L)
        assertEquals(1, first.size)
        assertEquals(AlertKind.TEMPERATURE, first.first().kind)
        assertTrue(first.first().text.contains("85"))

        // То же состояние повторно не уведомляет.
        assertTrue(engine.evaluate(settings, hot, 0, minute).isEmpty())
    }

    @Test
    fun temperatureReArmsAfterCoolingDown() {
        val engine = AlertEngine(cooldownMs = 0)
        engine.evaluate(settings, snapshot(temp = 85.0), 0, 0L)
        // Остыл с запасом — правило снова готово.
        engine.evaluate(settings, snapshot(temp = 70.0), 0, minute)
        assertEquals(1, engine.evaluate(settings, snapshot(temp = 86.0), 0, 2 * minute).size)
    }

    @Test
    fun smallDipDoesNotReArm() {
        val engine = AlertEngine(cooldownMs = 0)
        engine.evaluate(settings, snapshot(temp = 85.0), 0, 0L)
        // 78 °C при пороге 80 — это ещё не «остыл»: повторно не уведомляем.
        assertTrue(engine.evaluate(settings, snapshot(temp = 78.0), 0, minute).isEmpty())
    }

    @Test
    fun temperatureAlertCanBeDisabled() {
        val engine = AlertEngine()
        val off = settings.copy(temperature = false)
        assertTrue(engine.evaluate(off, snapshot(temp = 95.0), 0, 0L).isEmpty())
    }

    @Test
    fun customLimitIsRespected() {
        val engine = AlertEngine()
        val low = settings.copy(temperatureLimitC = 55.0)
        assertEquals(1, engine.evaluate(low, snapshot(temp = 60.0), 0, 0L).size)
        val high = settings.copy(temperatureLimitC = 100.0)
        assertTrue(engine.evaluate(high, snapshot(temp = 90.0), 0, minute).isEmpty())
    }

    @Test
    fun stoppedServiceFiresOnce() {
        val engine = AlertEngine()
        val down = snapshot(d2k = false)
        val alerts = engine.evaluate(settings, down, 0, 0L)
        assertEquals(1, alerts.size)
        assertEquals(AlertKind.D2K_DOWN, alerts.first().kind)
        assertTrue(alerts.first().title.contains("D2K"))
        assertTrue(engine.evaluate(settings, down, 0, minute).isEmpty())
    }

    @Test
    fun bothServicesCanBeReported() {
        val engine = AlertEngine()
        val alerts = engine.evaluate(settings, snapshot(d2k = false, doq = false), 0, 0L)
        assertEquals(2, alerts.size)
        assertEquals(
            setOf(AlertKind.D2K_DOWN, AlertKind.DOQ_DOWN),
            alerts.map { it.kind }.toSet())
    }

    @Test
    fun serviceAlertReArmsAfterRestart() {
        val engine = AlertEngine(cooldownMs = 0)
        engine.evaluate(settings, snapshot(d2k = false), 0, 0L)
        engine.evaluate(settings, snapshot(d2k = true), 0, minute)
        assertEquals(1, engine.evaluate(settings, snapshot(d2k = false), 0, 2 * minute).size)
    }

    @Test
    fun serviceAlertCanBeDisabled() {
        val engine = AlertEngine()
        val off = settings.copy(serviceDown = false)
        assertTrue(engine.evaluate(off, snapshot(d2k = false, doq = false), 0, 0L).isEmpty())
    }

    @Test
    fun connectionLossNeedsThreeFailures() {
        val engine = AlertEngine()
        assertTrue(engine.evaluate(settings, null, 1, 0L).isEmpty())
        assertTrue(engine.evaluate(settings, null, 2, minute).isEmpty())
        val alerts = engine.evaluate(settings, null, 3, 2 * minute)
        assertEquals(1, alerts.size)
        assertEquals(AlertKind.CONNECTION_LOST, alerts.first().kind)
    }

    @Test
    fun connectionAlertFiresOncePerOutage() {
        val engine = AlertEngine()
        engine.evaluate(settings, null, 3, 0L)
        assertTrue(engine.evaluate(settings, null, 4, minute).isEmpty())
    }

    @Test
    fun connectionReArmsAfterRecovery() {
        val engine = AlertEngine(cooldownMs = 0)
        engine.evaluate(settings, null, 3, 0L)
        engine.evaluate(settings, snapshot(), 0, minute)
        assertEquals(1, engine.evaluate(settings, null, 3, 2 * minute).size)
    }

    @Test
    fun connectionAlertCanBeDisabled() {
        val engine = AlertEngine()
        val off = settings.copy(connectionLost = false)
        assertTrue(engine.evaluate(off, null, 5, 0L).isEmpty())
    }

    @Test
    fun cooldownBlocksImmediateRepeatOfAnotherEvent() {
        // Кулдаун на тип события: повторное падение службы в пределах кулдауна
        // не уведомляет, даже если правило успело взвестись заново.
        val engine = AlertEngine(cooldownMs = 10 * minute)
        assertEquals(1, engine.evaluate(settings, snapshot(d2k = false), 0, 0L).size)
        engine.evaluate(settings, snapshot(d2k = true), 0, minute)
        assertTrue(engine.evaluate(settings, snapshot(d2k = false), 0, 2 * minute).isEmpty())
        // После кулдауна то же событие снова уведомляет.
        engine.evaluate(settings, snapshot(d2k = true), 0, 11 * minute)
        assertEquals(1, engine.evaluate(settings, snapshot(d2k = false), 0, 12 * minute).size)
    }

    @Test
    fun temperatureLimitIsClamped() {
        assertEquals(50.0, AlertSettings.normalizeLimit(10.0), 0.001)
        assertEquals(110.0, AlertSettings.normalizeLimit(500.0), 0.001)
        assertEquals(80.0, AlertSettings.normalizeLimit(Double.NaN), 0.001)
        assertEquals(75.0, AlertSettings.normalizeLimit(75.0), 0.001)
    }

    @Test
    fun noTemperatureSensorMeansNoAlert() {
        val engine = AlertEngine()
        assertTrue(engine.evaluate(settings, snapshot(temp = null), 0, 0L).isEmpty())
    }

    // ---------- E5: тихие часы и лимит ----------

    @Test
    fun quietHoursOffNeverQuiet() {
        val quiet = QuietHours(enabled = false, startHour = 23, endHour = 8)
        for (hour in 0..23) {
            assertFalse(AlertSchedule.isQuiet(hour, quiet))
        }
    }

    @Test
    fun quietHoursAcrossMidnight() {
        val quiet = QuietHours(enabled = true, startHour = 23, endHour = 8)
        assertTrue(AlertSchedule.isQuiet(23, quiet))
        assertTrue(AlertSchedule.isQuiet(0, quiet))
        assertTrue(AlertSchedule.isQuiet(7, quiet))
        assertFalse(AlertSchedule.isQuiet(8, quiet))
        assertFalse(AlertSchedule.isQuiet(12, quiet))
        assertFalse(AlertSchedule.isQuiet(22, quiet))
    }

    @Test
    fun quietHoursWithinOneDay() {
        val quiet = QuietHours(enabled = true, startHour = 13, endHour = 15)
        assertFalse(AlertSchedule.isQuiet(12, quiet))
        assertTrue(AlertSchedule.isQuiet(13, quiet))
        assertTrue(AlertSchedule.isQuiet(14, quiet))
        assertFalse(AlertSchedule.isQuiet(15, quiet))
    }

    @Test
    fun equalBoundsMeanNoQuietHours() {
        val quiet = QuietHours(enabled = true, startHour = 10, endHour = 10)
        assertFalse(AlertSchedule.isQuiet(10, quiet))
    }

    @Test
    fun hourlyLimitCountsOnlyTheLastHour() {
        val now = 10 * AlertSchedule.HOUR_MS
        val sent = listOf(now - 30 * minute, now - 2 * AlertSchedule.HOUR_MS)
        assertEquals(1, AlertSchedule.sentLastHour(sent, now))
    }

    @Test
    fun hourlyLimitBlocksAfterReachingIt() {
        val now = 5 * AlertSchedule.HOUR_MS
        val sent = listOf(now - minute, now - 2 * minute, now - 3 * minute)
        assertFalse(AlertSchedule.withinLimit(sent, now, 3))
        assertTrue(AlertSchedule.withinLimit(sent, now, 4))
        // Через час окно сдвигается, старые записи не мешают.
        val later = now + AlertSchedule.HOUR_MS + minute
        assertTrue(AlertSchedule.withinLimit(sent, later, 3))
    }

    @Test
    fun perHourLimitIsClamped() {
        val now = 0L
        assertTrue(AlertSchedule.withinLimit(emptyList(), now, 0))
        assertFalse(AlertSchedule.withinLimit(
            List(60) { now }, now, 1000))
    }
}
