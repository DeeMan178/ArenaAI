package ai.arena.app.presentation.drawer

import ai.arena.app.domain.model.Chat
import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.model.PinnedSiteChat
import ai.arena.app.presentation.components.ArenaTextField
import ai.arena.app.presentation.components.SectionTitle
import ai.arena.app.presentation.components.UserAvatar
import ai.arena.app.presentation.navigation.Routes
import ai.arena.app.presentation.site.PinnedChatsSection
import ai.arena.app.presentation.site.SiteRoutes
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.DividerDark
import ai.arena.app.presentation.theme.PureBlack
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Боковая навигационная панель: шапка с поиском, «Новый чат», разделы,
 * блокноты, история чатов и подвал с профилем.
 */
@Composable
fun DrawerContent(
    state: DrawerUiState,
    notebooks: List<Notebook>,
    onClose: () -> Unit,
    onNewChat: () -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTimeFilterChange: (TimeFilter) -> Unit,
    onOpenChat: (String) -> Unit,
    onRenameChat: (Chat) -> Unit,
    onDeleteChat: (String) -> Unit,
    onTogglePin: (Chat) -> Unit,
    onOpenSection: (String) -> Unit,
    onOpenInBrowser: () -> Unit,
    onCreateNotebook: () -> Unit,
    onOpenNotebook: (String) -> Unit,
    onOpenSettings: () -> Unit,
    showApiSections: Boolean = true,
    onToggleApiSections: (Boolean) -> Unit = {},
    onOpenSiteRoute: (String) -> Unit = {},
    onReloadSite: () -> Unit = {},
    onLogoutSite: () -> Unit = {},
    /** Закреплённые чаты сайта: локальный список приложения, показывается отдельной секцией. */
    pinnedChats: List<PinnedSiteChat> = emptyList(),
    onOpenPinned: (PinnedSiteChat) -> Unit = {},
    onUnpin: (String) -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Шапка меню
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Arena AI",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (showApiSections) {
                IconButton(onClick = { onSearchActiveChange(!state.searchActive) }) {
                    Icon(
                        imageVector = if (state.searchActive) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = "Поиск по чатам",
                        tint = TextPrimary,
                    )
                }
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Закрыть меню",
                    tint = TextPrimary,
                )
            }
        }

        if (state.searchActive) {
            ArenaTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "Поиск по чатам",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        // Кнопка нового чата
        Surface(
            color = SurfaceDark,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(52.dp)
                .clickable(onClick = onNewChat),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "Новый чат",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            // Закреплённые чаты сайта: своя секция над списком, в самом верху панели.
            if (pinnedChats.isNotEmpty()) {
                item(key = "pinned-site-chats") {
                    PinnedChatsSection(
                        chats = pinnedChats,
                        onOpen = onOpenPinned,
                        onUnpin = { chat -> onUnpin(chat.key) },
                    )
                }
            }
            if (showApiSections) {
                item {
                    DrawerItem(Icons.Outlined.Language, "Arena AI — сайт") {
                        onOpenInBrowser()
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.CollectionsBookmark, "Библиотека") {
                        onOpenSection(Routes.LIBRARY)
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.Schedule, "Запланировано") {
                        onOpenSection(Routes.SCHEDULED)
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.Tune, "Настройка") {
                        onOpenSection(Routes.SETTINGS)
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.Videocam, "Видео / Медиа") {
                        onOpenSection(Routes.MEDIA)
                    }
                }
            } else {
                item {
                    DrawerItem(Icons.Outlined.AutoAwesome, "Режим агента") {
                        onOpenSiteRoute(SiteRoutes.AGENT)
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.Image, "Картинки") {
                        onOpenSiteRoute(SiteRoutes.IMAGE)
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.Videocam, "Видео") {
                        onOpenSiteRoute(SiteRoutes.VIDEO)
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.Code, "Создать сайт") {
                        onOpenSiteRoute(SiteRoutes.CODE)
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.Search, "Поиск") {
                        onOpenSiteRoute(SiteRoutes.SEARCH)
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.Leaderboard, "Рейтинг моделей") {
                        onOpenSiteRoute(SiteRoutes.LEADERBOARD)
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.Refresh, "Обновить") {
                        onReloadSite()
                    }
                }
                item {
                    DrawerItem(Icons.Outlined.OpenInBrowser, "Открыть в браузере") {
                        onOpenInBrowser()
                    }
                }
                item {
                    DrawerItem(Icons.AutoMirrored.Outlined.Logout, "Выйти из аккаунта") {
                        onLogoutSite()
                    }
                }
            }

            item {
                ApiSectionsSwitch(
                    checked = showApiSections,
                    onCheckedChange = onToggleApiSections,
                )
            }

            if (showApiSections) {
                item {
                    SectionTitle(
                        text = "Блокноты",
                        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                item {
                    DrawerItem(Icons.Outlined.Add, "Новый блокнот", onCreateNotebook)
                }
                items(notebooks, key = { it.id }) { notebook ->
                    DrawerItem(
                        icon = Icons.Outlined.Folder,
                        label = "${notebook.emoji} ${notebook.name}",
                        onClick = { onOpenNotebook(notebook.id) },
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionTitle(text = "Все", modifier = Modifier.weight(1f))
                        FilterMenu(state.timeFilter, onTimeFilterChange)
                    }
                }
                if (state.chats.isEmpty()) {
                    item {
                        Text(
                            text = if (state.searchActive && state.searchQuery.isNotBlank()) {
                                "Ничего не найдено"
                            } else {
                                "Пока нет чатов"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        )
                    }
                }
                items(state.chats, key = { it.id }) { chat ->
                    ChatRow(
                        chat = chat,
                        onOpen = { onOpenChat(chat.id) },
                        onRename = { onRenameChat(chat) },
                        onDelete = { onDeleteChat(chat.id) },
                        onTogglePin = { onTogglePin(chat) },
                    )
                }
            }
        }

        HorizontalDivider(color = DividerDark)

        // Подвал меню
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UserAvatar(name = "Пользователь", size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Пользователь",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Настройки",
                    tint = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun ApiSectionsSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Tune,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Чаты через API-ключ",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
            )
            Text(
                text = "Свои ключи OpenAI, Gemini, Anthropic",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureBlack,
                checkedTrackColor = AccentBlue,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceDark,
                uncheckedBorderColor = DividerDark,
            ),
        )
    }
}

@Composable
private fun DrawerItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(
    chat: Chat,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onTogglePin: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onOpen,
                    onLongClick = { menuExpanded = true },
                )
                .padding(horizontal = 20.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (chat.pinned) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = "Закреплён",
                    tint = AccentBlue,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = chat.title,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(if (chat.pinned) "Открепить" else "Закрепить") },
                onClick = {
                    menuExpanded = false
                    onTogglePin()
                },
                leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null) },
            )
            DropdownMenuItem(
                text = { Text("Переименовать") },
                onClick = {
                    menuExpanded = false
                    onRename()
                },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
            )
            DropdownMenuItem(
                text = { Text("Удалить") },
                onClick = {
                    menuExpanded = false
                    onDelete()
                },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            )
        }
    }
}

@Composable
private fun FilterMenu(selected: TimeFilter, onSelect: (TimeFilter) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Outlined.FilterList,
                contentDescription = "Фильтр чатов",
                tint = if (selected == TimeFilter.ALL) TextSecondary else AccentBlue,
                modifier = Modifier.size(20.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TimeFilter.entries.forEach { filter ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = filter.title,
                            color = if (filter == selected) AccentBlue else TextPrimary,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(filter)
                    },
                )
            }
        }
    }
}

/** Диалог переименования чата. */
@Composable
fun RenameChatDialog(
    chat: Chat,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var title by remember { mutableStateOf(chat.title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Переименовать чат", color = TextPrimary) },
        text = {
            ArenaTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "Название чата",
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title) },
                enabled = title.isNotBlank(),
            ) {
                Text("Сохранить", color = AccentBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = TextSecondary)
            }
        },
    )
}
