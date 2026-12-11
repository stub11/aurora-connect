package dev.cm.monitor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SshLandingPolicyTest {
    @Test fun automaticFirstPollMustNotOverrideSelectedTab() {
        assertFalse(SshLandingPolicy.shouldNavigateHomeAfterSuccessfulPoll(fromEditor = false))
    }
    @Test fun successfulManualEditorConnectNavigatesHome() {
        assertTrue(SshLandingPolicy.shouldNavigateHomeAfterSuccessfulPoll(fromEditor = true))
    }

    @Test fun savedRouterStartsOnOverviewEvenBeforeFirstPoll() {
        assertFalse(SshLandingPolicy.needsEditor(hasSavedRouter = true))
    }
    @Test fun missingSavedRouterMustOpenEditor() {
        assertTrue(SshLandingPolicy.needsEditor(hasSavedRouter = false))
    }
    @Test fun automaticReconnectionAfterRotationKeepsOpenEditor() {
        assertFalse(SshLandingPolicy.shouldCloseEditorAfterSuccessfulPoll(
            firstConnection = true, fromEditor = false, editorOpen = true))
    }
    @Test fun manualConnectionFromEditorClosesItOnSuccess() {
        assertTrue(SshLandingPolicy.shouldCloseEditorAfterSuccessfulPoll(
            firstConnection = true, fromEditor = true, editorOpen = true))
    }
    @Test fun automaticFirstConnectionKeepsOverviewSelected() {
        assertTrue(SshLandingPolicy.shouldCloseEditorAfterSuccessfulPoll(
            firstConnection = true, fromEditor = false, editorOpen = false))
    }
}
