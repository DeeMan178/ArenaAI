package ai.arena.app.presentation.components

import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.DividerDark
import ai.arena.app.presentation.theme.Graphite
import ai.arena.app.presentation.theme.OnAccent
import ai.arena.app.presentation.theme.SuccessGreen
import ai.arena.app.presentation.theme.SurfaceDarkElevated
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Рендеринг Markdown в Compose: заголовки, списки, чек-листы, цитаты, блоки кода
 * с кнопкой «Копировать», таблицы с горизонтальной прокруткой и формулы.
 * Весь текст оборачивается в SelectionContainer вызывающим кодом —
 * любой фрагмент можно выделить системным выделением Android.
 */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    taskMode: Boolean = false,
    onTaskToggle: (Int) -> Unit = {},
) {
    val blocks = remember(text) { MarkdownParser.parse(text) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        blocks.forEach { block ->
            key(block) {
                MarkdownBlockView(block, style, taskMode, onTaskToggle)
            }
        }
    }
}

@Composable
private fun MarkdownBlockView(
    block: MdBlock,
    style: TextStyle,
    taskMode: Boolean,
    onTaskToggle: (Int) -> Unit,
) {
    when (block) {
        is MdBlock.Heading -> {
            val size = when (block.level) {
                1 -> 22.sp
                2 -> 20.sp
                3 -> 18.sp
                else -> 16.sp
            }
            Text(
                text = inlineMarkdown(block.text),
                style = style.copy(fontSize = size, lineHeight = size * 1.3f, fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
            )
        }

        is MdBlock.Paragraph -> Text(
            text = inlineMarkdown(block.text),
            style = style,
            color = TextPrimary,
            modifier = Modifier.padding(vertical = 2.dp),
        )

        is MdBlock.Code -> CodeBlockView(block.language, block.code)

        is MdBlock.Quote -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 4.dp),
        ) {
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(AccentBlue.copy(alpha = 0.6f)),
            )
            Text(
                text = inlineMarkdown(block.text),
                style = style,
                color = TextSecondary,
                modifier = Modifier.padding(start = 12.dp),
            )
        }

        is MdBlock.ListItem -> ListItemView(block, style, taskMode, onTaskToggle)

        is MdBlock.Table -> TableView(block.header, block.rows, style)

        is MdBlock.Math -> Surface(
            color = Graphite,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
        ) {
            Text(
                text = LatexFormatter.toUnicode(block.latex),
                style = style.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 18.sp,
                ),
                color = TextPrimary,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        MdBlock.Divider -> HorizontalDivider(
            color = DividerDark,
            modifier = Modifier.padding(vertical = 8.dp),
        )
    }
}

@Composable
private fun CodeBlockView(language: String, code: String) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }

    Surface(
        color = Graphite,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = language.ifBlank { "код" },
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    },
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (copied) SuccessGreen else TextSecondary,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (copied) "Скопировано" else "Копировать",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (copied) SuccessGreen else TextSecondary,
                    )
                }
            }
            HorizontalDivider(color = DividerDark)
            Text(
                text = code,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                ),
                color = TextPrimary,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp),
            )
        }
    }
}

