package ai.arena.app.presentation.auth

import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.SurfaceDarkElevated
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import ai.arena.app.presentation.theme.TextTertiary
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Диалог подключения Arena AI: показывает код подтверждения, пока пользователь
 * входит в аккаунт на портале, и сообщает результат.
 */
@Composable
fun ArenaLoginDialog(
    ui: ArenaLoginUiState,
    onOpenBrowser: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!ui.visible) return
    val finished = ui.approved || ui.error != null

    AlertDialog(
        onDismissRequest = { if (finished) onDismiss() else onCancel() },
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = when {
                    ui.approved -> "Arena AI подключён"
                    ui.error != null -> "Не удалось подключить"
                    else -> "Подтвердите вход в браузере"
                },
                color = TextPrimary,
            )
        },
        text = {
            when {
                ui.starting -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = AccentBlue,
                    )
                    Spacer(Modifier.size(12.dp))
                    Text("Запрашиваем код подтверждения…", color = TextSecondary)
                }

                ui.userCode != null -> Column {
                    Text(
                        text = "Войдите в свой аккаунт Arena AI (Google или почта) и подтвердите " +
                            "подключение. Код на сайте должен совпадать с этим:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = SurfaceDarkElevated,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = ui.userCode,
                            style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 3.sp),
                            color = AccentBlue,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Осталось ${ui.secondsLeft} с",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                        )
                        TextButton(onClick = { onCopyLink(ui.approvalUrl.orEmpty()) }) {
                            Text("Скопировать ссылку", color = AccentBlue)
                        }
                    }
                }

                ui.approved -> Text(
                    text = "API-ключ получен и сохранён. Прямой чат через Arena AI доступен.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                else -> Text(
                    text = ui.error.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        },
        confirmButton = {
            when {
                ui.userCode != null -> TextButton(
                    onClick = { onOpenBrowser(ui.approvalUrl.orEmpty()) },
                ) {
                    Text("Открыть браузер", color = AccentBlue)
                }

                ui.approved -> TextButton(onClick = onDismiss) {
                    Text("Готово", color = AccentBlue)
                }

                ui.error != null -> TextButton(onClick = onRetry) {
                    Text("Попробовать снова", color = AccentBlue)
                }

                else -> Unit
            }
        },
        dismissButton = {
            when {
                ui.userCode != null -> TextButton(onClick = onCancel) {
                    Text("Отмена", color = TextSecondary)
                }

                ui.error != null -> TextButton(onClick = onDismiss) {
                    Text("Закрыть", color = TextSecondary)
                }

                else -> Unit
            }
        },
    )
}
