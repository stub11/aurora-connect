package dev.cm.monitor

import org.json.JSONObject

/**
 * Профиль подключения для резервной копии — **без пароля и без токена**.
 *
 * Единственный способ получить такой профиль из сохранённого — [from], и он
 * намеренно не переносит секреты. Восстановленный профиль заполняет только
 * поля формы; пароль и токен пользователь вводит заново. Так файл резервной
 * копии можно хранить в облаке и пересылать, не рискуя доступом к роутеру.
 */
internal data class BackupRouterProfile(
    val name: String,
    val mode: String,
    val host: String,
    val port: Int,
    val username: String,
    val baseUrl: String
) {
    val isAgent: Boolean get() = mode == SavedRouter.MODE_AGENT

    companion object {
        /** Собирает профиль из сохранённого, отбрасывая пароль и токен. */
        fun from(saved: SavedRouter): BackupRouterProfile = BackupRouterProfile(
            name = saved.name,
            mode = if (saved.isAgent) SavedRouter.MODE_AGENT else SavedRouter.MODE_SSH,
            host = saved.host,
            port = saved.port,
            username = saved.username,
            baseUrl = saved.baseUrl
        )
    }
}

/**
 * Резервная копия настроек приложения.
 *
 * Что попадает в копию: профиль подключения без ключей, интервал опроса,
 * включена ли история измерений и правила уведомлений. Чего в копии нет и
 * быть не может: пароля SSH, токена агента, ключей хранилища и любых других
 * секретов — их нельзя восстановить из файла, их вводят заново.
 */
internal data class SettingsBackup(
    val router: BackupRouterProfile? = null,
    val refreshSeconds: Int = 5,
    val historyEnabled: Boolean = false,
    val alerts: AlertSettings = AlertSettings()
) {
    companion object {
        /** Метка формата: чужой JSON не примем за свои настройки. */
        const val FORMAT = "cm-aurora-settings"
        const val VERSION = 1
        /** Больше этого файл настроек быть не может; защита от подмены на гигабайт. */
        const val MAX_FILE_BYTES = 256 * 1024
    }
}

/** Итог разбора файла настроек: либо копия, либо понятная причина отказа. */
internal sealed class SettingsBackupResult {
    data class Ok(
        val backup: SettingsBackup,
        val warnings: List<String> = emptyList()
    ) : SettingsBackupResult()

    data class Failed(val reason: String) : SettingsBackupResult()
}

/**
 * Кодирование и разбор файла резервной копии.
 *
 * Разбор терпим к чужим полям, но строг к формату: не тот `format`, битая
 * версия или не-JSON — отказ с причиной, а не «полупустые» настройки. Числа
 * приводятся к допустимым границам теми же функциями, что и в приложении,
 * поэтому из файла нельзя получить интервал опроса вне политики.
 */
internal object SettingsBackupCodec {
    fun fileName(): String = "cm-aurora-settings.json"

    fun encode(backup: SettingsBackup): String {
        val root = JSONObject()
        root.put("format", SettingsBackup.FORMAT)
        root.put("version", SettingsBackup.VERSION)
        root.put("refreshSeconds", PollingPolicy.normalize(backup.refreshSeconds))
        root.put("historyEnabled", backup.historyEnabled)
        root.put("alerts", encodeAlerts(backup.alerts))
        backup.router?.let { root.put("router", encodeRouter(it)) }
        return root.toString(2)
    }

    private fun encodeAlerts(alerts: AlertSettings): JSONObject = JSONObject().apply {
        put("temperature", alerts.temperature)
        put("temperatureLimitC", AlertSettings.normalizeLimit(alerts.temperatureLimitC))
        put("serviceDown", alerts.serviceDown)
        put("connectionLost", alerts.connectionLost)
        put("perHourLimit", AlertSettings.normalizePerHour(alerts.perHourLimit))
        put("quietHours", JSONObject().apply {
            put("enabled", alerts.quietHours.enabled)
            put("startHour", alerts.quietHours.startHour.coerceIn(0, 23))
            put("endHour", alerts.quietHours.endHour.coerceIn(0, 23))
        })
    }

    /** В профиль попадают только несекретные поля — ключей здесь нет по построению. */
    private fun encodeRouter(router: BackupRouterProfile): JSONObject = JSONObject().apply {
        put("name", router.name.trim().take(60))
        put("mode", if (router.isAgent) SavedRouter.MODE_AGENT else SavedRouter.MODE_SSH)
        if (router.isAgent) {
            put("baseUrl", router.baseUrl.trim().take(200))
        } else {
            put("host", router.host.trim().take(45))
            put("port", router.port.coerceIn(1, 65535))
            put("username", router.username.trim().take(60))
        }
    }

