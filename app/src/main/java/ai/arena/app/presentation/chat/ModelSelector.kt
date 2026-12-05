package ai.arena.app.presentation.chat

import ai.arena.app.domain.model.ModelInfo
import ai.arena.app.presentation.components.UserAvatar
import ai.arena.app.presentation.icons.MenuLinesIcon
import ai.arena.app.presentation.icons.TemporaryChatIcon
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.DividerDark
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/**
 * Верхняя панель: меню, селектор модели, временный чат и аватар.
 */
@Composable
fun ChatTopBar(
    modelLabel: String,
    selectedModelId: String,
    models: List<ModelInfo>,
    modelsLoading: Boolean,
    isTemporary: Boolean,
    userName: String,
    onMenuClick: () -> Unit,
    onModelSelect: (String) -> Unit,
    onRefreshModels: () -> Unit,
    onConfigureModels: () -> Unit,
    onToggleTemporary: () -> Unit,
    onProfileClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMenuClick) {
            Icon(
                imageVector = MenuLinesIcon,
                contentDescription = "Открыть меню",
                tint = TextPrimary,
            )
        }
        ModelSelector(
            label = modelLabel,
            selectedId = selectedModelId,
            models = models,
            loading = modelsLoading,
            onSelect = onModelSelect,
            onRefresh = onRefreshModels,
            onConfigure = onConfigureModels,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onToggleTemporary) {
            TemporaryChatIcon(active = isTemporary, contentDescription = "Временный чат")
        }
        Spacer(Modifier.width(4.dp))
        UserAvatar(
            name = userName,
            size = 32.dp,
            onClick = onProfileClick,
            modifier = Modifier.padding(end = 4.dp),
        )
    }
}

/** Выпадающий селектор модели ИИ. */
@Composable
private fun ModelSelector(
    label: String,
    selectedId: String,
    models: List<ModelInfo>,
    loading: Boolean,
    onSelect: (String) -> Unit,
    onRefresh: () -> Unit,
    onConfigure: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = true }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Выбрать модель",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }

        if (expanded) {
            Popup(
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
                alignment = Alignment.TopStart,
                offset = IntOffset(0, with(LocalDensity.current) { 56.dp.roundToPx() }),
            ) {
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 12.dp,
                    border = BorderStroke(1.dp, DividerDark),
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = 260.dp, max = 340.dp)
                            .padding(vertical = 8.dp),
                    ) {
                        Text(
                            text = "Модель",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        )
                        LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                            items(models, key = { it.id }) { model ->
                                ModelRow(
                                    model = model,
                                    selected = model.id == selectedId,
                                    onClick = {
                                        expanded = false
                                        onSelect(model.id)
                                    },
                                )
                            }
                        }
                        HorizontalDivider(color = DividerDark, modifier = Modifier.padding(vertical = 6.dp))
                        PopupAction(
                            icon = Icons.Outlined.Refresh,
                            label = if (loading) "Загрузка…" else "Обновить список",
                            enabled = !loading,
                            onClick = onRefresh,
                        )
                        PopupAction(
                            icon = Icons.Outlined.Tune,
                            label = "Настроить подключение",
                            onClick = {
                                expanded = false
                                onConfigure()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelRow(model: ModelInfo, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = model.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (model.displayName != model.id) {
                Text(
                    text = model.id,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PopupAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon == Icons.Outlined.Refresh && !enabled) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = AccentBlue,
            )
        } else {
            Icon(imageVector = icon, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
    }
}
