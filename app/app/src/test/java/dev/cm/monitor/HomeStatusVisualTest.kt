package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStatusVisualTest {
    @Test fun missingEvidenceDoesNotReportHealthyTiles() {
        val tiles = HomeStatusVisual.tiles(
            HomeEvidenceSummary.fromPoll(false, 0, null, null)
        )
        assertEquals(listOf("Система", "Сеть", "Службы", "Бэкапы"), tiles.map { it.title })
        assertTrue(tiles.none { it.healthy })
        assertTrue(tiles.all { it.value == "Нет данных" })
    }

    @Test fun sshEvidenceNeverProvesInternetOrBackup() {
        val tiles = HomeStatusVisual.tiles(
            HomeEvidenceSummary.fromPoll(true, 0, true, true)
        )
        assertEquals("SSH доступен", tiles[0].value)
        assertTrue(tiles[0].healthy)
        assertEquals("Нет данных", tiles[1].value)
        assertFalse(tiles[1].healthy)
        assertEquals("2/2", tiles[2].value)
        assertTrue(tiles[2].healthy)
        assertFalse(tiles[3].healthy)
    }

    @Test fun stalePollCannotClaimServiceStatus() {
        val tiles = HomeStatusVisual.tiles(
            HomeEvidenceSummary.fromPoll(true, 1, true, true)
        )
        assertEquals("Нет связи", tiles[0].value)
        assertFalse(tiles[0].healthy)
        assertEquals("Нет данных", tiles[2].value)
        assertFalse(tiles[2].healthy)
    }

    @Test fun allFourGlyphsHaveStableMeaning() {
        val tiles = HomeStatusVisual.tiles(
            HomeEvidenceSummary.fromPoll(false, 0, null, null)
        )
        assertEquals(HomeStatusGlyph.SHIELD, tiles[0].glyph)
        assertEquals(HomeStatusGlyph.NETWORK, tiles[1].glyph)
        assertEquals(HomeStatusGlyph.STACK, tiles[2].glyph)
        assertEquals(HomeStatusGlyph.CLOUD, tiles[3].glyph)
    }
}
