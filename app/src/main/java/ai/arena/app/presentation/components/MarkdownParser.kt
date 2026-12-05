package ai.arena.app.presentation.components

/** Блок Markdown-документа. */
sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
    data class Quote(val text: String) : MdBlock

    /** Элемент списка. [checked] != null — это чек-лист (режим задачи). */
    data class ListItem(
        val text: String,
        val indent: Int,
        val number: String?,
        val checked: Boolean?,
        val taskIndex: Int,
    ) : MdBlock

    data class Table(val header: List<String>, val rows: List<List<String>>) : MdBlock
    data class Math(val latex: String) : MdBlock
    data object Divider : MdBlock
}

/**
 * Лёгкий парсер Markdown → блоки. Работает с незавершённым текстом,
 * поэтому подходит для потокового рендеринга ответа по мере генерации.
 */
object MarkdownParser {

    private val heading = Regex("""^(#{1,6})\s+(.*)$""")
    private val rule = Regex("""^\s*([-*_])(\s*\1){2,}\s*$""")
    private val bullet = Regex("""^(\s*)[-*+]\s+(.*)$""")
    private val numbered = Regex("""^(\s*)(\d+)[.)]\s+(.*)$""")
    private val taskPrefix = Regex("""^\[([ xX])]\s*(.*)$""")
    private val fence = Regex("""^\s*(`{3,}|~{3,})\s*([\w+#.\-]*).*$""")

    fun parse(source: String): List<MdBlock> {
        val lines = source.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val blocks = mutableListOf<MdBlock>()
        val paragraph = StringBuilder()
        var taskCounter = 0

        fun flush() {
            val text = paragraph.toString().trim()
            if (text.isNotEmpty()) blocks += MdBlock.Paragraph(text)
            paragraph.setLength(0)
        }

        fun addListItem(indent: Int, number: String?, body: String) {
            val task = taskPrefix.matchEntire(body)
            if (task != null) {
                blocks += MdBlock.ListItem(
                    text = task.groupValues[2],
                    indent = indent,
                    number = number,
                    checked = task.groupValues[1].lowercase() == "x",
                    taskIndex = taskCounter++,
                )
            } else {
                blocks += MdBlock.ListItem(body, indent, number, null, -1)
            }
        }

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val fenceMatch = fence.matchEntire(line)
            when {
                fenceMatch != null -> {
                    flush()
                    val marker = fenceMatch.groupValues[1]
                    val language = fenceMatch.groupValues[2]
                    val code = StringBuilder()
                    i++
                    while (i < lines.size && !lines[i].trimStart().startsWith(marker)) {
                        code.append(lines[i]).append('\n')
                        i++
                    }
                    if (i < lines.size) i++ // закрывающая ограда
                    blocks += MdBlock.Code(language, code.toString().trimEnd('\n'))
                }

                line.trim().startsWith("\$\$") -> {
                    flush()
                    val content = StringBuilder()
                    val first = line.trim().removePrefix("\$\$")
                    if (first.trim().length >= 2 && first.trim().endsWith("\$\$")) {
                        content.append(first.trim().removeSuffix("\$\$"))
                        i++
                    } else {
                        content.append(first).append('\n')
                        i++
                        while (i < lines.size && !lines[i].trim().endsWith("\$\$")) {
                            content.append(lines[i]).append('\n')
                            i++
                        }
                        if (i < lines.size) {
                            content.append(lines[i].trim().removeSuffix("\$\$"))
                            i++
                        }
                    }
                    blocks += MdBlock.Math(content.toString().trim())
                }

                line.isBlank() -> {
                    flush()
                    i++
                }

                heading.matchEntire(line) != null -> {
                    flush()
                    val match = heading.matchEntire(line)!!
                    blocks += MdBlock.Heading(match.groupValues[1].length, match.groupValues[2].trim())
                    i++
                }

                rule.matches(line) -> {
                    flush()
                    blocks += MdBlock.Divider
                    i++
                }

                line.trimStart().startsWith(">") -> {
                    flush()
                    val quote = StringBuilder()
                    while (i < lines.size && lines[i].trimStart().startsWith(">")) {
                        quote.append(lines[i].trimStart().removePrefix(">").trim()).append('\n')
                        i++
                    }
                    blocks += MdBlock.Quote(quote.toString().trim())
                }

                line.contains('|') && i + 1 < lines.size && isTableSeparator(lines[i + 1]) -> {
                    flush()
                    val header = splitTableRow(lines[i])
                    i += 2
                    val rows = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].contains('|') && lines[i].isNotBlank()) {
                        rows += splitTableRow(lines[i])
                        i++
                    }
                    blocks += MdBlock.Table(header, rows)
                }

                bullet.matchEntire(line) != null -> {
                    flush()
                    val match = bullet.matchEntire(line)!!
                    addListItem(match.groupValues[1].length / 2, null, match.groupValues[2].trim())
                    i++
                }

                numbered.matchEntire(line) != null -> {
                    flush()
                    val match = numbered.matchEntire(line)!!
                    addListItem(
                        match.groupValues[1].length / 2,
                        match.groupValues[2],
                        match.groupValues[3].trim(),
                    )
                    i++
                }

                else -> {
                    if (paragraph.isNotEmpty()) paragraph.append('\n')
                    paragraph.append(line)
                    i++
                }
            }
        }
        flush()
        return blocks
    }

    private fun isTableSeparator(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed.contains('|') &&
            trimmed.contains('-') &&
            trimmed.all { it == '|' || it == ':' || it == '-' || it == ' ' }
    }

    private fun splitTableRow(line: String): List<String> =
        line.trim().trim('|').split('|').map { it.trim() }
}
