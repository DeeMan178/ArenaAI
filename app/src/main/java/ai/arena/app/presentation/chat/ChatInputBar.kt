package ai.arena.app.presentation.chat

import ai.arena.app.domain.model.Attachment
import ai.arena.app.domain.model.AttachmentKind
import ai.arena.app.domain.model.ChatMode
import ai.arena.app.presentation.icons.WaveIcon
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.DividerDark
import ai.arena.app.presentation.theme.Graphite
import ai.arena.app.presentation.theme.OnAccent
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import ai.arena.app.presentation.theme.TextTertiary
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import java.io.File

/**
 * Нижняя панель: вложения, переключатель режимов «Чат / Задача» и капсула ввода.
 *
 * Отступы: [navigationBarsPadding] + [imePadding]. Модификаторы insets «потребляют» применённые
 * отступы, поэтому итог равен max(высота навбара, высота клавиатуры): поле плавно поднимается
 * строго над клавиатурой и не перекрывает системные кнопки, когда клавиатура скрыта.
 */
@Composable
fun ChatInputBar(
    text: String,
    mode: ChatMode,
    attachments: List<Attachment>,
    isStreaming: Boolean,
    voiceListening: Boolean,
    sendWithEnter: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onModeChange: (ChatMode) -> Unit,
    onMicClick: () -> Unit,
    onLiveClick: () -> Unit,
    onAttachPhoto: () -> Unit,
    onAttachFile: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp)
            .padding(top = 4.dp, bottom = 10.dp),
    ) {
        if (attachments.isNotEmpty()) {
            AttachmentPreviewRow(attachments, onRemoveAttachment)
            Spacer(Modifier.height(6.dp))
        }
        ModePills(mode, onModeChange)
        Spacer(Modifier.height(6.dp))
        InputCapsule(
            text = text,
            isStreaming = isStreaming,
            voiceListening = voiceListening,
            sendWithEnter = sendWithEnter,
            onTextChange = onTextChange,
            onSend = onSend,
            onStop = onStop,
            onMicClick = onMicClick,
            onLiveClick = onLiveClick,
            onAttachPhoto = onAttachPhoto,
            onAttachFile = onAttachFile,
        )
    }
}

/** Переключатель режимов: активная капсула #1E1F20, неактивная — без фона. */
@Composable
private fun ModePills(mode: ChatMode, onModeChange: (ChatMode) -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(50))
            .background(Graphite)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModePill("Чат", mode == ChatMode.CHAT) { onModeChange(ChatMode.CHAT) }
        ModePill("Задача", mode == ChatMode.TASK) { onModeChange(ChatMode.TASK) }
    }
}

@Composable
private fun ModePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (selected) SurfaceDark else Color.Transparent,
        label = "pillBackground",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) TextPrimary else TextSecondary,
        label = "pillContent",
    )
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .then(
                if (selected) Modifier.border(1.dp, DividerDark, CircleShape) else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = contentColor)
    }
}

/** Капсула ввода #1E1F20 со скруглением 28dp: «+», поле, микрофон и акцентная кнопка. */
@Composable
private fun InputCapsule(
    text: String,
    isStreaming: Boolean,
    voiceListening: Boolean,
    sendWithEnter: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onMicClick: () -> Unit,
    onLiveClick: () -> Unit,
    onAttachPhoto: () -> Unit,
    onAttachFile: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var attachMenu by remember { mutableStateOf(false) }

    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(28.dp),
        border = if (focused) BorderStroke(1.dp, AccentBlue.copy(alpha = 0.45f)) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                IconButton(onClick = { attachMenu = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Прикрепить файл",
                        tint = TextSecondary,
                    )
                }
                if (attachMenu) {
                    AttachMenuPopup(
                        onPhoto = {
                            attachMenu = false
                            onAttachPhoto()
                        },
                        onFile = {
                            attachMenu = false
                            onAttachFile()
                        },
                        onDismiss = { attachMenu = false },
                    )
                }
            }

            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { event ->
                        if (sendWithEnter &&
                            event.type == KeyEventType.KeyDown &&
                            event.key == Key.Enter &&
                            !event.isShiftPressed
                        ) {
                            onSend()
                            true
                        } else {
                            false
                        }
                    },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                cursorBrush = SolidColor(AccentBlue),
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (text.isEmpty()) {
                            Text(
                                text = "Введите ...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextTertiary,
                            )
                        }
                        innerTextField()
                    }
                },
            )

            IconButton(onClick = onMicClick) {
                Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = "Голосовой ввод",
                    tint = if (voiceListening) AccentBlue else TextSecondary,
                )
            }

            AccentActionButton(
                hasText = text.isNotBlank(),
                isStreaming = isStreaming,
                onSend = onSend,
                onStop = onStop,
                onLiveClick = onLiveClick,
            )
        }
    }
}

/**
 * Акцентная кнопка: звуковая волна (Live-режим) плавно превращается
 * в кнопку отправки при вводе текста и в «Стоп» во время генерации.
 */
@Composable
private fun AccentActionButton(
    hasText: Boolean,
    isStreaming: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onLiveClick: () -> Unit,
) {
    val gradient = remember { Brush.linearGradient(listOf(AccentBlue, Color(0xFFB9A7FF))) }
    val interactionSource = remember { MutableInteractionSource() }
    val scale by animateFloatAsState(
        targetValue = if (hasText || isStreaming) 1f else 0.94f,
        label = "accentScale",
    )
    val state = when {
        isStreaming -> 2
        hasText -> 1
        else -> 0
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(gradient)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    when (state) {
                        2 -> onStop()
                        1 -> onSend()
                        else -> onLiveClick()
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(targetState = state, label = "accentIcon") { target ->
            when (target) {
                2 -> Icon(
                    imageVector = Icons.Outlined.Stop,
                    contentDescription = "Остановить генерацию",
                    tint = OnAccent,
                    modifier = Modifier.size(22.dp),
                )

                1 -> Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Отправить",
                    tint = OnAccent,
                    modifier = Modifier.size(20.dp),
                )

                else -> Icon(
                    imageVector = WaveIcon,
                    contentDescription = "Голосовой диалог",
                    tint = OnAccent,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun AttachMenuPopup(onPhoto: () -> Unit, onFile: () -> Unit, onDismiss: () -> Unit) {
    val liftPx = with(LocalDensity.current) { 56.dp.roundToPx() }
    Popup(
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
        alignment = Alignment.BottomStart,
        offset = IntOffset(0, -liftPx),
    ) {
        Surface(
            color = SurfaceDark,
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, DividerDark),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 230.dp)
                    .padding(vertical = 8.dp),
            ) {
                AttachOption(Icons.Outlined.Image, "Фото или изображение", onPhoto)
                AttachOption(Icons.Outlined.Description, "Файл или документ", onFile)
            }
        }
    }
}

@Composable
private fun AttachOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
    }
}

@Composable
private fun AttachmentPreviewRow(attachments: List<Attachment>, onRemove: (String) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    ) {
        items(attachments, key = { it.id }) { attachment ->
            Box {
                if (attachment.kind == AttachmentKind.IMAGE) {
                    AsyncImage(
                        model = File(attachment.path),
                        contentDescription = attachment.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                } else {
                    Surface(color = SurfaceDark, shape = RoundedCornerShape(16.dp)) {
                        Row(
                            modifier = Modifier
                                .height(72.dp)
                                .widthIn(max = 200.dp)
                                .padding(horizontal = 12.dp),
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
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2A2B2D))
                        .clickable { onRemove(attachment.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Убрать",
                        tint = TextPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}
