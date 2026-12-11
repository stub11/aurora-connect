package dev.cm.monitor

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Ошибка удалённого агента: сеть, авторизация или некорректный ответ.
 *
 * [status] — HTTP-код, если агент успел ответить. По нему экран отличает
 * «неверный токен» от «нет связи», не разбирая текст исключения.
 */
internal class AgentApiException(message: String, val status: Int? = null) : IOException(message)

/**
 * Клиент Aurora Agent. Работает поверх обычного HTTPS через ту сеть, которая уже
 * есть на телефоне: приложение не поднимает VPN и не трогает настройки сети.
 */
internal class AgentClient {
    fun fetch(baseUrl: String, token: String): RouterSnapshot =
        AgentSnapshotMapper.parse(get(baseUrl, token, "/api/telemetry"))

    /**
     * Список процессов роутера вместе с суммарными тиками CPU.
     *
     * Отдельный вызов намеренно: экран процессов опрашивается реже, чем
     * мониторинг, и не должен грузить роутер постоянно. Лимит большой, потому
     * что процент CPU считается по полному списку: иначе «горячий» молодой
     * процесс не попадёт в топ по накопленным тикам и экран соврёт.
     */
    fun processSample(baseUrl: String, token: String, limit: Int = 200): ProcessSample =
        ProcessList.parseSample(get(baseUrl, token, "/api/processes?limit=$limit"))

    /** Детали службы: PID, время работы, память, тики CPU, автозапуск, хвост лога. */
    fun serviceDetail(baseUrl: String, token: String, service: String): ServiceDetail =
        ServiceDetailParser.parse(get(baseUrl, token, "/api/services/$service/detail"))

    /** Интерфейсы роутера и маршрут по умолчанию. */
    fun network(baseUrl: String, token: String): NetworkInfo =
        NetworkInfoParser.parse(get(baseUrl, token, "/api/network"))

    /** Клиенты домашней сети из ARP, с именами из аренды DHCP, если они есть. */
    fun clients(baseUrl: String, token: String): List<NetworkClient> =
        NetworkClientsParser.parse(get(baseUrl, token, "/api/clients"))

    /** Журнал операций агента: кто, что, когда — без содержимого запросов. */
    fun audit(baseUrl: String, token: String): List<AuditEntry> =
        AuditParser.parse(get(baseUrl, token, "/api/audit"))

    /** Хвост журнала ошибок агента: файл на роутере пишется с ротацией. */
    fun logs(baseUrl: String, token: String, lines: Int = 60): List<String> =
        AgentLogParser.parse(get(baseUrl, token, "/api/logs?lines=$lines"))

    /**
     * Отзыв доступа: агент перестаёт отдавать данные до перезапуска.
     *
     * По сети вернуть доступ нельзя — только перезапуском на роутере. Это
     * осознанно: отзыв должен работать даже если телефон потерян.
     */
    fun revokeAccess(baseUrl: String, token: String) {
        request(baseUrl, token, "/api/access/revoke", method = "POST", body = "{}")
    }

    /**
     * Проверка адреса и токена до сохранения профиля.
     *
     * Возвращает версию и имя агента — по ним пользователь видит, что попал
     * на свой роутер, а не на чужой адрес.
     */
    fun check(baseUrl: String, token: String): AgentInfo {
        // Ответ агента разбирается отдельно от запроса: иначе ошибка 401
        // превратилась бы в «ответ не JSON» и пользователь искал бы не ту причину.
        val body = get(baseUrl, token, "/api/status")
        return AgentInfoParser.parse(body)
    }

    /**
     * Ротация токена: агент записывает новый токен в свой файл и сразу начинает
     * его требовать. Старый токен перестаёт работать в тот же момент.
     *
     * Сам токен в ответе не возвращается: приложение уже знает, что отправило.
     */
    fun rotateToken(baseUrl: String, token: String, newToken: String) {
        require(AgentToken.isValid(newToken)) { "Новый токен неверной длины" }
        val body = JSONObject().put("new_token", newToken).toString()
        request(baseUrl, token, "/api/token/rotate", method = "POST", body = body)
    }

    /** Один запрос к агенту: таймауты, токен в заголовке и разбор кода в одном месте. */
    private fun get(baseUrl: String, token: String, path: String): String =
        request(baseUrl, token, path, method = "GET", body = null)

    /** DNS-серверы роутера и доступность управления. */
    fun dnsState(baseUrl: String, token: String): RouterControlState =
        RouterControlParser.parse(get(baseUrl, token, "/api/dns"))

    /** Возможности агента: по ним приложение решает, что показывать. */
    fun capabilities(baseUrl: String, token: String): AgentCapabilities =
        AgentCapabilitiesParser.parse(get(baseUrl, token, "/api/capabilities"))

    /**
     * Добавить DNS-сервер. Подтверждение уходит в теле: агент не примет запрос
     * без точной фразы, поэтому случайное нажатие не меняет настройки роутера.
     */
    fun addDnsServer(baseUrl: String, token: String, address: String) {
        val body = JSONObject()
            .put("address", address)
            .put("confirm", "dns-add")
            .toString()
        request(baseUrl, token, "/api/dns/servers", method = "POST", body = body)
    }

    fun deleteDnsServer(baseUrl: String, token: String, address: String) {
        val body = JSONObject()
            .put("address", address)
            .put("confirm", "dns-delete")
            .toString()
        request(baseUrl, token, "/api/dns/servers/delete", method = "POST", body = body)
    }

