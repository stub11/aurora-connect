package dev.cm.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val alertsSurface = Color(AuroraPalette.surface)
private val alertsOutline = Color(AuroraPalette.outline)
private val alertsSecondary = Color(AuroraPalette.secondary)
private val alertsAccent = Color(0xFF34DDF5)

/**
 * Настройки уведомлений.
 *
 * Каждое правило выключается отдельно; порог температуры выбирается из
 * разумных значений. Уведомления приходят на телефон, пока приложение
 * опрашивает роутер.
 */
@Composable
internal fun AuroraAlertsSection(
    settings: AlertSettings,
    permissionGranted: Boolean,
    onChange: (AlertSettings) -> Unit,
    onRequestPermission: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = alertsSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, alertsOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraUtilityIcon(AuroraUtilityGlyph.STATUS_UNKNOWN, alertsAccent,
                    Modifier.size(20.dp))
                Text("Уведомления", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (settings.temperature || settings.serviceDown || settings.connectionLost)
                    "Включены" else "Выключены",
                    color = alertsSecondary, style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, softWrap = false)
            }

            if (!permissionGranted) {
                Text("Android не разрешил показывать уведомления. Без разрешения правила " +
                    "работают, но сообщения не появятся.",
                    color = Color(0xFFFFC27C), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp)) {
                    Text("Разрешить уведомления", maxLines = 1,
                        style = MaterialTheme.typography.labelLarge)
                }
                HorizontalDivider(color = alertsOutline)
            }

            AlertToggle("Перегрев роутера", "температура выше порога",
                settings.temperature) { onChange(settings.copy(temperature = it)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(70.0, 80.0, 90.0, 100.0).forEach { limit ->
                    FilterChip(
                        selected = settings.temperatureLimitC == limit,
                        onClick = { onChange(settings.copy(temperatureLimitC = limit)) },
                        enabled = settings.temperature,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .semantics { contentDescription = "Порог ${limit.toInt()} градусов" },
                        label = {
                            Text("${limit.toInt()}°", maxLines = 1, softWrap = false,
                                style = MaterialTheme.typography.labelSmall)
                        })
                }
            }
            HorizontalDivider(color = alertsOutline)
            AlertToggle("Падение службы", "D2K или DoQ остановились",
                settings.serviceDown) { onChange(settings.copy(serviceDown = it)) }
            HorizontalDivider(color = alertsOutline)
            AlertToggle("Потеря связи", "три неудачных опроса подряд",
                settings.connectionLost) { onChange(settings.copy(connectionLost = it)) }
            HorizontalDivider(color = alertsOutline)
            AlertToggle("Тихие часы", "с 23:00 до 08:00 не беспокоить",
                settings.quietHours.enabled) {
                onChange(settings.copy(quietHours = settings.quietHours.copy(enabled = it)))
            }
            Text("Не больше уведомлений в час:",
                color = alertsSecondary, style = MaterialTheme.typography.labelSmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(3, 6, 12).forEach { limit ->
                    FilterChip(
                        selected = settings.perHourLimit == limit,
                        onClick = { onChange(settings.copy(perHourLimit = limit)) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .semantics { contentDescription = "Не больше $limit в час" },
                        label = {
                            Text("$limit", maxLines = 1, softWrap = false,
                                style = MaterialTheme.typography.labelSmall)
                        })
                }
            }
            Text("Одно и то же событие не повторяется чаще раза в 10 минут. " +
                "Уведомления приходят, пока приложение опрашивает роутер.",
                color = alertsSecondary, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun AlertToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
            value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Switch(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = alertsSecondary,
                style = MaterialTheme.typography.labelSmall, maxLines = 2)
        }
    }
}
