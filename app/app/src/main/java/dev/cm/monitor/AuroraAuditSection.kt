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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val auditSurface = Color(AuroraPalette.surface)
private val auditOutline = Color(AuroraPalette.outline)
private val auditSecondary = Color(AuroraPalette.secondary)
private val auditAccent = Color(0xFF34DDF5)

/**
 * Журнал операций агента: неудачные входы, срабатывания лимита, смена токена
 * и отзыв доступа.
 *
 * Журнал ведёт сам агент, приложение только читает его. Содержимого запросов
 * здесь нет — только действие, результат и время.
 */
@Composable
internal fun AuroraAuditSection(
    state: AuditScreenState,
    onLoad: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = auditSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, auditOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraUtilityIcon(AuroraUtilityGlyph.VERIFY, auditAccent, Modifier.size(20.dp))
                Text("Журнал операций", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.statusLabel(),
                    color = when {
                        state.error != null -> Color(0xFFFF929D)
                        state.entries.isNotEmpty() -> Color(0xFF4DE6A1)
                        else -> auditSecondary
                    },
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, softWrap = false)
            }

            when {
                state.error != null -> Text(state.error, color = Color(0xFFFFC27C),
                    style = MaterialTheme.typography.bodySmall)
                !state.available -> Text(
                    "Журнал ведёт агент. В режиме локального SSH его нет.",
                    color = auditSecondary, style = MaterialTheme.typography.bodySmall)
                state.entries.isEmpty() -> Text(
                    "Операций не зафиксировано. Сюда попадут неудачные входы, " +
                        "срабатывания лимита, смена токена и отзыв доступа.",
                    color = auditSecondary, style = MaterialTheme.typography.bodySmall)
                else -> {
                    for (entry in state.entries.take(10)) {
                        AuditRow(entry)
                    }
                    if (state.entries.size > 10) {
                        Text("Показаны последние 10 из ${state.entries.size}.",
                            color = auditSecondary,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            state.fetchedAt?.let {
                Text("Замер $it", color = auditSecondary,
                    style = MaterialTheme.typography.labelSmall)
            }
            if (state.available) {
                OutlinedButton(onClick = onLoad, enabled = !state.loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { contentDescription = "Запросить журнал операций у агента" },
                    shape = RoundedCornerShape(10.dp)) {
                    Text(if (state.loading) "Запрос…" else "Обновить журнал",
                        maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
            Text("В журнал не попадают токены, адреса клиентов и содержимое запросов.",
                color = auditSecondary, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun AuditRow(entry: AuditEntry) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(AuditDisplay.actionLabel(entry.action), modifier = Modifier.weight(1f),
                color = Color.White, style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(AuditDisplay.time(entry.at), color = auditSecondary,
                style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
        }
        Text(
            AuditDisplay.resultLabel(entry.result) +
                (entry.detail?.let { " · $it" } ?: ""),
            color = if (entry.result == "denied") Color(0xFFFFC27C) else auditSecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        HorizontalDivider(color = auditOutline, modifier = Modifier.padding(top = 4.dp))
    }
}
