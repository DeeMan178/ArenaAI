package ai.arena.app.presentation.library

import ai.arena.app.domain.model.LibraryItem
import ai.arena.app.domain.model.LibraryItemType
import ai.arena.app.presentation.chat.ChatViewModel
import ai.arena.app.presentation.components.ArenaTextField
import ai.arena.app.presentation.components.ConfirmDialog
import ai.arena.app.presentation.components.EmptyState
import ai.arena.app.presentation.components.ImagePreviewDialog
import ai.arena.app.presentation.components.ScreenTopBar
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import java.io.File

@Composable
fun LibraryRoute(
    viewModel: LibraryViewModel,
    chatViewModel: ChatViewModel,
    navController: NavHostController,
) {
    val prompts by viewModel.prompts.collectAsStateWithLifecycle()
    val files by viewModel.files.collectAsStateWithLifecycle()

    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<LibraryItem?>(null) }
    var previewPath by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        ScreenTopBar(
            title = "Библиотека",
            onBack = { navController.popBackStack() },
            actions = {
                if (tab == 0) {
                    IconButton(onClick = { showAdd = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = "Добавить промпт", tint = TextPrimary)
                    }
                }
            },
        )

        TabRow(
            selectedTabIndex = tab,
            containerColor = PureBlack,
            contentColor = AccentBlue,
        ) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text("Промпты") },
                selectedContentColor = AccentBlue,
                unselectedContentColor = TextSecondary,
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text("Файлы и медиа") },
                selectedContentColor = AccentBlue,
                unselectedContentColor = TextSecondary,
            )
        }

        if (tab == 0) {
            if (prompts.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = "Нет сохранённых промптов",
                    subtitle = "Добавляйте частые запросы и ответы модели, чтобы вставлять их в чат одним нажатием.",
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(prompts, key = { it.id }) { item ->
                        PromptCard(
                            item = item,
                            onUse = {
                                chatViewModel.updateInput(item.content)
                                navController.popBackStack(Routes.CHAT, false)
                            },
                            onDelete = { deleteTarget = item },
                        )
                    }
                    item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }
                }
            }
        } else {
            if (files.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.Folder,
                    title = "Файлов пока нет",
                    subtitle = "Все прикреплённые к сообщениям файлы и изображения появятся здесь.",
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(files, key = { it.id }) { item ->
                        FileCard(
                            item = item,
                            onOpen = { item.path?.let { path -> previewPath = path } },
                            onDelete = { deleteTarget = item },
                        )
                    }
                    item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }
                }
            }
        }
    }

    if (showAdd) {
        AddPromptDialog(
            onDismiss = { showAdd = false },
            onSave = { title, content ->
                viewModel.addPrompt(title, content)
                showAdd = false
            },
        )
    }

    deleteTarget?.let { item ->
        ConfirmDialog(
            title = "Удалить из библиотеки?",
            text = item.title,
            confirmLabel = "Удалить",
            onConfirm = {
                viewModel.delete(item.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }

    previewPath?.let { path ->
        ImagePreviewDialog(path = path, onDismiss = { previewPath = null })
    }
}

@Composable
private fun PromptCard(item: LibraryItem, onUse: () -> Unit, onDelete: () -> Unit) {
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onUse),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Удалить",
                    tint = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun FileCard(item: LibraryItem, onOpen: () -> Unit, onDelete: () -> Unit) {
    val isImage = item.type == LibraryItemType.IMAGE
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isImage) Modifier.clickable(onClick = onOpen) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isImage && item.path != null) {
                AsyncImage(
                    model = File(item.path),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Graphite),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = AccentBlue,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.mimeType ?: "Файл",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Удалить",
                    tint = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun AddPromptDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Новый промпт", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ArenaTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "Название",
                )
                ArenaTextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = "Текст промпта",
                    singleLine = false,
                    minLines = 4,
                    maxLines = 8,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, content) },
                enabled = content.isNotBlank(),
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
