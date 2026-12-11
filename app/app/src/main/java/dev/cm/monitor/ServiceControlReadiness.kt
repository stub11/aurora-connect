package dev.cm.monitor

/**
 * A service process running is not evidence that its init script is safe to call.
 * This class never issues shell commands; it only reports why controls remain disabled.
 */
internal object ServiceControlReadiness {
    enum class State {
        NO_CONNECTION,
        STALE_CONNECTION,
        MISSING_INIT_SCRIPT,
        UNKNOWN_INIT_SCRIPT,
        COMMANDS_UNVERIFIED
    }

    fun evaluate(
        connected: Boolean,
        stale: Boolean,
        initPresent: Boolean?
    ): State = when {
        !connected -> State.NO_CONNECTION
        stale -> State.STALE_CONNECTION
        initPresent == false -> State.MISSING_INIT_SCRIPT
        initPresent == null -> State.UNKNOWN_INIT_SCRIPT
        else -> State.COMMANDS_UNVERIFIED
    }

    fun description(state: State): String = when (state) {
        State.NO_CONNECTION -> "Нет подключения к роутеру"
        State.STALE_CONNECTION -> "SSH-соединение нестабильно; управление заблокировано"
        State.MISSING_INIT_SCRIPT -> "Сценарий управления не найден; действия недоступны"
        State.UNKNOWN_INIT_SCRIPT -> "Не удалось проверить наличие сценария управления"
        State.COMMANDS_UNVERIFIED ->
            "Сценарий найден, но поддерживаемые команды ещё не проверены на роутере"
    }

    // No control command handler exists. Execution is deliberately unavailable.
    fun executionEnabled(state: State): Boolean = false
}
