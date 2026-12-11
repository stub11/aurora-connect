package dev.cm.monitor

/**
 * Состояние экрана сети: интерфейсы роутера и клиенты домашней сети.
 *
 * Сеть и клиенты запрашиваются вместе: список клиентов без понимания, какой
 * интерфейс LAN, бесполезен.
 */
internal data class NetworkScreenState(
    val info: NetworkInfo? = null,
    val clients: List<NetworkClient> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val fetchedAt: String? = null,
    val available: Boolean = true
) {
    val hasData: Boolean get() = info != null

    fun statusLabel(): String = when {
        loading -> "Запрос…"
        error != null -> "Ошибка"
        !available -> "Только агент"
        hasData -> "Данные агента"
        else -> "Нет данных"
    }

    fun forTransport(agentMode: Boolean): NetworkScreenState =
        if (available == agentMode) this else copy(available = agentMode)
}
