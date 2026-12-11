package dev.cm.monitor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

private val auroraBackground = Color(AuroraPalette.background)
private val auroraCard = Color(AuroraPalette.surface)
private val auroraOutline = Color(AuroraPalette.outline)
private val auroraAccent = Color(0xFF34DDF5)
private val secondaryText = Color(AuroraPalette.secondary)

/**
 * Scalable original Aurora vector mark. Unlike the previous placeholder "A",
 * this has the neon overlapping triangular strokes of the approved references.
 */
@Composable
private fun AuroraBrandMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val body = Path().apply {
            moveTo(w * 0.15f, h * 0.78f)
            lineTo(w * 0.49f, h * 0.16f)
            quadraticTo(w * 0.54f, h * 0.08f, w * 0.61f, h * 0.20f)
            lineTo(w * 0.88f, h * 0.78f)
        }
        drawPath(body, Brush.linearGradient(
            listOf(Color(0xFF26DFFF), Color(0xFF7155FD), Color(0xFFD94AF8))),
            style = Stroke(width = w * 0.18f, cap = StrokeCap.Round,
                join = StrokeJoin.Round))
        drawLine(Color(0xFF29DBFF), Offset(w * 0.32f, h * 0.72f),
            Offset(w * 0.70f, h * 0.72f), strokeWidth = w * 0.12f,
            cap = StrokeCap.Round)
    }
}

@Composable
private fun AuroraRouterMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val ink = Color(0xFF73CDFF)
        val w = size.width
        val h = size.height
        val line = w * 0.065f
        for (x in listOf(0.23f, 0.50f, 0.77f)) {
            drawLine(ink, Offset(w * x, h * 0.50f),
                Offset(w * x, h * 0.10f), strokeWidth = line,
                cap = StrokeCap.Round)
        }
        drawRoundRect(color = Color(0xFF234C60),
            topLeft = Offset(w * 0.08f, h * 0.48f),
            size = androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.37f),
            cornerRadius = CornerRadius(w * 0.11f))
        drawRoundRect(color = ink,
            topLeft = Offset(w * 0.08f, h * 0.48f),
            size = androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.37f),
            cornerRadius = CornerRadius(w * 0.11f),
            style = Stroke(width = line))
        drawCircle(Color(0xFF38E39C), radius = w * 0.035f,
            center = Offset(w * 0.25f, h * 0.66f))
        drawCircle(Color(0xFF38E39C), radius = w * 0.035f,
            center = Offset(w * 0.38f, h * 0.66f))
    }
}

internal val auroraTabLabels = listOf("Главная", "Службы", "Мониторинг", "Бэкапы", "Инструменты")

