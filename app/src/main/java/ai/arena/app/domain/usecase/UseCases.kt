package ai.arena.app.domain.usecase

import ai.arena.app.domain.model.AppSettings
import ai.arena.app.domain.model.AttachmentKind
import ai.arena.app.domain.model.ChatMode
import ai.arena.app.domain.model.ChatRequest
import ai.arena.app.domain.model.LlmMessage
import ai.arena.app.domain.model.Message
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.model.AttachmentReader

/**
 * Собирает запрос к модели из истории диалога, системных промптов и вложений.
 * Здесь же происходит склейка соседних сообщений одной роли — это требование
 * некоторых API (например, Anthropic).
 */
class BuildCompletionRequestUseCase(
    private val attachmentReader: AttachmentReader,
) {
    suspend operator fun invoke(
        history: List<Message>,
        settings: AppSettings,
        notebook: Notebook?,
        mode: ChatMode,
    ): ChatRequest {
        val systemPrompt = listOfNotNull(
            settings.systemPrompt.takeIf { it.isNotBlank() },
            notebook?.systemPrompt?.takeIf { it.isNotBlank() },
            if (mode == ChatMode.TASK) TASK_MODE_PROMPT else null,
        ).joinToString("\n\n").ifBlank { null }

        val window = history
            .filter { it.role != MessageRole.SYSTEM }
            .takeLast(settings.historyLimit.coerceIn(4, 200))

        val merged = mutableListOf<LlmMessage>()
        window.forEach { message ->
            val text = buildString {
                append(message.content)
                message.attachments.filter { it.kind == AttachmentKind.TEXT }.forEach { attachment ->
                    val content = attachmentReader.readText(attachment)
                    if (!content.isNullOrBlank()) {
                        append("\n\n[Файл: ${attachment.name}]\n```text\n")
                        append(content)
                        append("\n```")
                    }
                }
                message.attachments
                    .filter { it.kind != AttachmentKind.TEXT && it.kind != AttachmentKind.IMAGE }
                    .forEach { attachment ->
                        append("\n\n[Прикреплён файл: ${attachment.name} (${attachment.mimeType})]")
                    }
            }
            val images = message.attachments
                .filter { it.kind == AttachmentKind.IMAGE || it.mimeType == "application/pdf" }
                .flatMap { attachmentReader.readImages(it) }

            val last = merged.lastOrNull()
            if (last != null && last.role == message.role) {
                merged[merged.lastIndex] = last.copy(
                    content = listOf(last.content, text).filter { it.isNotBlank() }.joinToString("\n\n"),
                    images = last.images + images,
                )
            } else {
                merged += LlmMessage(message.role, text, images)
            }
        }

        return ChatRequest(
            messages = merged,
            model = settings.activeConfig.model,
            systemPrompt = systemPrompt,
            temperature = settings.temperature,
            topP = settings.topP,
            maxTokens = settings.maxTokens,
            stream = settings.streaming,
        )
    }

    companion object {
        val TASK_MODE_PROMPT = """
            Ты — агент для решения задач. Работай по шагам:
            1. Сначала составь краткий план в формате Markdown-чек-листа: строки вида "1. [ ] Шаг".
            2. Затем выполни шаги, которые можешь выполнить, и отмечай выполненные как "1. [x] Шаг".
            3. В конце дай краткий итог.
            Не выдумывай факты и не отмечай шаг выполненным, если он не выполнен.
        """.trimIndent()
    }
}

/** Формирует название чата по первому сообщению пользователя. */
class GenerateChatTitleUseCase {
    operator fun invoke(text: String, attachmentName: String? = null): String {
        val source = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() }
            ?: attachmentName
            ?: "Новый чат"
        val clean = source.replace(Regex("""\s+"""), " ").trim()
        return if (clean.length <= 48) clean else clean.take(47).trimEnd() + "…"
    }
}

/** Переключение чекбокса шага в режиме задачи. */
object TaskChecklist {
    private val taskLine = Regex("""^(\s*(?:\d+[.)]|[-*+])\s+\[)([ xX])(\].*)$""")

    /** Индексы считаются по порядку строк вида "1. [ ] Шаг" вне блоков кода. */
    fun toggle(content: String, index: Int): String {
        val lines = content.split('\n').toMutableList()
        var inFence = false
        var counter = 0
        for (i in lines.indices) {
            val trimmed = lines[i].trimStart()
            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                inFence = !inFence
                continue
            }
            if (inFence) continue
            val match = taskLine.matchEntire(lines[i]) ?: continue
            if (counter == index) {
                val mark = if (match.groupValues[2].lowercase() == "x") " " else "x"
                lines[i] = match.groupValues[1] + mark + match.groupValues[3]
                break
            }
            counter++
        }
        return lines.joinToString("\n")
    }
}