    fun setDoh(baseUrl: String, token: String, enabled: Boolean) {
        val body = JSONObject()
            .put("enabled", enabled)
            .put("confirm", "doh")
            .toString()
        request(baseUrl, token, "/api/dns/doh", method = "POST", body = body)
    }

    /** Перезагрузка роутера: агент подтверждает и выполняет её через 2 секунды. */
    fun rebootRouter(baseUrl: String, token: String) {
        val body = JSONObject().put("confirm", "reboot").toString()
        request(baseUrl, token, "/api/router/reboot", method = "POST", body = body)
    }

    private fun request(
        baseUrl: String,
        token: String,
        path: String,
        method: String,
        body: String?
    ): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "Адрес агента должен начинаться с http:// или https://"
        }
        val connection = (URL(trimmed + path).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 12_000
            requestMethod = method
            setRequestProperty("Accept", "application/json")
            if (token.isNotBlank()) setRequestProperty("X-Aurora-Token", token)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw AgentApiException("Агент ответил $code", code)
            return text
        } finally {
            connection.disconnect()
        }
    }
}

/** Разбор ответа `/api/status` для проверки подключения. */
internal object AgentInfoParser {
    fun parse(body: String): AgentInfo {
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONObject("data")
            ?: throw AgentApiException("В ответе агента нет поля data")
        return AgentInfo(
            version = data.optString("agent_version").takeIf { it.isNotBlank() },
            hostname = data.optString("hostname").takeIf { it.isNotBlank() }
        )
    }
}

/** Превращает ответ агента в ту же модель, что и SSH-телеметрия. */
internal object AgentSnapshotMapper {
    fun parse(body: String): RouterSnapshot {
        val root = try {
            JSONObject(body)
        } catch (e: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONObject("data")
            ?: throw AgentApiException("В ответе агента нет поля data")

        val uptime = data.optDouble("uptime_seconds", Double.NaN)
        val memTotal = data.optLong("mem_total_kb", 0L)
        val cpuTotal = data.optLong("cpu_total_ticks", 0L)
        val cpuIdle = data.optLong("cpu_idle_ticks", 0L)
        val missing = buildList {
            if (!uptime.isFinite() || uptime < 0) add("UPTIME")
            if (memTotal <= 0) add("MEMTOTAL")
            if (cpuTotal <= 0 || cpuIdle < 0 || cpuIdle > cpuTotal) add("CPU")
        }
        if (missing.isNotEmpty()) throw RouterTelemetryException(missing)

        val services = data.optJSONArray("services")
        fun serviceByName(name: String): JSONObject? {
            if (services == null) return null
            for (i in 0 until services.length()) {
                val item = services.optJSONObject(i) ?: continue
                if (item.optString("name") == name) return item
            }
            return null
        }
        fun serviceByPrefix(prefix: String): JSONObject? {
            if (services == null) return null
            for (i in 0 until services.length()) {
                val item = services.optJSONObject(i) ?: continue
                if (item.optString("name").startsWith(prefix)) return item
            }
            return null
        }
        fun firstPid(item: JSONObject?): Int? {
            val pids = item?.optJSONArray("pids") ?: return null
            if (pids.length() == 0) return null
            return pids.optInt(0, 0).takeIf { it > 0 }
        }

        val d2k = serviceByName("d2k")
        val doq = serviceByPrefix("doq")
        // «Неизвестно» и «ноль» — разные вещи: без явного поля объём не считаем.
        val memAvailableKnown = data.has("mem_available_kb")
        val memAvailable = data.optLong("mem_available_kb", 0L).coerceIn(0L, memTotal)
        val storageTotal = data.optLong("storage_total_kb", 0L).coerceAtLeast(0L)
        val storageFreeKnown = data.has("storage_available_kb") && storageTotal > 0L
        val storageFree = data.optLong("storage_available_kb", 0L).coerceIn(0L, storageTotal)

        return RouterSnapshot(
            uptimeSeconds = uptime,
            memoryTotalKb = memTotal,
            memoryAvailableKb = memAvailable,
            memoryAvailableKnown = memAvailableKnown,
            temperatureC = data.optDouble("temp_c", Double.NaN).takeIf { it.isFinite() && it in -40.0..150.0 },
            loadAverage = data.optString("load"),
            d2kRunning = d2k?.optBoolean("running") == true,
            doqRunning = doq?.optBoolean("running") == true,
            cpuTotalTicks = cpuTotal,
            cpuIdleTicks = cpuIdle,
            networkRxBytes = data.optLong("net_rx_bytes", 0L).coerceAtLeast(0L),
            networkTxBytes = data.optLong("net_tx_bytes", 0L).coerceAtLeast(0L),
            storageTotalKb = storageTotal,
            storageAvailableKb = storageFree,
            storageAvailableKnown = storageFreeKnown,
            raw = body,
            d2kPid = firstPid(d2k),
            doqPid = firstPid(doq),
            d2kInitPresent = d2k != null,
            doqInitPresent = doq != null,
            d2kInitExecutable = d2k?.optBoolean("enabled"),
            doqInitExecutable = doq?.optBoolean("enabled"),
            wanInterface = data.optString("wan_interface").takeIf { it.matches(Regex("[A-Za-z0-9_.-]{1,32}")) },
            // Счётчики WAN необязательны: без поля это «нет данных», а не «0 Б».
            wanRxBytes = data.optLong("wan_rx_bytes", 0L)
                .takeIf { data.has("wan_rx_bytes") && it >= 0L },
            wanTxBytes = data.optLong("wan_tx_bytes", 0L)
                .takeIf { data.has("wan_tx_bytes") && it >= 0L }
        )
    }
}
