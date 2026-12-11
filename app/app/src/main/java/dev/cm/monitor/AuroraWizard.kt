package dev.cm.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val wizardSurface = Color(AuroraPalette.surface)
private val wizardOutline = Color(AuroraPalette.outline)
private val wizardSecondary = Color(AuroraPalette.secondary)
private val wizardAccent = Color(0xFF34DDF5)
private val wizardMint = Color(0xFF26E1AC)

/**
 * Мастер первого запуска: три шага вместо пустой формы с десятком полей.
 *
 * Пользователь видит только то, что нужно на текущем шаге, и может вернуться
 * назад. Ручная форма остаётся доступна кнопкой «Настроить вручную».
 */
@Composable
internal fun AuroraOnboardingWizard(
    step: Int,
    url: String,
    token: String,
    name: String,
    check: AgentCheckState,
    busy: Boolean,
    generatedToken: String?,
    commandCopied: Boolean,
    onStepChange: (Int) -> Unit,
    onUrlChange: (String) -> Unit,
    onTokenChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onGenerate: () -> Unit,
    onCopyCommand: () -> Unit,
    onCheck: () -> Unit,
    onConnect: () -> Unit,
    onManual: () -> Unit
) {
    val compact = LocalConfiguration.current.fontScale >= 1.3f
    val blocker = OnboardingWizard.blocker(step, url, token)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = wizardSurface, contentColor = Color.White),
        border = BorderStroke(1.dp, wizardOutline),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Настройка", modifier = Modifier.weight(1f), color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(OnboardingWizard.progressLabel(step), color = wizardAccent,
                    style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(OnboardingWizard.STEPS) { index ->
                    Box(
                        Modifier.weight(1f).height(4.dp)
                            .background(
                                if (index <= step) wizardMint else Color(0xFF2A3547),
                                RoundedCornerShape(2.dp))
                            .semantics {
                                contentDescription = "Шаг ${index + 1}" +
                                    if (index <= step) " пройден" else ""
                            }
                    )
                }
            }
            Text(OnboardingWizard.title(step), color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
            Text(OnboardingWizard.hint(step), color = wizardSecondary,
                style = MaterialTheme.typography.bodySmall)

            when (step) {
                0 -> {
                    OutlinedTextField(name, { onNameChange(it.take(60)) },
                        label = { Text("Имя роутера (по желанию)") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Text("Дальше — токен. Его создаст приложение, вводить вручную не нужно.",
                        color = wizardSecondary, style = MaterialTheme.typography.labelSmall)
                }
                1 -> {
                    OutlinedTextField(token, onTokenChange,
                        label = { Text("Токен агента") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedButton(onClick = onGenerate,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Сгенерировать токен", maxLines = 1,
                            style = MaterialTheme.typography.labelLarge)
                    }
                    generatedToken?.let { fresh ->
                        Card(colors = CardDefaults.cardColors(
                                containerColor = Color(0xFF1D3049), contentColor = Color.White),
                            border = BorderStroke(1.dp, wizardOutline),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Команда для роутера", color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge)
                                Text(AgentOnboarding.installCommand(fresh),
                                    color = Color(0xFFB9C9DE),
                                    style = MaterialTheme.typography.labelSmall)
                                OutlinedButton(onClick = onCopyCommand,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text(if (commandCopied) "Скопировано"
                                        else "Скопировать команду",
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
                else -> {
                    OutlinedTextField(url, onUrlChange,
                        label = { Text("Адрес агента (https://…)") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedButton(onClick = onCheck, enabled = !check.running,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text(if (check.running) "Проверяем…" else "Проверить подключение",
                            maxLines = 1, style = MaterialTheme.typography.labelLarge)
                    }
                    Text(check.describe(),
                        color = when (check.ok) {
                            true -> wizardMint
                            false -> Color(0xFFFFC27C)
                            null -> wizardSecondary
                        },
                        style = MaterialTheme.typography.bodySmall)
                }
            }

            if (blocker != null) {
                Text(blocker, color = Color(0xFFFFC27C),
                    style = MaterialTheme.typography.bodySmall)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (step > 0) {
                    OutlinedButton(onClick = { onStepChange(OnboardingWizard.previous(step)) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Назад", maxLines = 1, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (step < OnboardingWizard.STEPS - 1) {
                    Button(onClick = { onStepChange(OnboardingWizard.next(step)) },
                        enabled = blocker == null,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Дальше", maxLines = 1, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Button(onClick = onConnect,
                        enabled = !busy && OnboardingWizard.canConnect(url, token),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = wizardMint, contentColor = Color(0xFF071C1B)),
                        contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text(if (busy) "Подключаемся…" else "Подключиться",
                            maxLines = 1, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            TextButton(onClick = onManual,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (compact) "Вручную" else "Настроить вручную",
                    maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
