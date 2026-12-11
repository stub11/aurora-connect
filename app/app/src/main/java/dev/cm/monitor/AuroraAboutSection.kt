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

private val aboutSurface = Color(AuroraPalette.surface)
private val aboutOutline = Color(AuroraPalette.outline)
private val aboutSecondary = Color(AuroraPalette.secondary)
private val aboutAccent = Color(0xFF34DDF5)

/**
 * Экран «О приложении»: что установлено и когда был последний контакт с роутером.
 *
 * Версия агента известна только после успешной проверки — до неё так и написано,
 * чтобы не показывать выдуманное число.
 */
@Composable
internal fun AuroraAboutSection(
    appVersion: String,
    agentVersion: String?,
    agentHostname: String?,
    lastSampleTime: String?,
    lastSampleSource: String,
    check: AgentCheckState,
    onCheckAgent: () -> Unit,
    apkSignature: String = ""
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = aboutSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, aboutOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraUtilityIcon(AuroraUtilityGlyph.STATUS_UNKNOWN, aboutAccent,
                    Modifier.size(20.dp))
                Text("О приложении", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AboutRow("Приложение", "v$appVersion")
            HorizontalDivider(color = aboutOutline)
            AboutRow("Агент", agentVersion?.let { "v$it" } ?: "Не проверялся")
            agentHostname?.let {
                HorizontalDivider(color = aboutOutline)
                AboutRow("Устройство", it)
            }
            HorizontalDivider(color = aboutOutline)
            AboutRow("Последний контакт", lastSampleTime ?: "Нет данных")
            HorizontalDivider(color = aboutOutline)
            AboutRow("Источник данных", lastSampleSource)
            if (apkSignature.isNotBlank()) {
                HorizontalDivider(color = aboutOutline)
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Подпись релизного ключа · SHA-256",
                        color = aboutSecondary, style = MaterialTheme.typography.labelSmall)
                    Text(apkSignature.chunked(2).joinToString(":"),
                        color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (check.ok != null || check.running) {
                Text(check.describe(),
                    color = when (check.ok) {
                        true -> Color(0xFF4DE6A1)
                        false -> Color(0xFFFFC27C)
                        null -> aboutSecondary
                    },
                    style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = onCheckAgent, enabled = !check.running,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = "Проверить агента и его версию" },
                shape = RoundedCornerShape(10.dp)) {
                Text(if (check.running) "Проверяем…" else "Проверить агента",
                    maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.weight(0.8f), color = aboutSecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, modifier = Modifier.weight(1.6f), color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
