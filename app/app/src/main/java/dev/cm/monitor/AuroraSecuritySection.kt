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

private val securitySurface = Color(AuroraPalette.surface)
private val securityOutline = Color(AuroraPalette.outline)
private val securitySecondary = Color(AuroraPalette.secondary)
private val securityAccent = Color(0xFF34DDF5)

/**
 * Безопасность удалённого доступа: что уже сделано и одна кнопка ротации.
 *
 * Ротация меняет токен на роутере и в приложении одной операцией: старый токен
 * перестаёт работать сразу, новый сохраняется в защищённом хранилище телефона.
 */
@Composable
internal fun AuroraSecuritySection(
    state: SecurityScreenState,
    onRotateRequest: () -> Unit,
    onRevokeRequest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = securitySurface, contentColor = Color.White),
        border = BorderStroke(1.dp, securityOutline),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuroraUtilityIcon(AuroraUtilityGlyph.VERIFY, securityAccent, Modifier.size(20.dp))
                Text("Безопасность доступа", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SecurityFact("Токен в адресе", "не передаётся, только заголовком")
            HorizontalDivider(color = securityOutline)
            SecurityFact("Соединение", "https обязателен, сертификат проверяет Android")
            HorizontalDivider(color = securityOutline)
            SecurityFact("Лимит агента", "120 запросов в минуту, 10 попыток входа")
            HorizontalDivider(color = securityOutline)
            SecurityFact("Ротация", "меняет токен в приложении и на роутере сразу")
            HorizontalDivider(color = securityOutline)
            SecurityFact("Удаление", "профиль и ключ уходят с телефона, агент закрывается")
            Button(
                onClick = onRotateRequest,
                enabled = state.canRotate,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = "Сменить токен агента" },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    when {
                        state.rotating -> "Меняем токен…"
                        !state.agentMode -> "Только для режима агента"
                        !state.hasToken -> "Нужен сохранённый токен"
                        else -> "Ротация токена агента"
                    },
                    maxLines = 2, style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onRevokeRequest,
                enabled = state.canRevoke,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = "Отозвать доступ к агенту" },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFF8F4E61)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF929D))
            ) {
                Text(
                    when {
                        state.revoking -> "Удаляем…"
                        state.revoked -> "Доступ отозван"
                        !state.agentMode -> "Только для режима агента"
                        !state.hasToken -> "Нужен сохранённый токен"
                        else -> "Удалить профиль и ключ"
                    },
                    maxLines = 2, style = MaterialTheme.typography.labelLarge)
            }
            state.status?.let { message ->
                Text(message, color = securitySecondary,
                    style = MaterialTheme.typography.bodySmall)
            }
            Text("Старый токен перестаёт работать сразу. Новый сохраняется в Keystore телефона.",
                color = securitySecondary,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SecurityFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.weight(0.8f), color = securitySecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, modifier = Modifier.weight(1.7f), color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
