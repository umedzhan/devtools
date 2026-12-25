package io.github.umedzhan.devtools.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.core.text.*
import io.github.umedzhan.devtools.ui.components.*
import io.github.umedzhan.devtools.ui.theme.Mono
import java.util.regex.Pattern

@Composable
fun JsonToolScreen() = ToolPage {
    var minify by keep("minify") { false }
    var text by keep("text") { "" }
    val r = compute(minify, text) { if (text.isBlank()) null else if (minify) JsonTool.minify(text) else JsonTool.pretty(text) }
    Modes(listOf(false, true), minify, { minify = it }) { stringResource(if (it) R.string.json_minify else R.string.json_format) }
    InputField(text, { text = it }, "JSON", error = r.error)
    r.value?.let { Output(it) }
}

@Composable
fun RegexToolScreen() = ToolPage {
    val options = listOf(Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE to R.string.regex_ignore_case, Pattern.MULTILINE to R.string.regex_multiline, Pattern.DOTALL to R.string.regex_dotall)
    var pattern by keep("pattern") { "" }
    var text by keep("text") { "" }
    var flags by keep("flags") { 0 }
    val r = compute(pattern, text, flags) { if (pattern.isEmpty() || text.isEmpty()) null else text to RegexTool.find(pattern, text, flags) }
    InputField(pattern, { pattern = it }, stringResource(R.string.regex_pattern), error = r.error, minLines = 1, maxLines = 4)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (f, name) -> Choice(flags and f == f, stringResource(name)) { flags = flags xor f } }
    }
    InputField(text, { text = it }, stringResource(R.string.text))
    r.value?.let { (source, matches) ->
        if (matches.isEmpty()) Text(stringResource(R.string.regex_none), style = MaterialTheme.typography.titleMedium)
        else {
            val mark = SpanStyle(background = MaterialTheme.colorScheme.primary, color = MaterialTheme.colorScheme.onPrimary)
            val shown = source.take(20_000)
            Output(matches.joinToString("\n") { it.value }, stringResource(R.string.regex_matches, matches.size), annotated = buildAnnotatedString {
                append(shown)
                matches.forEach { if (!it.range.isEmpty() && it.range.last < shown.length) addStyle(mark, it.range.first, it.range.last + 1) }
            })
            val groups = matches.take(50).filter { it.groups.isNotEmpty() }
            if (groups.isNotEmpty()) Facts(groups.map { m -> m.value.take(80) to stringResource(R.string.regex_groups, m.groups.mapIndexed { i, g -> "${i + 1}: ${g ?: "—"}" }.joinToString("  ")) })
        }
    }
}

@Composable
fun DiffToolScreen() = ToolPage {
    var a by keep("a") { "" }
    var b by keep("b") { "" }
    val r = compute(a, b) { if (a.isEmpty() && b.isEmpty()) null else DiffTool.diff(a, b) }
    InputField(a, { a = it }, stringResource(R.string.diff_before), maxLines = 8)
    InputField(b, { b = it }, stringResource(R.string.diff_after), maxLines = 8, error = r.error)
    r.value?.let { lines ->
        val added = lines.count { it.kind == DiffTool.Kind.ADDED }
        val removed = lines.count { it.kind == DiffTool.Kind.REMOVED }
        if (added + removed == 0) { Text(stringResource(R.string.diff_same), style = MaterialTheme.typography.titleMedium); return@let }
        val c = MaterialTheme.colorScheme
        val text = lines.joinToString("\n") { sign(it.kind) + it.text }
        // Belgi (+/-) ham bor: ma'no faqat rangga tayanmaydi
        Output(text, stringResource(R.string.diff_summary, added, removed), annotated = buildAnnotatedString {
            lines.take(2000).forEachIndexed { i, l ->
                if (i > 0) append('\n')
                val s = when (l.kind) {
                    DiffTool.Kind.SAME -> SpanStyle()
                    DiffTool.Kind.ADDED -> SpanStyle(background = c.primary, color = c.onPrimary)
                    DiffTool.Kind.REMOVED -> SpanStyle(background = c.error, color = c.onError)
                }
                withStyle(s) { append(sign(l.kind) + l.text) }
            }
        })
        if (lines.size > 2000) Note(stringResource(R.string.view_shortened))
    }
}

