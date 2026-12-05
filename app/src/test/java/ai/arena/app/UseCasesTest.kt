package ai.arena.app

import ai.arena.app.domain.usecase.GenerateChatTitleUseCase
import ai.arena.app.domain.usecase.TaskChecklist
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskChecklistTest {

    @Test
    fun toggleNumberedTask() {
        val source = "1. [ ] Шаг один\n2. [x] Шаг два"
        assertEquals("1. [x] Шаг один\n2. [x] Шаг два", TaskChecklist.toggle(source, 0))
        assertEquals("1. [ ] Шаг один\n2. [ ] Шаг два", TaskChecklist.toggle(source, 1))
    }

    @Test
    fun toggleBulletTask() {
        val source = "- [ ] A\n* [x] B"
        assertEquals("- [x] A\n* [x] B", TaskChecklist.toggle(source, 0))
        assertEquals("- [ ] A\n* [ ] B", TaskChecklist.toggle(source, 1))
    }

    @Test
    fun ignoresCodeFences() {
        val source = "```\n1. [ ] in code\n```\n1. [ ] real"
        assertEquals("```\n1. [ ] in code\n```\n1. [x] real", TaskChecklist.toggle(source, 0))
    }

    @Test
    fun outOfRangeIndexKeepsText() {
        val source = "1. [ ] only"
        assertEquals(source, TaskChecklist.toggle(source, 5))
    }
}

class GenerateChatTitleUseCaseTest {

    private val generate = GenerateChatTitleUseCase()

    @Test
    fun firstNonBlankLineCollapsed() {
        assertEquals("Привет, мир", generate("  \n Привет,   мир \n ещё строка"))
    }

    @Test
    fun longTitleIsEllipsized() {
        val long = "а".repeat(60)
        assertEquals("а".repeat(47) + "…", generate(long))
    }

    @Test
    fun fallsBackToAttachmentName() {
        assertEquals("report.pdf", generate("", "report.pdf"))
    }

    @Test
    fun fallsBackToDefault() {
        assertEquals("Новый чат", generate("   "))
    }
}
