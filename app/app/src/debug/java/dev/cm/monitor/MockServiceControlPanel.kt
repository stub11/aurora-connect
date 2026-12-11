package dev.cm.monitor

import android.content.Context
import android.os.Build
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.transport.verification.HostKeyVerifier
import java.security.MessageDigest
import java.security.PublicKey
import java.util.Base64
import java.util.concurrent.TimeUnit

@Composable
internal fun MockServiceControlPanel() {
    val emulator = Build.FINGERPRINT.contains("generic", true) ||
        Build.FINGERPRINT.contains("emulator", true) ||
        Build.MODEL.contains("sdk_gphone", true)
    if (!emulator) return
    var service by remember { mutableStateOf(ServiceActionPlan.Service.D2K) }
    var action by remember { mutableStateOf(ServiceActionPlan.Action.RESTART) }
    var fault by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("Тесты ещё не выполнялись") }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("cm_mock_lab_log", Context.MODE_PRIVATE) }
    var recentRuns by remember {
        mutableStateOf(prefs.getString("entries", "").orEmpty().lines().filter { it.isNotBlank() })
    }
    // Persist disclosure state even when the tab leaves the Compose tree.
    var showHistory by remember { mutableStateOf(prefs.getBoolean("showHistory", false)) }
    var labExpanded by remember { mutableStateOf(prefs.getBoolean("labExpanded", false)) }
    Card(colors = CardDefaults.cardColors(
        containerColor = MockLabContrast.surface,
        contentColor = MockLabContrast.foreground),
        border = BorderStroke(1.dp, Color(0xFF26E1AC)),
        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            val toggleLab: () -> Unit = {
                labExpanded = !labExpanded
                prefs.edit().putBoolean("labExpanded", labExpanded).apply()
            }
            val largeLabHeader = MockLabContrast.stackedHeader(
                androidx.compose.ui.platform.LocalConfiguration.current.fontScale,
                androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
            )
            if (largeLabHeader) {
                Column(Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Лаборатория D2K / DoQ",
                        modifier = Modifier.fillMaxWidth(),
                        color = MockLabContrast.foreground,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("Только тестовый сервер · реальный Cudy не затрагивается",
                        color = Color(0xFFB6C9DE),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 3)
                    TextButton(onClick = toggleLab,
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(if (labExpanded) "Свернуть" else "Открыть",
                            color = MockLabContrast.action)
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Лаборатория D2K / DoQ",
                            color = MockLabContrast.foreground,
                            style = MaterialTheme.typography.titleMedium)
                        Text("Только тестовый сервер · реальный Cudy не затрагивается",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB6C9DE))
                    }
                    TextButton(onClick = toggleLab) {
                        Text(if (labExpanded) "Свернуть" else "Открыть",
                            color = MockLabContrast.action)
                    }
                }
            }
            if (labExpanded) {
            Text("Только Android Emulator · тестовый SSH 10.0.2.2:2223",
                style = MaterialTheme.typography.bodySmall, color = Color(0xFFB6C9DE))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ServiceActionPlan.Service.entries.forEach { item ->
                    FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = service == item, enabled = !busy,
                        onClick = { service = item }, label = { Text(item.title) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ServiceActionPlan.Action.entries.forEach { item ->
                    FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = action == item, enabled = !busy,
                        onClick = { action = item }, label = { Text(item.title) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("" to "Обычный", "FAIL" to "Отказ",
                    "BAD_PID" to "Нет PID").forEach { (value, label) ->
                    FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = fault == value, enabled = !busy,
                        onClick = { fault = value }, label = { Text(label) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("DROP_AFTER_SEND" to "Обрыв SSH",
                    "READ_TIMEOUT" to "Нет ответа").forEach { (value, label) ->
                    FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = fault == value, enabled = !busy,
                        onClick = { fault = value }, label = { Text(label) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("EXTERNAL_CHANGE" to "Чужое изменение",
                    "SLOW_READ" to "Задержка").forEach { (value, label) ->
                    FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = fault == value, enabled = !busy,
                        onClick = { fault = value }, label = { Text(label) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = fault == "AFTER_READ_RACE", enabled = !busy,
                    onClick = { fault = "AFTER_READ_RACE" },
                    label = { Text("Гонка перед командой") })
                FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = fault == "SSH_STALL", enabled = !busy,
                    onClick = { fault = "SSH_STALL" },
                    label = { Text("Зависание SSH (6 с)") })
            }
            Button(enabled = !busy, onClick = {
                busy = true
                report = "Проверка SSH mock…"
                val selectedService = service
                val selectedAction = action
                val injection = fault
                Thread({
                    val text = runCatching {
                        MockOnlySshTransport().use { transport ->
                            transport.nextFault = injection.ifBlank { null }
                            val result = ServiceRecoveryEngine.run(transport, selectedService, selectedAction)
                            buildString {
                                append("Результат: ").append(
                                    when (result.status) {
                                        ServiceRecoveryEngine.Status.SUCCESS -> "Действие подтверждено"
                                        ServiceRecoveryEngine.Status.PRECHECK_FAILED ->
                                            if (result.events.lastOrNull()?.contains("Atomic expected-state") == true)
                                                "Конфликт: состояние изменилось, команда отменена"
                                            else "Не пройдена предварительная проверка"
                                        ServiceRecoveryEngine.Status.COMMAND_FAILED -> "Команда отклонена"
                                        ServiceRecoveryEngine.Status.VERIFY_FAILED -> "Результат не подтверждён"
                                        ServiceRecoveryEngine.Status.ROLLED_BACK -> "Исходное состояние восстановлено"
                                        ServiceRecoveryEngine.Status.ROLLBACK_FAILED -> "Восстановление не удалось"
                                    }
                                )
                                append("\nДо: ").append(result.before?.let(::mockStateLabel) ?: "нет данных")
                                append("\nПосле: ").append(result.after?.let(::mockStateLabel) ?: "нет данных")
                                append("\nЭтапов проверки: ").append(result.events.size)
                            }
                        }
                    }.getOrElse { "Ошибка тестовой SSH-сессии: ${it.javaClass.simpleName}" }
                    Handler(Looper.getMainLooper()).post {
                        report = text
                        busy = false
                        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                        val outcome = text.lineSequence().firstOrNull().orEmpty().take(90)
                        val entry = "$timestamp · ${selectedService.title} / ${selectedAction.title} · $outcome"
                        recentRuns = MockLabHistory.append(recentRuns, entry)
                        prefs.edit().putString("entries", recentRuns.joinToString("\n")).apply()
                    }
                }, "cm-local-mock-only").start()
            }, modifier = Modifier.fillMaxWidth()) {
                Text(if (busy) "Проверка…" else "Выполнить только в симуляторе")
            }
            Text(report, modifier = Modifier.fillMaxWidth().height(98.dp),
                maxLines = 4, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = Color(0xFFE3F0FD))
            TextButton(onClick = {
                showHistory = !showHistory
                prefs.edit().putBoolean("showHistory", showHistory).apply()
            }) {
                Text(if (showHistory) "Скрыть журнал" else "Журнал испытаний (${recentRuns.size})")
            }
            if (showHistory) {
                recentRuns.take(6).forEach { entry ->
                    Text(entry, style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB6C9DE))
                }
                if (recentRuns.isEmpty()) {
                    Text("Пока пусто", color = MockLabContrast.foreground,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
            Text("Настоящий роутер не используется.",
                style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFCA8A))
            }
        }
    }
}

private fun mockStateLabel(state: ServiceRecoveryEngine.State): String =
    if (!state.running) "остановлена"
    else "работает, PID " + (state.pid?.toString() ?: "не получен")

/** Debug-only, fixed emulator host/port, known RSA key and fixed test protocol. */
private class MockOnlySshTransport : ServiceRecoveryEngine.ConditionalMockTransport, AutoCloseable {
    private val ssh = SSHClient()
    var nextFault: String? = null
    private var readTimeoutAfterWrite = false
    private var readCount = 0
    init {
        ssh.addHostKeyVerifier(object : HostKeyVerifier {
            override fun findExistingAlgorithms(hostname: String, port: Int): List<String> = emptyList()
            override fun verify(hostname: String, port: Int, key: PublicKey): Boolean {
                val sha = MessageDigest.getInstance("SHA-256").digest(key.encoded)
                return Base64.getEncoder().withoutPadding().encodeToString(sha) ==
                    "ihNj25dJif2pXWmhvGthk60u2ZqL7IRme2SsrK794Ls"
            }
        })
        try {
            ssh.connectTimeout = 3000
            ssh.connect("10.0.2.2", 2223)
            ssh.authPassword("tester", "cmtest")
        } catch (e: Exception) { close(); throw e }
    }
    override fun connected(): Boolean = ssh.isConnected && ssh.isAuthenticated
    override fun close() {
        runCatching { ssh.disconnect() }
        runCatching { ssh.close() }
    }
    private fun exec(cmd: String): Pair<String, Int> =
        ssh.startSession().use { session ->
            session.exec(cmd).use { operation ->
                try {
                    operation.join(3, TimeUnit.SECONDS)
                } catch (e: net.schmizz.sshj.connection.ConnectionException) {
                    if (e.cause is java.util.concurrent.TimeoutException) {
                        throw java.net.SocketTimeoutException("Mock SSH exec exceeded 3 seconds")
                    }
                    throw e
                }
                val status = operation.exitStatus ?: throw java.net.SocketTimeoutException(
                    "Mock SSH command timed out after 3 seconds"
                )
                operation.inputStream.bufferedReader().readText().trim() to status
            }
        }
    override fun scriptAvailable(service: ServiceActionPlan.Service): Boolean {
        // A real six-second pause in the local SSH fixture, before any state write.
        // The SSHJ client must reject it after three seconds without hanging UI.
        if (nextFault == "SSH_STALL") exec("CM_WAIT")
        return exec("CM_SCRIPT ${service.name}") == ("SCRIPT ${service.name} 1" to 0)
    }
    override fun read(service: ServiceActionPlan.Service): ServiceRecoveryEngine.State? {
        if (readTimeoutAfterWrite) throw java.io.IOException("Simulated postcheck timeout")
        readCount++
        // Inject a competing change before the prewrite state read; unlike
        // the requested operation this fixture mutation is never sent to a router.
        if (readCount == 2 && nextFault == "EXTERNAL_CHANGE") {
            exec("CM_ACTION ${service.name} restart")
        }
        if (nextFault == "SLOW_READ") Thread.sleep(400)
        val (reply, code) = exec("CM_READ ${service.name}")
        if (code != 0) return null
        val p = reply.split(' ')
        if (p.size != 4 || p[0] != "STATE" || p[1] != service.name) return null
        val running = when (p[2]) { "1" -> true; "0" -> false; else -> return null }
        val pid = if (p[3] == "-") null else p[3].toIntOrNull() ?: return null
        return ServiceRecoveryEngine.State(running, pid)
    }
    override fun commandIfUnchanged(
        service: ServiceActionPlan.Service,
        action: ServiceActionPlan.Action,
        expected: ServiceRecoveryEngine.State
    ): Boolean? {
        val flag = nextFault
        nextFault = null
        if (flag == "AFTER_READ_RACE") {
            // A competing operation is sent before the atomic mock-side check.
            exec("CM_ACTION ${service.name} restart")
        }
        val injection = if (flag in listOf("DROP_AFTER_SEND", "READ_TIMEOUT",
                "EXTERNAL_CHANGE", "SLOW_READ", "AFTER_READ_RACE")) null else flag
        val cmd = "CM_ACTION_IF ${service.name} ${action.argument} " +
            "${if (expected.running) 1 else 0} ${expected.pid ?: "-"}" +
            if (injection == null) "" else " $injection"
        val (_, status) = exec(cmd)
        if (status == 3) return null
        if (flag == "READ_TIMEOUT") readTimeoutAfterWrite = true
        if (flag == "DROP_AFTER_SEND") {
            close()
            throw java.io.IOException("Mock SSH disconnected after command")
        }
        return status == 0
    }

    override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
        val flag = nextFault
        nextFault = null
        val injection = if (flag in listOf("DROP_AFTER_SEND", "READ_TIMEOUT",
                "EXTERNAL_CHANGE", "SLOW_READ")) null else flag
        val cmd = "CM_ACTION ${service.name} ${action.argument}" +
            if (injection == null) "" else " $injection"
        val accepted = exec(cmd).second == 0
        if (flag == "READ_TIMEOUT") readTimeoutAfterWrite = true
        if (flag == "DROP_AFTER_SEND") {
            close()
            throw java.io.IOException("Mock SSH disconnected after command")
        }
        return accepted
    }
}
