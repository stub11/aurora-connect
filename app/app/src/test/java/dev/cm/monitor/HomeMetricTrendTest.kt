package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeMetricTrendTest {
    private fun point(cpu: Double? = 12.0, ram: Double? = 45.0, temp: Double? = 47.0) =
        TelemetryPoint(cpu, ram, 0.5, temp, 1024.0, 512.0)

    @Test fun threeRealReadingsDrawTrend() {
        val history = listOf(point(11.0), point(12.0), point(13.0))
        assertEquals(listOf(11.0, 12.0, 13.0),
            HomeMetricTrend.samples(history, HomeMiniMetricSpec.Kind.CPU, true))
    }

    @Test fun disconnectedNeverClaimsCurrentTrend() {
        val history = listOf(point(), point(), point())
        assertTrue(HomeMetricTrend.samples(history, HomeMiniMetricSpec.Kind.CPU, false).isEmpty())
    }

    @Test fun outageBreaksHistoricalLineUntilThreeNewSamples() {
        val history = listOf(point(11.0), point(12.0), point(13.0),
            HomeMetricTrend.disconnect, point(18.0), point(19.0))
        assertTrue(HomeMetricTrend.samples(history, HomeMiniMetricSpec.Kind.CPU, true).isEmpty())
        assertEquals(listOf(18.0, 19.0, 20.0),
            HomeMetricTrend.samples(history + point(20.0), HomeMiniMetricSpec.Kind.CPU, true))
    }

    @Test fun invalidPointsDoNotMakeUpTrend() {
        val history = listOf(point(11.0), point(Double.NaN), point(110.0))
        assertTrue(HomeMetricTrend.samples(history, HomeMiniMetricSpec.Kind.CPU, true).isEmpty())
    }

    @Test fun memoryAndTemperatureComeFromTheirOwnObservations() {
        val history = listOf(point(ram=45.0, temp=48.0),
            point(ram=46.0, temp=49.0), point(ram=47.0, temp=50.0))
        assertEquals(listOf(45.0, 46.0, 47.0),
            HomeMetricTrend.samples(history, HomeMiniMetricSpec.Kind.RAM, true))
        assertEquals(listOf(48.0, 49.0, 50.0),
            HomeMetricTrend.samples(history, HomeMiniMetricSpec.Kind.TEMPERATURE, true))
        assertTrue(HomeMetricTrend.samples(history, HomeMiniMetricSpec.Kind.TRAFFIC, true).isEmpty())
    }
}
