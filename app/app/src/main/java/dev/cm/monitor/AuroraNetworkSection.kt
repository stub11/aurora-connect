package dev.cm.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val netSurface = Color(AuroraPalette.surface)
private val netOutline = Color(AuroraPalette.outline)
private val netSecondary = Color(AuroraPalette.secondary)
private val netAccent = Color(0xFF34DDF5)

/**
 * Сеть и клиенты: WAN, LAN и устройства в домашней сети.
 *
 * MAC-адреса не показываются: для списка «кто дома» они не нужны, а это лишний
 * идентификатор устройства. Трафик по каждому клиенту роутер не отдаёт, поэтому
 * экран честно пишет «нет данных», а не выдумывает нули.
 */
@Composable
internal fun AuroraNetworkSection(
    state: NetworkScreenState,
    onLoad: () -> Unit
) {
    val compact = LocalConfiguration.current.fontScale >= 1.3f
    var expanded by rememberSaveable { mutableStateOf(false) }
    val clients = state.clients
    val visible = if (expanded) clients else clients.take(6)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = netSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, netOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraUtilityIcon(AuroraUtilityGlyph.NETWORK, netAccent, Modifier.size(20.dp))
                Text("Сеть и клиенты", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.statusLabel(),
                    color = when {
                        state.error != null -> Color(0xFFFF929D)
                        state.hasData -> Color(0xFF4DE6A1)
                        else -> netSecondary
                    },
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, softWrap = false)
            }

            if (state.error != null) {
                Text(state.error, color = Color(0xFFFFC27C),
                    style = MaterialTheme.typography.bodySmall)
            } else if (!state.available) {
                Text("Сеть отдаёт только агент. Локальный SSH показывает состояние " +
                    "соединения, но не список клиентов.",
                    color = netSecondary, style = MaterialTheme.typography.bodySmall)
            } else if (!state.hasData) {
                Text("Нет данных: сеть ещё не запрашивалась.",
                    color = netSecondary, style = MaterialTheme.typography.bodySmall)
            } else {
                NetworkRow("WAN", NetworkDisplay.wan(state.info))
                HorizontalDivider(color = netOutline)
                NetworkRow("LAN", NetworkDisplay.lan(state.info))
                HorizontalDivider(color = netOutline)
                NetworkRow("Клиенты", NetworkDisplay.clientCount(clients))
                if (clients.isNotEmpty()) {
                    HorizontalDivider(color = netOutline)
                    Text("Устройства в домашней сети",
                        color = netSecondary, style = MaterialTheme.typography.labelSmall)
                    for (client in visible) {
                        ClientRow(client, compact)
                    }
                    if (clients.size > 6) {
                        TextButton(onClick = { expanded = !expanded },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(if (expanded) "Свернуть список"
                                else "Показать все (${clients.size})",
                                maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Text("MAC-адреса не показываются, трафик по клиентам роутер не отдаёт.",
                    color = netSecondary, style = MaterialTheme.typography.labelSmall)
                state.fetchedAt?.let {
                    Text("Замер $it", color = netSecondary,
                        style = MaterialTheme.typography.labelSmall)
                }
            }

            if (state.available) {
                OutlinedButton(onClick = onLoad, enabled = !state.loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { contentDescription = "Запросить сеть и клиентов у агента" },
                    shape = RoundedCornerShape(10.dp)) {
                    Text(
                        when {
                            state.loading -> "Запрос…"
                            state.hasData -> "Обновить сеть"
                            else -> "Загрузить сеть"
                        },
                        maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun NetworkRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 34.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.weight(0.7f), color = netSecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, modifier = Modifier.weight(1.8f), color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ClientRow(client: NetworkClient, compact: Boolean) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(NetworkDisplay.clientName(client), color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!compact) {
                Text(client.ip, color = netSecondary,
                    style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
        if (compact) {
            Text(client.ip, color = netSecondary,
                style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        Text(if (client.online) "●" else "○",
            color = if (client.online) Color(0xFF4DE6A1) else netSecondary,
            style = MaterialTheme.typography.labelSmall)
    }
}
