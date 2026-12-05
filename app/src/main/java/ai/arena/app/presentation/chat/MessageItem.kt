package ai.arena.app.presentation.chat

import ai.arena.app.domain.model.Attachment
import ai.arena.app.domain.model.AttachmentKind
import ai.arena.app.domain.model.Message
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.MessageStatus
import ai.arena.app.presentation.components.MarkdownText
import ai.arena.app.presentation.icons.SparkleLogo
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.ErrorRed
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File

/** Одно сообщение в списке: пузырь пользователя или ответ модели с Markdown. */
@Composable
fun MessageItem(
    message: Message,
    isLastAssistant: Boolean,
    taskMode: Boolean,
    onCopy: (String) -> Unit,
    onRegenerate: () -> Unit,
    onDelete: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onSaveToLibrary: (Message) -> Unit,
    onToggleTaskStep: (String, Int) -> Unit,
    onOpenImage: (String) -> Unit,
) {
    when (message.role) {
        MessageRole.USER -> UserMessage(message, onOpenImage)
        MessageRole.ASSISTANT -> AssistantMessage(
            message = message,
            isLast = isLastAssistant,
            taskMode = taskMode,
            onCopy = onCopy,
            onRegenerate = onRegenerate,
            onDelete = onDelete,
            onSpeak = onSpeak,
            onSaveToLibrary = onSaveToLibrary,
            onToggleTaskStep = onToggleTaskStep,
        )

        MessageRole.SYSTEM -> Unit
    }
}

@Composable
private fun UserMessage(message: Message, onOpenImage: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.widthIn(max = 340.dp),
        ) {
            if (message.attachments.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 6.dp),
                ) {
                    message.attachments.take(4).forEach { attachment ->
                        AttachmentPreview(attachment, onOpenImage)
                    }
                }
            }
            if (message.content.isNotBlank()) {
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomEnd = 6.dp, bottomStart = 22.dp),
                ) {
                    SelectionContainer {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentPreview(attachment: Attachment, onOpenImage: (String) -> Unit) {
    if (attachment.kind == AttachmentKind.IMAGE) {
        AsyncImage(
            model = File(attachment.path),
            contentDescription = attachment.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onOpenImage(attachment.path) },
        )
    } else {
        Surface(color = SurfaceDark, shape = RoundedCornerShape(16.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = AccentBlue,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = attachment.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp),
                )
            }
        }
    }
}

@Composable
private fun AssistantMessage(
    message: Message,
    isLast: Boolean,
    taskMode: Boolean,
    onCopy: (String) -> Unit,
    onRegenerate: () -> Unit,
    onDelete: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onSaveToLibrary: (Message) -> Unit,
    onToggleTaskStep: (String, Int) -> Unit,
) {
    val streaming = message.status == MessageStatus.STREAMING
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        SparkleLogo(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp),
            animated = streaming,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (!message.reasoning.isNullOrBlank()) {
                ReasoningBlock(message.reasoning)
            }
            when {
                message.content.isBlank() && streaming -> ThinkingIndicator()
                message.content.isNotBlank() -> SelectionContainer {
                    MarkdownText(
                        text = message.content,
                        taskMode = taskMode,
                        onTaskToggle = { index -> onToggleTaskStep(message.id, index) },
                    )
                }
            }
            if (message.status == MessageStatus.ERROR) {
                ErrorBlock(message.error, onRetry = onRegenerate)
            }
            if (!streaming) {
                AssistantActions(
                    isLast = isLast,
                    onCopy = { onCopy(message.content) },
                    onRegenerate = onRegenerate,
                    onSpeak = { onSpeak(message.content) },
                    onSave = { onSaveToLibrary(message) },
                    onDelete = { onDelete(message.id) },
                )
            }
        }
    }
}

@Composable
private fun ReasoningBlock(reasoning: String) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Размышления модели",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
            )
        }
        if (expanded) {
            SelectionContainer {
                Text(
                    text = reasoning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 22.dp, bottom = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ThinkingIndicator() {
    val transition = rememberInfiniteTransition(label = "thinking")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "thinkingAlpha",
    )
    Text(
        text = "Думаю…",
        style = MaterialTheme.typography.bodyLarge,
        color = TextSecondary.copy(alpha = alpha),
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun ErrorBlock(error: String?, onRetry: () -> Unit) {
    Column(Modifier.padding(top = 6.dp)) {
        Text(
            text = error ?: "Не удалось получить ответ",
            style = MaterialTheme.typography.bodyMedium,
            color = ErrorRed,
        )
        TextButton(onClick = onRetry, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Повторить", style = MaterialTheme.typography.labelLarge, color = AccentBlue)
        }
    }
}

@Composable
private fun AssistantActions(
    isLast: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    onSpeak: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionIcon(Icons.Outlined.ContentCopy, "Копировать", onCopy)
        if (isLast) {
            ActionIcon(Icons.Outlined.Refresh, "Сгенерировать заново", onRegenerate)
        }
        ActionIcon(Icons.AutoMirrored.Outlined.VolumeUp, "Озвучить", onSpeak)
        ActionIcon(Icons.Outlined.BookmarkBorder, "Сохранить в библиотеку", onSave)
        ActionIcon(Icons.Outlined.Delete, "Удалить", onDelete)
    }
}

@Composable
private fun ActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}
