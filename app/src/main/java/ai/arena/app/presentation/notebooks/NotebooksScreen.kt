package ai.arena.app.presentation.notebooks

import ai.arena.app.domain.model.Chat
import ai.arena.app.domain.model.Notebook
import ai.arena.app.presentation.chat.ChatViewModel
import ai.arena.app.presentation.components.ArenaTextField
import ai.arena.app.presentation.components.ConfirmDialog
import ai.arena.app.presentation.components.EmptyState
import ai.arena.app.presentation.components.ScreenTopBar
import ai.arena.app.presentation.components.SectionTitle
import ai.arena.app.presentation.navigation.Routes
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.Graphite
import ai.arena.app.presentation.theme.PureBlack
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import ai.arena.app.presentation.theme.TextTertiary
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController

private val NOTEBOOK_EMOJIS = listOf(
    "📓", "💼", "🧠", "💻", "🎓", "🚀", "🎨", "📊", "🏠", "✈️", "🍳", "💪",
)

/** Диалог создания/редактирования блокнота: эмодзи, название, описание, системный промпт. */
@Composable
fun NotebookDialog(
    initial: Notebook?,
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String, description: String, systemPrompt: String) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var emoji by remember { mutableStateOf(initial?.emoji ?: NOTEBOOK_EMOJIS.first()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var systemPrompt by remember { mutableStateOf(initial?.systemPrompt.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = if (initial == null) "Новый блокнот" else "Редактировать блокнот",
                color = TextPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NOTEBOOK_EMOJIS) { item ->
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (item == emoji) AccentBlue.copy(alpha = 0.25f) else Graphite,
                                )
                                .clickable { emoji = item },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = item, fontSize = 20.sp)
                        }
                    }
                }
                ArenaTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "Название",
                )
                ArenaTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = "Описание (необязательно)",
                )
                ArenaTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    placeholder = "Системный промпт блокнота",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), emoji, description.trim(), systemPrompt.trim()) },
                enabled = name.isNotBlank(),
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

@Composable
fun NotebooksRoute(
    viewModel: NotebooksViewModel,
    navController: NavHostController,
) {
    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Notebook?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Notebook?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        ScreenTopBar(
            title = "Блокноты",
            onBack = { navController.popBackStack() },
            actions = {
                IconButton(
                    onClick = {
                        editing = null
                        showDialog = true
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Новый блокнот",
                        tint = TextPrimary,
                    )
                }
            },
        )

        if (notebooks.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Folder,
                title = "Блокнотов пока нет",
                subtitle = "Создайте тематическую папку со своим системным промптом — все чаты в ней будут вестись в одном контексте.",
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(notebooks, key = { it.id }) { notebook ->
                    NotebookCard(
                        notebook = notebook,
                        onOpen = { navController.navigate(Routes.notebookDetail(notebook.id)) },
                        onEdit = {
                            editing = notebook
                            showDialog = true
                        },
                        onDelete = { deleteTarget = notebook },
                    )
                }
                item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }
            }
        }
    }

    if (showDialog) {
        NotebookDialog(
            initial = editing,
            onDismiss = { showDialog = false },
            onSave = { name, emoji, description, systemPrompt ->
                viewModel.saveNotebook(name, emoji, description, systemPrompt, editing)
                showDialog = false
            },
        )
    }

    deleteTarget?.let { notebook ->
        ConfirmDialog(
            title = "Удалить блокнот?",
            text = "Чаты из блокнота «${notebook.name}» останутся в общей истории.",
            confirmLabel = "Удалить",
            onConfirm = {
                viewModel.deleteNotebook(notebook.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun NotebookCard(
    notebook: Notebook,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Graphite),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = notebook.emoji, fontSize = 22.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = notebook.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (notebook.description.isNotBlank()) {
                    Text(
                        text = notebook.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Меню блокнота",
                        tint = TextSecondary,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Редактировать") },
                        onClick = {
                            menuExpanded = false
                            onEdit()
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
    }
}

/** Экран блокнота: описание, системный промпт и список чатов внутри. */
@Composable
fun NotebookDetailRoute(
    notebookId: String,
    viewModel: NotebooksViewModel,
    chatViewModel: ChatViewModel,
    navController: NavHostController,
) {
    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
    val notebook = notebooks.firstOrNull { it.id == notebookId }
    val chats by remember(notebookId) { viewModel.chatsIn(notebookId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        ScreenTopBar(
            title = notebook?.let { "${it.emoji} ${it.name}" } ?: "Блокнот",
            onBack = { navController.popBackStack() },
            actions = {
                IconButton(onClick = { showEdit = true }, enabled = notebook != null) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Редактировать", tint = TextPrimary)
                }
                IconButton(onClick = { showDelete = true }, enabled = notebook != null) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Удалить", tint = TextPrimary)
                }
            },
        )

        notebook?.let { nb ->
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (nb.description.isNotBlank()) {
                    Text(
                        text = nb.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                if (nb.systemPrompt.isNotBlank()) {
                    Text(
                        text = "Системный промпт",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextTertiary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = nb.systemPrompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Button(
                    onClick = {
                        chatViewModel.newChat(nb)
                        navController.popBackStack(Routes.CHAT, false)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SurfaceDark,
                        contentColor = TextPrimary,
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Новый чат в блокноте")
                }
            }
        }

        SectionTitle(
            text = "Чаты в блокноте",
            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp),
        )

        if (chats.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Folder,
                title = "Здесь пока нет чатов",
                subtitle = "Начните новый диалог — он попадёт в этот блокнот.",
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(chats, key = { it.id }) { chat ->
                    NotebookChatRow(
                        chat = chat,
                        onClick = {
                            chatViewModel.openChat(chat.id)
                            navController.popBackStack(Routes.CHAT, false)
                        },
                    )
                }
            }
        }
    }

    if (showEdit && notebook != null) {
        NotebookDialog(
            initial = notebook,
            onDismiss = { showEdit = false },
            onSave = { name, emoji, description, systemPrompt ->
                viewModel.saveNotebook(name, emoji, description, systemPrompt, notebook)
                showEdit = false
            },
        )
    }

    if (showDelete && notebook != null) {
        ConfirmDialog(
            title = "Удалить блокнот?",
            text = "Чаты из блокнота «${notebook.name}» останутся в общей истории.",
            confirmLabel = "Удалить",
            onConfirm = {
                viewModel.deleteNotebook(notebook.id)
                showDelete = false
                navController.popBackStack()
            },
            onDismiss = { showDelete = false },
        )
    }
}

@Composable
private fun NotebookChatRow(chat: Chat, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = chat.title,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
