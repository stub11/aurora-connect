package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A deterministic transcript of the isolated SSH fixture, not real Cudy data. */
class SshTelemetryFixtureTest {
    private val fixture = """
        UPTIME=3601
        MEMTOTAL=497664
        MEMAVAILABLE=244000
        TEMP=61000
        LOAD=0.25 0.21 0.19
        D2K=1
        DOQ=1
        D2KPID=4200
        DOQPID=4300
        D2KINIT=1
        DOQINIT=1
        D2KAGE=125
        DOQAGE=240
        D2KINITX=1
        DOQINITX=0
        CPU=201000,40650
        NETRX=500100000
        NETTX=300042000
        STORAGE=14786560,14557184
    """.trimIndent()

    @Test fun fixtureProvidesTwoVerifiedProcessAges() {
        val snapshot = RouterSnapshotParser.parse(fixture)
        assertTrue(snapshot.d2kRunning == true)
        assertTrue(snapshot.doqRunning == true)
        assertEquals(4200, snapshot.d2kPid)
        assertEquals(4300, snapshot.doqPid)
        assertEquals(125L, snapshot.d2kServiceUptimeSeconds)
        assertEquals(240L, snapshot.doqServiceUptimeSeconds)
        assertEquals(true, snapshot.d2kInitExecutable)
        assertEquals(false, snapshot.doqInitExecutable)
    }

    @Test fun fixtureFlowsIntoReadOnlyServiceCardsWithoutFalseAutostart() {
        val snapshot = RouterSnapshotParser.parse(fixture)
        val d2k = ServiceTechnicalFields.fromPoll(
            snapshot.d2kPid, snapshot.d2kInitPresent, stale = false,
            serviceUptimeSeconds = snapshot.d2kServiceUptimeSeconds,
            initExecutable = snapshot.d2kInitExecutable)
        val doq = ServiceTechnicalFields.fromPoll(
            snapshot.doqPid, snapshot.doqInitPresent, stale = false,
            serviceUptimeSeconds = snapshot.doqServiceUptimeSeconds,
            initExecutable = snapshot.doqInitExecutable)
        assertEquals("Работа: 2м", d2k.uptime)
        assertEquals("Работа: 4м", doq.uptime)
        assertTrue(d2k.autostart.contains("не проверен"))
        assertTrue(doq.autostart.contains("не проверен"))
    }

    @Test fun sameFixtureIsSafeWhenReadingsBecomeStale() {
        val snapshot = RouterSnapshotParser.parse(fixture)
        val stale = ServiceTechnicalFields.fromPoll(
            snapshot.d2kPid, snapshot.d2kInitPresent, stale = true,
            serviceUptimeSeconds = snapshot.d2kServiceUptimeSeconds,
            initExecutable = snapshot.d2kInitExecutable)
        assertEquals("PID: —", stale.pid)
        assertEquals("Работа: нет данных", stale.uptime)
        assertEquals("Автозапуск: нет данных", stale.autostart)
    }

    @Test fun ageWithoutRunningProcessMustNeverAppear() {
        val stopped = RouterSnapshotParser.parse(fixture.replace("D2K=1", "D2K=0"))
        assertFalse(stopped.d2kRunning == true)
        assertNull(stopped.d2kServiceUptimeSeconds)
    }
}
