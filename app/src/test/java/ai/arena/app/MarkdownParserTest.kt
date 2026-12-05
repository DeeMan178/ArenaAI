package ai.arena.app

import ai.arena.app.presentation.components.MarkdownParser
import ai.arena.app.presentation.components.MdBlock
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun headingAndParagraph() {
        val blocks = MarkdownParser.parse("# Заголовок\n\nТекст абзаца\nвторая строка")
        assertEquals(2, blocks.size)
        assertEquals(MdBlock.Heading(1, "Заголовок"), blocks[0])
        assertEquals(MdBlock.Paragraph("Текст абзаца\nвторая строка"), blocks[1])
    }

    @Test
    fun codeFenceKeepsContentAndLanguage() {
        val blocks = MarkdownParser.parse("```kotlin\nval a = 1\n```")
        assertEquals(listOf(MdBlock.Code("kotlin", "val a = 1")), blocks)
    }

    @Test
    fun unclosedCodeFenceDuringStreaming() {
        val blocks = MarkdownParser.parse("```python\nprint(1)")
        assertEquals(listOf(MdBlock.Code("python", "print(1)")), blocks)
    }

    @Test
    fun taskListIndicesFollowOrder() {
        val blocks = MarkdownParser.parse("1. [ ] Первый\n2. [x] Второй\n- [ ] Третий")
        val items = blocks.filterIsInstance<MdBlock.ListItem>()
        assertEquals(3, items.size)
        assertEquals(listOf(0, 1, 2), items.map { it.taskIndex })
        assertEquals(listOf(false, true, false), items.map { it.checked })
        assertEquals(listOf("1", "2", null), items.map { it.number })
    }

    @Test
    fun tableParsing() {
        val blocks = MarkdownParser.parse("| A | B |\n|---|---|\n| 1 | 2 |\n| 3 | 4 |")
        val expected = MdBlock.Table(
            header = listOf("A", "B"),
            rows = listOf(listOf("1", "2"), listOf("3", "4")),
        )
        assertEquals(listOf(expected), blocks)
    }

    @Test
    fun quoteAndDivider() {
        val blocks = MarkdownParser.parse("> цитата\n\n---")
        assertEquals(listOf(MdBlock.Quote("цитата"), MdBlock.Divider), blocks)
    }

    @Test
    fun blockMathSingleLine() {
        val blocks = MarkdownParser.parse("\$\$E = mc^2\$\$")
        assertEquals(listOf(MdBlock.Math("E = mc^2")), blocks)
    }

    @Test
    fun blockMathMultiline() {
        val blocks = MarkdownParser.parse("\$\$\na + b\n\$\$")
        assertEquals(listOf(MdBlock.Math("a + b")), blocks)
    }

    @Test
    fun emptyInput() {
        assertEquals(emptyList<MdBlock>(), MarkdownParser.parse(""))
    }
}