private fun sign(k: DiffTool.Kind) = when (k) { DiffTool.Kind.SAME -> "  "; DiffTool.Kind.ADDED -> "+ "; DiffTool.Kind.REMOVED -> "- " }

@Composable
fun MarkdownTool() = ToolPage {
    var preview by keep("preview") { false }
    var text by keep("text") { "" }
    Modes(listOf(false, true), preview, { preview = it }) { stringResource(if (it) R.string.preview else R.string.write) }
    if (!preview) { InputField(text, { text = it }, "Markdown", minLines = 12, maxLines = 24); return@ToolPage }
    val r = compute(text) { Markdown.blocks(text) }
    val t = MaterialTheme.typography
    val c = MaterialTheme.colorScheme
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            r.value?.forEach { b ->
                when (b) {
                    is Markdown.Heading -> Text(inline(b.text), Modifier.semantics { heading() }, style = when (b.level) { 1 -> t.headlineMediumEmphasized; 2 -> t.headlineSmallEmphasized; 3 -> t.titleLargeEmphasized; else -> t.titleMediumEmphasized })
                    is Markdown.Paragraph -> Text(inline(b.text), style = t.bodyLarge)
                    is Markdown.Item -> Row(Modifier.padding(start = (b.depth.coerceAtMost(6) * 20).dp), Arrangement.spacedBy(10.dp)) { Text(b.marker, style = t.bodyLarge, color = c.primary); Text(inline(b.text), style = t.bodyLarge) }
                    is Markdown.Quote -> Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.width(4.dp).fillMaxHeight().background(c.tertiary, MaterialTheme.shapes.small))
                        Text(inline(b.text), style = t.bodyLarge, color = c.onSurfaceVariant)
                    }
                    is Markdown.Code -> Surface(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium), color = c.surfaceContainerHighest) {
                        Text(b.text, Modifier.horizontalScroll(rememberScrollState()).padding(16.dp), style = monoStyle)
                    }
                    Markdown.Rule -> HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun inline(text: String): AnnotatedString {
    val c = MaterialTheme.colorScheme
    return buildAnnotatedString {
        Markdown.spans(text).forEach { s ->
            val style = SpanStyle(
                fontWeight = if (Markdown.Style.BOLD in s.styles) FontWeight.Bold else null,
                fontStyle = if (Markdown.Style.ITALIC in s.styles) FontStyle.Italic else null,
                fontFamily = if (Markdown.Style.CODE in s.styles) Mono else null,
                background = if (Markdown.Style.CODE in s.styles) c.surfaceContainerHighest else androidx.compose.ui.graphics.Color.Unspecified,
                textDecoration = if (Markdown.Style.STRIKE in s.styles) TextDecoration.LineThrough else null,
            )
            val url = s.url?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            if (url != null) withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = c.primary, textDecoration = TextDecoration.Underline)))) { withStyle(style) { append(s.text) } }
            else withStyle(style) { append(s.text) }
        }
    }
}

@Composable
fun CaseTool() = ToolPage {
    var text by keep("text") { "" }
    val r = compute(text) { if (text.isBlank()) null else Case.entries.map { it to TextCase.convert(text, it) } to TextCase.stats(text) }
    InputField(text, { text = it }, stringResource(R.string.text))
    r.value?.let { (cases, s) ->
        Facts(cases.map { (c, v) -> TextCase.convert("letter case", c) to v })
        Facts(listOf(stringResource(R.string.stat_characters) to "${s.characters}", stringResource(R.string.stat_words) to "${s.words}", stringResource(R.string.stat_lines) to "${s.lines}", stringResource(R.string.stat_bytes) to "${s.bytes}"))
    }
}