    fun decode(text: String): SettingsBackupResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return SettingsBackupResult.Failed("файл пустой")
        if (trimmed.length > SettingsBackup.MAX_FILE_BYTES) {
            return SettingsBackupResult.Failed("файл слишком большой для настроек")
        }
        val root = try {
            JSONObject(trimmed)
        } catch (_: Exception) {
            return SettingsBackupResult.Failed("это не файл настроек CM Aurora (не JSON)")
        }
        if (root.optString("format") != SettingsBackup.FORMAT) {
            return SettingsBackupResult.Failed("это не файл настроек CM Aurora")
        }
        val version = root.optInt("version", 0)
        if (version <= 0) return SettingsBackupResult.Failed("в файле нет номера версии")
        if (version > SettingsBackup.VERSION) {
            return SettingsBackupResult.Failed(
                "файл создан более новой версией приложения (версия $version)")
        }
        val warnings = mutableListOf<String>()
        val alerts = decodeAlerts(root.optJSONObject("alerts"), warnings)
        val router = decodeRouter(root.optJSONObject("router"), warnings)
        return SettingsBackupResult.Ok(
            backup = SettingsBackup(
                router = router,
                refreshSeconds = PollingPolicy.normalize(root.optInt("refreshSeconds", 5)),
                historyEnabled = root.optBoolean("historyEnabled", false),
                alerts = alerts
            ),
            warnings = warnings
        )
    }

    private fun decodeAlerts(raw: JSONObject?, warnings: MutableList<String>): AlertSettings {
        if (raw == null) return AlertSettings()
        val quiet = raw.optJSONObject("quietHours")
        val limit = raw.optDouble("temperatureLimitC", AlertSettings.DEFAULT_LIMIT_C)
        if (!limit.isFinite()) warnings += "порог температуры в файле не число — взят по умолчанию"
        return AlertSettings(
            temperature = raw.optBoolean("temperature", true),
            temperatureLimitC = AlertSettings.normalizeLimit(limit),
            serviceDown = raw.optBoolean("serviceDown", true),
            connectionLost = raw.optBoolean("connectionLost", true),
            quietHours = QuietHours(
                enabled = quiet?.optBoolean("enabled", false) ?: false,
                startHour = (quiet?.optInt("startHour", 23) ?: 23).coerceIn(0, 23),
                endHour = (quiet?.optInt("endHour", 8) ?: 8).coerceIn(0, 23)
            ),
            perHourLimit = AlertSettings.normalizePerHour(
                raw.optInt("perHourLimit", AlertSettings.DEFAULT_PER_HOUR))
        )
    }

    private fun decodeRouter(raw: JSONObject?, warnings: MutableList<String>): BackupRouterProfile? {
        if (raw == null) return null
        // Даже если файл правили руками и вписали секреты, они не переносятся.
        if (raw.has("password") || raw.has("token")) {
            warnings += "в файле были пароль или токен — они проигнорированы"
        }
        val mode = if (raw.optString("mode") == SavedRouter.MODE_AGENT) {
            SavedRouter.MODE_AGENT
        } else {
            SavedRouter.MODE_SSH
        }
        val name = raw.optString("name").trim()
        if (name.isEmpty() || name.length > 60) {
            warnings += "профиль без имени — не восстановлен"
            return null
        }
        if (mode == SavedRouter.MODE_AGENT) {
            val baseUrl = raw.optString("baseUrl").trim()
            val problem = AgentEndpointPolicy.validate(baseUrl)
            if (problem != null) {
                warnings += "адрес агента в файле не принят: $problem"
                return null
            }
            return BackupRouterProfile(
                name = name, mode = mode, host = "", port = 0, username = "",
                baseUrl = baseUrl.take(200))
        }
        val host = raw.optString("host").trim()
        val port = raw.optInt("port", 22)
        if (host.isEmpty() || host.length > 45) {
            warnings += "адрес роутера в файле пустой или слишком длинный — профиль не восстановлен"
            return null
        }
        if (port !in 1..65535) {
            warnings += "порт в файле вне диапазона — профиль не восстановлен"
            return null
        }
        return BackupRouterProfile(
            name = name, mode = mode, host = host, port = port,
            username = raw.optString("username").trim().take(60), baseUrl = "")
    }
}
