package ai.arena.app.presentation.site

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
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
 * Верхняя панель экрана сайта — одна строка: меню сайта (основное, слева, как в Gemini),
 * название чата, «новый чат» и меню Arena AI справа. Панель низкая: место отдаётся чату.
 */
@Composable
internal fun SiteTopBar(
    title: String,
    drawerOpen: Boolean,
    recentChats: List<SiteChat>,
    quickSwitcher: Boolean,
    onMenu: () -> Unit,
    onNewChat: () -> Unit,
    onAppMenu: () -> Unit,
    onOpenRecentChat: (SiteChat) -> Unit,
    onOpenHistory: () -> Unit,
) {
    var switcherOpen by remember { mutableStateOf(false) }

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
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clickable(
                        enabled = quickSwitcher && recentChats.isNotEmpty() && title.isNotBlank(),
                        onClickLabel = "Последние чаты",
                    ) { switcherOpen = true }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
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
                if (quickSwitcher && recentChats.isNotEmpty() && title.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Последние чаты",
                        tint = TextSecondary,
                        modifier = Modifier
                            .padding(start = 2.dp)
                            .size(18.dp),
                    )
                }
            }
            RecentChatsMenu(
                expanded = switcherOpen,
                onDismiss = { switcherOpen = false },
                chats = recentChats,
                onOpen = { chat ->
                    switcherOpen = false
                    onOpenRecentChat(chat)
                },
                onOpenHistory = {
                    switcherOpen = false
                    onOpenHistory()
                },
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

/** Иконка «новый чат»: плюс, как в Gemini. */
@Composable
private fun PlusGlyph(color: Color) {
    Column(
        modifier = Modifier.size(width = 18.dp, height = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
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

/** Быстрое переключение: последние чаты приложения одним касанием названия в шапке. */
@Composable
private fun RecentChatsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    chats: List<SiteChat>,
    onOpen: (SiteChat) -> Unit,
    onOpenHistory: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.widthIn(max = 320.dp),
    ) {
        Text(
            text = "Последние чаты",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            modifier = Modifier.padding(start = 18.dp, top = 8.dp, bottom = 4.dp),
        )
        chats.forEach { chat ->
            DropdownMenuItem(
                text = {
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                onClick = { onOpen(chat) },
            )
        }
        HorizontalDivider(color = ai.arena.app.presentation.theme.DividerDark)
        DropdownMenuItem(
            text = {
                Text(
                    text = "Вся история и переименование",
                    style = MaterialTheme.typography.bodySmall,
                    color = ai.arena.app.presentation.theme.AccentBlue,
                )
            },
            onClick = onOpenHistory,
            modifier = Modifier.height(40.dp),
        )
    }
}
