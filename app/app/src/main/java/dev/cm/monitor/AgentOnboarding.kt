package dev.cm.monitor

/**
 * Онбординг тестера: токен создаётся в приложении, а не в файле на роутере.
 *
 * Ключ живёт на телефоне в Keystore. На роутер он попадает одной строкой,
 * которую пользователь копирует сам: приложение никогда не отправляет токен
 * по сети и не пишет его в открытом виде.
 */
internal object AgentOnboarding {
    /** Команда установки агента с уже готовым токеном. */
    fun installCommand(token: String, sha256: String = "ХЕШ_ИЗ_СБОРКИ"): String =
        "sh install.sh --agent ./aurora-agent --sha256 $sha256 --token '$token'"

    /** Если агент уже установлен: заменить только файл токена. */
    fun tokenCommand(token: String, dir: String = "/opt/tmp/aurora"): String =
        "printf '%s\\n' '$token' > $dir/agent.token && chmod 600 $dir/agent.token"

    /**
     * Маска для экрана: токен показывается целиком только по явному действию,
     * а в списке и в подсказках — в сокращённом виде.
     */
    fun masked(token: String): String {
        if (token.length <= 8) return "•".repeat(token.length)
        return token.take(4) + "…" + token.takeLast(4)
    }

    /** Готов ли адрес и токен к проверке: без этого запрос не отправляем. */
    fun readyToCheck(url: String, token: String): String? {
        AgentEndpointPolicy.validate(url)?.let { return it }
        if (token.isBlank()) return "Введите или сгенерируйте токен агента"
        if (!AgentToken.isValid(token)) {
            return "Токен должен быть от ${AgentToken.MIN_LENGTH} до ${AgentToken.MAX_LENGTH} " +
                "печатных символов без пробелов"
        }
        return null
    }
}

/** Что агент сообщает о себе при успешной проверке. */
internal data class AgentInfo(val version: String?, val hostname: String?)

/**
 * Результат проверки подключения до сохранения профиля.
 *
 * Отдельное состояние нужно, чтобы «ключ проверен» было видно явно, а не
 * выводилось пользователем из текста ошибки после первой неудачной попытки.
 */
internal data class AgentCheckState(
    val running: Boolean = false,
    val ok: Boolean? = null,
    val agentVersion: String? = null,
    val hostname: String? = null,
    val message: String? = null
) {
    fun describe(): String = when {
        running -> "Проверяем адрес и токен…"
        ok == true -> buildString {
            append("Ключ и адрес верны")
            agentVersion?.let { append(" · агент $it") }
            hostname?.let { append(" · $it") }
        }
        ok == false -> message ?: "Проверка не удалась"
        else -> "Проверка ещё не выполнялась"
    }
}
