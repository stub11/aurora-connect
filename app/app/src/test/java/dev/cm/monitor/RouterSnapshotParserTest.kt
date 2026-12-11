package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouterSnapshotParserTest {
    private val sample = """
        UPTIME=7200.2
        MEMTOTAL=497664
        MEMAVAILABLE=245760
        TEMP=62500
        LOAD=0.05 0.12 0.09
        D2K=1
        DOQ=0
        CPU=12345,5678
        NETRX=1234567
        NETTX=7654321
        STORAGE=14787584,14400000
    """.trimIndent()

    @Test fun normalEntwareSnapshot() {
        val result = RouterSnapshotParser.parse(sample)
        assertEquals(7200.2, result.uptimeSeconds, 0.001)
        assertEquals(497664L, result.memoryTotalKb)
        assertEquals(62.5, result.temperatureC!!, 0.001)
        assertEquals(12345L, result.cpuTotalTicks)
        assertEquals(5678L, result.cpuIdleTicks)
        assertEquals(1234567L, result.networkRxBytes)
        assertEquals(true, result.d2kRunning)
        assertEquals(false, result.doqRunning)
    }

    @Test fun wanCountersAreOptionalAndSeparateFromAggregate() {
        val legacy = RouterSnapshotParser.parse(sample)
        assertNull(legacy.wanInterface)
        assertNull(legacy.wanRxBytes)
        val result = RouterSnapshotParser.parse(
            sample + "\nWANIF=eth2.4\nWANRX=23456\nWANTX=98765\n"
        )
        assertEquals("eth2.4", result.wanInterface)
        assertEquals(23456L, result.wanRxBytes)
        assertEquals(98765L, result.wanTxBytes)
        assertEquals(1234567L, result.networkRxBytes)
    }

    @Test fun invalidWanInterfaceAndCountersStayUnavailable() {
        val result = RouterSnapshotParser.parse(
            sample + "\nWANIF=unsafe;name\nWANRX=?\nWANTX=-3\n"
        )
        assertNull(result.wanInterface)
        assertNull(result.wanRxBytes)
        assertNull(result.wanTxBytes)
    }

    @Test fun optionalServicePidsAreReadWithoutBreakingLegacySnapshots() {
        val legacy = RouterSnapshotParser.parse(sample)
        assertNull(legacy.d2kPid)
        assertNull(legacy.doqPid)

        val withPid = RouterSnapshotParser.parse(sample + "\nD2KPID=2345\nDOQPID=6789\n")
        assertEquals(2345, withPid.d2kPid)
        assertEquals(6789, withPid.doqPid)
    }

    @Test fun invalidOptionalPidsAreIgnored() {
        val result = RouterSnapshotParser.parse(sample + "\nD2KPID=not-a-number\nDOQPID=-1\n")
        assertNull(result.d2kPid)
        assertNull(result.doqPid)
    }

    @Test fun uptimeUsesDaysHoursAndMinutes() {
        assertEquals("2 д 3 ч 4 мин", formatRouterUptime(183840.0))
        assertEquals("1 ч 1 мин", formatRouterUptime(3660.0))
        assertEquals("Нет данных", formatRouterUptime(Double.NaN))
    }

    @Test fun optionalInitScriptsAreTriStateAndBackwardCompatible() {
        val legacy = RouterSnapshotParser.parse(sample)
        assertNull(legacy.d2kInitPresent)
        assertNull(legacy.doqInitPresent)
        val installed = RouterSnapshotParser.parse(sample + "\nD2KINIT=1\nDOQINIT=0\n")
        assertEquals(true, installed.d2kInitPresent)
        assertEquals(false, installed.doqInitPresent)
        val malformed = RouterSnapshotParser.parse(sample + "\nD2KINIT=unknown\n")
        assertNull(malformed.d2kInitPresent)
    }

    @Test fun serviceAgesAndStartupScriptExecutionAreOptional() {
        val legacy = RouterSnapshotParser.parse(sample)
        assertNull(legacy.d2kServiceUptimeSeconds)
        assertNull(legacy.d2kInitExecutable)
        val data = RouterSnapshotParser.parse(
            sample.replace("DOQ=0", "DOQ=1") +
                "\nD2KPID=5756\nDOQPID=6102\nD2KAGE=72\nDOQAGE=90\nD2KINITX=1\nDOQINITX=0\n"
        )
        assertEquals(72L, data.d2kServiceUptimeSeconds)
        assertEquals(90L, data.doqServiceUptimeSeconds)
        assertEquals(true, data.d2kInitExecutable)
        assertEquals(false, data.doqInitExecutable)
    }

    @Test fun serviceUptimeCannotExistWithoutLivePid() {
        val noPid = RouterSnapshotParser.parse(sample + "\nD2KAGE=200\n")
        assertNull(noPid.d2kServiceUptimeSeconds)
        val stopped = RouterSnapshotParser.parse(sample + "\nDOQPID=5000\nDOQAGE=200\n")
        assertNull(stopped.doqServiceUptimeSeconds)
    }

    @Test fun invalidServiceAgeNeverBecomesUptime() {
        val data = RouterSnapshotParser.parse(
            sample + "\nD2KAGE=?\nDOQAGE=100000000\nD2KINITX=unknown\n"
        )
        assertNull(data.d2kServiceUptimeSeconds)
        assertNull(data.doqServiceUptimeSeconds)
        assertNull(data.d2kInitExecutable)
    }

    @Test fun rejectsKeeneticConfigurationCliResponse() {
        try {
            RouterSnapshotParser.parse("Command::Base error[7405600]: no such command: awk")
            throw AssertionError("Expected command-output validation error")
        } catch (expected: IllegalArgumentException) {
            assert(expected.message?.contains("shell") == true)
        }
    }

    @Test fun rejectsTruncatedMetrics() {
        try {
            RouterSnapshotParser.parse("UPTIME=50\nMEMTOTAL=4000\nCPU=\n")
            throw AssertionError("Expected incomplete metrics rejection")
        } catch (_: IllegalArgumentException) { }
    }

    @Test fun reportsMissingCoreFieldsWithoutRawTerminalOutput() {
        try {
            RouterSnapshotParser.parse("Welcome to KeeneticOS\nUPTIME=10\nMEMTOTAL=8000\n")
            throw AssertionError("Expected CPU parsing failure")
        } catch (expected: RouterTelemetryException) {
            assertEquals(listOf("CPU"), expected.missingFields)
            assert(expected.message?.contains("CPU") == true)
            assert(expected.message?.contains("KeeneticOS") == false)
        }
    }

    @Test fun unavailableSensorIsNotReportedAsZero() {
        val result = RouterSnapshotParser.parse(sample.replace("TEMP=62500", "TEMP=0"))
        assertNull(result.temperatureC)
    }

    @Test fun missingAvailableMemoryIsNotReportedAsFullUsage() {
        val missing = RouterSnapshotParser.parse(sample.replace("MEMAVAILABLE=245760\n", ""))
        assertEquals(false, missing.memoryAvailableKnown)
        val malformed = RouterSnapshotParser.parse(sample.replace("MEMAVAILABLE=245760", "MEMAVAILABLE=-1"))
        assertEquals(false, malformed.memoryAvailableKnown)
        assertEquals(true, RouterSnapshotParser.parse(sample).memoryAvailableKnown)
    }

    @Test fun clampsInvalidAvailableMemory() {
        val result = RouterSnapshotParser.parse(sample.replace("MEMAVAILABLE=245760", "MEMAVAILABLE=800000"))
        assertEquals(0.0, result.memoryUsedPercent, 0.001)
    }
}
