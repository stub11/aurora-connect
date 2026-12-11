package dev.cm.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val controlSurface = Color(AuroraPalette.surface)
private val controlOutline = Color(AuroraPalette.outline)
private val controlSecondary = Color(AuroraPalette.secondary)
private val controlAccent = Color(0xFF34DDF5)
private val controlDanger = Color(0xFFFF929D)

/**
 * Управление роутером: DNS-серверы, DoH и перезагрузка.
 *
 * Всё, что здесь меняет настройки, требует подтверждения: удаление — диалог,
 * перезагрузка — введённое слово. Если агент запущен без `-allow-control`,
 * раздел честно говорит об этом и ничего не отправляет.
 */
@Composable
internal fun AuroraRouterControlSection(
    state: RouterControlState,
    draftAddress: String,
    onDraftChange: (String) -> Unit,
    onLoad: () -> Unit,
    onAdd: () -> Unit,
    onDelete: (DnsServerEntry) -> Unit,
    onDohChange: (Boolean) -> Unit,
    onRebootRequest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = controlSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, controlOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraUtilityIcon(AuroraUtilityGlyph.SETTINGS, controlAccent, Modifier.size(20.dp))
                Text("Управление роутером", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.statusLabel(), color = controlSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, softWrap = false)
            }
            if (state.fetchedAt != null) {
                Text("Агент ${state.capabilities.agentVersion} · " +
                    "${state.capabilities.platform} · " +
                    state.capabilities.controlLevelLabel(),
                    color = controlSecondary, style = MaterialTheme.typography.labelSmall)
            }
            when {
                !state.available -> {
                    Text("Управление доступно только в режиме агента: по SSH приложение " +
                        "только читает.",
                        color = controlSecondary, style = MaterialTheme.typography.bodySmall)
                }
                state.fetchedAt == null && !state.loading -> {
                    Text("Загрузите настройки, чтобы увидеть DNS-серверы роутера и " +
                        "доступность управления.",
                        color = controlSecondary, style = MaterialTheme.typography.bodySmall)
                }
                !state.capabilities.canDns -> {
                    Text("Агент запущен с уровнем «" +
                        state.capabilities.controlLevelLabel() + "»: менять настройки " +
                        "роутера нельзя. Перезапустите агент с -control-level config " +
                        "(или full, если нужна и перезагрузка).",
                        color = Color(0xFFFFC27C), style = MaterialTheme.typography.bodySmall)
                }
                else -> {
                    Text("DNS-серверы роутера",
                        color = Color.White, fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall)
                    if (state.servers.isEmpty()) {
                        Text("Серверы не заданы: роутер получает DNS от провайдера.",
                            color = controlSecondary, style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.servers.forEach { entry ->
                            DnsServerRow(entry, state.busy) { onDelete(entry) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = draftAddress,
                            onValueChange = onDraftChange,
                            label = { Text("IP-адрес DNS-сервера") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onAdd,
                            enabled = !state.busy &&
                                RouterControl.normalize(draftAddress) != null,
                            modifier = Modifier.heightIn(min = 48.dp)
                                .semantics { contentDescription = "Добавить DNS-сервер" },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Добавить", maxLines = 1) }
                    }
                    RouterControl.normalize(draftAddress).let { valid ->
                        if (valid == null && draftAddress.isNotBlank()) {
                            Text(RouterControl.problem(draftAddress) ?: "",
                                color = Color(0xFFFFC27C),
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    HorizontalDivider(color = controlOutline)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("DNS-over-HTTPS", color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(
                                when {
                                    !state.dohSupported ->
                                        "Прошивка роутера не поддерживает DoH"
                                    !state.capabilities.canDoh ->
                                        "Недоступно на этом уровне управления"
                                    state.dohEnabled -> "Включён"
                                    else -> "Выключен"
                                },
                                color = controlSecondary,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = state.dohEnabled,
                            onCheckedChange = onDohChange,
                            enabled = state.dohSupported && state.capabilities.canDoh &&
                                !state.busy
                        )
                    }
                    HorizontalDivider(color = controlOutline)
                    if (state.capabilities.canReboot) {
                        OutlinedButton(
                            onClick = onRebootRequest,
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .semantics { contentDescription = "Перезагрузить роутер" },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF8F4E61)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = controlDanger)
                        ) {
                            Text("Перезагрузить роутер", maxLines = 1,
                                style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Text("Перезагрузка недоступна: нужен уровень управления full. " +
                            "Это действие рвёт связь, поэтому включается отдельно.",
                            color = controlSecondary,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Изменения сохраняются в конфигурации роутера и переживают " +
                        "перезагрузку. Каждая операция попадает в журнал.",
                        color = controlSecondary,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
            state.error?.let {
                Text(it, color = Color(0xFFFFC27C),
                    style = MaterialTheme.typography.bodySmall)
            }
            state.status?.let {
                Text(it, color = controlAccent,
                    style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = onLoad, enabled = !state.loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = "Запросить настройки DNS у агента" },
                shape = RoundedCornerShape(10.dp)) {
                Text(
                    when {
                        state.loading -> "Запрос…"
                        state.fetchedAt != null -> "Обновить"
                        else -> "Загрузить DNS-серверы"
                    },
                    maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun DnsServerRow(
    entry: DnsServerEntry,
    busy: Boolean,
    onDelete: () -> Unit
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(entry.address, color = Color.White,
                style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            if (entry.local) {
                Text("Локальный резолвер роутера", color = controlSecondary,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        val blocked = RouterControl.deleteBlockedReason(entry)
        if (blocked == null) {
            OutlinedButton(onClick = onDelete, enabled = !busy,
                modifier = Modifier.heightIn(min = 40.dp)
                    .semantics { contentDescription = "Удалить DNS-сервер ${entry.address}" },
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 10.dp)) {
                Text("Удалить", maxLines = 1, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
