package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class CompactUptimeTest {
    @Test fun invalidUptimeIsNotReportedAsValid() {
        assertEquals("Нет данных", formatCompactUptime(-1.0))
        assertEquals("Нет данных", formatCompactUptime(Double.NaN))
    }

    @Test fun minutesAndHoursAreFormattedClearly() {
        assertEquals("0 ч 0 мин", formatCompactUptime(0.0))
        assertEquals("1 ч 2 мин", formatCompactUptime(3720.0))
    }

    @Test fun daysKeepCompactWidth() {
        assertEquals("2 д 3 ч", formatCompactUptime(2*86400.0+3*3600.0))
    }

    @Test fun routerUptimeKeepsMinutesBelowOneHour() {
        // Раньше 25 минут усекались до «0 ч» — это выдуманный ноль.
        assertEquals("0 ч 25 мин", formatRouterUptime(1500.0))
        assertEquals("5 ч 59 мин", formatRouterUptime(5*3600.0 + 59*60.0))
    }

    @Test fun realZeroUptimeIsShownAsZero() {
        assertEquals("0 ч 0 мин", formatRouterUptime(0.0))
    }

    @Test fun routerUptimeInvalidStaysUnknown() {
        assertEquals("Нет данных", formatRouterUptime(Double.NaN))
        assertEquals("Нет данных", formatRouterUptime(-5.0))
    }
}
