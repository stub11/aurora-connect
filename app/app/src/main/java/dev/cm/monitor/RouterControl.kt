package dev.cm.monitor

import org.json.JSONObject

/** Один DNS-сервер из конфигурации роутера. */
internal data class DnsServerEntry(
    val address: String,
    /** Резолвер на самом роутере: через него работает локальный DNS и Smart DNS. */
    val local: Boolean
)

/**
 * Состояние раздела «Управление роутером».
 *
 * Отдельный экран, потому что здесь всё, что меняет настройки роутера: список
 * DNS-серверов, добавление и удаление, DoH и перезагрузка. Пока агент запущен
 * без `-allow-control`, раздел показывает, что запись выключена, и ничего не
 * отправляет — молчаливых попыток изменить роутер быть не должно.
 */
internal data class RouterControlState(
    val servers: List<DnsServerEntry> = emptyList(),
    val dohSupported: Boolean = false,
    val dohEnabled: Boolean = false,
    val controlEnabled: Boolean = false,
    /** Возможности агента: источник правды для видимости разделов. */
    val capabilities: AgentCapabilities = AgentCapabilities.readonly(),
    val available: Boolean = true,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val status: String? = null,
    val fetchedAt: String? = null
) {
    fun forTransport(agentMode: Boolean): RouterControlState =
        if (agentMode) this else copy(
            available = false,
            controlEnabled = false,
            loading = false,
            busy = false,
            error = null,
            status = null
        )

    fun statusLabel(): String = when {
        !available -> "Только агент"
        error != null -> "Ошибка"
        loading -> "Запрос…"
        fetchedAt != null -> "Данные агента"
        else -> "Нет данных"
    }
}

/**
 * Тексты и проверки для управления роутером.
 *
 * Проверка адреса повторяет правила агента, чтобы ошибку было видно до запроса,
 * а не после. Агент проверяет то же самое ещё раз: приложение — не единственный
 * клиент, и доверять его проверкам нельзя.
 */
internal object RouterControl {
    /** Фраза подтверждения для перезагрузки: её вводят руками. */
    const val REBOOT_PHRASE = "перезагрузить"

    private val ipv4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
    private val ipv6 = Regex("""^[0-9a-fA-F:]{2,45}$""")

    /** Адрес в виде, который примет агент, или null с причиной в [problem]. */
    fun problem(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return "Введите адрес DNS-сервера"
        if (value.length > 64) return "Адрес слишком длинный"
        if (value.any { it.isWhitespace() || it.code < 0x20 || it.code >= 0x7f }) {
            return "В адресе недопустимый символ"
        }
        val (host, port) = splitHostPort(value)
        if (port != null && (port < 1 || port > 65535)) return "Неверный порт"
        if (!isIp(host)) return "Нужен IP-адрес, а не имя"
        return null
    }

    fun normalize(raw: String): String? = if (problem(raw) == null) raw.trim() else null

    private fun splitHostPort(value: String): Pair<String, Int?> {
        if (value.startsWith("[")) {
            val close = value.indexOf(']')
            if (close < 0) return value to null
            val host = value.substring(1, close)
            val rest = value.substring(close + 1)
            if (!rest.startsWith(":")) return value to null
            return host to rest.removePrefix(":").toIntOrNull()
        }
        val colons = value.count { it == ':' }
        if (colons == 1) {
            val host = value.substringBefore(':')
            val port = value.substringAfter(':').toIntOrNull()
            return if (ipv4.matches(host)) host to port else value to null
        }
        return value to null
    }

    private fun isIp(host: String): Boolean {
        if (ipv4.matches(host)) {
            return host.split('.').all { it.toIntOrNull() in 0..255 }
        }
        if (!ipv6.matches(host)) return false
        // IPv6: только hex-группы и не больше восьми групп.
        if (!host.contains(':')) return false
        val groups = host.split(':').filter { it.isNotEmpty() }
        if (groups.size > 8) return false
        return groups.all { it.length <= 4 && it.all { ch -> ch.isDigit() || ch.lowercaseChar() in 'a'..'f' } }
    }

    /** Почему этот сервер нельзя удалить из приложения. */
    fun deleteBlockedReason(entry: DnsServerEntry): String? =
        if (entry.local) "Адрес самого роутера: через него работает локальный DNS" else null

    /** Что увидит пользователь перед перезагрузкой. */
    fun rebootWarning(routerName: String): String {
        val name = routerName.trim().ifEmpty { "роутер" }
        return "Роутер «$name» перезагрузится. Связь пропадёт на 1–2 минуты, " +
            "приложение перестанет получать данные. Чтобы подтвердить, введите слово " +
            "«$REBOOT_PHRASE»."
    }

    fun rebootConfirmed(typed: String): Boolean =
        typed.trim().equals(REBOOT_PHRASE, ignoreCase = true)
}

/** Разбор ответа агента `GET /api/dns`. */
internal object RouterControlParser {
    fun parse(body: String): RouterControlState {
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONObject("data")
            ?: throw AgentApiException("В ответе агента нет поля data")
        val servers = ArrayList<DnsServerEntry>()
        data.optJSONArray("servers")?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val address = item.optString("address").trim()
                if (address.isEmpty()) continue
                servers += DnsServerEntry(address, item.optBoolean("local"))
            }
        }
        return RouterControlState(
            servers = servers,
            dohSupported = data.optBoolean("doh_supported"),
            dohEnabled = data.optBoolean("doh_enabled"),
            controlEnabled = data.optBoolean("control_enabled"),
            available = true
        )
    }
}