/** Compact functional top header and five horizontal tabs from approved 8492. */
@Composable
internal fun AuroraAppTopBar(
    version: String,
    onRefresh: () -> Unit,
    onSettings: () -> Unit
) {
    val config = LocalConfiguration.current
    val compact = AuroraHeaderLayoutSpec.compact(config.screenWidthDp, config.fontScale)
    val logoDp = AuroraHeaderLayoutSpec.logoDp(config.screenWidthDp, config.fontScale)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .background(auroraBackground).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp)
    ) {
        Box(
            Modifier.size(logoDp.dp)
                .background(Brush.linearGradient(listOf(
                    Color(0xFF252252), Color(0xFF173754), Color(0xFF322054)
                )), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF6758BD), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            AuroraBrandMark(Modifier.size((logoDp - 9).dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("CM Aurora", color = Color.White,
                style = if (compact) MaterialTheme.typography.titleMedium
                else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(
                if (compact) "v$version" else "Мониторинг · Сервисы",
                color = secondaryText,
                fontSize = if (compact) 11.sp else 10.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (AuroraHeaderLayoutSpec.showVersionBadge(config.screenWidthDp, config.fontScale)) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF211C3C),
                border = BorderStroke(1.dp, Color(0xFF7957B2))
            ) {
                Text("v$version", modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    color = Color(0xFFE0D0FF), fontSize = 10.sp, maxLines = 1)
            }
        }
        IconButton(onClick = onRefresh,
            modifier = Modifier.size(48.dp).semantics { contentDescription = "Обновить данные по SSH" }) {
            Canvas(Modifier.size(23.dp)) {
                val stroke = 2.dp.toPx()
                drawArc(auroraAccent, -55f, 285f, false,
                    topLeft = Offset(size.width*.15f, size.height*.15f),
                    size = androidx.compose.ui.geometry.Size(size.width*.7f,size.height*.7f),
                    style = Stroke(stroke, cap = StrokeCap.Round))
                val arrow = Path().apply {
                    moveTo(size.width*.55f,size.height*.12f)
                    lineTo(size.width*.79f,size.height*.12f)
                    lineTo(size.width*.79f,size.height*.36f)
                }
                drawPath(arrow,auroraAccent,style=Stroke(stroke,cap=StrokeCap.Round,join=StrokeJoin.Round))
            }
        }
        IconButton(onClick = onSettings,
            modifier = Modifier.size(48.dp).semantics { contentDescription = "Настройки SSH-подключения" }) {
            AuroraNavIcon(4, false, Modifier.size(23.dp))
        }
    }
}

@Composable
internal fun AuroraNavigationBar(selected: Int, onSelect: (Int) -> Unit) {
    val config = LocalConfiguration.current
    val compact = config.screenWidthDp < 360 || config.fontScale >= 1.3f
    val labels = if (compact) BottomNavigationSpec.compactLabels
        else BottomNavigationSpec.labels
    Row(
        Modifier.fillMaxWidth()
            .background(Color(0xFF111520), RoundedCornerShape(12.dp))
            .padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        labels.forEachIndexed { index, name ->
            val chosen = selected == index
            Column(
                Modifier.weight(1f)
                    .height(BottomNavigationSpec.tabHeightDp(compact).dp)
                    .background(
                        if (chosen) Brush.verticalGradient(
                            listOf(Color(0xFF59338E), Color(0xFF321B60)))
                        else Brush.verticalGradient(
                            listOf(Color(0xFF111520), Color(0xFF111520))),
                        RoundedCornerShape(11.dp))
                    .border(
                        width = if (chosen) 1.dp else 0.dp,
                        color = if (chosen) Color(0xFFBB6EFF) else Color.Transparent,
                        shape = RoundedCornerShape(10.dp))
                    .semantics { contentDescription = BottomNavigationSpec.labels[index] }
                    .clickable { onSelect(index) }
                    .padding(horizontal = 2.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                AuroraNavIcon(index, chosen, Modifier.size(if (compact) 18.dp else 21.dp))
                Text(name, color = if (chosen) Color.White else secondaryText,
                    fontSize = if (compact) 9.sp else 10.sp,
                    maxLines = 1, softWrap = false,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun AuroraTabContent(
    selected: Int,
    tabScrollState: ScrollState,
    routerName: String,
    host: String,
    port: String,
    // Подпись подключения: «SSH · порт 22» или адрес агента. Собирается в
    // Activity, потому что только там известен режим подключения.
    connectionLabel: String,
    snapshot: RouterSnapshot?,
    lastSampleTime: String?,
    fetchLatencyMs: Long?,
    connectionFailures: Int,
    history: List<TelemetryPoint>,
    cpuPercent: Double?,
    transferRate: Pair<Double, Double>?,
    autoRefresh: Boolean,
    refreshSeconds: Int,
    onAutoRefreshChange: (Boolean) -> Unit,
    onRefreshSecondsChange: (Int) -> Unit,
    version: String,
    githubStatus: String,
    updateAvailable: Boolean,
    onRefresh: () -> Unit,
    onEditProfile: () -> Unit,
    onNavigateServices: () -> Unit,
    previewRequest: Pair<ServiceActionPlan.Service, ServiceActionPlan.Action>?,
    onPreviewService: (ServiceActionPlan.Service, ServiceActionPlan.Action) -> Unit,
    onPreviewConsumed: () -> Unit,
    onNavigateBackups: () -> Unit,
    onNavigateTools: () -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenGithubSettings: () -> Unit,
    processState: ProcessScreenState,
    onLoadProcesses: () -> Unit,
    historyEnabled: Boolean,
    historyRecords: List<HistoryRecord>,
    onHistoryEnabledChange: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    serviceDetailState: ServiceDetailState,
    onSelectServiceTarget: (ServiceTarget) -> Unit,
    onLoadServiceDetail: () -> Unit,
    showOwnerUpdates: Boolean,
    securityState: SecurityScreenState,
    onRotateToken: () -> Unit,
    networkState: NetworkScreenState,
    onLoadNetwork: () -> Unit,
    auditState: AuditScreenState,
    onLoadAudit: () -> Unit,
    onRevokeAccess: () -> Unit,
    logState: AgentLogState,
    onLoadLog: () -> Unit,
    alertSettings: AlertSettings,
    notificationsAllowed: Boolean,
    onAlertSettingsChange: (AlertSettings) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onCheckAgent: () -> Unit,
    agentMode: Boolean,
    agentCheck: AgentCheckState,
    // Резервная копия настроек: в файл не попадают пароль и токен.
    settingsBackupStatus: String?,
    onExportSettings: () -> Unit,
    onImportSettings: () -> Unit,
    // Управление роутером: DNS-серверы, DoH и перезагрузка.
    routerControlState: RouterControlState,
    dnsDraft: String,
    onDnsDraftChange: (String) -> Unit,
    onLoadRouterControl: () -> Unit,
    onAddDnsServer: () -> Unit,
    onDeleteDnsServer: (DnsServerEntry) -> Unit,
    onDohChange: (Boolean) -> Unit,
    onRebootRequest: () -> Unit
) {
    var homeDetailsExpanded by rememberSaveable { mutableStateOf(false) }
    var trafficWindow by rememberSaveable { mutableStateOf(90) }
    var trafficExpanded by rememberSaveable { mutableStateOf(false) }
    val shortLandscape = LocalConfiguration.current.screenHeightDp < 420
    val compactWidth = LocalConfiguration.current.screenWidthDp < 360
    Column(
        Modifier.fillMaxSize().background(auroraBackground)
            .verticalScroll(tabScrollState).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(
            if (shortLandscape) 5.dp else if (selected == 0) 6.dp else 8.dp)
    ) {
        if (selected == 0) {
            AuroraHomeRouterDashboard(
                routerName = routerName, connectionLabel = connectionLabel,
                snapshot = snapshot, connectionFailures = connectionFailures,
                lastSampleTime = lastSampleTime, cpuPercent = cpuPercent,
                transferRate = transferRate, history = history,
                onEditProfile = onEditProfile
            )
        }
        // Approved 8488/8490/8491 start with each tab's own content.
        // The full router hero belongs on Home only. The global Settings
        // control and Tools > Connection continue to edit the saved profile.

        when (selected) {
            0 -> {
                // Hero + four real metrics are grouped inside AuroraHomeRouterDashboard.
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            val compactServiceHeader = compactWidth &&
                                LocalConfiguration.current.fontScale >= 1.3f
                            Row(Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AuroraNavIcon(1, true, Modifier.size(20.dp))
                                Text(if (compactServiceHeader) "Службы" else "Службы Smart DNS",
                                    modifier = Modifier.weight(1f),
                                    color = Color.White,
                                    style = if (compactServiceHeader)
                                        MaterialTheme.typography.titleSmall
                                    else MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = onNavigateServices,
                                contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text(if (compactServiceHeader) "Все ›" else "Все службы ›",
                                    color = auroraAccent,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1, softWrap = false)
                            }
                        }
                        val fresh = snapshot?.takeIf { connectionFailures == 0 }
                        AuroraServiceRow("D2K (Smart DNS)", fresh?.d2kRunning,
                            fresh?.d2kPid, ServiceActionPlan.Service.D2K,
                            onNavigateServices, onPreviewService)
                        HorizontalDivider(color = auroraOutline)
                        AuroraServiceRow("DoQ (DNS-over-QUIC)", fresh?.doqRunning,
                            fresh?.doqPid, ServiceActionPlan.Service.DOQ,
                            onNavigateServices, onPreviewService)
                    }
                }
                // Same four actions on both layouts; at 160% make them two rows to prevent clipping.
                AuroraHomeActionStrip(
                    onD2k = {
                        onPreviewService(ServiceActionPlan.Service.D2K,
                            ServiceActionPlan.Action.RESTART)
                    },
                    onDoq = {
                        onPreviewService(ServiceActionPlan.Service.DOQ,
                            ServiceActionPlan.Action.RESTART)
                    },
                    onSsh = onRefresh,
                    onBackups = onNavigateBackups
                )
                Card(modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = auroraCard),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val networkCompact = NetworkTypographySpec.isCompact(
                                LocalConfiguration.current.fontScale,
                                LocalConfiguration.current.screenWidthDp)
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AuroraUtilityIcon(AuroraUtilityGlyph.NETWORK, auroraAccent, Modifier.size(18.dp))
                            Text(NetworkTypographySpec.header(
                                LocalConfiguration.current.fontScale,
                                LocalConfiguration.current.screenWidthDp),
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Bold,
                                style = if (networkCompact)
                                    MaterialTheme.typography.labelLarge
                                else MaterialTheme.typography.titleSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(if (LocalConfiguration.current.fontScale >= 1.3f)
                                "SSH ›" else "SSH-диагностика", color = auroraAccent,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.clickable(onClick = onNavigateTools))
                        }
                        val online = snapshot != null && connectionFailures == 0
                        AuroraNetworkLine("Маршрутизатор",
                            if (online) "SSH доступен" else "Нет связи", online)
                        HorizontalDivider(color = auroraOutline)
                        val wanEvidence = HomeWanEvidence.fromPoll(snapshot, connectionFailures)
                        AuroraNetworkLine("WAN · маршрут IPv4", wanEvidence.routeLabel, false)
                        HorizontalDivider(color = auroraOutline)
                        AuroraNetworkLine("Резервный WAN", wanEvidence.backupLabel, false)
                        HorizontalDivider(color = auroraOutline)
                        AuroraNetworkLine("DNS / DoQ",
                            if (online) MonitoringStatus.serviceLabel(snapshot?.doqRunning, false)
                            else "Нет данных", online && snapshot?.doqRunning == true)
                        HorizontalDivider(color = auroraOutline)
                    }
                }
                AuroraHomeBackupCard(
                    onNavigateBackups = onNavigateBackups,
                    evidence = HomeBackupEvidence.fromVerifiedArchive(null)
                )
                AuroraHomeEvidenceStrip(
                    HomeEvidenceSummary.fromPoll(
                        snapshotPresent = snapshot != null,
                        failedPolls = connectionFailures,
                        d2kRunning = snapshot?.d2kRunning,
                        doqRunning = snapshot?.doqRunning
                    )
                )
                AuroraHomeDetailsPanel(
                    expanded = homeDetailsExpanded,
                    onExpand = { homeDetailsExpanded = !homeDetailsExpanded },
                    history = history,
                    transferRate = transferRate,
                    autoRefresh = autoRefresh,
                    refreshSeconds = refreshSeconds,
                    onEditProfile = onEditProfile,
                    onRefresh = onRefresh,
                    onAutoRefreshChange = onAutoRefreshChange,
                    onRefreshSecondsChange = onRefreshSecondsChange
                )
            }
            1 -> {
                val compactServiceText = compactWidth &&
                    LocalConfiguration.current.fontScale >= 1.3f
                val serviceHeader = ServiceHeaderStatus.fromEvidence(
                    savedName = routerName,
                    snapshotPresent = snapshot != null,
                    failedPolls = connectionFailures
                )
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(if (compactServiceText) "Службы" else "Управление службами",
                            style = if (compactServiceText)
                                MaterialTheme.typography.titleMedium
                            else MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold, color = Color.White,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (compactServiceText) "D2K · DoQ"
                            else "D2K · DoQ · Сервисы роутера",
                            color = secondaryText, style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (serviceHeader.verifiedConnection)
                            Color(0xFF14352D) else Color(0xFF292B38),
                        border = BorderStroke(1.dp,
                            if (serviceHeader.verifiedConnection) Color(0xFF267E56)
                            else auroraOutline)
                    ) {
                        Column(Modifier.widthIn(max = if (compactServiceText) 118.dp else 145.dp)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(serviceHeader.routerLabel, color = secondaryText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(serviceHeader.connectionLabel,
                                color = if (serviceHeader.verifiedConnection)
                                    Color(0xFF4DE6A1) else Color(0xFFFFC27C),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = auroraCard),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (compactServiceText) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AuroraServiceShortcutGlyph(ServiceShortcutGlyph.SSH,
                                    Modifier.size(22.dp))
                                Text("SSH-подключение", color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row(Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(connectionLabel, modifier = Modifier.weight(1f),
                                    color = secondaryText, style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                TextButton(onClick = onEditProfile,
                                    contentPadding = PaddingValues(horizontal = 4.dp)) {
                                    Text("Настроить", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AuroraServiceShortcutGlyph(ServiceShortcutGlyph.SSH,
                                    Modifier.size(25.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("SSH-подключение", color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(connectionLabel + " · " +
                                        (if (snapshot != null && connectionFailures == 0)
                                            "Данные получены" else "Нет актуальных данных"),
                                        color = secondaryText,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(onClick = onEditProfile,
                                    contentPadding = PaddingValues(horizontal = 4.dp)) {
                                    Text("Настроить", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        HorizontalDivider(color = auroraOutline)
                        val evidence = ServiceEvidence.fromPoll(
                            snapshotPresent = snapshot != null,
                            failedPolls = connectionFailures
                        )
                        val checkStates = listOf(
                            evidence.connection, evidence.reading,
                            evidence.rootPermissions, evidence.safeMode,
                            evidence.backupAvailable
                        )
                        val checksFont = LocalConfiguration.current.fontScale
                        val checksWidth = LocalConfiguration.current.screenWidthDp
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ServiceChecksLayout.rows(checksFont, checksWidth).forEach { row ->
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    row.forEach { index ->
                                        AuroraServiceCheck(
                                            ServiceChecksLayout.labels[index],
                                            checkStates[index],
                                            Modifier.weight(1f),
                                            minHeightDp = ServiceChecksLayout.minHeightDp(
                                                checksFont, checksWidth)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(if (compactServiceText) "Только планы · без запуска" else
                    "Действия: предварительный план, без выполнения на роутере",
                    color = Color(0xFFFFC27C), style = MaterialTheme.typography.labelSmall)
                ReadOnlyServiceCard("D2K", snapshot?.d2kRunning,
                    snapshot?.d2kPid, "Фильтрация трафика", connectionFailures > 0,
                    snapshot?.d2kInitPresent, "/opt/etc/init.d/S99d2k",
                    ServiceActionPlan.Service.D2K,
                    serviceUptimeSeconds = snapshot?.d2kServiceUptimeSeconds,
                    initExecutable = snapshot?.d2kInitExecutable,
                    requestedAction = previewRequest?.takeIf {
                        it.first == ServiceActionPlan.Service.D2K }?.second,
                    onRequestConsumed = onPreviewConsumed)
                ReadOnlyServiceCard("DoQ", snapshot?.doqRunning,
                    snapshot?.doqPid, "DNS over QUIC", connectionFailures > 0,
                    snapshot?.doqInitPresent, "/opt/etc/init.d/S56doqd",
                    ServiceActionPlan.Service.DOQ,
                    serviceUptimeSeconds = snapshot?.doqServiceUptimeSeconds,
                    initExecutable = snapshot?.doqInitExecutable,
                    requestedAction = previewRequest?.takeIf {
                        it.first == ServiceActionPlan.Service.DOQ }?.second,
                    onRequestConsumed = onPreviewConsumed)
                AuroraServiceDetailSection(
                    state = serviceDetailState,
                    onSelectTarget = onSelectServiceTarget,
                    onLoad = onLoadServiceDetail
                )
                Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onNavigateBackups),
                    colors = CardDefaults.cardColors(containerColor = auroraCard),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(15.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AuroraServiceShortcutGlyph(ServiceShortcutGlyph.BACKUP,
                            Modifier.size(28.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Резервные копии и восстановление",
                                color = Color.White, fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Не настроено · открыть раздел",
                                color = secondaryText,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Text("›", color = secondaryText, fontSize = 22.sp)
                    }
                }
                AuroraAuditSection(state = auditState, onLoad = onLoadAudit)
                Card(
                    colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ресурсы роутера", fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Время работы: " + (
                                snapshot?.takeIf { connectionFailures == 0 }
                                ?.uptimeSeconds?.let(::formatRouterUptime) ?: "Нет данных"
                            ), color = secondaryText)
                        Text("Хранилище /opt: " + (
                            snapshot?.takeIf { connectionFailures == 0 }?.let {
                                StorageDisplay.usage(it.storageTotalKb, it.storageAvailableKb,
                                    it.storageAvailableKnown)
                            } ?: "Нет данных"
                        ), color = secondaryText)
                        if (connectionFailures > 0) {
                            Text("Нет связи — предыдущие показатели скрыты",
                                color = Color(0xFFFFC27C),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Button(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                    Text("Проверить службы по SSH")
                }
                Text("Проверка только читает состояние процессов и ресурсы роутера. " +
                    "Команды запуска, остановки и обновления пока не реализованы.",
                    color = secondaryText, style = MaterialTheme.typography.bodySmall)
                MockServiceControlPanel()
            }
            2 -> {
                val recent = MonitoringCurrentSample.current(history, snapshot != null && connectionFailures == 0)
                val fresh = snapshot?.takeIf { connectionFailures == 0 }
                Row(Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (LocalConfiguration.current.fontScale >= 1.3f)
                            "Монитор" else "Мониторинг системы",
                        modifier = Modifier.weight(1f),
                        color = Color.White, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (fresh != null) "● Данные SSH" else "○ Нет связи",
                        color = if (fresh != null) Color(0xFF4DE6A1) else secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1)
                }
                Text((if (LocalConfiguration.current.fontScale >= 1.3f)
                        "Сессия: " else "Последние измерения текущей сессии: ") + "${history.size}/${TelemetryHistory.CAPACITY}",
                    color = secondaryText, style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Use the 3x2 reference density only if physical width and
                // font scale leave useful room for each metric. Otherwise 2x3.
                val monitoringColumns = MonitoringMetricGridSpec.columns(
                    LocalConfiguration.current.screenWidthDp,
                    LocalConfiguration.current.fontScale)
                if (monitoringColumns == 3) {
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        MiniMetric("CPU", MonitoringDisplay.percent(recent?.cpu),
                            history.map { it.cpu }, Modifier.weight(1f), percentScale = true)
                        MiniMetric("Память", MonitoringDisplay.percent(recent?.ram),
                            history.map { it.ram }, Modifier.weight(1f), percentScale = true)
                        MiniMetric("Темп.", MonitoringDisplay.temperature(recent?.temp),
                            history.map { it.temp }, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        MiniMetric("Аптайм",
                            fresh?.uptimeSeconds?.let { formatCompactUptime(it) } ?: "—",
                            emptyList(), Modifier.weight(1f))
                        MiniMetric("Приём", MonitoringDisplay.compactRate(recent?.rxBps),
                            history.map { it.rxBps }, Modifier.weight(1f))
                        MiniMetric("Отдача", MonitoringDisplay.compactRate(recent?.txBps),
                            history.map { it.txBps }, Modifier.weight(1f))
                    }
                } else {
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        MiniMetric("Аптайм",
                            fresh?.uptimeSeconds?.let { formatCompactUptime(it) } ?: "—",
                            emptyList(), Modifier.weight(1f))
                        MiniMetric("Темп.", MonitoringDisplay.temperature(recent?.temp),
                            history.map { it.temp }, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        MiniMetric("CPU", MonitoringDisplay.percent(recent?.cpu),
                            history.map { it.cpu }, Modifier.weight(1f), percentScale = true)
                        MiniMetric("Память", MonitoringDisplay.percent(recent?.ram),
                            history.map { it.ram }, Modifier.weight(1f), percentScale = true)
                    }
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        MiniMetric("Приём", MonitoringDisplay.compactRate(recent?.rxBps),
                            history.map { it.rxBps }, Modifier.weight(1f))
                        MiniMetric("Отдача", MonitoringDisplay.compactRate(recent?.txBps),
                            history.map { it.txBps }, Modifier.weight(1f))
                    }
                }
                Card(colors = CardDefaults.cardColors(
                        containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (LocalConfiguration.current.fontScale >= 1.3f)
                                "Трафик" else "Сетевой трафик", color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Сессия SSH", color = secondaryText,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Text("Окно · количество замеров",
                            color = secondaryText,
                            style = MaterialTheme.typography.labelSmall)
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TrafficChartViewport.windows.forEach { count ->
                                FilterChip(selected = trafficWindow == count,
                                    onClick = { trafficWindow = count },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        .semantics { contentDescription = "$count замеров" },
                                    label = { Text("$count", maxLines = 1) })
                            }
                        }
                        val chartHistory = TrafficChartViewport.select(history, trafficWindow)
                        Text("В окне: ${chartHistory.size} · последовательность замеров",
                            color = secondaryText, style = MaterialTheme.typography.labelSmall)
                        AuroraTrafficChart(chartHistory.map { it.rxBps }, chartHistory.map { it.txBps },
                            showAxes = true, expanded = trafficExpanded)
                        OutlinedButton(onClick = { trafficExpanded = !trafficExpanded },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp)) {
                            Text(if (trafficExpanded) "Свернуть график" else "Развернуть график")
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("↓ Приём · ${MonitoringDisplay.rate(recent?.rxBps)}",
                                color = Color(0xFF2EC9FF), style = MaterialTheme.typography.labelSmall)
                            Text("↑ Отдача · ${MonitoringDisplay.rate(recent?.txBps)}",
                                color = Color(0xFFC77BFB), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Card(colors = CardDefaults.cardColors(
                        containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically) {
                            Row(Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AuroraNavIcon(1, true, Modifier.size(20.dp))
                                Text(if (LocalConfiguration.current.fontScale >= 1.3f)
                                    "Службы" else "Службы Smart DNS",
                                    modifier = Modifier.weight(1f),
                                    color = Color.White, fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = onNavigateServices) {
                                Text(if (LocalConfiguration.current.fontScale >= 1.3f)
                                    "Все ›" else "Все службы ›",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1, softWrap = false)
                            }
                        }
                        AuroraNetworkLine("D2K",
                            if (fresh == null) "Нет данных" else
                                MonitoringStatus.serviceLabel(fresh.d2kRunning, false),
                            fresh?.d2kRunning == true)
                        AuroraNetworkLine("DoQ",
                            if (fresh == null) "Нет данных" else
                                MonitoringStatus.serviceLabel(fresh.doqRunning, false),
                            fresh?.doqRunning == true)
                    }
                }
                Text("Нагрузка: ${MonitoringDisplay.load(recent?.load1)} · Графики показывают только историю этой сессии. " +
                    "Данные не сохраняются в облако.",
                    color = secondaryText, style = MaterialTheme.typography.labelSmall)
                AuroraNetworkSection(state = networkState, onLoad = onLoadNetwork)
                AuroraHistorySection(
                    enabled = historyEnabled,
                    onEnabledChange = onHistoryEnabledChange,
                    records = historyRecords,
                    onClear = onClearHistory
                )
                AuroraProcessSection(state = processState, onLoad = onLoadProcesses)
            }
            3 -> {
                val largeFont = LocalConfiguration.current.fontScale >= 1.3f
                Card(modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(52.dp)
                            .background(Color(0xFF203B58), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center) {
                            AuroraUtilityIcon(AuroraUtilityGlyph.BACKUP, auroraAccent, Modifier.size(32.dp))
                        }
                        Column(Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (largeFont) "Резервные копии"
                                else "Резервное копирование и восстановление",
                                color = Color.White, fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = if (largeFont) 2 else 3,
                                overflow = TextOverflow.Ellipsis)
                            Text("Роутер · конфигурация · службы",
                                color = secondaryText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Card(modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF16283A), contentColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFF49616C)),
                    shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AuroraUtilityIcon(AuroraUtilityGlyph.WARNING,
                                Color(0xFFFFC27C), Modifier.size(27.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (largeFont) "Нет копии"
                                    else "Нет подтверждённой копии",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2)
                                Text(BackupEvidenceCopy.UNVERIFIED_ROUTER_ARCHIVES,
                                    color = secondaryText,
                                    style = MaterialTheme.typography.labelSmall)
                            }
                            AuroraStatusPill(if (largeFont) "Нет"
                                else "Нет данных", tone = StatusEvidenceTone.UNKNOWN)
                        }
                        Text("Приложение ещё не создавало и не проверяло архивы роутера.",
                            color = secondaryText,
                            style = MaterialTheme.typography.bodySmall)
                        Button(onClick = {}, enabled = false,
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = Color(0xFF283C64),
                                disabledContentColor = Color(0xFFADBDDA)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            AuroraUtilityIcon(AuroraUtilityGlyph.BACKUP, LocalContentColor.current, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Создать резервную копию",
                                maxLines = 2, style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(onClick = onRefresh,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            AuroraUtilityIcon(AuroraUtilityGlyph.REFRESH, LocalContentColor.current, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Проверить SSH-соединение",
                                maxLines = 2, style = MaterialTheme.typography.labelMedium)
                        }
                        Text("Проверка SSH не создаёт архив.",
                            color = secondaryText,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AuroraBackupDisabledAction(AuroraUtilityGlyph.RESTORE, "Восстановить архив", if (largeFont) "Восст." else "Восстановить",
                        Modifier.weight(1f))
                    AuroraBackupDisabledAction(AuroraUtilityGlyph.FOLDER, "Открыть папку архивов", if (largeFont) "Папка" else "Открыть папку",
                        Modifier.weight(1f))
                    AuroraBackupDisabledAction(AuroraUtilityGlyph.VERIFY, "Проверить целостность архива", if (largeFont) "Проверка" else "Проверить",
                        Modifier.weight(1f))
                }
                Text("Восстановление, доступ к архивам и проверка целостности пока недоступны.",
                    color = secondaryText,
                    style = MaterialTheme.typography.labelSmall)
                Card(modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Информация об архиве",
                            color = Color.White, fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider(color = auroraOutline)
                        AuroraBackupInfoRow("Последний", "Нет данных")
                        HorizontalDivider(color = auroraOutline)
                        AuroraBackupInfoRow("Размер", "Неизвестен")
                        HorizontalDivider(color = auroraOutline)
                        AuroraBackupInfoRow("Проверка", "Не проводилась")
                        HorizontalDivider(color = auroraOutline)
                        AuroraBackupInfoRow("Файлы", "Не обнаружены")
                    }
                }
                Card(modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Стратегия хранения", color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        AuroraBackupStorageRow(AuroraUtilityGlyph.COMPUTER, "ПК (локально)",
                            "Предпочтительное место для полных копий проекта")
                        AuroraBackupStorageRow(AuroraUtilityGlyph.CODE, "GitHub (приватно)",
                            "Исходный код и инструкции; без пользовательских архивов")
                        Text("Это рекомендации по хранению, не подтверждение созданного бэкапа.",
                            color = secondaryText,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
                Card(modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF1D3049), contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("ⓘ  Важно", color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall)
                        Text("Полные копии проекта хранятся на ПК. " +
                            "Эта вкладка пока не создаёт и не восстанавливает архивы роутера.",
                            color = secondaryText,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .background(Color(0xFF1A253A), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AuroraUtilityIcon(AuroraUtilityGlyph.WARNING,
                        Color(0xFFFFC27C), Modifier.size(21.dp))
                    Text(BackupEvidenceCopy.UNVERIFIED_ROUTER_BACKUP,
                        color = secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 2)
                }
                Text("Этап 07 · операции записи пока недоступны",
                    color = secondaryText, style = MaterialTheme.typography.labelSmall)
            }
            4 -> {
                val fresh = snapshot?.takeIf { connectionFailures == 0 }
                val compactTools = LocalConfiguration.current.fontScale >= 1.3f
                Card(colors = CardDefaults.cardColors(
                    containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(if (compactTools) 40.dp else 46.dp)
                            .background(Color(0xFF203B58), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center) {
                            AuroraUtilityIcon(AuroraUtilityGlyph.SETTINGS, auroraAccent, Modifier.size(26.dp))
                        }
                        Column(Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(if (compactTools) "Диагностика"
                                else "Диагностика и настройки",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2, color = Color.White)
                            Text("Подключение · проверки · состояние служб",
                                color = secondaryText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2)
                        }
                    }
                }
                val diagnosticTone = StatusEvidenceTone.fromConnection(
                    fresh != null, connectionFailures)
                val diagnosticColor = when (diagnosticTone) {
                    StatusEvidenceTone.HEALTHY -> Color(0xFF45E6A1)
                    StatusEvidenceTone.FAILURE -> Color(0xFFFF929D)
                    StatusEvidenceTone.UNKNOWN -> Color(0xFFB6C6DB)
                }
                Card(colors = CardDefaults.cardColors(
                    containerColor = when (diagnosticTone) {
                        StatusEvidenceTone.HEALTHY -> Color(0xFF142F33)
                        StatusEvidenceTone.FAILURE -> Color(0xFF372A35)
                        StatusEvidenceTone.UNKNOWN -> Color(0xFF222E3D)
                    }, contentColor = Color.White),
                    border = BorderStroke(1.dp, when (diagnosticTone) {
                        StatusEvidenceTone.HEALTHY -> Color(0xFF28664F)
                        StatusEvidenceTone.FAILURE -> Color(0xFF8F4E61)
                        StatusEvidenceTone.UNKNOWN -> Color(0xFF53667B)
                    }),
                    shape = RoundedCornerShape(17.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        AuroraUtilityIcon(when (diagnosticTone) {
                            StatusEvidenceTone.HEALTHY -> AuroraUtilityGlyph.STATUS_OK
                            StatusEvidenceTone.FAILURE -> AuroraUtilityGlyph.WARNING
                            StatusEvidenceTone.UNKNOWN -> AuroraUtilityGlyph.STATUS_UNKNOWN
                        }, diagnosticColor, Modifier.size(24.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (fresh != null) {
                                if (compactTools) "SSH активно" else "SSH-соединение активно"
                            } else if (connectionFailures > 0) "SSH недоступен"
                                else if (compactTools) "Нет опроса"
                                else "Нет актуального SSH-опроса",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2)
                            Text("Последний опрос: " + (lastSampleTime ?: "Нет данных"),
                                color = secondaryText,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        AuroraStatusPill(if (fresh != null)
                            if (compactTools) "SSH ✓" else "Данные SSH"
                            else if (connectionFailures > 0)
                                if (compactTools) "Ошибка" else "Сбой SSH"
                            else if (compactTools) "Нет" else "Нет данных",
                            StatusEvidenceTone.fromConnection(fresh != null, connectionFailures))
                    }
                }
                Card(colors = CardDefaults.cardColors(
                    containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(if (compactTools) "SSH" else "SSH-подключение",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sshTone = StatusEvidenceTone.fromConnection(
                                fresh != null, connectionFailures)
                            Text(when (sshTone) {
                                StatusEvidenceTone.HEALTHY ->
                                    if (compactTools) "● Есть" else "● Активно"
                                StatusEvidenceTone.FAILURE ->
                                    if (compactTools) "● Сбой" else "● Сбой SSH"
                                StatusEvidenceTone.UNKNOWN ->
                                    if (compactTools) "○ Нет" else "○ Нет данных"
                            },
                                color = when (sshTone) {
                                    StatusEvidenceTone.HEALTHY -> Color(0xFF44E69B)
                                    StatusEvidenceTone.FAILURE -> Color(0xFFFF929D)
                                    StatusEvidenceTone.UNKNOWN -> Color(0xFFB6C6DB)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1, softWrap = false)
                        }
                        HorizontalDivider(color = auroraOutline)
                        Text("Профиль роутера", color = secondaryText,
                            style = MaterialTheme.typography.labelSmall)
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            AuroraUtilityIcon(AuroraUtilityGlyph.SETTINGS,
                                auroraAccent, Modifier.size(20.dp))
                            Column(Modifier.weight(1f)) {
                                Text(host, color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("SSH · порт $port · доступ только для чтения",
                                    color = secondaryText,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2)
                            }
                        }
                        HorizontalDivider(color = auroraOutline)
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text("Последний опрос", color = secondaryText,
                                    style = MaterialTheme.typography.labelSmall)
                                Text(lastSampleTime ?: "Нет данных",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Задержка", color = secondaryText,
                                    style = MaterialTheme.typography.labelSmall)
                                Text(fetchLatencyMs?.let { "$it мс" } ?: "—",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White, maxLines = 1)
                            }
                        }
                        if (SshDiagnosticActionLayout.stackButtons(
                                LocalConfiguration.current.fontScale,
                                LocalConfiguration.current.screenWidthDp)) {
                            Button(onClick = onRefresh,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text("Опрос SSH")
                            }
                            OutlinedButton(onClick = onEditProfile,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp)) {
                                Text("Изменить SSH")
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onRefresh,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Повторить SSH-диагностику" },
                                    contentPadding = PaddingValues(horizontal = 6.dp)) {
                                    Text("Повторить опрос",
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(onClick = onEditProfile,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Изменить SSH-подключение" },
                                    contentPadding = PaddingValues(horizontal = 6.dp),
                                    shape = RoundedCornerShape(10.dp)) {
                                    Text("Настроить SSH",
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        Text("Пароль не отображается. Изменение профиля открывает защищённый редактор.",
                            color = secondaryText,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (compactTools) "Состояние служб"
                            else "Состояние служб (текущий опрос)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = Color.White)
                        AuroraToolServiceStatus("D2K", fresh?.d2kRunning,
                            fresh?.d2kPid)
                        HorizontalDivider(color = auroraOutline)
                        AuroraToolServiceStatus("DoQ", fresh?.doqRunning,
                            fresh?.doqPid)
                        Text("Показания только для чтения. Команды запуска и остановки не выполняются.",
                            color = secondaryText,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Журнал последнего опроса",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = Color.White)
                        HorizontalDivider(color = auroraOutline)
                        AuroraToolLogLine("SSH",
                            if (fresh != null) "Данные получены" else
                                if (connectionFailures > 0) "Нет связи" else "Нет данных",
                            fresh != null)
                        AuroraToolLogLine("Время",
                            lastSampleTime ?: "Нет данных", fresh != null)
                        AuroraToolLogLine("Задержка",
                            fetchLatencyMs?.let { "$it мс" } ?: "Нет данных",
                            fresh != null)
                        Text("История операций и результаты тестов пока не сохраняются. " +
                            "Это данные только последнего опроса.",
                            color = secondaryText,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
                AuroraSecuritySection(
                    state = securityState,
                    onRotateRequest = onRotateToken,
                    onRevokeRequest = onRevokeAccess
                )
                AuroraRouterControlSection(
                    state = routerControlState,
                    draftAddress = dnsDraft,
                    onDraftChange = onDnsDraftChange,
                    onLoad = onLoadRouterControl,
                    onAdd = onAddDnsServer,
                    onDelete = onDeleteDnsServer,
                    onDohChange = onDohChange,
                    onRebootRequest = onRebootRequest
                )
                AuroraAgentLogSection(state = logState, onLoad = onLoadLog)
                AuroraAlertsSection(
                    settings = alertSettings,
                    permissionGranted = notificationsAllowed,
                    onChange = onAlertSettingsChange,
                    onRequestPermission = onRequestNotificationPermission
                )
                AuroraSettingsBackupSection(
                    status = settingsBackupStatus,
                    onExport = onExportSettings,
                    onImport = onImportSettings
                )
                AuroraAboutSection(
                    appVersion = version,
                    agentVersion = agentCheck.agentVersion,
                    agentHostname = agentCheck.hostname,
                    lastSampleTime = lastSampleTime,
                    lastSampleSource = if (agentMode) "Агент по HTTPS" else "SSH на домашней сети",
                    check = agentCheck,
                    onCheckAgent = onCheckAgent,
                    apkSignature = BuildConfig.RELEASE_CERT_SHA256
                )
                // Сборка тестера не показывает канал обновлений и отчётов владельца.
                if (showOwnerUpdates) {
                Card(colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("Обновления CM", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold)
                            Text("v$version", color = auroraAccent,
                                style = MaterialTheme.typography.labelMedium)
                        }
                        Button(onClick = onCheckUpdate,
                            modifier = Modifier.fillMaxWidth()) {
                            Text("Проверить обновления")
                        }
                        if (updateAvailable) {
                            OutlinedButton(onClick = onInstallUpdate,
                                modifier = Modifier.fillMaxWidth()) {
                                Text("Скачать и установить APK")
                            }
                        }
                        Text(githubStatus, color = secondaryText,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
                    border = BorderStroke(1.dp, auroraOutline),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("GitHub и диагностика",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = onOpenGithubSettings,
                            modifier = Modifier.fillMaxWidth()) {
                            Text("Открыть настройки GitHub")
                        }
                        Text("Авторизация SSH хранится в защищённом хранилище приложения.",
                            color = secondaryText, style = MaterialTheme.typography.bodySmall)
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun AuroraToolServiceStatus(name: String, running: Boolean?, pid: Int?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val good = running == true
        Text(if (good) "●" else "○",
            color = if (good) Color(0xFF44E6A2) else secondaryText,
            style = MaterialTheme.typography.labelMedium)
        Text(name, color = Color.White,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1)
        Column(horizontalAlignment = Alignment.End) {
            Text(when (running) {
                true -> "Работает"
                false -> "Остановлена"
                null -> "Нет данных"
            }, color = if (good) Color(0xFF4DE6A1) else secondaryText,
                style = MaterialTheme.typography.labelSmall)
            if (running == true && pid != null) {
                Text("PID $pid", color = secondaryText,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun AuroraToolLogLine(label: String, status: String, good: Boolean) {
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.weight(1f), color = secondaryText,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1)
        Text(status,
            color = if (good) Color(0xFF52DBA8) else secondaryText,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AuroraBackupDisabledAction(glyph: AuroraUtilityGlyph, description: String,
    label: String, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = {}, enabled = false,
        modifier = modifier.heightIn(min = if (LocalConfiguration.current.fontScale >= 1.3f) 92.dp else 76.dp)
            .semantics { contentDescription = description },
        shape = RoundedCornerShape(13.dp),
        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 6.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AuroraUtilityIcon(glyph, LocalContentColor.current, Modifier.size(21.dp))
            Text(label, maxLines = 2, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                overflow = TextOverflow.Ellipsis)
        }
    }
}
@Composable
private fun AuroraBackupInfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 34.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(label, modifier = Modifier.weight(1f), color = secondaryText,
            style = MaterialTheme.typography.labelMedium)
        Text(value, color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AuroraBackupStorageRow(icon: AuroraUtilityGlyph, label: String, detail: String) {
    Row(Modifier.fillMaxWidth().background(Color(0xFF1B2B43),
            RoundedCornerShape(12.dp)).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.size(34.dp)
            .background(Color(0xFF233F58), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center) {
            AuroraUtilityIcon(icon, auroraAccent, Modifier.size(23.dp))
        }
        Column(Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = Color.White, fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium)
            Text(detail, color = secondaryText,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun AuroraServiceRow(
    name: String, running: Boolean?, pid: Int?,
    service: ServiceActionPlan.Service,
    onOpen: () -> Unit,
    onPreview: (ServiceActionPlan.Service, ServiceActionPlan.Action) -> Unit
) {
    val compact = LocalConfiguration.current.screenWidthDp < 360 ||
        LocalConfiguration.current.fontScale >= 1.3f
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(Modifier.size(29.dp)
            .background(Color(0xFF263F56), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center) {
            AuroraServiceVectorIcon(isD2k = service == ServiceActionPlan.Service.D2K,
                modifier = Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
            Text(if (compact) service.title else name, color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(
                when (running) {
                    true -> "● Работает" + (pid?.let { " · PID $it" } ?: "")
                    false -> "● Не работает"
                    null -> "● Нет данных"
                },
                color = when (running) {
                    true -> Color(0xFF44E6A2)
                    false -> Color(0xFFFFC27C)
                    null -> secondaryText
                }, style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (compact) {
            TextButton(
                onClick = {
                    onPreview(service, ServiceActionPlan.Action.RESTART)
                }, contentPadding = PaddingValues(horizontal = 3.dp),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("План ›", color = auroraAccent, maxLines = 1,
                    style = MaterialTheme.typography.labelSmall)
            }
        } else {
            AuroraHomePreviewButton(HomeServiceActionIcon.RESTART, name, Color(0xFF52D9FE)) {
                onPreview(service, ServiceActionPlan.Action.RESTART)
            }
            AuroraHomePreviewButton(HomeServiceActionIcon.STOP, name, Color(0xFFFF8899)) {
                onPreview(service, ServiceActionPlan.Action.STOP)
            }
            AuroraHomePreviewButton(HomeServiceActionIcon.DETAILS, name, Color(0xFFB4A0F7)) {
                onOpen()
            }
        }
    }
}

@Composable
private fun AuroraHomePreviewButton(
    action: HomeServiceActionIcon, serviceName: String,
    tint: Color, onClick: () -> Unit
) {
    Box(
        Modifier.size(48.dp)
            .background(tint.copy(alpha = 0.11f), RoundedCornerShape(10.dp))
            .semantics { contentDescription = "${action.actionLabel} $serviceName" }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(20.dp)) {
            val sw = 1.8.dp.toPx()
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (action) {
                HomeServiceActionIcon.RESTART -> {
                    drawArc(tint, 42f, 282f, useCenter = false,
                        topLeft = Offset(w * .12f, h * .12f),
                        size = androidx.compose.ui.geometry.Size(w * .76f, h * .76f),
                        style = stroke)
                    val arrow = Path().apply {
                        moveTo(w * .58f, h * .05f)
                        lineTo(w * .90f, h * .12f)
                        lineTo(w * .84f, h * .43f)
                    }
                    drawPath(arrow, tint, style = stroke)
                }
                HomeServiceActionIcon.STOP -> {
                    drawRoundRect(tint,
                        topLeft = Offset(w * .22f, h * .22f),
                        size = androidx.compose.ui.geometry.Size(w * .56f, h * .56f),
                        cornerRadius = CornerRadius(w * .08f))
                }
                HomeServiceActionIcon.DETAILS -> {
                    drawCircle(tint, radius = w * .25f, style = stroke)
                    drawCircle(tint, radius = w * .06f)
                    for (i in 0 until 8) {
                        val angle = i * Math.PI / 4.0
                        val dx = kotlin.math.cos(angle).toFloat()
                        val dy = kotlin.math.sin(angle).toFloat()
                        drawLine(tint,
                            Offset(w * (.5f + .34f * dx), h * (.5f + .34f * dy)),
                            Offset(w * (.5f + .45f * dx), h * (.5f + .45f * dy)),
                            strokeWidth = sw, cap = StrokeCap.Round)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuroraHomeRouterDashboard(
    routerName: String,
    connectionLabel: String,
    snapshot: RouterSnapshot?,
    connectionFailures: Int,
    lastSampleTime: String?,
    cpuPercent: Double?,
    transferRate: Pair<Double, Double>?,
    history: List<TelemetryPoint>,
    onEditProfile: () -> Unit
) {
    val fresh = snapshot?.takeIf { connectionFailures == 0 }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = auroraCard),
        border = BorderStroke(1.dp, auroraOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .clickable(onClick = onEditProfile)
                    .background(Brush.horizontalGradient(
                        listOf(Color(AuroraPalette.surfaceRaised), Color(AuroraPalette.surfaceInset))),
                        RoundedCornerShape(13.dp))
                    .heightIn(min = 54.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AuroraRouterMark(Modifier.size(36.dp))
                Column(Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(routerName.ifBlank { "Домашний роутер" },
                        color = Color.White, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(connectionLabel, color = secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (fresh != null) "● Онлайн · " +
                        formatCompactUptime(fresh.uptimeSeconds)
                    else if (connectionFailures > 0) "● Нет связи"
                    else (lastSampleTime?.let { "Последний опрос $it" }
                        ?: "Нет актуальных данных"),
                        color = if (fresh != null) Color(0xFF4DE6A1) else Color(0xFFFFC27C),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("›", color = secondaryText,
                    style = MaterialTheme.typography.titleLarge)
            }
            val scale = LocalConfiguration.current.fontScale
            val widthDp = LocalConfiguration.current.screenWidthDp
            val cols = HomeMiniMetricSpec.columns(scale, widthDp)
            val metrics = listOf(
                HomeMiniMetricData(HomeMiniMetricSpec.Kind.CPU, "CPU",
                    if (fresh == null) "—" else cpuPercent?.let {
                        String.format(Locale.US, "%.0f%%", it)
                    } ?: "—", Color(0xFF45E99A)),
                HomeMiniMetricData(HomeMiniMetricSpec.Kind.RAM, "RAM",
                    fresh?.takeIf { it.memoryAvailableKnown }?.let {
                        String.format(Locale.US, "%.0f%%", it.memoryUsedPercent)
                    } ?: "—", Color(0xFF45CFFF)),
                HomeMiniMetricData(HomeMiniMetricSpec.Kind.TEMPERATURE, "Темп.",
                    fresh?.temperatureC?.let {
                        String.format(Locale.US, "%.0f°C", it)
                    } ?: "—", Color(0xFF45E8AC)),
                HomeMiniMetricData(HomeMiniMetricSpec.Kind.TRAFFIC,
                    if (cols == 2) "Трафик" else "RX / TX",
                    HomeTrafficMetricDisplay.receive(
                        transferRate?.first?.takeIf { fresh != null }, cols),
                    Color(0xFF40C8FF),
                    detail = HomeTrafficMetricDisplay.transmit(
                        transferRate?.second?.takeIf { fresh != null }, cols))
            )
            Column(Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                metrics.chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { metric ->
                            AuroraCompactMetric(
                                metric,
                                HomeMetricTrend.samples(history, metric.kind, fresh != null),
                                Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class HomeMiniMetricData(
    val kind: HomeMiniMetricSpec.Kind,
    val title: String,
    val value: String,
    val tint: Color,
    val detail: String = ""
)

@Composable
private fun AuroraCompactMetric(
    metric: HomeMiniMetricData,
    trend: List<Double?>,
    modifier: Modifier = Modifier
) {
    val config = LocalConfiguration.current
    val available = HomeMiniMetricSpec.accentVisible(metric.value != "—")
    Card(modifier = modifier.height(HomeMiniMetricSpec.cardHeightDp(
        config.fontScale, config.screenWidthDp).dp),
        colors = CardDefaults.cardColors(containerColor = Color(AuroraPalette.surfaceInset)),
        border = BorderStroke(1.dp, auroraOutline),
        shape = RoundedCornerShape(11.dp)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AuroraMiniMetricGlyph(metric.kind,
                    if (available) metric.tint else secondaryText,
                    Modifier.size(15.dp))
                Text(metric.title, color = secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp, lineHeight = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(metric.value, color = if (available) Color.White else secondaryText,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (metric.detail.isNotEmpty()) {
                Text(metric.detail, color = metric.tint,
                    fontSize = 10.sp, lineHeight = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (available && trend.size >= 3 && metric.detail.isEmpty()) {
                Sparkline(
                    points = trend, color = metric.tint,
                    modifier = Modifier.fillMaxWidth().height(12.dp),
                    percentScale = metric.kind == HomeMiniMetricSpec.Kind.CPU ||
                        metric.kind == HomeMiniMetricSpec.Kind.RAM
                )
            } else {
                Box(Modifier.fillMaxWidth().height(2.dp)
                    .background(if (available) metric.tint.copy(alpha = 0.78f)
                        else auroraOutline, RoundedCornerShape(3.dp)))
            }
        }
    }
}

@Composable
private fun AuroraMiniMetricGlyph(
    kind: HomeMiniMetricSpec.Kind,
    ink: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = 1.7.dp.toPx()
        fun point(x: Float, y: Float) = Offset(w*x,h*y)
        when(kind) {
            HomeMiniMetricSpec.Kind.CPU, HomeMiniMetricSpec.Kind.RAM -> {
                drawRoundRect(ink, topLeft=point(.22f,.22f),
                    size=androidx.compose.ui.geometry.Size(w*.56f,h*.56f),
                    cornerRadius=CornerRadius(w*.07f), style=Stroke(sw))
                for (f in listOf(.35f,.65f)) {
                    drawLine(ink,point(f,.06f),point(f,.20f),sw)
                    drawLine(ink,point(f,.80f),point(f,.94f),sw)
                    drawLine(ink,point(.06f,f),point(.20f,f),sw)
                    drawLine(ink,point(.80f,f),point(.94f,f),sw)
                }
                if(kind == HomeMiniMetricSpec.Kind.RAM)
                    drawLine(ink,point(.38f,.52f),point(.62f,.52f),sw)
                else drawCircle(ink,w*.075f,point(.50f,.50f))
            }
            HomeMiniMetricSpec.Kind.TEMPERATURE -> {
                drawRoundRect(ink,topLeft=point(.40f,.12f),
                    size=androidx.compose.ui.geometry.Size(w*.20f,h*.65f),
                    cornerRadius=CornerRadius(w*.10f),style=Stroke(sw))
                drawCircle(ink,radius=w*.16f,center=point(.50f,.78f),
                    style=Stroke(sw))
                drawLine(ink,point(.50f,.41f),point(.50f,.77f),sw,
                    cap=StrokeCap.Round)
            }
            HomeMiniMetricSpec.Kind.TRAFFIC -> {
                drawLine(ink,point(.28f,.70f),point(.28f,.15f),sw,
                    cap=StrokeCap.Round)
                drawLine(ink,point(.28f,.15f),point(.13f,.31f),sw)
                drawLine(ink,point(.28f,.15f),point(.43f,.31f),sw)
                drawLine(ink,point(.72f,.29f),point(.72f,.85f),sw,
                    cap=StrokeCap.Round)
                drawLine(ink,point(.72f,.85f),point(.57f,.68f),sw)
                drawLine(ink,point(.72f,.85f),point(.87f,.68f),sw)
            }
        }
    }
}

/**
 * Original vector glyphs for the two service families. Sized in dp, independent
 * of emoji rendering, system fonts and device vendor assets.
 */
@Composable
private fun AuroraServiceVectorIcon(isD2k: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        if (isD2k) {
            // Three stacked rhomboid tiles, as in the approved Services reference.
            val ink = Color(0xFF3BD5FF)
            for (i in 0..2) {
                val top = (0.10f + 0.22f * i) * h
                val p = Path().apply {
                    moveTo(w * 0.50f, top)
                    lineTo(w * 0.88f, top + h * 0.16f)
                    lineTo(w * 0.50f, top + h * 0.32f)
                    lineTo(w * 0.12f, top + h * 0.16f)
                    close()
                }
                drawPath(p, color = ink.copy(alpha = 1f - i * 0.15f),
                    style = Stroke(width = stroke, join = StrokeJoin.Round))
            }
        } else {
            // Cloud silhouette for DNS-over-QUIC. No platform emoji dependency.
            val ink = Color(0xFF3DD8F9)
            val p = Path().apply {
                moveTo(w * 0.23f, h * 0.73f)
                cubicTo(w * 0.07f, h * 0.72f, w * 0.08f, h * 0.49f,
                    w * 0.26f, h * 0.45f)
                cubicTo(w * 0.31f, h * 0.13f, w * 0.70f, h * 0.13f,
                    w * 0.75f, h * 0.44f)
                cubicTo(w * 0.98f, h * 0.48f, w * 0.95f, h * 0.74f,
                    w * 0.76f, h * 0.75f)
                lineTo(w * 0.23f, h * 0.73f)
                close()
            }
            drawPath(p, color = ink, style = Stroke(width = stroke,
                cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun AuroraStatusPill(label: String, tone: StatusEvidenceTone) {
    val background = when (tone) {
        StatusEvidenceTone.HEALTHY -> Color(0xFF123D32)
        StatusEvidenceTone.FAILURE -> Color(0xFF432A34)
        StatusEvidenceTone.UNKNOWN -> Color(0xFF253345)
    }
    val outline = when (tone) {
        StatusEvidenceTone.HEALTHY -> Color(0xFF267E56)
        StatusEvidenceTone.FAILURE -> Color(0xFF9C5260)
        StatusEvidenceTone.UNKNOWN -> Color(0xFF526479)
    }
    val foreground = when (tone) {
        StatusEvidenceTone.HEALTHY -> Color(0xFF4DE6A1)
        StatusEvidenceTone.FAILURE -> Color(0xFFFF929D)
        StatusEvidenceTone.UNKNOWN -> Color(0xFFB6C6DB)
    }
    Surface(shape = RoundedCornerShape(12.dp),
        color = background, border = BorderStroke(1.dp, outline)) {
        Text(label, modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
            color = foreground,
            style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun AuroraServiceCheck(
    name: String, state: Boolean?, modifier: Modifier = Modifier,
    minHeightDp: Int = 50
) {
    Column(modifier.heightIn(min = minHeightDp.dp)
            .background(Color(0xFF192B43), RoundedCornerShape(9.dp))
            .border(1.dp, auroraOutline, RoundedCornerShape(9.dp))
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        val indicator = when (state) {
            true -> "✓"
            false -> "×"
            null -> "?"
        }
        Text(indicator, fontWeight = FontWeight.Bold,
            color = when(state) {
                true -> Color(0xFF48E699)
                false -> Color(0xFFFF818C)
                null -> secondaryText
            }, style = MaterialTheme.typography.titleSmall)
        Text(name, color = secondaryText,
            style = MaterialTheme.typography.labelSmall,
            fontSize = if (LocalConfiguration.current.fontScale >= 1.3f)
                11.sp else 11.sp,
            lineHeight = 14.sp,
            maxLines = 2, textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AuroraHomeAction(
    kind: Int, title: String, caption: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, featured: Boolean = false
) {
    val config = LocalConfiguration.current
    val twoColumns = HomeActionLayoutSpec.columns(config.fontScale, config.screenWidthDp) == 2
    Card(modifier = modifier.height(HomeActionLayoutSpec.actionHeightDp(
        config.fontScale, config.screenWidthDp).dp)
        .semantics { contentDescription = when (kind) {
            0 -> "Быстрый план перезапуска D2K"
            1 -> "Быстрый план перезапуска DoQ"
            2 -> "Опросить роутер по SSH"
            else -> "Открыть состояние резервных копий"
        } }.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor =
            if (featured) Color(0xFF34235C) else Color(0xFF1A263B)),
        border = BorderStroke(1.dp, if (featured) Color(0xFF8853DE) else auroraOutline),
        shape = RoundedCornerShape(13.dp)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) {
            if (kind >= 2) {
                AuroraNavIcon(if (kind == 2) 2 else 3, true, Modifier.size(22.dp))
            } else {
                Canvas(Modifier.size(22.dp)) {
                    val ink = if (featured) Color(0xFFC99AFF) else auroraAccent
                    val w = size.width
                    val h = size.height
                    val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawArc(ink, 42f, 282f, false,
                        topLeft = Offset(w*.12f,h*.12f),
                        size = androidx.compose.ui.geometry.Size(w*.76f,h*.76f), style = stroke)
                    val arrow = Path().apply {
                        moveTo(w*.58f,h*.05f);lineTo(w*.90f,h*.12f);lineTo(w*.84f,h*.43f)
                    }
                    drawPath(arrow,ink,style=stroke)
                }
            }
            Text(title, color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = if (twoColumns) 11.sp else 11.sp,
                lineHeight = if (twoColumns) 14.sp else 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(caption, color = secondaryText,
                fontSize = if (twoColumns) 9.sp else 9.sp,
                lineHeight = if (twoColumns) 12.sp else 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AuroraNetworkLine(name: String, value: String, healthy: Boolean) {
    val compact = LocalConfiguration.current.fontScale >= 1.3f ||
        LocalConfiguration.current.screenWidthDp < 360
    val statusColor = if (healthy) Color(0xFF4EE7A3) else secondaryText
    if (compact) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .semantics { contentDescription = "$name: $value" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(if (healthy) "●" else "○", color = statusColor,
                style = MaterialTheme.typography.labelSmall)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(NetworkTypographySpec.label(name,
                    LocalConfiguration.current.fontScale,
                    LocalConfiguration.current.screenWidthDp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(value, color = statusColor,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = NetworkTypographySpec.valueLines(
                        LocalConfiguration.current.fontScale,
                        LocalConfiguration.current.screenWidthDp),
                    overflow = TextOverflow.Ellipsis)
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = 29.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (healthy) "●" else "○", color = statusColor,
                style = MaterialTheme.typography.labelSmall)
            Text(name, modifier = Modifier.weight(1f), color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = statusColor,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AuroraSummaryCell(
    title: String, detail: String, modifier: Modifier, healthy: Boolean
) {
    Card(modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF132239), contentColor = Color.White),
        border = BorderStroke(1.dp, auroraOutline),
        shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = secondaryText,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = if (healthy) auroraAccent else Color(0xFFFFC27C),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AuroraServiceActionVector(action: ServiceActionPlan.Action, tint: Color) {
    Canvas(Modifier.size(17.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (action) {
            ServiceActionPlan.Action.START -> {
                val triangle = Path().apply {
                    moveTo(w * .30f, h * .16f)
                    lineTo(w * .78f, h * .50f)
                    lineTo(w * .30f, h * .84f)
                    close()
                }
                drawPath(triangle, tint)
            }
            ServiceActionPlan.Action.STOP -> drawRoundRect(tint,
                topLeft = Offset(w * .23f, h * .23f),
                size = androidx.compose.ui.geometry.Size(w * .54f, h * .54f),
                cornerRadius = CornerRadius(w * .08f))
            ServiceActionPlan.Action.RESTART -> {
                drawArc(tint, 40f, 282f, useCenter = false,
                    topLeft = Offset(w * .12f, h * .12f),
                    size = androidx.compose.ui.geometry.Size(w * .76f, h * .76f), style = stroke)
                val arrow = Path().apply {
                    moveTo(w * .58f, h * .05f)
                    lineTo(w * .90f, h * .12f)
                    lineTo(w * .84f, h * .43f)
                }
                drawPath(arrow, tint, style = stroke)
            }
        }
    }
}

@Composable
private fun AuroraServiceDetailsVector(tint: Color) {
    Canvas(Modifier.size(17.dp)) {
        drawCircle(tint, radius = size.width * .34f,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(tint, radius = size.width * .07f)
    }
}

@Composable
private fun AuroraServicePreviewAction(
    action: ServiceActionPlan.Action, modifier: Modifier = Modifier,
    onPreview: (ServiceActionPlan.Action) -> Unit, compact: Boolean = false
) {
    val tint = when (action) {
        ServiceActionPlan.Action.START -> Color(0xFF39DCA6)
        ServiceActionPlan.Action.STOP -> Color(0xFFFF7B8D)
        ServiceActionPlan.Action.RESTART -> Color(0xFF38CFFF)
    }
    val title = when (action) {
        ServiceActionPlan.Action.START -> "Старт"
        ServiceActionPlan.Action.STOP -> "Стоп"
        ServiceActionPlan.Action.RESTART -> "Рестарт"
    }
    Card(modifier = modifier.height(ServiceCardLayout.previewActionHeightDp(compact).dp)
        .semantics { contentDescription = "Предварительный план: $title" }
        .clickable { onPreview(action) },
        shape = RoundedCornerShape(11.dp),
        colors = CardDefaults.cardColors(
            containerColor = tint.copy(alpha = 0.14f),
            contentColor = Color.White),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.6f))) {
        if (compact) {
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
                AuroraServiceActionVector(action, tint)
                Text(title, color = Color.White, fontSize = 11.sp, lineHeight = 15.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) {
                AuroraServiceActionVector(action, tint)
                Text(title, color = Color.White, fontSize = 11.sp, lineHeight = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AuroraServiceDetailsAction(
    modifier: Modifier = Modifier, compact: Boolean = false, onClick: () -> Unit
) {
    Card(modifier = modifier.height(ServiceCardLayout.previewActionHeightDp(compact).dp)
        .semantics { contentDescription = "Детали службы" }
        .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF393052),
            contentColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFF8061B3))) {
        if (compact) {
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
                AuroraServiceDetailsVector(Color(0xFFC19CFF))
                Text("Детали", color = Color.White,
                    fontSize = 11.sp, lineHeight = 15.sp, maxLines = 2)
            }
        } else {
            Column(Modifier.fillMaxSize().padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) {
                AuroraServiceDetailsVector(Color(0xFFC19CFF))
                Text("Детали", color = Color.White,
                    fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun AuroraServiceHealthPill(running: Boolean?, stale: Boolean) {
    val healthy = running == true && !stale
    Surface(shape = RoundedCornerShape(50.dp),
        color = if (healthy) Color(0xFF123D32) else Color(0xFF3B3024),
        border = BorderStroke(1.dp,
            if (healthy) Color(0xFF267E56) else Color(0xFF6F5A3D))) {
        Text(if (healthy) "● Работает" else MonitoringStatus.serviceLabel(running, stale),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            color = if (healthy) Color(0xFF48E699) else Color(0xFFFFC27C),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ReadOnlyServiceCard(
    name: String, running: Boolean?, pid: Int?, description: String,
    stale: Boolean, initPresent: Boolean?, initPath: String,
    service: ServiceActionPlan.Service,
    serviceUptimeSeconds: Long? = null,
    initExecutable: Boolean? = null,
    requestedAction: ServiceActionPlan.Action? = null,
    onRequestConsumed: () -> Unit = {}
) {
    val compactActions = ServiceCardLayout.useTwoRowHeader(
        LocalConfiguration.current.fontScale,
        LocalConfiguration.current.screenWidthDp
    )
    val evidence = ServiceCardEvidence.fromPoll(pid, initPresent, stale)
    var expanded by remember { mutableStateOf(false) }
    var selectedAction by remember { mutableStateOf<ServiceActionPlan.Action?>(null) }
    var reviewedAction by remember { mutableStateOf<ServiceActionPlan.Action?>(null) }
    val planBringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(expanded, selectedAction) {
        if (expanded && selectedAction != null) {
            // Wait for the new plan to be measured before bringing it on screen.
            withFrameNanos { }
            planBringIntoView.bringIntoView()
        }
    }
    LaunchedEffect(requestedAction) {
        if (requestedAction != null) {
            selectedAction = requestedAction
            reviewedAction = null
            expanded = true
            onRequestConsumed()
        }
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
        border = BorderStroke(1.dp, auroraOutline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Narrow/large-font: title and status remain in one row, while
            // the full description gets its own width instead of ellipsis.
            if (compactActions) {
                Row(Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(32.dp)
                        .background(Color(0xFF203952), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center) {
                        AuroraServiceVectorIcon(isD2k = name == "D2K",
                            modifier = Modifier.size(23.dp))
                    }
                    Text(name, modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold, maxLines = 1)
                    AuroraServiceHealthPill(running, stale)
                }
                Text(description, modifier = Modifier.fillMaxWidth(),
                    color = secondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            } else {
                Row(Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.size(32.dp)
                        .background(Color(0xFF203952), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center) {
                        AuroraServiceVectorIcon(isD2k = name == "D2K",
                            modifier = Modifier.size(23.dp))
                    }
                    Column(Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(name, style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, maxLines = 1)
                            AuroraServiceHealthPill(running, stale)
                        }
                        Text(description, color = secondaryText,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            val metadataStacked = ServiceCardLayout.stackMetadata(
                LocalConfiguration.current.fontScale,
                LocalConfiguration.current.screenWidthDp)
            AuroraServiceTechnicalRow(
                fields = ServiceTechnicalFields.fromPoll(
                    pid = pid, initPresent = initPresent, stale = stale,
                    serviceUptimeSeconds = serviceUptimeSeconds,
                    initExecutable = initExecutable),
                compact = metadataStacked
            )
            // Actions open READ-ONLY plans. On large-font narrow screens use 2x2
            // to preserve readable labels and accessible minimum touch height.
            val preview: (ServiceActionPlan.Action) -> Unit = { action ->
                selectedAction = action
                reviewedAction = null
                expanded = true
            }
            if (compactActions) {
                Column(Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AuroraServicePreviewAction(ServiceActionPlan.Action.START,
                            Modifier.weight(1f), preview, compactActions)
                        AuroraServicePreviewAction(ServiceActionPlan.Action.STOP,
                            Modifier.weight(1f), preview, compactActions)
                    }
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AuroraServicePreviewAction(ServiceActionPlan.Action.RESTART,
                            Modifier.weight(1f), preview, compactActions)
                        AuroraServiceDetailsAction(Modifier.weight(1f), compact = true) {
                            expanded = !expanded
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ServiceActionPlan.Action.entries.forEach { action ->
                        AuroraServicePreviewAction(action, Modifier.weight(1f),
                            preview, compactActions)
                    }
                    AuroraServiceDetailsAction(Modifier.weight(1f)) {
                        expanded = !expanded
                    }
                }
            }
            if (expanded) {
                HorizontalDivider(color = auroraOutline)
                Text(
                    if (stale) "Последний замер: " +
                        MonitoringStatus.lastKnownLabel(running)
                    else "Проверка процесса: " + when (running) {
                        true -> "найден"
                        false -> "не обнаружен"
                        null -> "данные не получены"
                    },
                    color = secondaryText, style = MaterialTheme.typography.bodyMedium
                )
                Text(evidence.pidLabel,
                    color = secondaryText, style = MaterialTheme.typography.bodyMedium)
                Text("Сценарий управления: $initPath",
                    color = secondaryText, style = MaterialTheme.typography.bodySmall)
                Text("Init-скрипт: " + when {
                    stale -> "данные устарели"
                    initPresent == true -> "найден (проверено чтением)"
                    initPresent == false -> "не найден"
                    else -> "проверка недоступна"
                }, color = secondaryText, style = MaterialTheme.typography.bodySmall)
                val readiness = ServiceControlReadiness.evaluate(
                    connected = running != null,
                    stale = stale,
                    initPresent = initPresent
                )
                Text("Готовность управления: " +
                    ServiceControlReadiness.description(readiness),
                    color = Color(0xFFFFC27C),
                    style = MaterialTheme.typography.bodySmall)
                Text("Проверяемый сценарий безопасного управления",
                    style = MaterialTheme.typography.labelLarge, color = secondaryText)
                selectedAction?.let { action ->
                    val plan = ServiceActionPlan.preview(
                        service, action, running != null, if (stale) 1 else 0,
                        initPresent
                    )
                    Card(
                        modifier = Modifier.bringIntoViewRequester(planBringIntoView),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF263545), contentColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFF5C5860))
                    ) {
                        Column(Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("План: ${action.title} ${service.title}",
                                fontWeight = FontWeight.Bold)
                            Text(plan.previewCommand, color = secondaryText,
                                style = MaterialTheme.typography.bodySmall)
                            Text(plan.expectedResult, color = secondaryText,
                                style = MaterialTheme.typography.bodySmall)
                            val checklist = ServiceActionWorkflow.create(action)
                            Text("Порядок безопасного выполнения:",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall)
                            checklist.steps.forEachIndexed { i, step ->
                                Text("${i + 1}. ${step.title}",
                                    color = secondaryText,
                                    style = MaterialTheme.typography.labelSmall)
                            }
                            Text(checklist.rollbackAdvice(running),
                                color = secondaryText,
                                style = MaterialTheme.typography.bodySmall)
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                    value = reviewedAction == action,
                                    role = Role.Checkbox,
                                    onValueChange = { reviewed ->
                                        reviewedAction = if (reviewed) action else null
                                    }
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = reviewedAction == action,
                                    onCheckedChange = null
                                )
                                Text(if (reviewedAction == action)
                                    "План прочитан. Исполнение остаётся отключённым."
                                    else "Ознакомиться с планом (не подтверждает запуск)",
                                    modifier = Modifier.weight(1f),
                                    color = secondaryText,
                                    style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                enabled = checklist.canExecute(
                                    if (reviewedAction == action)
                                        ServiceActionWorkflow.Confirmation.REVIEWED_PREVIEW_ONLY
                                    else ServiceActionWorkflow.Confirmation.NOT_REVIEWED
                                ),
                                onClick = { },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Выполнить — недоступно") }
                            Text("Не выполняется: " + plan.reason,
                                color = Color(0xFFFFC27C),
                                style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                selectedAction = null
                                reviewedAction = null
                            }) {
                                Text("Закрыть план")
                            }
                        }
                    }
                }
                Text("Команды не отправляются роутеру",
                    color = secondaryText, style = MaterialTheme.typography.bodySmall)
                Text("Источник: локальное SSH-подключение · только чтение",
                    color = secondaryText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

internal fun formatCompactUptime(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0) return "Нет данных"
    val minutes = (seconds / 60).toLong()
    val days = minutes / 1440
    val hours = minutes / 60 % 24
    val mins = minutes % 60
    return if (days > 0) "$days д $hours ч" else "$hours ч $mins мин"
}

internal fun formatRouterUptime(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0) return "Нет данных"
    val total = seconds.toLong()
    val days = total / 86_400
    val hours = total % 86_400 / 3_600
    val minutes = total % 3_600 / 60
    return if (days > 0) "${days} д ${hours} ч ${minutes} мин"
        else "${hours} ч ${minutes} мин"
}

@Composable
private fun ServiceStatusCard(title: String, running: Boolean?, description: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
        border = BorderStroke(1.dp, auroraOutline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(40.dp).background(Color(0xFF173F4C),
                        RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center
                ) {
                    Text(if (title == "D2K") "▤" else "◇",
                        color = auroraAccent, fontSize = 24.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    Text(description, color = secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = if (running == true) Color(0xFF125142) else Color(0xFF564230)
                ) {
                    Text(
                        when (running) {
                            true -> "● Работает"
                            false -> "Не найден"
                            null -> "Нет данных"
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        color = if (running == true) auroraAccent else Color(0xFFFFC27C),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun AuroraTrafficSeries(
    title: String, value: String, compactValue: String,
    values: List<Double?>, tint: Color
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.widthIn(min = 84.dp).weight(0.9f),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = secondaryText, style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (LocalConfiguration.current.fontScale >= 1.3f)
                    compactValue else value,
                color = tint, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Sparkline(values, tint, Modifier.weight(1.6f).height(52.dp))
    }
}

@Composable
private fun HistoryChartCard(
    title: String, values: List<Double?>, percent: Boolean, unit: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
        border = BorderStroke(1.dp, auroraOutline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            val last = values.lastOrNull()?.takeIf { it.isFinite() }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
                Text(
                    last?.let {
                        if (unit == "бит/с") overviewRate(it)
                        else String.format(Locale.US, "%.1f%s", it, unit)
                    } ?: "—",
                    color = auroraAccent, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Sparkline(values, auroraAccent,
                modifier = Modifier.fillMaxWidth().height(76.dp), percentScale = percent)
        }
    }
}

private fun overviewRate(rate: Double): String =
    if (rate >= 1_000_000.0) String.format(Locale.US, "%.1f Мб/с", rate / 1_000_000.0)
    else String.format(Locale.US, "%.0f Кб/с", rate / 1000.0)

/** Four evidence-based icon+status cells reflecting the approved 8492 composition. */
@Composable
private fun AuroraHomeEvidenceStrip(summary: HomeEvidenceSummary) {
    val large = LocalConfiguration.current.fontScale >= 1.3f ||
        LocalConfiguration.current.screenWidthDp < 360
    val entries = HomeStatusVisual.tiles(summary)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = auroraCard),
        border = BorderStroke(1.dp, auroraOutline),
        shape = RoundedCornerShape(16.dp)
    ) {
        if (large) {
            Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        pair.forEach { tile ->
                            HomeEvidenceCell(tile, Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                entries.forEach { tile ->
                    HomeEvidenceCell(tile, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HomeEvidenceCell(tile: HomeStatusTile, modifier: Modifier = Modifier) {
    val large = LocalConfiguration.current.fontScale >= 1.3f
    val ink = if (tile.healthy) Color(0xFF4DE6A1) else Color(0xFF82A7C7)
    Column(
        modifier = modifier.heightIn(min = if (large) 70.dp else 54.dp)
            .semantics { contentDescription = tile.title + ": " + tile.value },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        HomeEvidenceGlyph(tile.glyph, ink, Modifier.size(if (large) 20.dp else 18.dp))
        Text(tile.title, color = secondaryText,
            fontSize = if (large) 11.sp else 10.sp,
            lineHeight = if (large) 14.sp else 12.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(tile.value,
            color = if (tile.healthy) Color(0xFF4DE6A1) else secondaryText,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (large) 11.sp else 10.sp,
            lineHeight = if (large) 14.sp else 12.sp,
            textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Original vector icons: no external fonts, no fake state and no platform emoji. */
@Composable
private fun HomeEvidenceGlyph(
    glyph: HomeStatusGlyph,
    ink: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        when (glyph) {
            HomeStatusGlyph.SHIELD -> {
                val outline = Path().apply {
                    moveTo(w * 0.50f, h * 0.07f)
                    lineTo(w * 0.88f, h * 0.21f)
                    lineTo(w * 0.83f, h * 0.63f)
                    quadraticTo(w * 0.72f, h * 0.83f, w * 0.50f, h * 0.94f)
                    quadraticTo(w * 0.28f, h * 0.83f, w * 0.17f, h * 0.63f)
                    lineTo(w * 0.12f, h * 0.21f)
                    close()
                }
                drawPath(outline, ink, style = Stroke(width = stroke, join = StrokeJoin.Round))
                drawLine(ink, Offset(w * 0.30f, h * 0.49f),
                    Offset(w * 0.46f, h * 0.65f), strokeWidth = stroke,
                    cap = StrokeCap.Round)
                drawLine(ink, Offset(w * 0.46f, h * 0.65f),
                    Offset(w * 0.72f, h * 0.36f), strokeWidth = stroke,
                    cap = StrokeCap.Round)
            }
            HomeStatusGlyph.NETWORK -> {
                val points = listOf(
                    Offset(w * 0.13f, h * 0.77f),
                    Offset(w * 0.38f, h * 0.52f),
                    Offset(w * 0.57f, h * 0.64f),
                    Offset(w * 0.87f, h * 0.24f)
                )
                for (i in 0 until points.size - 1) {
                    drawLine(ink, points[i], points[i + 1], stroke,
                        cap = StrokeCap.Round)
                }
                drawLine(ink, Offset(w * 0.68f, h * 0.24f),
                    Offset(w * 0.87f, h * 0.24f), stroke,
                    cap = StrokeCap.Round)
                drawLine(ink, Offset(w * 0.87f, h * 0.24f),
                    Offset(w * 0.87f, h * 0.44f), stroke,
                    cap = StrokeCap.Round)
            }
            HomeStatusGlyph.STACK -> {
                for (i in 0..2) {
                    val y = h * (0.12f + 0.27f * i)
                    val tile = Path().apply {
                        moveTo(w * 0.50f, y)
                        lineTo(w * 0.89f, y + h * 0.14f)
                        lineTo(w * 0.50f, y + h * 0.28f)
                        lineTo(w * 0.11f, y + h * 0.14f)
                        close()
                    }
                    drawPath(tile, ink.copy(alpha = 1f - i * 0.12f),
                        style = Stroke(width = stroke, join = StrokeJoin.Round))
                }
            }
            HomeStatusGlyph.CLOUD -> {
                val cloud = Path().apply {
                    moveTo(w * 0.25f, h * 0.75f)
                    cubicTo(w * 0.02f, h * 0.75f, w * 0.04f, h * 0.40f,
                        w * 0.28f, h * 0.40f)
                    cubicTo(w * 0.30f, h * 0.08f, w * 0.72f, h * 0.07f,
                        w * 0.78f, h * 0.41f)
                    cubicTo(w * 1.00f, h * 0.47f, w * 0.99f, h * 0.77f,
                        w * 0.75f, h * 0.77f)
                    close()
                }
                drawPath(cloud, ink, style = Stroke(width = stroke,
                    join = StrokeJoin.Round, cap = StrokeCap.Round))
            }
        }
    }
}

// Compact by default to reproduce the dense Home composition of original 8492.
// Tap to reveal the existing detailed traffic chart and polling controls.
@Composable
private fun AuroraHomeDetailsPanel(
    expanded: Boolean,
    onExpand: () -> Unit,
    history: List<TelemetryPoint>,
    transferRate: Pair<Double, Double>?,
    autoRefresh: Boolean,
    refreshSeconds: Int,
    onEditProfile: () -> Unit,
    onRefresh: () -> Unit,
    onAutoRefreshChange: (Boolean) -> Unit,
    onRefreshSecondsChange: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = auroraCard, contentColor = Color.White),
        border = BorderStroke(1.dp, auroraOutline),
        shape = RoundedCornerShape(15.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = if (expanded)
                        "Свернуть график и параметры SSH" else "Развернуть график и параметры SSH" }
                    .clickable(onClick = onExpand),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Сетевой трафик · SSH", color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        softWrap = true)
                    Text("↓ " + (transferRate?.first?.let(::overviewRate) ?: "Нет данных") +
                        "   ↑ " + (transferRate?.second?.let(::overviewRate) ?: "Нет данных"),
                        color = secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        softWrap = true)
                }
                Text(if (expanded) "Свернуть ⌃" else "График и настройки ›",
                    color = auroraAccent, style = MaterialTheme.typography.labelSmall,
                    softWrap = true)
            }
            if (expanded) {
                Text("Измерений: ${history.size}", color = secondaryText,
                    style = MaterialTheme.typography.labelSmall)
                AuroraTrafficChart(history.map { it.rxBps }, history.map { it.txBps })
                FlowRow(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = if (LocalConfiguration.current.fontScale >= 1.3f) 1 else 2) {
                    OutlinedButton(onClick = onEditProfile, modifier = Modifier.weight(1f)) {
                        Text("Профиль")
                    }
                    Button(onClick = onRefresh, modifier = Modifier.weight(1f)) {
                        Text("Опрос SSH")
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(
                        value = autoRefresh,
                        role = Role.Checkbox,
                        onValueChange = onAutoRefreshChange
                    ), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = autoRefresh, onCheckedChange = null)
                    Text("Автообновление", color = secondaryText)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PollingPolicy.supportedSeconds.forEach { seconds ->
                        FilterChip(
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = refreshSeconds == seconds,
                            enabled = autoRefresh,
                            onClick = { onRefreshSecondsChange(seconds) },
                            label = { Text("${seconds} с") }
                        )
                    }
                }
                Text("Скорость WAN рассчитана по интерфейсу маршрута IPv4. Резервный WAN не проверен.",
                    style = MaterialTheme.typography.labelSmall, color = secondaryText)
            }
        }
    }
}

/** Separate read-only backup summary from original 8492, never a fake archive. */
@Composable
private fun AuroraHomeBackupCard(
    onNavigateBackups: () -> Unit,
    evidence: HomeBackupEvidence
) {
    Card(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics { contentDescription = "Резервные копии. ${evidence.subtitle}" }
            .clickable(onClick = onNavigateBackups),
        colors = CardDefaults.cardColors(containerColor = auroraCard),
        border = BorderStroke(1.dp, auroraOutline),
        shape = RoundedCornerShape(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(34.dp)
                    .background(Color(0xFF203952), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                AuroraUtilityIcon(AuroraUtilityGlyph.BACKUP, auroraAccent, Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Резервные копии", color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(evidence.subtitle,
                    color = if (evidence.verified) Color(0xFF4DE6A1) else secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text("›", color = secondaryText,
                style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Responsive Home action grid. Existing actions and read-only safety are unchanged. */
@Composable
private fun AuroraHomeActionStrip(
    onD2k: () -> Unit,
    onDoq: () -> Unit,
    onSsh: () -> Unit,
    onBackups: () -> Unit
) {
    val config = LocalConfiguration.current
    val columns = HomeActionLayoutSpec.columns(config.fontScale, config.screenWidthDp)
    val actions = listOf(
        Triple("D2K", "План", onD2k),
        Triple("DoQ", "План", onDoq),
        Triple("SSH", "Опрос", onSsh),
        Triple("Бэкап", "Статус", onBackups)
    )
    Column(verticalArrangement = Arrangement.spacedBy(if (columns == 2) 7.dp else 0.dp)) {
        actions.chunked(columns).forEachIndexed { rowIndex, rowActions ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowActions.forEachIndexed { colIndex, item ->
                    val index = rowIndex * columns + colIndex
                    AuroraHomeAction(
                        kind = index,
                        title = item.first,
                        caption = item.second,
                        onClick = item.third,
                        modifier = Modifier.weight(1f),
                        featured = index == 0
                    )
                }
            }
        }
    }
}

/** Distinct, local vector marks for the approved Services page (8489.png). */
@Composable
private fun AuroraServiceShortcutGlyph(
    kind: ServiceShortcutGlyph,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.semantics { contentDescription = kind.contentLabel }) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        when (kind) {
            ServiceShortcutGlyph.SSH -> {
                for (top in listOf(0.12f, 0.53f)) {
                    drawRoundRect(
                        color = auroraAccent,
                        topLeft = Offset(w * 0.12f, h * top),
                        size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.29f),
                        cornerRadius = CornerRadius(w * 0.09f),
                        style = Stroke(width = stroke)
                    )
                    drawCircle(
                        color = auroraAccent, radius = w * 0.045f,
                        center = Offset(w * 0.26f, h * (top + 0.145f))
                    )
                    drawLine(
                        color = auroraAccent,
                        start = Offset(w * 0.56f, h * (top + 0.145f)),
                        end = Offset(w * 0.74f, h * (top + 0.145f)),
                        strokeWidth = stroke, cap = StrokeCap.Round
                    )
                }
            }
            ServiceShortcutGlyph.BACKUP -> {
                drawOval(
                    color = auroraAccent,
                    topLeft = Offset(w * 0.14f, h * 0.12f),
                    size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.23f),
                    style = Stroke(width = stroke)
                )
                drawLine(auroraAccent, Offset(w * 0.14f, h * 0.23f),
                    Offset(w * 0.14f, h * 0.81f), strokeWidth = stroke)
                drawLine(auroraAccent, Offset(w * 0.86f, h * 0.23f),
                    Offset(w * 0.86f, h * 0.81f), strokeWidth = stroke)
                for (y in listOf(0.52f, 0.81f)) {
                    drawOval(
                        color = auroraAccent,
                        topLeft = Offset(w * 0.14f, h * (y - 0.115f)),
                        size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.23f),
                        style = Stroke(width = stroke)
                    )
                }
            }
            ServiceShortcutGlyph.JOURNAL -> {
                val page = Path().apply {
                    moveTo(w * 0.22f, h * 0.08f)
                    lineTo(w * 0.64f, h * 0.08f)
                    lineTo(w * 0.83f, h * 0.28f)
                    lineTo(w * 0.83f, h * 0.91f)
                    lineTo(w * 0.22f, h * 0.91f)
                    close()
                }
                drawPath(page, auroraAccent, style = Stroke(
                    width = stroke, join = StrokeJoin.Round))
                drawLine(auroraAccent, Offset(w * 0.64f, h * 0.08f),
                    Offset(w * 0.64f, h * 0.29f), strokeWidth = stroke)
                drawLine(auroraAccent, Offset(w * 0.64f, h * 0.29f),
                    Offset(w * 0.83f, h * 0.29f), strokeWidth = stroke)
                for (y in listOf(0.43f, 0.58f, 0.73f)) {
                    drawLine(auroraAccent, Offset(w * 0.34f, h * y),
                        Offset(w * 0.69f, h * y), strokeWidth = stroke,
                        cap = StrokeCap.Round)
                }
            }
        }
    }
}

/** Evidence-first technical strip, following the fields in original 8489. */
@Composable
private fun AuroraServiceTechnicalRow(
    fields: ServiceTechnicalFields, compact: Boolean
) {
    if (compact) {
        val items = listOf(fields.pid, fields.init, fields.autostart, fields.uptime)
        Column(
            Modifier.fillMaxWidth()
                .background(Color(0xFF192B43), RoundedCornerShape(9.dp))
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Leave status messages (autostart/init) full width at 160% font.
            // PID and service uptime are the only short paired values.
            ServiceCardLayout.compactMetadataRows.forEach { indices ->
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    indices.forEach { index ->
                        val value = items[index]
                        Text(
                            value, modifier = Modifier.weight(1f)
                                .semantics { contentDescription = value },
                            color = secondaryText,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(fields.pid, fields.autostart, fields.uptime).forEach { value ->
                    Text(
                        value, modifier = Modifier.weight(1f)
                            .semantics { contentDescription = value },
                        color = secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp, lineHeight = 13.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                fields.init, color = secondaryText,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp, lineHeight = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}
