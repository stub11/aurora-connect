package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WanTrafficSelectionTest {
    private fun snapshot(iface: String?, rx: Long?, tx: Long?) =
        RouterSnapshot(
            uptimeSeconds = 100.0, memoryTotalKb = 1000, memoryAvailableKb = 500,
            temperatureC = null, loadAverage = "0.1",
            d2kRunning = false, doqRunning = false,
            cpuTotalTicks = 200, cpuIdleTicks = 100,
            networkRxBytes = 9000000, networkTxBytes = 8000000,
            storageTotalKb = 0, storageAvailableKb = 0, raw = "",
            wanInterface = iface, wanRxBytes = rx, wanTxBytes = tx)

    @Test fun readsOnlyDefaultRouteCounters() {
        val counters = WanTrafficSelection.from(snapshot("eth2.4", 100L, 200L))
        assertEquals("eth2.4", counters?.interfaceName)
        assertEquals(100L, counters?.rxBytes)
    }

    @Test fun changingDefaultWanCannotCreateRateSpike() {
        val before = snapshot("eth2.4", 100L, 200L)
        val after = snapshot("ppp0", 2000L, 3000L)
        assertNull(WanTrafficSelection.rateBeforeAfter(before, after, 1000))
    }

    @Test fun singleWanRateUsesOneDeviceNotAllInterfaces() {
        val rate = WanTrafficSelection.rateBeforeAfter(
            snapshot("eth2.4", 100L, 200L),
            snapshot("eth2.4", 1100L, 700L),
            1000L)
        assertEquals(8000.0, rate!!.first, 0.01)
        assertEquals(4000.0, rate.second, 0.01)
    }

    @Test fun missingOrMalformedWanCountersAreUnknown() {
        assertNull(WanTrafficSelection.from(snapshot(null, 1L, 1L)))
        assertNull(WanTrafficSelection.from(snapshot("bad;name", 1L, 1L)))
        assertNull(WanTrafficSelection.from(snapshot("eth0", -1L, 3L)))
        assertNull(WanTrafficSelection.from(snapshot("eth0", null, 1L)))
    }

    @Test fun rebootWithSameInterfaceAndIncreasingCounterMustNotProduceRate() {
        val before = snapshot("eth2.4", 100L, 200L)
        val after = snapshot("eth2.4", 10000L, 20000L)
            .copy(uptimeSeconds = 1.0)
        assertNull(WanTrafficSelection.rateBeforeAfter(before, after, 1000))
    }

    @Test fun invalidUptimeNeverProducesRate() {
        val before = snapshot("eth2.4", 100L, 200L)
        val after = snapshot("eth2.4", 1100L, 1200L)
            .copy(uptimeSeconds = Double.NaN)
        assertNull(WanTrafficSelection.rateBeforeAfter(before, after, 1000))
    }

    @Test fun counterResetIsNotTreatedAsTraffic() {
        val rate = WanTrafficSelection.rateBeforeAfter(
            snapshot("eth2.4", 1200L, 2000L),
            snapshot("eth2.4", 500L, 300L),
            1000L)
        assertNull(rate)
    }
}