@Composable
private fun ListItemView(
    item: MdBlock.ListItem,
    style: TextStyle,
    taskMode: Boolean,
    onTaskToggle: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (item.indent.coerceIn(0, 4) * 16).dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        when {
            item.checked != null -> {
                TaskCheckbox(
                    checked = item.checked,
                    enabled = taskMode,
                    onClick = { onTaskToggle(item.taskIndex) },
                )
                Spacer(Modifier.width(10.dp))
            }

            item.number != null -> Text(
                text = "${item.number}.",
                style = style,
                color = TextSecondary,
                modifier = Modifier.widthIn(min = 24.dp),
            )

            else -> Text(
                text = "•",
                style = style,
                color = TextSecondary,
                modifier = Modifier.widthIn(min = 24.dp),
            )
        }
        Text(
            text = inlineMarkdown(item.text),
            style = style,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TaskCheckbox(checked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (checked) AccentBlue else Color.Transparent,
        label = "taskBackground",
    )
    Box(
        modifier = Modifier
            .padding(top = 2.dp)
            .size(20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .border(1.5.dp, if (checked) AccentBlue else TextSecondary, RoundedCornerShape(6.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = OnAccent,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun TableView(header: List<String>, rows: List<List<String>>, style: TextStyle) {
    val columns = maxOf(header.size, rows.maxOfOrNull { it.size } ?: 0)
    Surface(
        color = Graphite,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for (column in 0 until columns) {
                Column(Modifier.width(IntrinsicSize.Max)) {
                    TableCell(header.getOrNull(column).orEmpty(), header = true, style = style)
                    rows.forEach { row ->
                        TableCell(row.getOrNull(column).orEmpty(), header = false, style = style)
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCell(text: String, header: Boolean, style: TextStyle) {
    Column(
        modifier = Modifier
            .widthIn(max = 280.dp)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = inlineMarkdown(text),
            style = style.copy(
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (header) TextPrimary else TextPrimary.copy(alpha = 0.92f),
        )
    }
}

// ---------- Инлайн-разметка ----------

@Composable
private fun inlineMarkdown(text: String): AnnotatedString {
    val linkColor = AccentBlue
    val codeBackground = SurfaceDarkElevated
    return remember(text, linkColor, codeBackground) {
        buildInlineMarkdown(text, linkColor, codeBackground)
    }
}

private val linkRegex = Regex("""\[([^\]]+)]\(([^)\s]+)\)""")
private const val ESCAPABLE = "\\`*_{}[]()#+-.!$~"

@OptIn(ExperimentalTextApi::class)
fun buildInlineMarkdown(text: String, linkColor: Color, codeBackground: Color): AnnotatedString =
    buildAnnotatedString {
        appendInline(this, text, linkColor, codeBackground, 0)
    }

@OptIn(ExperimentalTextApi::class)
private fun appendInline(
    builder: AnnotatedString.Builder,
    text: String,
    linkColor: Color,
    codeBackground: Color,
    depth: Int,
) {
    if (depth > 6) {
        builder.append(text)
        return
    }
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c == '\\' && i + 1 < text.length && text[i + 1] in ESCAPABLE -> {
                builder.append(text[i + 1])
                i += 2
            }

            c == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i) {
                    builder.pushStyle(
                        SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground),
                    )
                    builder.append(text, i + 1, end)
                    builder.pop()
                    i = end + 1
                } else {
                    builder.append(c)
                    i++
                }
            }

            c == '$' -> {
                val end = findInlineMathEnd(text, i)
                if (end > i) {
                    builder.pushStyle(
                        SpanStyle(fontFamily = FontFamily.Monospace, fontStyle = FontStyle.Italic),
                    )
                    builder.append(LatexFormatter.toUnicode(text.substring(i + 1, end)))
                    builder.pop()
                    i = end + 1
                } else {
                    builder.append(c)
                    i++
                }
            }

            text.startsWith("**", i) || text.startsWith("__", i) -> {
                val token = text.substring(i, i + 2)
                val end = text.indexOf(token, i + 2)
                if (end > i) {
                    builder.pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    appendInline(builder, text.substring(i + 2, end), linkColor, codeBackground, depth + 1)
                    builder.pop()
                    i = end + 2
                } else {
                    builder.append(c)
                    i++
                }
            }

            text.startsWith("~~", i) -> {
                val end = text.indexOf("~~", i + 2)
                if (end > i) {
                    builder.pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                    appendInline(builder, text.substring(i + 2, end), linkColor, codeBackground, depth + 1)
                    builder.pop()
                    i = end + 2
                } else {
                    builder.append(c)
                    i++
                }
            }

            c == '*' || c == '_' -> {
                val end = text.indexOf(c, i + 1)
                val wordStart = c == '_' && i > 0 && text[i - 1].isLetterOrDigit()
                val wordEnd = c == '_' && end > 0 && end + 1 < text.length && text[end + 1].isLetterOrDigit()
                if (end > i + 1 && !wordStart && !wordEnd) {
                    builder.pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    appendInline(builder, text.substring(i + 1, end), linkColor, codeBackground, depth + 1)
                    builder.pop()
                    i = end + 1
                } else {
                    builder.append(c)
                    i++
                }
            }

            c == '[' -> {
                val match = linkRegex.find(text, i)
                if (match != null && match.range.first == i) {
                    builder.withLink(
                        LinkAnnotation.Url(
                            url = match.groupValues[2],
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                        ),
                    ) {
                        appendInline(this, match.groupValues[1], linkColor, codeBackground, depth + 1)
                    }
                    i = match.range.last + 1
                } else {
                    builder.append(c)
                    i++
                }
            }

            else -> {
                builder.append(c)
                i++
            }
        }
    }
}

/** Границы инлайн-формулы $...$ по правилам Pandoc: без пробелов у знаков и переносов строк. */
private fun findInlineMathEnd(text: String, start: Int): Int {
    if (start + 1 >= text.length || text[start + 1].isWhitespace()) return -1
    var i = start + 1
    while (i < text.length) {
        val ch = text[i]
        if (ch == '\n') return -1
        if (ch == '$') {
            val ok = i > start + 1 &&
                !text[i - 1].isWhitespace() &&
                (i + 1 >= text.length || !text[i + 1].isDigit())
            return if (ok) i else -1
        }
        i++
    }
    return -1
}
