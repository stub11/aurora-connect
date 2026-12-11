package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomNavigationSpecTest {
    @Test fun fiveStableRoutesAcrossBothLayouts() {
        assertEquals(5, BottomNavigationSpec.labels.size)
        assertEquals(BottomNavigationSpec.labels.size, BottomNavigationSpec.compactLabels.size)
        assertEquals("Главная", BottomNavigationSpec.label(0, false))
        assertEquals("Службы", BottomNavigationSpec.label(1, false))
        assertEquals("Бэкапы", BottomNavigationSpec.label(3, false))
        assertEquals("Опции", BottomNavigationSpec.label(4, true))
    }

    @Test fun navigationHasNoInvisibleExtraRoutes() {
        assertTrue(BottomNavigationSpec.validIndex(0))
        assertTrue(BottomNavigationSpec.validIndex(4))
        assertFalse(BottomNavigationSpec.validIndex(-1))
        assertFalse(BottomNavigationSpec.validIndex(5))
        assertEquals("", BottomNavigationSpec.label(9, false))
    }

    @Test fun largeFontDoesNotReduceTapTarget() {
        assertTrue(BottomNavigationSpec.tabHeightDp(false) >= BottomNavigationSpec.MIN_TOUCH_HEIGHT_DP)
        assertTrue(BottomNavigationSpec.tabHeightDp(true) >= BottomNavigationSpec.MIN_TOUCH_HEIGHT_DP)
        assertTrue(BottomNavigationSpec.tabHeightDp(true) > BottomNavigationSpec.tabHeightDp(false))
    }
}
