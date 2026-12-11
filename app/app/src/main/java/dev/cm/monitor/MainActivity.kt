package dev.cm.monitor

import android.os.Bundle
import android.os.Build
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale
import java.util.concurrent.Executors

private val bg = Color(AuroraPalette.background)
private val card = Color(AuroraPalette.surface)
private val mint = Color(0xFF26E1AC)
private val worker = Executors.newSingleThreadExecutor()
// Процессы живут в своём потоке: между двумя замерами нужна пауза, и она не
// должна задерживать обычный опрос телеметрии.
private val processWorker = Executors.newSingleThreadExecutor()

private const val ALERT_CHANNEL_ID = "cm_alerts"

/** Сколько процессов просить у агента: нужен полный список, а не «топ-20». */
private const val PROCESS_LIMIT = 200

/** Пауза между двумя замерами, из которых считается процент CPU. */
private const val PROCESS_BASELINE_DELAY_MS = 1500L

// Configuration-only retention for an in-progress SSH secret. Never saved in
// Android Bundle, logs, files or SavedStateHandle; cleared when activity finishes.
internal class SshDraftViewModel : ViewModel() {
    val passwordState = mutableStateOf("")
    val agentTokenState = mutableStateOf("")
    var initialized = false

    override fun onCleared() {
        passwordState.value = ""
        agentTokenState.value = ""
        super.onCleared()
    }
}

/**
 * Retain explicit SSH editor navigation only across configuration changes.
 * Never persist this UI navigation flag to Android saved-state bundles: after
 * process recreation, a saved router should land on the read-only overview.
 */
internal class SshEditorNavigationViewModel : ViewModel() {
    var initialized = false
    val editorOpen = mutableStateOf(true)
}

class MainActivity : ComponentActivity() {
    private var foreground by mutableStateOf(true)
    // Ссылка cm-aurora://connect: заполняет форму одним тапом.
    private var deepLink by mutableStateOf<String?>(null)
    private var notificationsAllowed by mutableStateOf(true)

