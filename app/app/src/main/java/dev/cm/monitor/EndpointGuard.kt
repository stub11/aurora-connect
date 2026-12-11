package dev.cm.monitor

/**
 * Защита от подмены адреса агента.
 *
 * Токен — это доступ к роутеру. Если приложение уже отправляло его на один адрес,
 * а потом адрес изменился, отправлять токен на новый без подтверждения нельзя:
 * так токен мог бы уйти чужому агенту (подменённый профиль, восстановленная копия,
 * чужая ссылка).
 *
 * Адрес сравнивается в нормализованном виде: без хвостового слэша и без учёта
 * регистра схемы и хоста.
 */
internal object EndpointGuard {
    fun normalize(address: String): String {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return ""
        val withoutSlash = trimmed.trimEnd('/')
        val schemeEnd = withoutSlash.indexOf("://")
        if (schemeEnd < 0) return withoutSlash.lowercase()
        val scheme = withoutSlash.substring(0, schemeEnd).lowercase()
        val rest = withoutSlash.substring(schemeEnd + 3)
        return "$scheme://${rest.lowercase()}"
    }

    /**
     * Нужно ли подтверждение: адрес изменился после того, как токен уже уходил
     * на прежний адрес.
     */
    fun needsConfirmation(pinned: String?, current: String): Boolean {
        val known = pinned?.let { normalize(it) } ?: return false
        val now = normalize(current)
        if (now.isEmpty() || known.isEmpty()) return false
        return known != now
    }

    /** Текст предупреждения: что было и что стало, без токена. */
    fun reason(pinned: String, current: String): String =
        "Токен уже отправлялся на ${normalize(pinned)}. Сейчас адрес другой: " +
            "${normalize(current)}. Если вы не меняли адрес сами, отправлять токен нельзя."

    /** Адрес, который стоит запомнить после успешного подключения. */
    fun remember(address: String): String = normalize(address)
}
