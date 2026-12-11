package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeActionLayoutSpecTest {
    @Test fun normalFontKeepsApprovedFourAcross() {
        assertEquals(4, HomeActionLayoutSpec.columns(1.0f, 393))
        assertEquals(1, HomeActionLayoutSpec.rows(1.0f, 393).size)
        assertEquals(53, HomeActionLayoutSpec.actionHeightDp(1.0f, 393))
    }
    @Test fun largeFontHasTwoColumnsAndExtraVerticalRoom() {
        assertEquals(2, HomeActionLayoutSpec.columns(1.6f, 393))
        assertEquals(2, HomeActionLayoutSpec.rows(1.6f, 393).size)
        assertTrue(HomeActionLayoutSpec.actionHeightDp(1.6f, 393) >= 72)
    }
    @Test fun narrowScreenDoesNotForceFourTinyCards() {
        assertEquals(2, HomeActionLayoutSpec.columns(1.0f, 320))
        assertEquals(2, HomeActionLayoutSpec.rows(1.0f, 320).size)
    }
    @Test fun orderAndTargetsRemainStableAcrossLayouts() {
        val four = HomeActionLayoutSpec.rows(1.0f, 420).flatten()
        val two = HomeActionLayoutSpec.rows(1.6f, 320).flatten()
        assertEquals(listOf("D2K", "DoQ", "SSH", "BACKUPS"), four)
        assertEquals(four, two)
        assertTrue(HomeActionLayoutSpec.actionHeightDp(1.0f, 420) >= 48)
    }
}
