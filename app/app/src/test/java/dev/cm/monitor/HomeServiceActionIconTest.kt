package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeServiceActionIconTest {
    @Test fun threeDistinctPreviewActionsHaveExplicitNames() {
        val actions = HomeServiceActionIcon.entries
        assertEquals(3, actions.size)
        assertEquals(3, actions.map { it.actionLabel }.distinct().size)
        assertTrue(actions.all { it.actionLabel.isNotBlank() })
    }

    @Test fun restartAndStopAreLabeledAsPlansNotImmediateCommands() {
        assertEquals("План перезапуска", HomeServiceActionIcon.RESTART.actionLabel)
        assertEquals("План остановки", HomeServiceActionIcon.STOP.actionLabel)
        assertEquals("Открыть подробности", HomeServiceActionIcon.DETAILS.actionLabel)
    }
}
