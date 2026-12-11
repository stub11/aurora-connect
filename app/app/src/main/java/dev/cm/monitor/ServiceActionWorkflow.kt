package dev.cm.monitor

/**
 * A preparation/checklist model. This code cannot execute commands and does
 * not report a successful remote action. There is no SSH write API.
 */
internal object ServiceActionWorkflow {
    enum class Step(val title: String) {
        CHECK_LINK("Проверить актуальное SSH-подключение"),
        CHECK_SCRIPT("Убедиться, что сценарий управления существует"),
        SAVE_BASELINE("Зафиксировать исходный PID и состояние службы"),
        REQUEST_CONFIRMATION("Получить подтверждение действия"),
        EXECUTE("Выполнить разрешённую команду"),
        VERIFY("Повторно прочитать PID и состояние службы"),
        RECOVER("Если проверка не пройдена — предложить восстановление")
    }

    enum class Confirmation {
        NOT_REVIEWED,
        REVIEWED_PREVIEW_ONLY
    }

    data class Checklist(
        val steps: List<Step>,
        val action: ServiceActionPlan.Action,
        val previewOnly: Boolean = true
    ) {
        fun canExecute(confirmation: Confirmation): Boolean = false

        fun rollbackAdvice(wasRunning: Boolean?): String = when (wasRunning) {
            true -> "Если служба перестала работать, после проверки причины потребуется безопасное восстановление исходного состояния."
            false -> "Если служба была остановлена до операции, не запускайте её автоматически без проверки исходного состояния."
            null -> "Исходное состояние неизвестно: автоматический откат недопустим."
        }
    }

    fun create(action: ServiceActionPlan.Action): Checklist = Checklist(
        steps = Step.entries,
        action = action
    )
}
