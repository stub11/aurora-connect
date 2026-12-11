package dev.cm.monitor

import org.json.JSONObject

/** Интерфейс роутера: имя, состояние и адреса. */
internal data class RouterInterface(
    val name: String,
    val up: Boolean,
    val loopback: Boolean,
    val addresses: List<String>
)

/** Ответ `/api/network`: интерфейсы и маршрут по умолчанию. */
internal data class NetworkInfo(
    val interfaces: List<RouterInterface>,
    val defaultGateway: String?,
    val defaultInterface: String?
)

/**
 * Клиент в локальной сети из ARP.
 *
 * MAC намеренно не показывается на экране: для списка «кто дома» он не нужен,
 * а это лишний идентификатор устройства (минимизация данных).
 */
internal data class NetworkClient(
    val ip: String,
    val device: String?,
    val name: String?
) {
    val online: Boolean get() = device != null && device.isNotBlank()
}

internal object NetworkInfoParser {
    fun parse(body: String): NetworkInfo {
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONObject("data")
            ?: throw AgentApiException("В ответе агента нет поля data")
        val interfaces = ArrayList<RouterInterface>()
        data.optJSONArray("interfaces")?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                if (name.isEmpty()) continue
                val addresses = ArrayList<String>()
                item.optJSONArray("addresses")?.let { list ->
                    for (j in 0 until list.length()) {
                        val address = list.optString(j).trim()
                        if (address.isNotEmpty()) addresses += address
                    }
                }
                interfaces += RouterInterface(
                    name = name,
                    up = item.optBoolean("up"),
                    loopback = item.optBoolean("loopback"),
                    addresses = addresses
                )
            }
        }
        return NetworkInfo(
            interfaces = interfaces,
            defaultGateway = data.optString("default_gateway").takeIf { it.isNotBlank() },
            defaultInterface = data.optString("default_interface").takeIf { it.isNotBlank() }
        )
    }
}

internal object NetworkClientsParser {
    fun parse(body: String): List<NetworkClient> {
        // Агент всегда отвечает конвертом {schema_version, data}: список клиентов
        // лежит в data, а не на верхнем уровне.
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<NetworkClient>(data.length())
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val ip = item.optString("ip").trim()
            if (ip.isEmpty()) continue
            out += NetworkClient(
                ip = ip,
                device = item.optString("device").takeIf { it.isNotBlank() },
                name = item.optString("name").takeIf { it.isNotBlank() }
            )
        }
        return out
    }
}

/** Текстовые значения экрана сети. */
internal object NetworkDisplay {
    /** WAN: интерфейс и шлюз, если агент их определил. */
    fun wan(info: NetworkInfo?): String {
        if (info == null) return "Нет данных"
        val iface = info.defaultInterface ?: return "Не определён"
        val gateway = info.defaultGateway
        return if (gateway != null) "$iface · шлюз $gateway" else iface
    }

    /** LAN: адрес самого роутера в домашней сети. */
    fun lan(info: NetworkInfo?): String {
        if (info == null) return "Нет данных"
        val wanName = info.defaultInterface
        fun usable(iface: RouterInterface) = !iface.loopback && iface.up && iface.name != wanName
        val candidate = info.interfaces.firstOrNull { iface ->
            usable(iface) && iface.addresses.any {
                it.startsWith("192.168.") || it.startsWith("10.") || it.startsWith("172.")
            }
        } ?: info.interfaces.firstOrNull { iface ->
            usable(iface) && iface.addresses.isNotEmpty()
        }
        val address = candidate?.addresses?.firstOrNull() ?: return "Не определён"
        return "${candidate.name} · $address"
    }

    /** Имя клиента или честное «имя неизвестно». */
    fun clientName(client: NetworkClient): String = client.name ?: "Имя неизвестно"

    fun clientCount(clients: List<NetworkClient>): String =
        if (clients.isEmpty()) "Клиентов не найдено" else "Устройств: ${clients.size}"

    fun summary(info: NetworkInfo?): String =
        if (info == null) "Нет данных"
        else "Интерфейсов: ${info.interfaces.size} · активных: " +
            info.interfaces.count { it.up && !it.loopback }
}
