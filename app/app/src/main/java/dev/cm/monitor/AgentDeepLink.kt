package dev.cm.monitor

import java.net.URI
import java.net.URLDecoder

/** Что пришло по ссылке `cm-aurora://connect`. */
internal data class DeepLinkTarget(
    val url: String,
    val token: String,
    val name: String?
)

internal sealed interface DeepLinkResult {
    /** Ссылка наша и полная: можно заполнять форму. */
    data class Ready(val target: DeepLinkTarget) : DeepLinkResult

    /** Ссылка наша, но в ней что-то не так — текст показывается пользователю. */
    data class Invalid(val reason: String) : DeepLinkResult

    /** Не наша ссылка: приложение открыли обычным способом. */
    data object NotOurs : DeepLinkResult
}

/**
 * Ссылка `cm-aurora://connect?url=…&token=…&name=…`.
 *
 * Один тап вместо набора длинного адреса и токена: ссылку можно отправить
 * в мессенджере или открыть через `adb`. Адрес и токен проверяются теми же
 * правилами, что и при ручном вводе, поэтому ссылка не может протащить
 * открытый http или короткий токен.
 */
internal object AgentDeepLink {
    const val SCHEME = "cm-aurora"
    const val HOST = "connect"

    fun parse(raw: String?): DeepLinkResult {
        if (raw.isNullOrBlank()) return DeepLinkResult.NotOurs
        val uri = try {
            URI(raw.trim())
        } catch (_: Exception) {
            return DeepLinkResult.NotOurs
        }
        if (!SCHEME.equals(uri.scheme, ignoreCase = true)) return DeepLinkResult.NotOurs
        if (!HOST.equals(uri.host, ignoreCase = true)) {
            return DeepLinkResult.Invalid("Ссылка не для подключения к агенту")
        }
        val params = queryParameters(uri.rawQuery)
        val url = params["url"].orEmpty().trim()
        val token = params["token"].orEmpty().trim()
        if (url.isEmpty()) return DeepLinkResult.Invalid("В ссылке нет адреса агента")
        AgentEndpointPolicy.validate(url)?.let { return DeepLinkResult.Invalid(it) }
        if (token.isEmpty()) return DeepLinkResult.Invalid("В ссылке нет токена агента")
        if (!AgentToken.isValid(token)) {
            return DeepLinkResult.Invalid(
                "Токен в ссылке должен быть от ${AgentToken.MIN_LENGTH} до " +
                    "${AgentToken.MAX_LENGTH} печатных символов")
        }
        return DeepLinkResult.Ready(
            DeepLinkTarget(
                url = url,
                token = token,
                name = params["name"]?.takeIf { it.isNotBlank() }?.take(60)
            )
        )
    }

    /** Готовая ссылка: пригодится, чтобы перенести настройки на другое устройство. */
    fun build(url: String, token: String, name: String? = null): String {
        val base = "$SCHEME://$HOST?url=${encode(url)}&token=${encode(token)}"
        return if (name.isNullOrBlank()) base else "$base&name=${encode(name)}"
    }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8")

    private fun queryParameters(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val out = HashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val index = pair.indexOf('=')
            val key = if (index >= 0) pair.substring(0, index) else pair
            val value = if (index >= 0) pair.substring(index + 1) else ""
            val decodedKey = try {
                URLDecoder.decode(key, "UTF-8")
            } catch (_: Exception) {
                key
            }
            val decodedValue = try {
                URLDecoder.decode(value, "UTF-8")
            } catch (_: Exception) {
                value
            }
            if (!out.containsKey(decodedKey)) out[decodedKey] = decodedValue
        }
        return out
    }
}
