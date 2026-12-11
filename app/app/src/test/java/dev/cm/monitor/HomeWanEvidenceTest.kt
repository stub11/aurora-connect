package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeWanEvidenceTest {
    private fun snapshot(iface: String?, rx: Long? = 10L, tx: Long? = 20L) =
        RouterSnapshot(
            uptimeSeconds = 120.0,
            memoryTotalKb = 1000, memoryAvailableKb = 500,
            temperatureC = null, loadAverage = "0.1",
            d2kRunning = false, doqRunning = false,
            cpuTotalTicks = 200, cpuIdleTicks = 100,
            networkRxBytes = 0, networkTxBytes = 0,
            storageTotalKb = 0, storageAvailableKb = 0, raw = "",
            wanInterface = iface, wanRxBytes = rx, wanTxBytes = tx
        )

    @Test fun displaysActualDefaultRouteWithoutClaimingBackup() {
        val evidence = HomeWanEvidence.fromPoll(snapshot("eth2.4"), 0)
        assertEquals("eth2.4 · маршрут IPv4", evidence.routeLabel)
        assertEquals("Не проверен", evidence.backupLabel)
    }

    @Test fun hidesPreviousWanAfterFailedPoll() {
        assertEquals("Нет свежих данных",
            HomeWanEvidence.fromPoll(snapshot("eth2.4"), 1).routeLabel)
    }

    @Test fun missingOrInvalidWanCannotClaimVerifiedRoute() {
        assertEquals("Нет свежих данных", HomeWanEvidence.fromPoll(null, 0).routeLabel)
        assertEquals("Нет свежих данных",
            HomeWanEvidence.fromPoll(snapshot("bad;name"), 0).routeLabel)
        assertEquals("Нет свежих данных",
            HomeWanEvidence.fromPoll(snapshot("eth2.4", null), 0).routeLabel)
    }

    @Test fun backupIsNeverDerivedFromTheDefaultRoute() {
        assertEquals("Не проверен",
            HomeWanEvidence.fromPoll(snapshot("ppp0"), 0).backupLabel)
    }
}
