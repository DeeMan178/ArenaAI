package ai.arena.app.presentation.scheduled

import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.model.ScheduleType
import ai.arena.app.domain.model.ScheduledTask
import ai.arena.app.presentation.chat.ChatViewModel
import ai.arena.app.presentation.components.ArenaTextField
import ai.arena.app.presentation.components.ChoiceChip
import ai.arena.app.presentation.components.EmptyState
import ai.arena.app.presentation.components.ScreenTopBar
import ai.arena.app.presentation.navigation.Routes
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.PureBlack
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import ai.arena.app.presentation.theme.TextTertiary
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val HOUR_MS = 60L * 60 * 1000

private val dateFormat = SimpleDateFormat("d MMM, HH:mm", Locale("ru"))

private fun formatDateTime(millis: Long): String = dateFormat.format(Date(millis))

private fun millisUntilTomorrowNineAm(): Long {
    val calendar = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return (calendar.timeInMillis - System.currentTimeMillis()).coerceAtLeast(HOUR_MS)
}

@Composable
fun ScheduledRoute(
    viewModel: ScheduledViewModel,
    chatViewModel: ChatViewModel,
    navController: NavHostController,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* уведомления необязательны — результат не блокирует работу */ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        ScreenTopBar(
            title = "Запланировано",
            onBack = { navController.popBackStack() },
            actions = {
                IconButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        showDialog = true
                    },
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Новая задача", tint = TextPrimary)
                }
            },
        )

        if (ui.tasks.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Schedule,
                title = "Нет запланированных задач",
                subtitle = "Создайте отложенный или регулярный запрос — приложение выполнит его в фоне и сохранит ответ в отдельный чат.",
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ui.tasks, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        onToggle = { enabled -> viewModel.setEnabled(task.id, enabled) },
                        onDelete = { viewModel.delete(task.id) },
                        onOpenResult = { chatId ->
                            chatViewModel.openChat(chatId)
                            navController.popBackStack(Routes.CHAT, false)
                        },
                    )
                }
                item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }
            }
        }
    }

    if (showDialog) {
        NewTaskDialog(
            notebooks = ui.notebooks,
            onDismiss = { showDialog = false },
            onCreate = { title, prompt, type, intervalHours, delayMillis, notebookId ->
                viewModel.createTask(title, prompt, type, intervalHours, delayMillis, notebookId)
                showDialog = false
            },
        )
    }
}

@Composable
private fun TaskCard(
    task: ScheduledTask,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onOpenResult: (String) -> Unit,
) {
    val schedule = when (task.scheduleType) {
        ScheduleType.ONCE -> "Один раз"
        ScheduleType.DAILY -> "Ежедневно"
        ScheduleType.WEEKLY -> "Еженедельно"
        ScheduleType.INTERVAL -> "Каждые ${task.intervalHours} ч"
    }
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = task.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "$schedule • след. запуск: ${formatDateTime(task.nextRunAt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentBlue,
                )
                task.lastRunAt?.let { ranAt ->
                    Text(
                        text = "Последний запуск: ${formatDateTime(ranAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
                task.lastResultChatId?.let { chatId ->
                    TextButton(
                        onClick = { onOpenResult(chatId) },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("Открыть результат", style = MaterialTheme.typography.labelLarge, color = AccentBlue)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Switch(checked = task.enabled, onCheckedChange = onToggle)
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Удалить задачу",
                        tint = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun NewTaskDialog(
    notebooks: List<Notebook>,
    onDismiss: () -> Unit,
    onCreate: (String, String, ScheduleType, Int, Long, String?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ScheduleType.ONCE) }
    var onceOption by remember { mutableIntStateOf(0) }
    var interval by remember { mutableFloatStateOf(6f) }
    var notebookId by remember { mutableStateOf<String?>(null) }

    val onceOptions = remember {
        listOf(
            "Через 1 час" to HOUR_MS,
            "Через 3 часа" to 3 * HOUR_MS,
            "Через 6 часов" to 6 * HOUR_MS,
            "Завтра в 9:00" to -1L,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Новая задача", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ArenaTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "Название",
                )
                ArenaTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = "Запрос к модели",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                )

                Text("Расписание", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("Один раз", type == ScheduleType.ONCE, onClick = { type = ScheduleType.ONCE })
                    ChoiceChip("Ежедневно", type == ScheduleType.DAILY, onClick = { type = ScheduleType.DAILY })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("Еженедельно", type == ScheduleType.WEEKLY, onClick = { type = ScheduleType.WEEKLY })
                    ChoiceChip("Интервал", type == ScheduleType.INTERVAL, onClick = { type = ScheduleType.INTERVAL })
                }

                when (type) {
                    ScheduleType.ONCE -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(onceOptions) { option ->
                            ChoiceChip(
                                label = option.first,
                                selected = onceOptions[onceOption].first == option.first,
                                onClick = { onceOption = onceOptions.indexOf(option) },
                            )
                        }
                    }

                    ScheduleType.INTERVAL -> Column {
                        Text(
                            text = "Каждые ${interval.toInt()} ч",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                        Slider(
                            value = interval,
                            onValueChange = { interval = it },
                            valueRange = 1f..48f,
                            steps = 0,
                        )
                    }

                    ScheduleType.DAILY -> Text(
                        text = "Повторяется каждые 24 часа после первого запуска",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    ScheduleType.WEEKLY -> Text(
                        text = "Повторяется раз в 7 дней после первого запуска",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }

                Text("Блокнот", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        ChoiceChip("Без блокнота", notebookId == null, onClick = { notebookId = null })
                    }
                    items(notebooks, key = { it.id }) { notebook ->
                        ChoiceChip(
                            label = "${notebook.emoji} ${notebook.name}",
                            selected = notebookId == notebook.id,
                            onClick = { notebookId = notebook.id },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val delay = when (type) {
                        ScheduleType.ONCE -> {
                            val raw = onceOptions[onceOption].second
                            if (raw < 0) millisUntilTomorrowNineAm() else raw
                        }

                        else -> HOUR_MS
                    }
                    onCreate(title, prompt, type, interval.toInt(), delay, notebookId)
                },
                enabled = title.isNotBlank() && prompt.isNotBlank(),
            ) {
                Text("Создать", color = AccentBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = TextSecondary)
            }
        },
    )
}
