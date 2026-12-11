package dev.cm.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.sp

private val logSurface = Color(AuroraPalette.surface)
private val logOutline = Color(AuroraPalette.outline)
private val logSecondary = Color(AuroraPalette.secondary)
private val logAccent = Color(0xFF34DDF5)

/**
 * Журнал ошибок агента.
 *
 * Файл на роутере пишется с ротацией: после сбоя есть что прочитать, а размер
 * не растёт бесконечно. Экран показывает только хвост и не даёт ничего менять.
 */
@Composable
internal fun AuroraAgentLogSection(
    state: AgentLogState,
    onLoad: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = logSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, logOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraUtilityIcon(AuroraUtilityGlyph.CODE, logAccent, Modifier.size(20.dp))
                Text("Журнал ошибок", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.statusLabel(),
                    color = when {
                        state.error != null -> Color(0xFFFF929D)
                        state.lines.isNotEmpty() -> Color(0xFF4DE6A1)
                        else -> logSecondary
                    },
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, softWrap = false)
            }
            when {
                state.error != null -> Text(state.error, color = Color(0xFFFFC27C),
                    style = MaterialTheme.typography.bodySmall)
                !state.available -> Text(
                    "Журнал ведёт агент на роутере. В режиме локального SSH его нет.",
                    color = logSecondary, style = MaterialTheme.typography.bodySmall)
                state.lines.isEmpty() -> Text(
                    "Записей нет. Сюда попадают ошибки обработчиков агента; файл на роутере " +
                        "ротируется и не растёт бесконечно.",
                    color = logSecondary, style = MaterialTheme.typography.bodySmall)
                else -> {
                    for (line in state.lines.take(12)) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            AgentLogDisplay.timeOf(line)?.let {
                                Text(it, color = logSecondary,
                                    style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                            Text(AgentLogDisplay.line(AgentLogDisplay.messageOf(line)),
                                color = Color(0xFFB9C9DE), fontSize = 11.sp,
                                maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (state.lines.size > 12) {
                        Text("Показаны последние 12 из ${state.lines.size}.",
                            color = logSecondary,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            state.fetchedAt?.let {
                Text("Замер $it", color = logSecondary,
                    style = MaterialTheme.typography.labelSmall)
            }
            if (state.available) {
                OutlinedButton(onClick = onLoad, enabled = !state.loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { contentDescription = "Запросить журнал ошибок агента" },
                    shape = RoundedCornerShape(10.dp)) {
                    Text(if (state.loading) "Запрос…" else "Обновить журнал ошибок",
                        maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
