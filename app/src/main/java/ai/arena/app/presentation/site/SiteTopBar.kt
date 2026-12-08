package ai.arena.app.presentation.site

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary

/**
 * Верхняя панель сайта: меню, кликабельное название чата, кнопки файловой области/обновления,
 * создание нового чата и меню приложения. Панель низкая: место отдаётся чату.
 */
@Composable
internal fun SiteTopBar(
    title: String,
    titleClickable: Boolean,
    workspaceAvailable: Boolean,
    drawerOpen: Boolean,
    onMenu: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    pinned: Boolean,
    onTogglePin: () -> Unit,
    onOpenWorkspace: () -> Unit,
    onRefresh: () -> Unit,
    onNewChat: () -> Unit,
    onAppMenu: () -> Unit,
) {
    var titleMenuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(44.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteBarButton(
            label = "Меню сайта",
            active = drawerOpen,
            onClick = onMenu,
        ) {
            SiteMenuGlyph()
        }
        // Название чата: тап переименовывает (штатное действие сайта), стрелка
        // открывает быстрый выбор из последних чатов сайта.
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = titleClickable, onClick = { titleMenuOpen = true })
                    .semantics {
                        contentDescription = if (titleClickable) {
                            "Название чата: $title. Переименовать или удалить"
                        } else {
                            title
                        }
                    }
                    .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (titleClickable) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(15.dp),
                    )
                }
            }
            // Меню названия: те же действия, что на сайте, — переименовать или удалить.
            DropdownMenu(
                expanded = titleMenuOpen,
                onDismissRequest = { titleMenuOpen = false },
                containerColor = SurfaceDark,
                shape = RoundedCornerShape(20.dp),
            ) {
                DropdownMenuItem(
                    text = { Text("Переименовать", color = TextPrimary) },
                    onClick = {
                        titleMenuOpen = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text(if (pinned) "Открепить" else "Закрепить", color = TextPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        titleMenuOpen = false
                        onTogglePin()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Удалить чат", color = TextPrimary) },
                    onClick = {
                        titleMenuOpen = false
                        onDelete()
                    },
                )
            }
        }
        if (workspaceAvailable) {
            SiteBarButton(label = "Рабочая область Arena, файлы", onClick = onOpenWorkspace) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        SiteBarButton(label = "Обновить страницу", onClick = onRefresh) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        SiteBarButton(label = "Новый чат", onClick = onNewChat) {
            PlusGlyph(color = TextPrimary)
        }
        SiteBarButton(label = "Меню Arena AI", onClick = onAppMenu) {
            Row(
                modifier = Modifier.size(width = 18.dp, height = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(3) {
                    Dot(color = TextSecondary)
                }
            }
        }
    }
}

/** Кнопка панели: круглая «таблетка» с подсветкой у активного пункта. */
@Composable
private fun SiteBarButton(
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 38.dp, height = 34.dp)
            .background(
                color = if (active) SurfaceDark else Color.Transparent,
                shape = RoundedCornerShape(50),
            )
            .semantics { contentDescription = label }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Иконка меню сайта: две линии разной длины, как у Gemini. */
@Composable
private fun SiteMenuGlyph() {
    Column(
        modifier = Modifier.size(width = 18.dp, height = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Bar(width = 18.dp)
        Bar(width = 12.dp)
    }
}

/** Иконка «новый чат»: две пересекающиеся линии образуют обычный плюс. */
@Composable
private fun PlusGlyph(color: Color) {
    Box(
        modifier = Modifier.size(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(15.dp)
                .height(2.dp)
                .background(color, RoundedCornerShape(1.dp)),
        )
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(15.dp)
                .background(color, RoundedCornerShape(1.dp)),
        )
    }
}

@Composable
private fun Bar(width: Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .height(2.dp)
            .background(TextPrimary, RoundedCornerShape(1.dp)),
    )
}

@Composable
private fun Dot(color: Color) {
    Box(
        modifier = Modifier
            .size(3.5.dp)
            .background(color, RoundedCornerShape(50)),
    )
}
