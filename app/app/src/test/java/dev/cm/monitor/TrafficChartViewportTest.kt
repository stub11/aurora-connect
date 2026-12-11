package dev.cm.monitor

import org.junit.Assert.*
import org.junit.Test

class TrafficChartViewportTest {
    private fun point(value: Double?) = TelemetryPoint(null,null,null,null,value,null)
    @Test fun windowKeepsLatestRealMeasurementsAndNullGaps() {
        val history=(0..49).map { point(if(it==40)null else it.toDouble()) }
        val selected=TrafficChartViewport.select(history,30)
        assertEquals(30,selected.size)
        assertEquals(20.0,selected.first().rxBps)
        assertNull(selected[20].rxBps)
        assertEquals(49.0,selected.last().rxBps)
    }
    @Test fun invalidWindowCannotExposeMoreThanBoundedHistory() {
        assertEquals(180,TrafficChartViewport.select((0..299).map { point(it.toDouble()) },Int.MAX_VALUE).size)
        assertTrue(TrafficChartViewport.select(emptyList(),30).isEmpty())
    }
    @Test fun sharedScaleIncludesTransmitAndRejectsCorruptValues() {
        assertEquals(5000.0,TrafficChartViewport.ceiling(listOf(900.0,Double.NaN,-100.0),listOf(2400.0,Double.POSITIVE_INFINITY)),0.0)
        assertEquals(1.0,TrafficChartViewport.ceiling(listOf(null,-1.0),emptyList()),0.0)
    }
    @Test fun extremeFiniteRateCannotOverflowAxisToInfinity() {
        val top=TrafficChartViewport.ceiling(listOf(Double.MAX_VALUE),emptyList())
        assertTrue(top.isFinite())
        assertEquals(Double.MAX_VALUE,top,0.0)
    }
    @Test fun axisMarksFollowRealSharedScale() {
        assertEquals("0b", TrafficChartViewport.tickLabel(5000.0, 0.0))
        assertEquals(MonitoringDisplay.compactRate(2500.0),
            TrafficChartViewport.tickLabel(5000.0, 0.5))
        assertEquals(MonitoringDisplay.compactRate(5000.0),
            TrafficChartViewport.tickLabel(5000.0, 1.0))
        assertEquals("—", TrafficChartViewport.tickLabel(Double.NaN, 0.5))
        assertEquals("—", TrafficChartViewport.tickLabel(5000.0, -0.5))
    }
}