package dev.cm.monitor

/**
 * Проверка адреса агента перед подключением.
 *
 * Токен уходит только заголовком, но по открытому http он ушёл бы открытым
 * текстом: любой посредник прочитал бы его и получил доступ к роутеру. Поэтому
 * приложение принимает только https — и это же запрещено манифестом
 * (`usesCleartextTraffic="false"`), так что открытый http не пройдёт даже
 * в обход этой проверки.
 *
 * Сам TLS проверяет Android по системным корневым сертификатам: приложение не
 * устанавливает свой SSLSocketFactory и не отключает проверку имени хоста,
 * поэтому самоподписанный сертификат не принимается молча.
 */
internal object AgentEndpointPolicy {
    /** Текст ошибки для экрана или null, если адрес допустим. */
    fun validate(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return "Введите адрес агента"
        if (trimmed.any { it.isWhitespace() }) return "В адресе не должно быть пробелов"
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return "Адрес агента должен начинаться с http:// или https://"
        }
        if (hostOf(trimmed) == null) return "В адресе нет имени хоста"
        if (trimmed.startsWith("http://")) {
            return "Агент доступен только по https:// — открытый http приложение не разрешает"
        }
        return null
    }

    fun isHttps(rawUrl: String): Boolean = rawUrl.trim().startsWith("https://")

    /** Хост без порта; для IPv6 — без квадратных скобок. */
    fun hostOf(rawUrl: String): String? {
        val afterScheme = rawUrl.substringAfter("://", "")
        if (afterScheme.isEmpty()) return null
        val authority = afterScheme.substringBefore('/').substringBefore('?')
        if (authority.isEmpty()) return null
        val host = if (authority.startsWith("[")) {
            authority.substringAfter('[').substringBefore(']')
        } else {
            authority.substringBefore(':')
        }
        return host.ifEmpty { null }
    }
}

/**
 * Токен агента: генерация и проверка формы.
 *
 * 32 случайных байта в base64url без выравнивания — 43 символа. Такой токен
 * нельзя подобрать, и он помещается в файл на роутере без переносов строки.
 */
internal object AgentToken {
    const val MIN_LENGTH = 24
    const val MAX_LENGTH = 200
    const val BYTES = 32

    fun generate(random: java.security.SecureRandom = java.security.SecureRandom()): String {
        val bytes = ByteArray(BYTES)
        random.nextBytes(bytes)
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /** Та же проверка, что и в агенте: длина и только печатные ASCII без пробелов. */
    fun isValid(value: String): Boolean {
        if (value.length < MIN_LENGTH || value.length > MAX_LENGTH) return false
        return value.all { it.code in 0x21..0x7e }
    }
}

/** Состояние карточки безопасности: что можно сделать и что уже произошло. */
internal data class SecurityScreenState(
    val agentMode: Boolean = false,
    val hasToken: Boolean = false,
    val rotating: Boolean = false,
    val status: String? = null,
    val revoking: Boolean = false,
    val revoked: Boolean = false
) {
    /** Ротация требует текущего токена и режима агента; после отзыва она бессмысленна. */
    val canRotate: Boolean get() = agentMode && hasToken && !rotating && !revoking && !revoked

    /** Отзыв доступен, пока доступ не отозван. */
    val canRevoke: Boolean get() = agentMode && hasToken && !rotating && !revoking && !revoked
}
