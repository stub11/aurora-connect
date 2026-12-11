package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class MonitoringDisplayTest {
    @Test fun measurementsNeedActualFiniteSamples() {
        assertEquals("—", MonitoringDisplay.percent(null))
        assertEquals("—", MonitoringDisplay.percent(Double.NaN))
        assertEquals("—", MonitoringDisplay.percent(120.0))
        assertEquals("—", MonitoringDisplay.temperature(Double.POSITIVE_INFINITY))
        assertEquals("—", MonitoringDisplay.load(-1.0))
        assertEquals("—", MonitoringDisplay.rate(-90.0))
    }
    @Test fun finiteValuesPreserveMeasurementUnits() {
        assertEquals("18.5%", MonitoringDisplay.percent(18.5))
        assertEquals("51.2°C", MonitoringDisplay.temperature(51.2))
        assertEquals("0.41", MonitoringDisplay.load(0.41))
        assertEquals("800 кбит/с", MonitoringDisplay.rate(800_000.0))
        assertEquals("550 бит/с", MonitoringDisplay.rate(550.0))
        assertEquals("550b", MonitoringDisplay.compactRate(550.0))
        assertEquals("800k", MonitoringDisplay.compactRate(800_000.0))
        assertEquals("—", MonitoringDisplay.compactRate(Double.NaN))
        assertEquals("0 бит/с", MonitoringDisplay.rate(0.0))
    }

    @Test fun blankLoadMeansUnknownNotZero() {
        assertEquals("—", MonitoringDisplay.loadLabel(null))
        assertEquals("—", MonitoringDisplay.loadLabel(""))
        assertEquals("—", MonitoringDisplay.loadLabel("   "))
        assertEquals("—", MonitoringDisplay.loadLabel("не число"))
    }

    @Test fun loadLabelShowsRealFirstNumberIncludingZero() {
        assertEquals("0.46", MonitoringDisplay.loadLabel("0.46 0.43 0.48"))
        assertEquals("0.00", MonitoringDisplay.loadLabel("0.00 0.01 0.02"))
        assertEquals("1.50", MonitoringDisplay.loadLabel(" 1.5 "))
    }
}
