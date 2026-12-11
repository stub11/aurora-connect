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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val historySurface = Color(AuroraPalette.surface)
private val historyOutline = Color(AuroraPalette.outline)
private val historySecondary = Color(AuroraPalette.secondary)
private val historyAccent = Color(0xFF34DDF5)

/**
 * История замеров на телефоне.
 *
 * По умолчанию выключена: приложение не пишет на диск ничего, пока владелец
 * сам не включит хранение. Записи остаются только на устройстве.
 */
@Composable
internal fun AuroraHistorySection(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    records: List<HistoryRecord>,
    onClear: () -> Unit
) {
    val compact = LocalConfiguration.current.fontScale >= 1.3f
    var windowIndex by rememberSaveable { mutableIntStateOf(0) }
    val window = HistoryWindow.values().getOrElse(windowIndex) { HistoryWindow.HOUR }
    // Окно считается от текущего момента: при каждом новом опросе экран
    // перерисовывается, и «последние 24 часа» сдвигаются сами.
    val nowMillis = System.currentTimeMillis()
    val points = HistoryBuckets.window(records, window, nowMillis)
    val cpu = points.map { it.cpu }
    val ram = points.map { it.ram }
    val temp = points.map { it.temp }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = historySurface, contentColor = Color.White),
        border = BorderStroke(1.dp, historyOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraUtilityIcon(AuroraUtilityGlyph.STATUS_UNKNOWN, historyAccent,
                    Modifier.size(18.dp))
                Text("История", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (enabled) "Включена" else "Выключена",
                    color = if (enabled) Color(0xFF4DE6A1) else historySecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, softWrap = false)
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = enabled,
                    role = Role.Switch,
                    onValueChange = onEnabledChange
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Switch(checked = enabled, onCheckedChange = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (compact) "Хранить на телефоне"
                        else "Хранить историю на телефоне",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 2)
                    Text("Одна точка в минуту, хранится сутки",
                        color = historySecondary,
                        style = MaterialTheme.typography.labelSmall, maxLines = 2)
                }
            }
            if (!enabled) {
                Text("Выключено по умолчанию. Пока хранение не включено, приложение " +
                    "ничего не пишет на диск. Записи не отправляются никуда.",
                    color = historySecondary,
                    style = MaterialTheme.typography.bodySmall)
            } else {
                HorizontalDivider(color = historyOutline)
                Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HistoryWindow.values().forEachIndexed { index, item ->
                        FilterChip(selected = windowIndex == index,
                            onClick = { windowIndex = index },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                .semantics {
                                    contentDescription = "История за ${item.label}"
                                },
                            label = {
                                Text(if (compact) item.compactLabel else item.label,
                                    maxLines = 1, softWrap = false,
                                    style = MaterialTheme.typography.labelSmall)
                            })
                    }
                }
                if (points.isEmpty()) {
                    Text("Нет данных за ${window.label}: история копится по мере опросов.",
                        color = historySecondary,
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Точек в окне: ${points.size} · всего записей: ${records.size}",
                        color = historySecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    HistoryChartRow("CPU", cpu, percent = true)
                    HistoryChartRow("Память", ram, percent = true)
                    HistoryChartRow("Температура", temp, percent = false, unit = "°C")
                }
                OutlinedButton(onClick = onClear,
                    enabled = records.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { contentDescription = "Удалить историю с телефона" },
                    shape = RoundedCornerShape(10.dp)) {
                    Text(if (records.isEmpty()) "История пуста"
                        else "Удалить историю (${records.size})",
                        maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
            Text("История живёт только в памяти телефона и не входит в отчёты.",
                color = historySecondary,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun HistoryChartRow(
    title: String,
    values: List<Double?>,
    percent: Boolean,
    unit: String = ""
) {
    val last = values.lastOrNull()?.takeIf { it.isFinite() }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.widthIn(min = 92.dp).weight(0.9f),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = historySecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (percent) MonitoringDisplay.percent(last)
                else last?.let { String.format(java.util.Locale.US, "%.1f%s", it, unit) } ?: "—",
                color = historyAccent, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Sparkline(values, historyAccent,
            modifier = Modifier.weight(1.6f).height(48.dp),
            percentScale = percent)
    }
}
