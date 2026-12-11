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

private val backupSurface = Color(AuroraPalette.surface)
private val backupOutline = Color(AuroraPalette.outline)
private val backupSecondary = Color(AuroraPalette.secondary)
private val backupAccent = Color(0xFF34DDF5)

/**
 * Резервная копия настроек: сохранить и загрузить файл.
 *
 * Копия намеренно не содержит ключей: пароль SSH и токен агента сюда не
 * попадают и после загрузки вводятся заново. Файл можно хранить где угодно —
 * утечка копии не даёт доступа к роутеру.
 */
@Composable
internal fun AuroraSettingsBackupSection(
    status: String?,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = backupSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, backupOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraUtilityIcon(AuroraUtilityGlyph.BACKUP, backupAccent, Modifier.size(20.dp))
                Text("Настройки: копия и восстановление",
                    modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text("В файл попадут профиль подключения без пароля и токена, интервал опроса, " +
                "включение истории и правила уведомлений.",
                color = backupSecondary, style = MaterialTheme.typography.bodySmall)
            HorizontalDivider(color = backupOutline)
            OutlinedButton(
                onClick = onExport,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = "Сохранить настройки приложения в файл" },
                shape = RoundedCornerShape(10.dp)
            ) {
                AuroraUtilityIcon(AuroraUtilityGlyph.BACKUP, Color.White, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Сохранить настройки в файл", maxLines = 2,
                    style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onImport,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = "Загрузить настройки приложения из файла" },
                shape = RoundedCornerShape(10.dp)
            ) {
                AuroraUtilityIcon(AuroraUtilityGlyph.RESTORE, Color.White, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Загрузить настройки из файла", maxLines = 2,
                    style = MaterialTheme.typography.labelLarge)
            }
            Text("Пароль SSH и токен агента в файл не записываются и из файла не читаются: " +
                "после загрузки их вводят заново в форме подключения.",
                color = backupSecondary, style = MaterialTheme.typography.labelSmall)
            status?.let { message ->
                Text(message, color = backupAccent,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
