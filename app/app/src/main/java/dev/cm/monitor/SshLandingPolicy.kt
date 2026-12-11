package dev.cm.monitor

/** New process: only a genuinely absent saved router requires the SSH editor.
 * Opening the editor during the same Activity lifetime is handled by the
 * configuration-surviving ViewModel, not by Android's persisted state bundle.
 */
internal object SshLandingPolicy {
    fun needsEditor(hasSavedRouter: Boolean): Boolean = !hasSavedRouter

    /** Auto-poll after Activity rotation must not dismiss an explicitly open editor. */
    fun shouldNavigateHomeAfterSuccessfulPoll(fromEditor: Boolean): Boolean = fromEditor

    fun shouldCloseEditorAfterSuccessfulPoll(
        firstConnection: Boolean,
        fromEditor: Boolean,
        editorOpen: Boolean
    ): Boolean = fromEditor || (firstConnection && !editorOpen)
}
