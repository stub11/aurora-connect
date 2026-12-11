package dev.cm.monitor

import java.io.EOFException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ConnectionErrorMessageTest {
    @Test fun refusedConnectionHasSimpleAction() {
        assertEquals("Нет соединения с роутером. Проверь адрес, сеть и SSH-порт.",
            ConnectionErrorMessage.forUser(ConnectException("failed to connect to /10.0.2.2:2222 ECONNREFUSED")))
    }
    @Test fun wrappedNetworkCauseIsTranslated() {
        assertEquals("Нет соединения с роутером. Проверь адрес, сеть и SSH-порт.",
            ConnectionErrorMessage.forUser(IllegalStateException("SSHJ", NoRouteToHostException("no route"))))
    }
    @Test fun timeoutIsClear() {
        assertEquals("Роутер не ответил вовремя. Проверь связь и повтори.",
            ConnectionErrorMessage.forUser(SocketTimeoutException("timeout")))
    }
    @Test fun missingAddressIsClear() {
        assertEquals("Адрес роутера не найден. Проверь указанный IP-адрес.",
            ConnectionErrorMessage.forUser(UnknownHostException("example.invalid")))
    }
    @Test fun resetIsClear() {
        assertEquals("SSH-соединение прервалось. Попробуй обновить данные.",
            ConnectionErrorMessage.forUser(SocketException("connection reset")))
        assertEquals("SSH-соединение прервалось. Попробуй обновить данные.",
            ConnectionErrorMessage.forUser(EOFException("closed")))
    }
    @Test fun authMessageAndUnexpectedErrorDoNotLeakRawText() {
        assertEquals("SSH отклонил вход. Проверь логин и пароль SSH (он может отличаться от пароля веб-панели).",
            ConnectionErrorMessage.forUser(RuntimeException("Exhausted available authentication methods")))
        val m = ConnectionErrorMessage.forUser(IllegalStateException("secret-username.example:2222"))
        assertEquals("Не удалось прочитать данные по SSH. Проверь подключение и повтори.", m)
        assertFalse(m.contains("secret-username"))
    }

    @Test fun agentAuthFailureNamesTheToken() {
        assertEquals("Агент отклонил токен. Сверь токен с agent.token на роутере.",
            ConnectionErrorMessage.forUser(AgentApiException("Агент ответил 401", 401)))
    }

    @Test fun agentStatusesAreExplainedWithoutRawText() {
        assertEquals("Агент не знает этот запрос. Обнови агент на роутере.",
            ConnectionErrorMessage.forUser(AgentApiException("Агент ответил 404", 404)))
        assertEquals("Слишком много запросов. Подожди минуту и повтори.",
            ConnectionErrorMessage.forUser(AgentApiException("Агент ответил 429", 429)))
        assertEquals("Агент ответил 502. Повтори позже.",
            ConnectionErrorMessage.forUser(AgentApiException("Агент ответил 502", 502)))
    }

    @Test fun agentNonJsonMeansWrongAddress() {
        assertEquals("Ответ не от агента: проверь адрес и включённый Funnel.",
            ConnectionErrorMessage.forUser(AgentApiException("Ответ агента не является JSON")))
    }

    @Test fun agentMessageWithoutStatusStaysGeneric() {
        val message = ConnectionErrorMessage.forUser(AgentApiException("В ответе агента нет поля data"))
        assertEquals("Агент ответил неполными данными. Повтори запрос.", message)
    }
}
