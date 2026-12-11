package dev.cm.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.sp

private val detailSurface = Color(AuroraPalette.surface)
private val detailOutline = Color(AuroraPalette.outline)
private val detailSecondary = Color(AuroraPalette.secondary)
private val detailAccent = Color(0xFF34DDF5)

/**
 * Детали службы: состояние, PID, время работы, память, CPU, автозапуск и лог.
 *
 * Всё приходит одним ответом агента. Пока детали не запрошены, карточка честно
 * говорит «нет данных», а не показывает нули.
 */
@Composable
internal fun AuroraServiceDetailSection(
    state: ServiceDetailState,
    onSelectTarget: (ServiceTarget) -> Unit,
    onLoad: () -> Unit
) {
    val compact = LocalConfiguration.current.fontScale >= 1.3f
    var logExpanded by rememberSaveable { mutableStateOf(false) }
    val detail = state.detail

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = detailSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, detailOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraNavIcon(1, true, Modifier.size(20.dp))
                Text("Детали службы", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.statusLabel(),
                    color = when {
                        state.error != null -> Color(0xFFFF929D)
                        detail != null -> Color(0xFF4DE6A1)
                        else -> detailSecondary
                    },
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, softWrap = false)
            }
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ServiceTargets.all.forEach { target ->
                    FilterChip(
                        selected = state.target.key == target.key,
                        onClick = { onSelectTarget(target) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .semantics { contentDescription = "Детали службы ${target.label}" },
                        label = {
                            Text(target.label, maxLines = 1, softWrap = false,
                                style = MaterialTheme.typography.labelMedium)
                        })
                }
            }
            if (state.error != null) {
                Text(state.error, color = Color(0xFFFFC27C),
                    style = MaterialTheme.typography.bodySmall)
            } else if (!state.available) {
                Text("Детали отдаёт только агент. Локальный SSH показывает состояние " +
                    "службы без лога и времени работы процесса.",
                    color = detailSecondary,
                    style = MaterialTheme.typography.bodySmall)
            } else if (detail == null) {
                Text("Нет данных: детали ещё не запрашивались.",
                    color = detailSecondary,
                    style = MaterialTheme.typography.bodySmall)
            } else {
                DetailRow("Состояние", ServiceDetailDisplay.state(detail.running),
                    good = detail.running)
                HorizontalDivider(color = detailOutline)
                DetailRow("PID", ServiceDetailDisplay.pidLabel(detail.mainPid, detail.pids.size))
                HorizontalDivider(color = detailOutline)
                DetailRow("Время работы", ServiceDetailDisplay.uptime(detail.uptimeSeconds))
                HorizontalDivider(color = detailOutline)
                DetailRow("Память", ServiceDetailDisplay.memory(detail.rssKb))
                HorizontalDivider(color = detailOutline)
                DetailRow("CPU", ServiceDetailDisplay.cpu(state.cpuPercent))
                HorizontalDivider(color = detailOutline)
                DetailRow("Автозапуск", ServiceDetailDisplay.autostart(detail.enabled),
                    good = detail.enabled)
                if (detail.script.isNotBlank()) {
                    HorizontalDivider(color = detailOutline)
                    DetailRow("Скрипт", detail.script)
                }
                HorizontalDivider(color = detailOutline)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Лог", modifier = Modifier.weight(1f), color = detailSecondary,
                        style = MaterialTheme.typography.labelSmall)
                    Text(ServiceDetailDisplay.logSummary(detail.logTail.size),
                        color = detailSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, softWrap = false)
                }
                if (detail.logTail.isEmpty()) {
                    Text("Файл лога не найден или пуст.",
                        color = detailSecondary, style = MaterialTheme.typography.bodySmall)
                } else {
                    val shown = if (logExpanded) detail.logTail else detail.logTail.takeLast(6)
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (line in shown) {
                            Text(line, color = Color(0xFFB9C9DE),
                                fontSize = 11.sp, maxLines = 3,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (detail.logTail.size > 6) {
                        TextButton(onClick = { logExpanded = !logExpanded },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(if (logExpanded) "Свернуть лог"
                                else "Показать весь хвост (${detail.logTail.size})",
                                maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (state.needsSecondSample) {
                    Text("Процент CPU появится после второго замера.",
                        color = detailSecondary,
                        style = MaterialTheme.typography.labelSmall)
                }
                if (state.fetchedAt != null) {
                    Text("Замер ${state.fetchedAt}",
                        color = detailSecondary,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
            if (state.available) {
                OutlinedButton(onClick = onLoad, enabled = !state.loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics {
                            contentDescription =
                                "Запросить детали службы ${state.target.label}"
                        },
                    shape = RoundedCornerShape(10.dp)) {
                    Text(
                        when {
                            state.loading -> "Запрос…"
                            detail != null -> "Обновить детали"
                            else -> if (compact) "Запросить" else "Запросить детали"
                        },
                        maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
            }
            Text("Только чтение: лог и состояние показываются, команды не выполняются.",
                color = detailSecondary,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, good: Boolean? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.weight(0.8f), color = detailSecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, modifier = Modifier.weight(1.6f),
            color = when (good) {
                true -> Color(0xFF4DE6A1)
                false -> Color(0xFFFFC27C)
                null -> Color.White
            },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
