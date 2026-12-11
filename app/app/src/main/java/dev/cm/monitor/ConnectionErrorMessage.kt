package dev.cm.monitor

import java.io.EOFException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeoutException

/**
 * Short, actionable user-facing SSH errors. Do not print exception text:
 * lower-level messages may contain endpoint details or unreadable stack text.
 * Original exception is still available to internal diagnostics policy.
 */
internal object ConnectionErrorMessage {
    fun forUser(error: Throwable): String {
        val causes = buildList {
            var current: Throwable? = error
            val visited = HashSet<Throwable>()
            while (current != null && visited.add(current)) {
                add(current)
                current = current.cause
            }
        }
        if (causes.any {
            it.message?.contains("Exhausted available authentication", ignoreCase = true) == true
        }) {
            return "SSH отклонил вход. Проверь логин и пароль SSH (он может отличаться от пароля веб-панели)."
        }
        if (causes.any { it is SshTelemetryFrameException }) {
            return "SSH вернул неполный или слишком большой ответ. Повтори опрос."
        }
        if (causes.any { it is RouterTelemetryException }) {
            return "Роутер вернул неполные или некорректные данные. Повтори опрос."
        }
        if (causes.any { it is AgentApiException }) {
            val agent = causes.filterIsInstance<AgentApiException>().first()
            return when {
                agent.status == 401 -> "Агент отклонил токен. Сверь токен с agent.token на роутере."
                agent.status == 403 -> "Агент запретил доступ. Проверь токен и адрес."
                agent.status == 404 -> "Агент не знает этот запрос. Обнови агент на роутере."
                agent.status == 429 -> "Слишком много запросов. Подожди минуту и повтори."
                agent.status != null -> "Агент ответил ${agent.status}. Повтори позже."
                agent.message?.contains("не является JSON") == true ->
                    "Ответ не от агента: проверь адрес и включённый Funnel."
                else -> "Агент ответил неполными данными. Повтори запрос."
            }
        }
        if (causes.any { it is ConnectException || it is NoRouteToHostException }) {
            return "Нет соединения с роутером. Проверь адрес, сеть и SSH-порт."
        }
        if (causes.any { it is SshShellTimeout || it is SocketTimeoutException || it is TimeoutException }) {
            return "Роутер не ответил вовремя. Проверь связь и повтори."
        }
        if (causes.any { it is UnknownHostException }) {
            return "Адрес роутера не найден. Проверь указанный IP-адрес."
        }
        if (causes.any { it is SocketException || it is EOFException }) {
            return "SSH-соединение прервалось. Попробуй обновить данные."
        }
        return "Не удалось прочитать данные по SSH. Проверь подключение и повтори."
    }
}