    private fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 42) notificationsAllowed = notificationsGranted()
    }

    override fun onResume() {
        super.onResume()
        foreground = true
    }

    override fun onPause() {
        foreground = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink = intent.dataString
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deepLink = intent?.dataString
        val client = RouterClient(applicationContext)
        val agentClient = AgentClient()
        val github = GitHubFeatures(applicationContext)
        val profileStore = RouterProfileStore(applicationContext)
        val rememberedRouter = profileStore.load()
        val transientDraft = ViewModelProvider(this)[SshDraftViewModel::class.java]
        val editorNavigation = ViewModelProvider(this)[SshEditorNavigationViewModel::class.java]
        if (!editorNavigation.initialized) {
            editorNavigation.editorOpen.value = SshLandingPolicy.needsEditor(
                hasSavedRouter = rememberedRouter != null
            )
            editorNavigation.initialized = true
        }
        if (!transientDraft.initialized) {
            transientDraft.passwordState.value = rememberedRouter?.password ?: ""
            transientDraft.agentTokenState.value = rememberedRouter?.token ?: ""
            transientDraft.initialized = true
        }
        // Only persist credentials when they actually change, never on every telemetry poll.
        var lastSavedProfile = rememberedRouter
        val requestInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
        val uiPreferences = getSharedPreferences("cm_display", MODE_PRIVATE)
        // История выключена по умолчанию: файл не создаётся, пока её не включат.
        val historyPreferences = getSharedPreferences("cm_history", MODE_PRIVATE)
        val alertPreferences = getSharedPreferences("cm_alerts", MODE_PRIVATE)
        // Уведомления: канал создаётся один раз, правила по умолчанию включены.
        val alertEngine = AlertEngine()
        val notificationManager = getSystemService(android.app.NotificationManager::class.java)
        notificationManager?.createNotificationChannel(
            android.app.NotificationChannel(
                ALERT_CHANNEL_ID, "События роутера",
                android.app.NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Перегрев, падение службы, потеря связи" }
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 42)
        }
        notificationsAllowed = notificationsGranted()
        val historyStore = HistoryStore(java.io.File(filesDir, "history/telemetry.csv"))
        // Сборка тестера не ходит в инфраструктуру владельца.
        val testerBuild = BuildConfig.TESTER_BUILD
        val showOwnerUpdates = TesterBuildPolicy.showUpdateSection(testerBuild)
        @Suppress("DEPRECATION")
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: "0.1.2"
        setContent {
            var githubTokenInput by remember { mutableStateOf("") }
            var githubHasToken by remember { mutableStateOf(github.hasToken()) }
            var diagnosticsEnabled by remember { mutableStateOf(github.reportingEnabled()) }
            var githubStatus by remember { mutableStateOf("Обновления проверяются по GitHub. Автоотчёты — в приватный CM.") }
            var update by remember { mutableStateOf<CmUpdate?>(null) }
            var hasUpdateFile by remember { mutableStateOf(false) }
            var githubBusy by remember { mutableStateOf(false) }
            fun checkForUpdate() {
                if (githubBusy) return
                githubBusy = true
                githubStatus = "Проверяем доступные версии…"
                worker.execute {
                    try {
                        val found = github.latestUpdate(version)
                        runOnUiThread {
                            update = found
                            githubStatus = if (found == null) "Обновлений нет ($version)" else "Новая версия CM ${found.version}"
                            githubBusy = false
                        }
                    } catch (e: Exception) {
                        runOnUiThread { githubStatus = "Проверка обновлений: ${e.message ?: "ошибка сети"}"; githubBusy = false }
                    }
                }
            }
            fun downloadUpdate() {
                val selected = update ?: return
                if (githubBusy) return
                githubBusy = true
                githubStatus = "Загружаем CM ${selected.version}…"
                worker.execute {
                    try {
                        github.fetchApk(selected)
                        runOnUiThread {
                            hasUpdateFile = true
                            githubBusy = false
                            githubStatus = "APK загружен. Подтверди установку Android."
                            try { github.installDownloadedApk() } catch (e: Exception) {
                                githubStatus = "Запуск установки: ${e.message}"
                            }
                        }
                    } catch (e: Exception) {
                        runOnUiThread { githubBusy = false; githubStatus = "Не удалось загрузить: ${e.message}" }
                    }
                }
            }
            var routerName by rememberSaveable { mutableStateOf(rememberedRouter?.name ?: TesterBuildPolicy.defaultRouterName()) }
            var host by rememberSaveable { mutableStateOf(rememberedRouter?.host ?: "") }
            var portText by rememberSaveable { mutableStateOf(rememberedRouter?.port?.toString() ?: "22") }
            var username by rememberSaveable { mutableStateOf(rememberedRouter?.username ?: "admin") }
            // Retained in memory only during configuration changes; not in saved state.
            var password by transientDraft.passwordState
            var agentToken by transientDraft.agentTokenState
            var connectionMode by rememberSaveable { mutableStateOf(rememberedRouter?.mode ?: SavedRouter.MODE_SSH) }
            var agentUrl by rememberSaveable { mutableStateOf(rememberedRouter?.baseUrl ?: "") }
            var rememberRouter by rememberSaveable { mutableStateOf(true) }
            var savedRouter by remember { mutableStateOf(rememberedRouter != null) }
            var showConnectionSettings by editorNavigation.editorOpen
            var connectionFormError by rememberSaveable { mutableStateOf<String?>(null) }
            var confirmProfileDeletion by rememberSaveable { mutableStateOf(false) }
            // Мастер первого запуска: показывается, пока не настроено подключение.
            var wizardStep by rememberSaveable { mutableIntStateOf(0) }
            var wizardActive by rememberSaveable {
                mutableStateOf(!uiPreferences.getBoolean("wizard_done", false))
            }
            // Защита от подмены адреса: токен не уходит на новый адрес без подтверждения.
            var endpointWarning by remember { mutableStateOf<String?>(null) }
            var endpointConfirmed by remember { mutableStateOf(false) }
            var status by remember { mutableStateOf("Подключись к роутеру по домашнему Wi-Fi") }
            fun clearConnectionFormError() {
                val previous = connectionFormError
                if (previous != null && status == previous) status = ""
                connectionFormError = null
            }
            var snapshot by remember { mutableStateOf<RouterSnapshot?>(null) }
            var cpuPercent by remember { mutableStateOf<Double?>(null) }
            var transferRate by remember { mutableStateOf<Pair<Double, Double>?>(null) }
            var history by remember { mutableStateOf<List<TelemetryPoint>>(emptyList()) }
            val legacyScrollState = rememberScrollState()
            val overviewScroll = rememberScrollState()
            val servicesScroll = rememberScrollState()
            val historyScroll = rememberScrollState()
            val backupScroll = rememberScrollState()
            val settingsScroll = rememberScrollState()
            var selectedTab by rememberSaveable { mutableIntStateOf(0) }
            var pendingServicePreview by remember {
                mutableStateOf<Pair<ServiceActionPlan.Service, ServiceActionPlan.Action>?>(null)
            }
            var editorExtrasExpanded by rememberSaveable { mutableStateOf(false) }
            var showDetails by remember { mutableStateOf(false) }
            var showGithubSettings by remember { mutableStateOf(false) }
            // Показ шаблона отчёта об ошибке: что именно уйдёт на GitHub.
            var showDiagnosticPreview by remember { mutableStateOf(false) }
            var lastFetchAt by remember { mutableStateOf<Long?>(null) }
            var fetchLatencyMs by remember { mutableStateOf<Long?>(null) }
            var lastSampleTime by remember { mutableStateOf<String?>(null) }
            var lastEndpoint by remember { mutableStateOf<String?>(null) }
            // Preserve an unapproved host-key prompt across rotation/font changes.
            // Only endpoint and public key fingerprint are saved; SSH passwords are not.
            val pendingSaver = remember {
                listSaver<Triple<String, Int, String>?, String>(
                    save = { pendingValue ->
                        pendingValue?.let {
                            listOf(it.first, it.second.toString(), it.third)
                        } ?: emptyList()
                    },
                    restore = { values ->
                        if (values.size == 3) values[1].toIntOrNull()?.let { port ->
                            Triple(values[0], port, values[2])
                        } else null
                    }
                )
            }
            var pending by rememberSaveable(stateSaver = pendingSaver) {
                mutableStateOf<Triple<String, Int, String>?>(null)
            }
            var busy by remember { mutableStateOf(false) }
            var autoRefresh by remember { mutableStateOf(false) }
            var refreshSeconds by remember { mutableIntStateOf(PollingPolicy.normalize(uiPreferences.getInt("refresh_seconds", 5))) }
            var consecutiveFailures by remember { mutableIntStateOf(0) }
            var processState by remember { mutableStateOf(ProcessScreenState()) }
            // Предыдущий замер процессов: без него процент CPU не посчитать.
            var processBaseline by remember { mutableStateOf<ProcessSample?>(null) }
            var historyEnabled by remember { mutableStateOf(historyPreferences.getBoolean("enabled", false)) }
            var historyRecords by remember { mutableStateOf<List<HistoryRecord>>(emptyList()) }
            var serviceDetailState by remember { mutableStateOf(ServiceDetailState()) }
            var serviceDetailBaseline by remember { mutableStateOf<ServiceDetail?>(null) }
            var securityState by remember { mutableStateOf(SecurityScreenState()) }
            var confirmTokenRotation by remember { mutableStateOf(false) }
            var networkState by remember { mutableStateOf(NetworkScreenState()) }
            var auditState by remember { mutableStateOf(AuditScreenState()) }
            var logState by remember { mutableStateOf(AgentLogState()) }
            var alertSettings by remember {
                mutableStateOf(
                    AlertSettings(
                        temperature = alertPreferences.getBoolean("temperature", true),
                        temperatureLimitC = AlertSettings.normalizeLimit(
                            alertPreferences.getFloat("limit", 80f).toDouble()),
                        serviceDown = alertPreferences.getBoolean("service_down", true),
                        connectionLost = alertPreferences.getBoolean("connection_lost", true),
                        quietHours = QuietHours(
                            enabled = alertPreferences.getBoolean("quiet", false),
                            startHour = alertPreferences.getInt("quiet_start", 23),
                            endHour = alertPreferences.getInt("quiet_end", 8)
                        ),
                        perHourLimit = AlertSettings.normalizePerHour(
                            alertPreferences.getInt("per_hour", 6))
                    )
                )
            }
            // Время отправленных уведомлений: лимит в час считается по нему.
            val sentAlerts = remember { mutableStateListOf<Long>() }
            /** Сохраняет настройки уведомлений: они переживают перезапуск приложения. */
            fun saveAlertSettings(next: AlertSettings) {
                alertSettings = next
                alertPreferences.edit()
                    .putBoolean("temperature", next.temperature)
                    .putFloat("limit", next.temperatureLimitC.toFloat())
                    .putBoolean("service_down", next.serviceDown)
                    .putBoolean("connection_lost", next.connectionLost)
                    .putBoolean("quiet", next.quietHours.enabled)
                    .putInt("quiet_start", next.quietHours.startHour)
                    .putInt("quiet_end", next.quietHours.endHour)
                    .putInt("per_hour", next.perHourLimit)
                    .apply()
            }
            // Резервная копия настроек: в файл уходят только несекретные настройки.
            var settingsBackupStatus by remember { mutableStateOf<String?>(null) }
            var pendingExportText by remember { mutableStateOf("") }
            /** Профиль для копии: те же поля, что в форме, но без пароля и токена. */
            fun backupRouterOfForm(): BackupRouterProfile? {
                val name = routerName.trim()
                if (name.isEmpty()) return null
                return if (connectionMode == SavedRouter.MODE_AGENT) {
                    val url = agentUrl.trim()
                    if (url.isEmpty()) null
                    else BackupRouterProfile(name, SavedRouter.MODE_AGENT, "", 0, "", url)
                } else {
                    val address = host.trim()
                    if (address.isEmpty()) null
                    else BackupRouterProfile(
                        name, SavedRouter.MODE_SSH, address,
                        portText.toIntOrNull() ?: 22, username.trim(), "")
                }
            }
            fun currentSettingsBackup(): SettingsBackup = SettingsBackup(
                router = backupRouterOfForm(),
                refreshSeconds = refreshSeconds,
                historyEnabled = historyEnabled,
                alerts = alertSettings
            )
            /** Применяет копию: настройки сразу, профиль — в форму, секреты — вручную. */
            fun applySettingsBackup(parsed: SettingsBackupResult.Ok) {
                val restored = parsed.backup
                refreshSeconds = restored.refreshSeconds
                uiPreferences.edit().putInt("refresh_seconds", restored.refreshSeconds).apply()
                if (historyEnabled != restored.historyEnabled) {
                    historyEnabled = restored.historyEnabled
                    historyPreferences.edit().putBoolean("enabled", restored.historyEnabled).apply()
                    if (restored.historyEnabled) {
                        worker.execute {
                            val loaded = runCatching {
                                historyStore.load(System.currentTimeMillis())
                            }.getOrDefault(emptyList())
                            runOnUiThread { if (historyEnabled) historyRecords = loaded }
                        }
                    }
                }
                saveAlertSettings(restored.alerts)
                val notes = mutableListOf<String>()
                restored.router?.let { profile ->
                    routerName = profile.name
                    connectionMode = profile.mode
                    if (profile.isAgent) {
                        agentUrl = profile.baseUrl
                        host = ""
                        portText = "22"
                        username = "admin"
                    } else {
                        host = profile.host
                        portText = profile.port.toString()
                        username = profile.username.ifEmpty { "admin" }
                        agentUrl = ""
                    }
                    // Пароль и токен в копии не хранятся: старые значения очищаем,
                    // чтобы они случайно не ушли на другой адрес из файла.
                    password = ""
                    agentToken = ""
                    savedRouter = false
                    // Форма подключения живёт на «Главной», поэтому мало открыть её:
                    // без переключения вкладки пользователь увидел бы только сообщение.
                    showConnectionSettings = true
                    selectedTab = 0
                    notes += if (profile.isAgent) {
                        "Профиль «${profile.name}» восстановлен — введите токен агента."
                    } else {
                        "Профиль «${profile.name}» восстановлен — введите пароль SSH."
                    }
                }
                notes += parsed.warnings
                settingsBackupStatus = (listOf("Настройки загружены") + notes).joinToString(". ")
            }
            val exportSettingsLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri: Uri? ->
                if (uri == null) {
                    settingsBackupStatus = "Сохранение отменено"
                } else {
                    settingsBackupStatus = try {
                        contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(pendingExportText.toByteArray(Charsets.UTF_8))
                        } ?: error("файл недоступен для записи")
                        "Настройки сохранены. Пароль и токен в файл не попали."
                    } catch (e: Exception) {
                        "Не удалось сохранить файл: ${e.message ?: "ошибка доступа"}"
                    }
                }
            }
            val importSettingsLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri == null) {
                    settingsBackupStatus = "Загрузка отменена"
                } else {
                    try {
                        val text = contentResolver.openInputStream(uri)?.use { input ->
                            val buffer = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val read = input.read(chunk)
                                if (read < 0) break
                                total += read
                                if (total > SettingsBackup.MAX_FILE_BYTES) {
                                    error("файл слишком большой для настроек")
                                }
                                buffer.write(chunk, 0, read)
                            }
                            buffer.toString("UTF-8")
                        } ?: error("файл недоступен для чтения")
                        when (val parsed = SettingsBackupCodec.decode(text)) {
                            is SettingsBackupResult.Failed ->
                                settingsBackupStatus = "Файл не принят: ${parsed.reason}"
                            is SettingsBackupResult.Ok -> applySettingsBackup(parsed)
                        }
                    } catch (e: Exception) {
                        settingsBackupStatus =
                            "Не удалось прочитать файл: ${e.message ?: "ошибка доступа"}"
                    }
                }
            }
            // Управление роутером: DNS-серверы, DoH и перезагрузка. Это изменение
            // настроек роутера, поэтому каждая операция подтверждается и попадает
            // в аудит агента; без -allow-control агент отвечает отказом.
            var routerControlState by remember { mutableStateOf(RouterControlState()) }
            var dnsDraft by rememberSaveable { mutableStateOf("") }
            var pendingDnsDelete by remember { mutableStateOf<DnsServerEntry?>(null) }
            var showRebootDialog by remember { mutableStateOf(false) }
            var rebootPhrase by remember { mutableStateOf("") }
            fun loadRouterControl() {
                if (connectionMode != SavedRouter.MODE_AGENT) {
                    routerControlState = routerControlState.copy(
                        available = false, loading = false)
                    return
                }
                if (routerControlState.loading) return
                val base = agentUrl.trim()
                if (base.isEmpty()) {
                    routerControlState = routerControlState.copy(
                        available = true, loading = false,
                        error = "Сначала укажите адрес агента")
                    return
                }
                val token = agentToken
                routerControlState = routerControlState.copy(
                    available = true, loading = true, error = null, status = null)
                processWorker.execute {
                    try {
                        val caps = agentClient.capabilities(base, token)
                        val loaded = agentClient.dnsState(base, token).copy(capabilities = caps)
                        val at = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            .format(java.util.Date())
                        runOnUiThread {
                            routerControlState = loaded.copy(
                                loading = false, error = null, fetchedAt = at)
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            routerControlState = routerControlState.copy(
                                loading = false,
                                error = ConnectionErrorMessage.forUser(e))
                        }
                    }
                }
            }
            /** Выполняет изменение настроек и перечитывает состояние после него. */
            fun mutateRouterControl(
                busyMessage: String,
                success: String,
                action: (String, String) -> Unit
            ) {
                if (connectionMode != SavedRouter.MODE_AGENT) return
                val base = agentUrl.trim()
                val token = agentToken
                if (base.isEmpty()) return
                routerControlState = routerControlState.copy(
                    busy = true, error = null, status = busyMessage)
                processWorker.execute {
                    try {
                        action(base, token)
                        runOnUiThread {
                            routerControlState = routerControlState.copy(
                                busy = false, status = success)
                            loadRouterControl()
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            routerControlState = routerControlState.copy(
                                busy = false, status = null,
                                error = ConnectionErrorMessage.forUser(e))
                        }
                    }
                }
            }
            fun addDnsServer() {
                val address = RouterControl.normalize(dnsDraft) ?: return
                dnsDraft = ""
                mutateRouterControl(
                    busyMessage = "Добавляем $address…",
                    success = "DNS-сервер $address добавлен и сохранён"
                ) { base, token -> agentClient.addDnsServer(base, token, address) }
            }
            fun deleteDnsServer(entry: DnsServerEntry) {
                mutateRouterControl(
                    busyMessage = "Удаляем ${entry.address}…",
                    success = "DNS-сервер ${entry.address} удалён"
                ) { base, token -> agentClient.deleteDnsServer(base, token, entry.address) }
            }
            fun changeDoh(enabled: Boolean) {
                mutateRouterControl(
                    busyMessage = if (enabled) "Включаем DoH…" else "Выключаем DoH…",
                    success = if (enabled) "DNS-over-HTTPS включён" else "DNS-over-HTTPS выключен"
                ) { base, token -> agentClient.setDoh(base, token, enabled) }
            }
            fun rebootRouter() {
                mutateRouterControl(
                    busyMessage = "Отправляем команду перезагрузки…",
                    success = "Роутер перезагружается: связь вернётся через 1–2 минуты"
                ) { base, token -> agentClient.rebootRouter(base, token) }
            }
            /** Показывает системное уведомление; без разрешения молча ничего не делает. */
            fun notifyAlert(alert: Alert) {
                if (!notificationsGranted()) return
                val manager = notificationManager ?: return
                val now = System.currentTimeMillis()
                // Тихие часы и лимит в час проверяются до показа.
                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                if (AlertSchedule.isQuiet(hour, alertSettings.quietHours)) return
                sentAlerts.removeAll { it < now - AlertSchedule.HOUR_MS }
                if (!AlertSchedule.withinLimit(sentAlerts, now, alertSettings.perHourLimit)) return
                sentAlerts.add(now)
                val notification = android.app.Notification.Builder(
                    this@MainActivity, ALERT_CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_notify_error)
                    .setContentTitle(alert.title)
                    .setContentText(alert.text)
                    .setStyle(android.app.Notification.BigTextStyle().bigText(alert.text))
                    .setAutoCancel(true)
                    .build()
                runCatching { manager.notify(alert.kind.ordinal, notification) }
            }
            var confirmRevoke by remember { mutableStateOf(false) }
            // Онбординг: токен создаётся в приложении, проверка — до сохранения.
            var generatedToken by remember { mutableStateOf<String?>(null) }
            var agentCheck by remember { mutableStateOf(AgentCheckState()) }
            var commandCopied by remember { mutableStateOf(false) }
            fun connect(fromEditor: Boolean = false) {
                val agentMode = connectionMode == SavedRouter.MODE_AGENT
                val validationError = if (agentMode) {
                    // https обязателен для всего, кроме локальной отладки:
                    // по открытому http токен ушёл бы открытым текстом.
                    AgentEndpointPolicy.validate(agentUrl)
                } else ConnectionFormValidation.firstError(host, portText, username)
                if (validationError != null) {
                    connectionFormError = validationError
                    status = validationError
                    showConnectionSettings = true
                    selectedTab = 0
                    return
                }
                connectionFormError = null
                // Токен не отправляется на изменившийся адрес без явного согласия.
                if (agentMode && !endpointConfirmed) {
                    val pinned = uiPreferences.getString("pinned_endpoint", null)
                    if (EndpointGuard.needsConfirmation(pinned, agentUrl)) {
                        endpointWarning = EndpointGuard.reason(pinned.orEmpty(), agentUrl)
                        return
                    }
                }
                if (!requestInFlight.compareAndSet(false, true)) return
                val firstConnection = snapshot == null
                if (firstConnection) {
                    busy = true
                    status = if (agentMode) "Подключение к агенту…" else "Подключение по SSH…"
                }
                val h = host.trim()
                val p = portText.toIntOrNull() ?: 0
                val u = username.trim()
                val pw = password
                val endpoint = if (agentMode) agentUrl.trim() else "$h:$p:$u"
                val nameForSave = routerName.trim().ifEmpty { "Домашний роутер" }.take(60)
                val shouldRemember = rememberRouter
                worker.execute {
                    try {
                        val startedAt = android.os.SystemClock.elapsedRealtime()
                        val result = if (agentMode) agentClient.fetch(agentUrl.trim(), agentToken)
                        else client.fetch(h, p, u, pw)
                        val durationMs = android.os.SystemClock.elapsedRealtime() - startedAt
                        val candidate = SavedRouter(
                            nameForSave, h, p, u, pw, connectionMode, agentUrl.trim(), agentToken
                        )
                        val profileSaved = if (!shouldRemember) false else if (lastSavedProfile == candidate) true else {
                            runCatching {
                                profileStore.save(candidate)
                                lastSavedProfile = candidate
                            }.isSuccess
                        }
                        runOnUiThread {
                            consecutiveFailures = 0
                            fetchLatencyMs = durationMs
                            lastSampleTime = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(java.util.Date())
                            if (profileSaved) savedRouter = true
                            // Do not close an open editor on every automatic telemetry poll.
                            if (SshLandingPolicy.shouldCloseEditorAfterSuccessfulPoll(
                                    firstConnection = firstConnection,
                                    fromEditor = fromEditor,
                                    editorOpen = showConnectionSettings)) {
                                showConnectionSettings = false
                                // Automatic first SSH sample never overrides tab choice.
                                if (fromEditor) selectedTab = 0
                            }
                            val old = if (endpoint == lastEndpoint) snapshot else null
                            if (old != null) {
                                cpuPercent = TelemetryMath.cpuPercent(
                                    old.cpuTotalTicks, old.cpuIdleTicks,
                                    result.cpuTotalTicks, result.cpuIdleTicks
                                )
                                val now = android.os.SystemClock.elapsedRealtime()
                                val elapsed = now - (lastFetchAt ?: now)
                                // WAN-only rate: bridge + VLAN + NIC totals overlap.
                                // If the default-route interface switches, wait for
                                // a new baseline rather than displaying a false spike.
                                transferRate = WanTrafficSelection.rateBeforeAfter(
                                    old, result, elapsed)
                            }
                            if (old == null) { cpuPercent = null; transferRate = null }
                            lastEndpoint = endpoint
                            lastFetchAt = android.os.SystemClock.elapsedRealtime()
                            snapshot = result
                            // Правила уведомлений проверяются на каждом замере.
                            alertEngine.evaluate(
                                alertSettings, result, 0, System.currentTimeMillis()
                            ).forEach { notifyAlert(it) }
                            history = TelemetryHistory.append(history,
                                TelemetryPoint(cpuPercent,
                                    result.memoryUsedPercent.takeIf { result.memoryAvailableKnown },
                                    result.loadAverage.split(" ").firstOrNull()?.toDoubleOrNull(),
                                    result.temperatureC, transferRate?.first, transferRate?.second))
                            // История пишется только по явному включению в настройках.
                            if (historyEnabled) {
                                val record = HistoryRecord(
                                    atMillis = System.currentTimeMillis(),
                                    cpu = cpuPercent,
                                    ram = result.memoryUsedPercent
                                        .takeIf { result.memoryAvailableKnown },
                                    temp = result.temperatureC,
                                    load1 = result.loadAverage.split(" ")
                                        .firstOrNull()?.toDoubleOrNull(),
                                    rxBps = transferRate?.first,
                                    txBps = transferRate?.second
                                )
                                val before = historyRecords
                                val updated = HistoryBuckets.add(before, record)
                                historyRecords = updated
                                // На диск попадает только новая минутная точка,
                                // а не каждый опрос: флеш не изнашивается впустую.
                                if (updated.size != before.size) {
                                    val point = updated.last()
                                    worker.execute {
                                        runCatching { historyStore.append(point) }
                                    }
                                }
                            }
                            status = if (profileSaved) "Подключено · Роутер сохранён" else "Подключено"
                            // Первое успешное подключение закрывает мастер навсегда.
                            if (wizardActive) {
                                wizardActive = false
                                uiPreferences.edit().putBoolean("wizard_done", true).apply()
                            }
                            // Адрес запоминается: следующая смена потребует подтверждения.
                            if (agentMode) {
                                uiPreferences.edit()
                                    .putString("pinned_endpoint", EndpointGuard.remember(agentUrl))
                                    .apply()
                                endpointConfirmed = false
                            }
                            // A manual refresh must not override the user's paused polling choice.
                            if (firstConnection) autoRefresh = true
                            pending = null
                            if (firstConnection) busy = false
                            requestInFlight.set(false)
                        }
                    } catch (e: UntrustedHostKey) {
                        runOnUiThread {
                            pending = Triple(h, p, e.fingerprint)
                            status = "Подтверди ключ роутера"
                            if (firstConnection) busy = false
                            autoRefresh = false
                            // The previous sample is not a valid rate baseline after an interrupted connection.
                            cpuPercent = null
                            transferRate = null
                            lastEndpoint = null
                            lastFetchAt = null
                            // Mark the outage in history so trends never connect across it.
                            if (history.isNotEmpty() && history.last() != HomeMetricTrend.disconnect) {
                                history = TelemetryHistory.append(history, HomeMetricTrend.disconnect)
                            }
                            requestInFlight.set(false)
                        }
                    } catch (e: Exception) {
                        // Network failures are expected during outages: do not upload their details.
                        val reported = if (!TesterBuildPolicy.allowErrorReports(testerBuild)) false
                            else if (TelemetryFailurePolicy.isExpectedConnectivityFailure(e)) false
                            else try { github.sendErrorReport(e, version) } catch (_: Exception) { false }
                        runOnUiThread {
                            status = ConnectionErrorMessage.forUser(e)
                            if (reported) status += " · Отчёт отправлен в приватный GitHub."
                            if (firstConnection) busy = false
                            // Never display cached rates as live after an SSH failure.
                            // Require two new samples before resuming CPU/WAN rate display.
                            cpuPercent = null
                            transferRate = null
                            lastEndpoint = null
                            lastFetchAt = null
                            // Mark the outage in history so trends never connect across it.
                            if (history.isNotEmpty() && history.last() != HomeMetricTrend.disconnect) {
                                history = TelemetryHistory.append(history, HomeMetricTrend.disconnect)
                            }
                            requestInFlight.set(false)
                            consecutiveFailures++
                            // Потеря связи — событие для уведомления, но не на первом сбое.
                            alertEngine.evaluate(
                                alertSettings, null, consecutiveFailures,
                                System.currentTimeMillis()
                            ).forEach { notifyAlert(it) }
                            // Stop after repeated failures; never hammer the router.
                            if (consecutiveFailures >= 4) {
                                autoRefresh = false
                                status += " · Автоопрос остановлен после 4 ошибок."
                            }
                        }
                    }
                }
            }
            /**
             * Запрос списка процессов у агента.
             *
             * Первый замер сразу дополняется вторым: процент CPU — это разница
             * двух замеров, и без паузы показать нагрузку нечем. Второй запрос
             * идёт в отдельный поток, чтобы не задерживать опрос телеметрии.
             */
            fun loadProcesses() {
                if (connectionMode != SavedRouter.MODE_AGENT) {
                    processState = processState.copy(available = false, loading = false)
                    return
                }
                if (processState.loading) return
                val base = agentUrl.trim()
                if (base.isEmpty()) {
                    processState = processState.copy(
                        available = true, loading = false,
                        error = "Сначала укажите адрес агента")
                    return
                }
                val token = agentToken
                processState = processState.copy(available = true, loading = true, error = null)
                processWorker.execute {
                    try {
                        val previous = processBaseline
                        val first = agentClient.processSample(base, token, PROCESS_LIMIT)
                        // Первый замер сам становится базой для второго: иначе
                        // процент CPU считать не из чего и экран покажет «—».
                        val before: ProcessSample
                        val current: ProcessSample
                        if (previous == null) {
                            before = first
                            Thread.sleep(PROCESS_BASELINE_DELAY_MS)
                            current = agentClient.processSample(base, token, PROCESS_LIMIT)
                        } else {
                            before = previous
                            current = first
                        }
                        val percents = ProcessCpu.percents(before, current)
                        val totalRam = snapshot?.memoryTotalKb ?: 0L
                        val measuredAt = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            .format(java.util.Date())
                        runOnUiThread {
                            processBaseline = current
                            processState = ProcessScreenState(
                                entries = current.entries,
                                cpuPercents = percents,
                                totalRamKb = totalRam,
                                loading = false,
                                error = null,
                                fetchedAt = measuredAt,
                                available = true,
                                needsSecondSample = percents.isEmpty()
                            )
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            processState = processState.copy(
                                loading = false,
                                error = ConnectionErrorMessage.forUser(e))
                        }
                    }
                }
            }
            /**
             * Детали выбранной службы.
             *
             * Первый замер сразу дополняется вторым: процент CPU — это разница
             * двух замеров, и без паузы показать нагрузку службы нечем.
             */
            fun loadServiceDetail() {
                if (connectionMode != SavedRouter.MODE_AGENT) {
                    serviceDetailState = serviceDetailState.copy(
                        available = false, loading = false)
                    return
                }
                if (serviceDetailState.loading) return
                val base = agentUrl.trim()
                if (base.isEmpty()) {
                    serviceDetailState = serviceDetailState.copy(
                        available = true, loading = false,
                        error = "Сначала укажите адрес агента")
                    return
                }
                val token = agentToken
                val target = serviceDetailState.target
                serviceDetailState = serviceDetailState.copy(
                    available = true, loading = true, error = null)
                processWorker.execute {
                    try {
                        val first = agentClient.serviceDetail(base, token, target.key)
                        // Базовая линия годится только для той же службы. Если её
                        // нет, первый замер становится базой, а второй — текущим:
                        // иначе процент CPU не посчитать.
                        val stored = serviceDetailBaseline?.takeIf { it.name == first.name }
                        val before: ServiceDetail?
                        val current: ServiceDetail
                        if (stored == null) {
                            before = first
                            Thread.sleep(PROCESS_BASELINE_DELAY_MS)
                            current = agentClient.serviceDetail(base, token, target.key)
                        } else {
                            before = stored
                            current = first
                        }
                        val percent = ProcessCpu.percent(
                            before?.cpuTicks, current.cpuTicks,
                            before?.totalCpuTicks, current.totalCpuTicks)
                        val measuredAt = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            .format(java.util.Date())
                        runOnUiThread {
                            serviceDetailBaseline = current
                            serviceDetailState = serviceDetailState.copy(
                                detail = current,
                                cpuPercent = percent,
                                loading = false,
                                error = null,
                                fetchedAt = measuredAt,
                                needsSecondSample = percent == null
                            )
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            serviceDetailState = serviceDetailState.copy(
                                loading = false,
                                error = ConnectionErrorMessage.forUser(e))
                        }
                    }
                }
            }
            /**
             * Ротация токена одной операцией.
             *
             * Новый токен придумывает приложение (32 случайных байта), агент
             * записывает его в свой файл и начинает требовать сразу. После успеха
             * новый токен сохраняется в Keystore телефона — иначе следующий опрос
             * получил бы 401.
             */
            fun rotateAgentToken() {
                if (connectionMode != SavedRouter.MODE_AGENT) {
                    securityState = securityState.copy(
                        status = "Ротация доступна только в режиме агента")
                    return
                }
                if (securityState.rotating) return
                val base = agentUrl.trim()
                val current = agentToken
                if (base.isEmpty() || current.isBlank()) {
                    securityState = securityState.copy(
                        status = "Сначала подключитесь к агенту: нужен текущий токен")
                    return
                }
                val next = AgentToken.generate()
                securityState = securityState.copy(rotating = true, status = "Меняем токен…")
                processWorker.execute {
                    try {
                        agentClient.rotateToken(base, current, next)
                        val saved = SavedRouter(
                            routerName.trim().ifEmpty { "Домашний роутер" }.take(60),
                            host.trim(), portText.toIntOrNull() ?: 0, username.trim(),
                            password, connectionMode, base, next
                        )
                        val stored = runCatching { profileStore.save(saved) }.isSuccess
                        val at = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            .format(java.util.Date())
                        runOnUiThread {
                            agentToken = next
                            lastSavedProfile = saved
                            if (stored) savedRouter = true
                            securityState = securityState.copy(
                                rotating = false,
                                status = if (stored)
                                    "Токен обновлён на роутере и в приложении · $at"
                                else "Токен обновлён на роутере, но не сохранён в телефоне · $at"
                            )
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            securityState = securityState.copy(
                                rotating = false,
                                status = "Ротация не выполнена: " +
                                    ConnectionErrorMessage.forUser(e))
                        }
                    }
                }
            }
            /**
             * Проверка адреса и токена до сохранения профиля.
             *
             * Неверный ключ отклоняется сразу и понятным текстом, а верный
             * показывает версию и имя агента: так видно, что попал на свой роутер.
             */
            fun checkAgentConnection() {
                val problem = AgentOnboarding.readyToCheck(agentUrl, agentToken)
                if (problem != null) {
                    agentCheck = AgentCheckState(ok = false, message = problem)
                    return
                }
                if (agentCheck.running) return
                agentCheck = AgentCheckState(running = true)
                val base = agentUrl.trim()
                val token = agentToken
                processWorker.execute {
                    try {
                        val info = agentClient.check(base, token)
                        runOnUiThread {
                            agentCheck = AgentCheckState(
                                ok = true, agentVersion = info.version, hostname = info.hostname)
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            agentCheck = AgentCheckState(
                                ok = false, message = ConnectionErrorMessage.forUser(e))
                        }
                    }
                }
            }
            /**
             * Сеть и клиенты одним запросом к агенту.
             *
             * Список клиентов без интерфейсов бесполезен, поэтому оба запроса
             * идут вместе и показываются как один замер.
             */
            fun loadNetwork() {
                if (connectionMode != SavedRouter.MODE_AGENT) {
                    networkState = networkState.copy(available = false, loading = false)
                    return
                }
                if (networkState.loading) return
                val base = agentUrl.trim()
                if (base.isEmpty()) {
                    networkState = networkState.copy(
                        available = true, loading = false,
                        error = "Сначала укажите адрес агента")
                    return
                }
                val token = agentToken
                networkState = networkState.copy(available = true, loading = true, error = null)
                processWorker.execute {
                    try {
                        val info = agentClient.network(base, token)
                        val clients = agentClient.clients(base, token)
                        val at = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            .format(java.util.Date())
                        runOnUiThread {
                            networkState = NetworkScreenState(
                                info = info,
                                clients = clients,
                                loading = false,
                                error = null,
                                fetchedAt = at,
                                available = true
                            )
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            networkState = networkState.copy(
                                loading = false,
                                error = ConnectionErrorMessage.forUser(e))
                        }
                    }
                }
            }
            /**
             * Журнал операций ведёт агент: приложение только читает записи.
             */
            fun loadAudit() {
                if (connectionMode != SavedRouter.MODE_AGENT) {
                    auditState = auditState.copy(available = false, loading = false)
                    return
                }
                if (auditState.loading) return
                val base = agentUrl.trim()
                if (base.isEmpty()) {
                    auditState = auditState.copy(
                        available = true, loading = false,
                        error = "Сначала укажите адрес агента")
                    return
                }
                val token = agentToken
                auditState = auditState.copy(available = true, loading = true, error = null)
                processWorker.execute {
                    try {
                        val entries = agentClient.audit(base, token)
                        val at = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            .format(java.util.Date())
                        runOnUiThread {
                            auditState = AuditScreenState(
                                entries = entries, loading = false, error = null,
                                fetchedAt = at, available = true)
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            auditState = auditState.copy(
                                loading = false,
                                error = ConnectionErrorMessage.forUser(e))
                        }
                    }
                }
            }

            /**
             * Удаление профиля и отзыв ключа одним действием.
             *
             * Если агент недоступен, профиль всё равно удаляется с телефона:
             * «забыть ключ» должно работать и без связи. Об этом честно сказано
             * в сообщении, чтобы владелец знал: на роутере доступ ещё открыт.
             */
            fun revokeAccess() {
                if (connectionMode != SavedRouter.MODE_AGENT) {
                    securityState = securityState.copy(
                        status = "Удаление доступно только в режиме агента")
                    return
                }
                if (securityState.revoking) return
                val base = agentUrl.trim()
                val current = agentToken
                if (base.isEmpty() || current.isBlank()) {
                    securityState = securityState.copy(
                        status = "Сначала подключитесь к агенту")
                    return
                }
                securityState = securityState.copy(
                    revoking = true, status = "Отзываем доступ и удаляем профиль…")
                processWorker.execute {
                    var remoteError: String? = null
                    try {
                        agentClient.revokeAccess(base, current)
                    } catch (e: Exception) {
                        remoteError = ConnectionErrorMessage.forUser(e)
                    }
                    val removed = lastSavedProfile
                    profileStore.clear()
                    removed?.let { client.forgetHost(it.host, it.port) }
                    worker.execute { runCatching { historyStore.clear() } }
                    val failure = remoteError
                    runOnUiThread {
                        lastSavedProfile = null
                        savedRouter = false
                        rememberRouter = false
                        password = ""
                        agentToken = ""
                        snapshot = null
                        cpuPercent = null
                        transferRate = null
                        history = emptyList()
                        historyRecords = emptyList()
                        processState = ProcessScreenState()
                        processBaseline = null
                        serviceDetailState = ServiceDetailState()
                        serviceDetailBaseline = null
                        networkState = NetworkScreenState()
                        auditState = AuditScreenState()
                        autoRefresh = false
                        consecutiveFailures = 0
                        showConnectionSettings = true
                        selectedTab = 0
                        status = if (failure == null) "Доступ отозван"
                            else "Профиль удалён, доступ на роутере не отозван"
                        securityState = SecurityScreenState(
                            revoked = failure == null,
                            status = if (failure == null) {
                                "Доступ отозван, профиль и ключ удалены с телефона."
                            } else {
                                "Профиль и ключ удалены с телефона. Отозвать доступ " +
                                    "на роутере не удалось: $failure"
                            }
                        )
                    }
                }
            }
            LaunchedEffect(deepLink) {
                val raw = deepLink ?: return@LaunchedEffect
                deepLink = null
                when (val result = AgentDeepLink.parse(raw)) {
                    is DeepLinkResult.Ready -> {
                        connectionMode = SavedRouter.MODE_AGENT
                        agentUrl = result.target.url
                        agentToken = result.target.token
                        result.target.name?.let { routerName = it }
                        agentCheck = AgentCheckState()
                        connectionFormError = null
                        // Ссылка уже всё заполнила: мастер не нужен.
                        wizardActive = false
                        showConnectionSettings = true
                        selectedTab = 0
                        status = "Адрес и токен из ссылки. Проверьте подключение."
                    }
                    is DeepLinkResult.Invalid -> {
                        connectionFormError = result.reason
                        status = result.reason
                        showConnectionSettings = true
                        selectedTab = 0
                    }
                    DeepLinkResult.NotOurs -> Unit
                }
            }
            /**
             * Хвост журнала ошибок агента.
             *
             * Файл на роутере пишется с ротацией, поэтому читать его безопасно:
             * он не растёт бесконечно и не содержит секретов.
             */
            fun loadAgentLog() {
                if (connectionMode != SavedRouter.MODE_AGENT) {
                    logState = logState.copy(available = false, loading = false)
                    return
                }
                if (logState.loading) return
                val base = agentUrl.trim()
                if (base.isEmpty()) {
                    logState = logState.copy(
                        available = true, loading = false,
                        error = "Сначала укажите адрес агента")
                    return
                }
                val token = agentToken
                logState = logState.copy(available = true, loading = true, error = null)
                processWorker.execute {
                    try {
                        val lines = agentClient.logs(base, token)
                        val at = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            .format(java.util.Date())
                        runOnUiThread {
                            logState = AgentLogState(
                                lines = lines, loading = false, error = null,
                                fetchedAt = at, available = true)
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            logState = logState.copy(
                                loading = false,
                                error = ConnectionErrorMessage.forUser(e))
                        }
                    }
                }
            }
            LaunchedEffect(Unit) {
                if (TesterBuildPolicy.autoCheckUpdates(testerBuild)) checkForUpdate()
                if (rememberedRouter != null) connect()
                // История читается один раз при запуске и только если включена.
                if (historyEnabled) {
                    worker.execute {
                        val loaded = runCatching {
                            historyStore.load(System.currentTimeMillis())
                        }.getOrDefault(emptyList())
                        runOnUiThread { if (historyEnabled) historyRecords = loaded }
                    }
                }
            }
            // Explicitly opening the SSH editor starts at the form, not at the
            // old telemetry scroll position. GitHub settings keep their own jump.
            LaunchedEffect(showConnectionSettings, selectedTab, showGithubSettings) {
                if (showConnectionSettings && selectedTab == 0 && !showGithubSettings) {
                    legacyScrollState.scrollTo(0)
                }
            }
            LaunchedEffect(selectedTab, showGithubSettings, showConnectionSettings) {
                if (selectedTab == 0 && showGithubSettings && showConnectionSettings) {
                    delay(350)
                    legacyScrollState.animateScrollTo(legacyScrollState.maxValue)
                }
            }
            LaunchedEffect(autoRefresh, snapshot, busy, refreshSeconds,
                consecutiveFailures, foreground, showConnectionSettings) {
                if (PollingPolicy.canAutoPoll(foreground, autoRefresh, snapshot != null,
                        busy, showConnectionSettings)) {
                    delay(PollingPolicy.delayMs(refreshSeconds, consecutiveFailures))
                    connect()
                }
            }
            MaterialTheme(colorScheme = darkColorScheme(
                primary = mint, onPrimary = bg, background = bg, onBackground = Color.White,
                surface = card, onSurface = Color.White, onSurfaceVariant = Color(AuroraPalette.secondary),
                surfaceVariant = card, outline = Color(0xFF71839C)
            )) {
                pending?.let { (pendingHost, pendingPort, fingerprint) ->
                    AlertDialog(
                        onDismissRequest = {
                            pending = null
                            autoRefresh = false
                            status = "Подключение отменено: SSH-ключ не принят"
                        },
                        title = { Text("Новый SSH-ключ") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Сверь отпечаток ключа с роутером. Без подтверждения доступ запрещён. После принятия ключа приложение подключится по SSH.")
                                Text("Адрес: $pendingHost:$pendingPort",
                                    style = MaterialTheme.typography.bodySmall)
                                Text(fingerprint, style = MaterialTheme.typography.bodySmall)
                            }
                        },
                        confirmButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = {
                                client.approve(pendingHost, pendingPort, fingerprint)
                                pending = null
                                status = "Ключ принят. Подключение…"
                                connect(fromEditor = true)
                            }) { Text("Принять ключ") }
                        },
                        dismissButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = {
                                pending = null
                                autoRefresh = false
                                status = "Подключение отменено: SSH-ключ не принят"
                            }) { Text("Отмена") }
                        }
                    )
                }
                endpointWarning?.let { message ->
                    AlertDialog(
                        onDismissRequest = { endpointWarning = null },
                        title = { Text("Адрес агента изменился") },
                        text = { Text(message) },
                        confirmButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = {
                                    endpointWarning = null
                                    endpointConfirmed = true
                                    connect()
                                }) { Text("Отправить токен") }
                        },
                        dismissButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = { endpointWarning = null }) { Text("Отмена") }
                        }
                    )
                }
                if (confirmRevoke) {
                    AlertDialog(
                        onDismissRequest = { confirmRevoke = false },
                        title = { Text("Удалить профиль и отозвать ключ?") },
                        text = { Text("Агент перестанет отдавать данные до перезапуска на " +
                            "роутере, профиль и токен будут удалены с телефона. " +
                            "Если связи нет, профиль удалится, но доступ на роутере " +
                            "останется — его закроет только перезапуск агента.") },
                        confirmButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = {
                                    confirmRevoke = false
                                    revokeAccess()
                                }) { Text("Удалить и отозвать") }
                        },
                        dismissButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = { confirmRevoke = false }) { Text("Отмена") }
                        }
                    )
                }
                if (confirmTokenRotation) {
                    AlertDialog(
                        onDismissRequest = { confirmTokenRotation = false },
                        title = { Text("Сменить токен агента?") },
                        text = { Text("Агент запишет новый токен в свой файл и сразу начнёт его " +
                            "требовать. Старый токен перестанет работать в тот же момент: " +
                            "другие устройства с прежним токеном потеряют доступ.") },
                        confirmButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = {
                                    confirmTokenRotation = false
                                    rotateAgentToken()
                                }) { Text("Сменить токен") }
                        },
                        dismissButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = { confirmTokenRotation = false }) { Text("Отмена") }
                        }
                    )
                }
                if (pendingDnsDelete != null) {
                    val entry = pendingDnsDelete!!
                    AlertDialog(
                        onDismissRequest = { pendingDnsDelete = null },
                        title = { Text("Удалить DNS-сервер?") },
                        text = { Text("Из конфигурации роутера будет удалён " +
                            "${entry.address}. Если через него шло разрешение имён, " +
                            "роутер переключится на оставшиеся серверы или на DNS " +
                            "провайдера. Перед изменением агент сохраняет копию " +
                            "конфигурации.") },
                        confirmButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = {
                                    pendingDnsDelete = null
                                    deleteDnsServer(entry)
                                }) { Text("Удалить") }
                        },
                        dismissButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = { pendingDnsDelete = null }) { Text("Отмена") }
                        }
                    )
                }
                if (showRebootDialog) {
                    AlertDialog(
                        onDismissRequest = { showRebootDialog = false },
                        title = { Text("Перезагрузить роутер?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(RouterControl.rebootWarning(routerName))
                                OutlinedTextField(
                                    value = rebootPhrase,
                                    onValueChange = { rebootPhrase = it },
                                    label = { Text("Введите «${RouterControl.REBOOT_PHRASE}»") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                enabled = RouterControl.rebootConfirmed(rebootPhrase),
                                onClick = {
                                    showRebootDialog = false
                                    rebootPhrase = ""
                                    rebootRouter()
                                }) { Text("Перезагрузить") }
                        },
                        dismissButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = {
                                    showRebootDialog = false
                                    rebootPhrase = ""
                                }) { Text("Отмена") }
                        }
                    )
                }
                if (confirmProfileDeletion) {
                    AlertDialog(
                        onDismissRequest = { confirmProfileDeletion = false },
                        title = { Text("Удалить сохранённое подключение?") },
                        text = { Text("Пароль, профиль и доверенный SSH-ключ этого подключения будут удалены с телефона. Текущая сессия завершится. Роутер и его службы не изменятся.") },
                        confirmButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = {
                                if (requestInFlight.get()) {
                                    status = "Дождитесь завершения SSH-опроса и повторите удаление"
                                    confirmProfileDeletion = false
                                } else {
                                    confirmProfileDeletion = false
                                    autoRefresh = false
                                    val removedProfile = lastSavedProfile
                                    profileStore.clear()
                                    removedProfile?.let { client.forgetHost(it.host, it.port) }
                                    lastSavedProfile = null
                                    savedRouter = false
                                    rememberRouter = false
                                    password = ""
                                    pending = null
                                    snapshot = null
                                    cpuPercent = null
                                    transferRate = null
                                    history = emptyList()
                                    lastEndpoint = null
                                    lastFetchAt = null
                                    fetchLatencyMs = null
                                    lastSampleTime = null
                                    consecutiveFailures = 0
                                    processState = ProcessScreenState()
                                    processBaseline = null
                                    historyRecords = emptyList()
                                    worker.execute { runCatching { historyStore.clear() } }
                                    serviceDetailState = ServiceDetailState()
                                    serviceDetailBaseline = null
                                    showConnectionSettings = true
                                    selectedTab = 0
                                    status = "Профиль удалён. Закрываем SSH-сессию…"
                                    worker.execute {
                                        client.close()
                                        runOnUiThread {
                                            if (!savedRouter && snapshot == null)
                                                status = "Профиль удалён, SSH-сессия завершена"
                                        }
                                    }
                                }
                            }) { Text("Удалить") }
                        },
                        dismissButton = {
                            TextButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = { confirmProfileDeletion = false }
                            ) {
                                Text("Отмена")
                            }
                        }
                    )
                }
                Column(Modifier.fillMaxSize().background(bg)
                    .statusBarsPadding().navigationBarsPadding()) {
                    AuroraAppTopBar(
                        version = version,
                        onRefresh = { connect() },
                        onSettings = { showConnectionSettings = true; selectedTab = 0 }
                    )
                    AuroraNavigationBar(selectedTab, onSelect = { selectedTab = it })
                    Box(Modifier.weight(1f)) {
                        if (selectedTab == 0 && wizardActive && snapshot == null && !savedRouter) {
                            Column(
                                Modifier.fillMaxSize().background(bg)
                                    .verticalScroll(legacyScrollState)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                AuroraOnboardingWizard(
                                    step = wizardStep,
                                    url = agentUrl,
                                    token = agentToken,
                                    name = routerName,
                                    check = agentCheck,
                                    busy = busy,
                                    generatedToken = generatedToken,
                                    commandCopied = commandCopied,
                                    onStepChange = { wizardStep = it },
                                    onUrlChange = {
                                        agentUrl = it
                                        clearConnectionFormError()
                                        agentCheck = AgentCheckState()
                                    },
                                    onTokenChange = {
                                        agentToken = it
                                        agentCheck = AgentCheckState()
                                    },
                                    onNameChange = { routerName = it },
                                    onGenerate = {
                                        val next = AgentToken.generate()
                                        agentToken = next
                                        generatedToken = next
                                        commandCopied = false
                                        agentCheck = AgentCheckState()
                                        clearConnectionFormError()
                                    },
                                    onCopyCommand = {
                                        generatedToken?.let { fresh ->
                                            val clipboard = getSystemService(
                                                android.content.ClipboardManager::class.java)
                                            clipboard?.setPrimaryClip(
                                                android.content.ClipData.newPlainText(
                                                    "Aurora Agent",
                                                    AgentOnboarding.installCommand(fresh)))
                                            commandCopied = true
                                        }
                                    },
                                    onCheck = { checkAgentConnection() },
                                    onConnect = {
                                        connectionMode = SavedRouter.MODE_AGENT
                                        connect(fromEditor = true)
                                    },
                                    onManual = { wizardActive = false }
                                )
                            }
                        } else if (selectedTab == 0 && (showConnectionSettings || (snapshot == null && !savedRouter))) {
                Column(
                    Modifier.fillMaxSize().background(bg)
                        .verticalScroll(legacyScrollState).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text("SSH-подключение", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Локальный доступ · профиль и проверка соединения",
                        style = MaterialTheme.typography.labelSmall, color = Color(AuroraPalette.secondary))
                    Card(modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = card, contentColor = Color.White),
                        border = BorderStroke(1.dp, Color(AuroraPalette.outline)),
                        shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    if ((snapshot != null || savedRouter) && !showConnectionSettings) {
                        Card(colors = CardDefaults.cardColors(containerColor = card),
                            modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(routerName.ifBlank { "Домашний роутер" },
                                    color = Color.White, style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold)
                                Text(
                                    (if (connectionMode == SavedRouter.MODE_AGENT) agentUrl
                                    else "$host · SSH $portText") + " · " +
                                        ConnectionFreshness.label(snapshot != null, consecutiveFailures),
                                    color = if (ConnectionFreshness.isLive(snapshot != null, consecutiveFailures)) mint else Color(0xFFFFC27C),
                                    style = MaterialTheme.typography.bodyMedium)
                                Text("Последний замер: ${lastSampleTime ?: "—"} · ${fetchLatencyMs?.let { "${it} мс" } ?: "—"}",
                                    color = Color(AuroraPalette.secondary), style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { showConnectionSettings = true },
                                        modifier = Modifier.weight(1f)) { Text("Настройки") }
                                    Button(onClick = { connect() }, enabled = true,
                                        modifier = Modifier.weight(1f)) {
                                        Text("Обновить", maxLines = 1)
                                    }
                                }
                            }
                        }
                    } else {
                        if (snapshot != null || savedRouter) {
                            TextButton(onClick = { showConnectionSettings = false }) {
                                Text("Вернуться на главную")
                            }
                        }
                        OutlinedTextField(routerName, { routerName = it.take(60) },
                            label = { Text("Имя роутера") }, modifier = Modifier.fillMaxWidth(),
                            singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                SavedRouter.MODE_SSH to "SSH (домашний Wi-Fi)",
                                SavedRouter.MODE_AGENT to "Агент (удалённо)"
                            ).forEach { (value, label) ->
                                FilterChip(
                                    selected = connectionMode == value,
                                    onClick = { connectionMode = value; clearConnectionFormError() },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                        if (connectionMode == SavedRouter.MODE_AGENT) {
                            OutlinedTextField(agentUrl,
                                { agentUrl = it; clearConnectionFormError(); agentCheck = AgentCheckState() },
                                label = { Text("Адрес агента (https://…)") },
                                modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(agentToken,
                                { agentToken = it; agentCheck = AgentCheckState() },
                                label = { Text("Токен агента") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(), singleLine = true)
                            // Токен создаётся в приложении, а не в файле на роутере:
                            // на устройство он попадает одной строкой, которую копирует
                            // сам пользователь. Проверка — до сохранения профиля.
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val next = AgentToken.generate()
                                        agentToken = next
                                        generatedToken = next
                                        commandCopied = false
                                        agentCheck = AgentCheckState()
                                        clearConnectionFormError()
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text("Сгенерировать токен", maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { checkAgentConnection() },
                                    enabled = !agentCheck.running,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text(if (agentCheck.running) "Проверяем…"
                                        else "Проверить подключение",
                                        maxLines = 2, textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Text(agentCheck.describe(),
                                color = when (agentCheck.ok) {
                                    true -> mint
                                    false -> Color(0xFFFFC27C)
                                    null -> Color(AuroraPalette.secondary)
                                },
                                style = MaterialTheme.typography.bodySmall)
                            generatedToken?.let { fresh ->
                                Card(colors = CardDefaults.cardColors(
                                        containerColor = Color(0xFF1D3049), contentColor = Color.White),
                                    border = BorderStroke(1.dp, Color(AuroraPalette.outline)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Новый токен · показывается один раз",
                                            color = Color.White, fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelLarge)
                                        Text(fresh, color = mint,
                                            style = MaterialTheme.typography.bodyMedium)
                                        Text("Вставьте на роутере эту строку — она поставит агента " +
                                            "с этим токеном:",
                                            color = Color(AuroraPalette.secondary),
                                            style = MaterialTheme.typography.labelSmall)
                                        Text(AgentOnboarding.installCommand(fresh),
                                            color = Color(0xFFB9C9DE),
                                            style = MaterialTheme.typography.labelSmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    val clipboard = getSystemService(
                                                        android.content.ClipboardManager::class.java)
                                                    clipboard?.setPrimaryClip(
                                                        android.content.ClipData.newPlainText(
                                                            "Aurora Agent", AgentOnboarding.installCommand(fresh)))
                                                    commandCopied = true
                                                },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp)
                                            ) {
                                                Text(if (commandCopied) "Скопировано"
                                                    else "Скопировать команду",
                                                    maxLines = 2, textAlign = TextAlign.Center,
                                                    style = MaterialTheme.typography.labelMedium)
                                            }
                                            OutlinedButton(
                                                onClick = { generatedToken = null; commandCopied = false },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp)
                                            ) {
                                                Text("Скрыть", maxLines = 1,
                                                    textAlign = TextAlign.Center,
                                                    style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        Text("Токен хранится в Keystore телефона. Потеряли — " +
                                            "сгенерируйте новый и повторите команду.",
                                            color = Color(AuroraPalette.secondary),
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        } else {
                        OutlinedTextField(host, { host = it; clearConnectionFormError() },
                            label = { Text("Локальный IPv4 роутера") },
                            isError = connectionFormError != null && ConnectionFormValidation.hostError(host) != null,
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                        // Give field labels full width on narrow screens or large system fonts.
                        val formConfiguration = LocalConfiguration.current
                        val stackSshIdentityFields =
                            formConfiguration.screenWidthDp < 360 ||
                                formConfiguration.fontScale >= 1.3f
                        if (stackSshIdentityFields) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(portText, { portText = it; clearConnectionFormError() },
                                    label = { Text("SSH порт") },
                                    isError = connectionFormError != null && ConnectionFormValidation.portError(portText) != null,
                                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(username, { username = it; clearConnectionFormError() },
                                    label = { Text("Пользователь") },
                                    isError = connectionFormError != null && ConnectionFormValidation.userError(username) != null,
                                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(portText, { portText = it; clearConnectionFormError() },
                                    label = { Text("SSH порт") },
                                    isError = connectionFormError != null && ConnectionFormValidation.portError(portText) != null,
                                    modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(username, { username = it; clearConnectionFormError() },
                                    label = { Text("Пользователь") },
                                    isError = connectionFormError != null && ConnectionFormValidation.userError(username) != null,
                                    modifier = Modifier.weight(2f), singleLine = true)
                            }
                        }
                        OutlinedTextField(password, { password = it }, label = { Text("SSH пароль") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .toggleable(
                                    value = rememberRouter,
                                    role = Role.Checkbox,
                                    onValueChange = { rememberRouter = it }
                                ),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(checked = rememberRouter, onCheckedChange = null)
                            Text("Запомнить роутер и SSH-вход на этом телефоне",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall, color = Color(AuroraPalette.secondary))
                        }
                        if (savedRouter) {
                            OutlinedButton(
                                onClick = { confirmProfileDeletion = true },
                                modifier = Modifier.fillMaxWidth().heightIn(
                                    min = SshFormActionVisual.heightDp(
                                        LocalConfiguration.current.fontScale).dp),
                                enabled = !busy,
                                shape = RoundedCornerShape(SshFormActionVisual.cornerDp.dp),
                                border = BorderStroke(1.dp, Color(0xFF8D8197)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color(0xFFD9C9D4))
                            ) {
                                SshFormActionIcon(SshFormActionVisual.Kind.DELETE,
                                    color = Color(0xFFD9C9D4), modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Удалить сохранённое подключение",
                                    maxLines = 2)
                            }
                        }
                        Button(onClick = { connect(fromEditor = true) }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth().heightIn(
                                min = SshFormActionVisual.heightDp(
                                    LocalConfiguration.current.fontScale).dp),
                            shape = RoundedCornerShape(SshFormActionVisual.cornerDp.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = mint, contentColor = Color(0xFF071C1B))) {
                            SshFormActionIcon(SshFormActionVisual.Kind.CONNECT,
                                color = Color(0xFF071C1B), modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (busy) "Подключение…" else "Подключиться / Обновить",
                                maxLines = 2)
                        }
                        if (connectionFormError != null) {
                            Text(connectionFormError ?: "",
                                color = Color(0xFFFFC27C),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if ((snapshot == null || (consecutiveFailures > 0 && !busy)) &&
                        status != connectionFormError && status.isNotBlank()) {
                        Text(status, color = if (ConnectionFreshness.isLive(snapshot != null, consecutiveFailures)) mint else Color(0xFFFFC27C))
                    }
                    }
                    }
                    OutlinedButton(onClick = {
                        val expanded = editorExtrasExpanded || showGithubSettings
                        editorExtrasExpanded = !expanded
                        if (expanded) showGithubSettings = false
                    },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp)) {
                        Text(if (editorExtrasExpanded || showGithubSettings) "Скрыть дополнительные настройки"
                            else "Обновления и дополнительные настройки")
                    }
                    if (editorExtrasExpanded || showGithubSettings) {
                    Card(modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = card, contentColor = Color.White),
                        border = BorderStroke(1.dp, Color(AuroraPalette.outline)),
                        shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (snapshot != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Checkbox(checked = autoRefresh, onCheckedChange = { autoRefresh = it })
                            Text("Автообновление", modifier = Modifier.padding(top = 12.dp),
                                color = Color(AuroraPalette.secondary))
                        }
                    }
                    if (snapshot != null && autoRefresh) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PollingPolicy.supportedSeconds.forEach { seconds ->
                                FilterChip(
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    selected = refreshSeconds == seconds,
                                    onClick = {
                                        refreshSeconds = seconds
                                        uiPreferences.edit().putInt("refresh_seconds", seconds).apply()
                                    },
                                    label = { Text("${seconds} с") }
                                )
                            }
                        }
                        if (consecutiveFailures > 0) {
                            Text("Повтор подключения: задержка ${PollingPolicy.delayMs(refreshSeconds, consecutiveFailures) / 1000} с",
                                color = Color(0xFFFFC27C), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    snapshot?.let { s ->
                        Text("Обзор", style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            MiniMetric("Процессор",
                                cpuPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "Замер…",
                                history.map { it.cpu }, Modifier.weight(1f), percentScale = true)
                            MiniMetric("Память",
                                if (s.memoryAvailableKnown)
                                    String.format(Locale.US, "%.1f%%", s.memoryUsedPercent)
                                else "Нет данных",
                                history.map { it.ram }, Modifier.weight(1f), percentScale = true)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            MiniMetric("Температура",
                                s.temperatureC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Нет датчика",
                                history.map { it.temp }, Modifier.weight(1f))
                            MiniMetric("Нагрузка · 1 мин",
                                MonitoringDisplay.loadLabel(s.loadAverage),
                                history.map { it.load1 }, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            MiniMetric("Приём ↓",
                                transferRate?.first?.let(::formatRate) ?: "Замер…",
                                history.map { it.rxBps }, Modifier.weight(1f))
                            MiniMetric("Отдача ↑",
                                transferRate?.second?.let(::formatRate) ?: "Замер…",
                                history.map { it.txBps }, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            ServiceMetric("D2K", s.d2kRunning, Modifier.weight(1f))
                            ServiceMetric("DoQ", s.doqRunning, Modifier.weight(1f))
                        }
                        Text(
                            s.wanInterface?.let { "Скорость WAN · интерфейс: $it" }
                                ?: "WAN не определён · скорость недоступна",
                            color = Color(0xFF9CB7D6), style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { showDetails = !showDetails },
                            modifier = Modifier.fillMaxWidth()) {
                            Text(if (showDetails) "Скрыть подробности" else "Подробные показатели")
                        }
                        if (showDetails) {
                            Metric("Время работы", formatRouterUptime(s.uptimeSeconds), "")
                            Metric("WAN · получено",
                                s.wanRxBytes?.let(::formatBytes) ?: "Нет данных",
                                s.wanInterface ?: "Нет проверенного WAN")
                            Metric("WAN · отправлено",
                                s.wanTxBytes?.let(::formatBytes) ?: "Нет данных",
                                s.wanInterface ?: "Нет проверенного WAN")
                            Metric("Entware /opt",
                                StorageDisplay.usedPercent(s.storageTotalKb, s.storageAvailableKb,
                                    s.storageAvailableKnown),
                                StorageDisplay.usage(s.storageTotalKb, s.storageAvailableKb,
                                    s.storageAvailableKnown).takeIf { it != "Нет данных" } ?: "")
                        }
                    }
                    // Сборка тестера не показывает канал обновлений владельца.
                    if (showOwnerUpdates) {
                    HorizontalDivider()
                    Text("Обновления CM", fontWeight = FontWeight.Bold, color = Color.White)
                    Button(onClick = { checkForUpdate() }, enabled = !githubBusy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (githubBusy) "Проверка / загрузка…" else "Проверить обновления")
                    }
                    update?.let { available ->
                        Text("Доступна версия ${available.version}", color = mint)
                        Button(onClick = { downloadUpdate() }, enabled = !githubBusy && githubHasToken,
                            modifier = Modifier.fillMaxWidth()) { Text("Скачать и установить внутри CM") }
                        if (!githubHasToken) {
                            Text("Для загрузки из GitHub Actions нужен токен с Actions: Read. Или открой сборку в браузере.")
                            TextButton(onClick = {
                                startActivity(Intent(Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/stub11/cudy-monitor-pro/actions/runs/${available.runId}")))
                            }) { Text("Открыть APK на GitHub") }
                        }
                    }
                    if (hasUpdateFile) {
                        OutlinedButton(onClick = {
                            try { github.installDownloadedApk() }
                            catch (e: Exception) { githubStatus = "Не удалось открыть установщик: ${e.message}" }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Продолжить установку загруженного APK") }
                    }
                    OutlinedButton(
                        onClick = { showGithubSettings = !showGithubSettings },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (showGithubSettings) "Скрыть настройки GitHub" else "Диагностика и настройки GitHub") }
                    if (showGithubSettings) {
                    HorizontalDivider()
                    Text("Автодиагностика GitHub", fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Ошибки SSH отправляются только в приватный stub11/CM. Пароли, IP-адреса, SSH-ключи и журналы не передаются.",
                        style = MaterialTheme.typography.bodySmall, color = Color(AuroraPalette.secondary))
                    OutlinedTextField(value = githubTokenInput, onValueChange = { githubTokenInput = it },
                        label = { Text(if (githubHasToken) "Заменить GitHub-токен" else "GitHub-токен: Issues Write + Actions Read") },
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                        singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            try {
                                if (githubTokenInput.isBlank()) error("Введите токен")
                                github.saveToken(githubTokenInput)
                                githubTokenInput = ""
                                githubHasToken = true
                                githubStatus = "Токен защищён Android Keystore"
                            } catch (e: Exception) { githubStatus = "Не удалось сохранить токен: ${e.message}" }
                        }, modifier = Modifier.weight(1f)) { Text("Сохранить") }
                        OutlinedButton(onClick = {
                            github.removeToken()
                            githubHasToken = false
                            diagnosticsEnabled = false
                            github.setReportingEnabled(false)
                            githubTokenInput = ""
                            githubStatus = "Токен удалён"
                        }, modifier = Modifier.weight(1f)) { Text("Удалить токен") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Checkbox(checked = diagnosticsEnabled, enabled = githubHasToken,
                            onCheckedChange = { value ->
                                diagnosticsEnabled = value
                                github.setReportingEnabled(value)
                            })
                        Text("Отправлять новые ошибки SSH автоматически (не чаще раза в сутки " +
                            "на тип). По умолчанию выключено.",
                            modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodySmall,
                            color = Color(AuroraPalette.secondary))
                    }
                    OutlinedButton(onClick = { showDiagnosticPreview = !showDiagnosticPreview },
                        modifier = Modifier.fillMaxWidth()) {
                        Text(if (showDiagnosticPreview) "Скрыть, что уйдёт"
                            else "Показать, что уйдёт в отчёте")
                    }
                    if (showDiagnosticPreview) {
                        Text(DiagnosticReport.preview(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB9C9DE))
                        Text("Это весь отчёт: код ошибки, версия приложения, версия Android, этап и " +
                            "разрешённые названия полей. Адреса, имена, пароли, токены и журналы " +
                            "не отправляются.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(AuroraPalette.secondary))
                    }
                    Text(githubStatus, color = Color(AuroraPalette.secondary))
                    }
                    } // showOwnerUpdates
                    }
                    }
                    }
                    Text("CM $version · SSH без серверного агента", color = Color.Gray)
                }
                        } else {
                            AuroraTabContent(
                                selected = selectedTab,
                                tabScrollState = when (selectedTab) {
                                    0 -> overviewScroll
                                    1 -> servicesScroll
                                    2 -> historyScroll
                                    3 -> backupScroll
                                    else -> settingsScroll
                                },
                                routerName = routerName,
                                host = host,
                                port = portText,
                                connectionLabel = if (connectionMode == SavedRouter.MODE_AGENT) {
                                    "Агент · " + agentUrl.trim()
                                        .removePrefix("https://").removePrefix("http://")
                                        .trimEnd('/')
                                } else "$host · SSH $portText",
                                snapshot = snapshot,
                                lastSampleTime = lastSampleTime,
                                fetchLatencyMs = fetchLatencyMs,
                                connectionFailures = consecutiveFailures,
                                history = history,
                                cpuPercent = cpuPercent,
                                transferRate = transferRate,
                                autoRefresh = autoRefresh,
                                refreshSeconds = refreshSeconds,
                                onAutoRefreshChange = { autoRefresh = it },
                                onRefreshSecondsChange = { seconds ->
                                    refreshSeconds = seconds
                                    uiPreferences.edit().putInt("refresh_seconds", seconds).apply()
                                },
                                version = version,
                                githubStatus = githubStatus,
                                updateAvailable = update != null,
                                onRefresh = { connect() },
                                onEditProfile = {
                                    showConnectionSettings = true
                                    selectedTab = 0
                                },
                                onNavigateServices = { selectedTab = 1 },
                                previewRequest = pendingServicePreview,
                                onPreviewService = { service, action ->
                                    pendingServicePreview = service to action
                                    selectedTab = 1
                                },
                                onPreviewConsumed = { pendingServicePreview = null },
                                onNavigateBackups = { selectedTab = 3 },
                                onNavigateTools = { selectedTab = 4 },
                                onCheckUpdate = { checkForUpdate() },
                                onInstallUpdate = { downloadUpdate() },
                                onOpenGithubSettings = {
                                    showConnectionSettings = true
                                    showGithubSettings = true
                                    selectedTab = 0
                                },
                                processState = processState.forTransport(
                                    connectionMode == SavedRouter.MODE_AGENT),
                                onLoadProcesses = { loadProcesses() },
                                historyEnabled = historyEnabled,
                                historyRecords = historyRecords,
                                onHistoryEnabledChange = { value ->
                                    historyEnabled = value
                                    historyPreferences.edit().putBoolean("enabled", value).apply()
                                    if (value) {
                                        worker.execute {
                                            val loaded = runCatching {
                                                historyStore.load(System.currentTimeMillis())
                                            }.getOrDefault(emptyList())
                                            runOnUiThread {
                                                if (historyEnabled) historyRecords = loaded
                                            }
                                        }
                                    }
                                },
                                onClearHistory = {
                                    historyRecords = emptyList()
                                    worker.execute { runCatching { historyStore.clear() } }
                                },
                                serviceDetailState = serviceDetailState.forTransport(
                                    connectionMode == SavedRouter.MODE_AGENT),
                                onSelectServiceTarget = { target ->
                                    serviceDetailState = serviceDetailState.selectTarget(target)
                                    serviceDetailBaseline = null
                                },
                                onLoadServiceDetail = { loadServiceDetail() },
                                showOwnerUpdates = showOwnerUpdates,
                                networkState = networkState.forTransport(
                                    connectionMode == SavedRouter.MODE_AGENT),
                                onLoadNetwork = { loadNetwork() },
                                auditState = auditState.forTransport(
                                    connectionMode == SavedRouter.MODE_AGENT),
                                onLoadAudit = { loadAudit() },
                                onRevokeAccess = { confirmRevoke = true },
                                logState = logState.forTransport(
                                    connectionMode == SavedRouter.MODE_AGENT),
                                onLoadLog = { loadAgentLog() },
                                alertSettings = alertSettings,
                                notificationsAllowed = notificationsAllowed,
                                onAlertSettingsChange = { saveAlertSettings(it) },
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        requestPermissions(
                                            arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 42)
                                    }
                                },
                                onCheckAgent = { checkAgentConnection() },
                                settingsBackupStatus = settingsBackupStatus,
                                onExportSettings = {
                                    settingsBackupStatus = null
                                    pendingExportText =
                                        SettingsBackupCodec.encode(currentSettingsBackup())
                                    exportSettingsLauncher.launch(SettingsBackupCodec.fileName())
                                },
                                onImportSettings = {
                                    settingsBackupStatus = null
                                    importSettingsLauncher.launch(
                                        arrayOf("application/json", "text/plain"))
                                },
                                routerControlState = routerControlState.forTransport(
                                    connectionMode == SavedRouter.MODE_AGENT),
                                dnsDraft = dnsDraft,
                                onDnsDraftChange = { dnsDraft = it },
                                onLoadRouterControl = { loadRouterControl() },
                                onAddDnsServer = { addDnsServer() },
                                onDeleteDnsServer = { entry -> pendingDnsDelete = entry },
                                onDohChange = { enabled -> changeDoh(enabled) },
                                onRebootRequest = {
                                    rebootPhrase = ""
                                    showRebootDialog = true
                                },
                                agentMode = connectionMode == SavedRouter.MODE_AGENT,
                                agentCheck = agentCheck,
                                securityState = securityState.copy(
                                    agentMode = connectionMode == SavedRouter.MODE_AGENT,
                                    hasToken = agentToken.isNotBlank()
                                ),
                                onRotateToken = { confirmTokenRotation = true }
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun ServiceMetric(title: String, running: Boolean, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = card), modifier = modifier) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = Color(AuroraPalette.secondary), style = MaterialTheme.typography.labelLarge)
            Text(if (running) "Работает" else "Не найден",
                color = if (running) mint else Color(0xFFFFC27C),
                fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Metric(title: String, value: String, subtitle: String) {
    Card(colors = CardDefaults.cardColors(containerColor = card), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Color(AuroraPalette.secondary))
            Text(value, color = mint, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, color = Color(0xFFADC1DB))
        }
    }
}

private fun formatRate(bitsPerSecond: Double): String =
    if (bitsPerSecond >= 1_000_000.0)
        String.format(Locale.US, "%.1f Мб/с", bitsPerSecond / 1_000_000.0)
    else String.format(Locale.US, "%.0f Кб/с", bitsPerSecond / 1000.0)

private fun formatBytes(value: Long): String = when {
    value >= 1_000_000_000 -> String.format(Locale.US, "%.2f ГБ", value / 1_000_000_000.0)
    value >= 1_000_000 -> String.format(Locale.US, "%.1f МБ", value / 1_000_000.0)
    value >= 1_000 -> String.format(Locale.US, "%.1f КБ", value / 1_000.0)
    else -> "$value Б"
}
