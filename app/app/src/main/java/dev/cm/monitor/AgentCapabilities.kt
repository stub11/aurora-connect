package dev.cm.monitor

import org.json.JSONObject

/**
 * Что умеет агент на этом роутере.
 *
 * Приложение не угадывает возможности по коду ошибки, а спрашивает агента:
 * версию, платформу, уровень управления и набор возможностей. Если возможность
 * не подтверждена, раздел не показывается вовсе — вместо пустой формы или
 * кнопки, которая вернёт отказ.
 */
internal data class AgentCapabilities(
    val agentVersion: String,
    val platform: String,
    /** readonly | safe | config | full */
    val controlLevel: String,
    val capabilities: Map<String, Boolean>
) {
    fun has(name: String): Boolean = capabilities[name] == true

    val canDns: Boolean get() = has("dns")
    val canDoh: Boolean get() = has("doh")
    val canReboot: Boolean get() = has("reboot")

    /** Человеческое название уровня для экрана. */
    fun controlLevelLabel(): String = when (controlLevel.lowercase()) {
        "full" -> "полное управление"
        "config" -> "настройки (DNS)"
        "safe" -> "безопасные действия"
        else -> "только чтение"
    }

    companion object {
        fun readonly(): AgentCapabilities =
            AgentCapabilities(agentVersion = "", platform = "", controlLevel = "readonly",
                capabilities = emptyMap())
    }
}

internal object AgentCapabilitiesParser {
    fun parse(body: String): AgentCapabilities {
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw AgentApiException("Ответ агента не является JSON")
        }
        val data = root.optJSONObject("data")
            ?: throw AgentApiException("В ответе агента нет поля data")
        val capabilities = HashMap<String, Boolean>()
        data.optJSONObject("capabilities")?.let { map ->
            for (key in map.keys()) {
                capabilities[key] = map.optBoolean(key)
            }
        }
        return AgentCapabilities(
            agentVersion = data.optString("agent_version").trim(),
            platform = data.optString("platform").trim(),
            controlLevel = data.optString("control_level", "readonly").trim(),
            capabilities = capabilities
        )
    }
}
