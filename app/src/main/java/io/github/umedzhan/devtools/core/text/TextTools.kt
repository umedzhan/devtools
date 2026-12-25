package io.github.umedzhan.devtools.core.text

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.fail
import java.util.concurrent.atomic.AtomicInteger
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

object RegexTool {
    data class Match(val range: IntRange, val value: String, val groups: List<String?>)
    const val MAX_MATCHES = 1000
    private val running = AtomicInteger()

    /** Android regexi to'xtatib bo'lmaydigan native kod: og'ir ifoda alohida oqimda, vaqt chegarasi bilan ishlaydi. */
    fun find(pattern: String, text: String, flags: Int, timeoutMs: Long = 2000): List<Match> {
        val p = try { Pattern.compile(pattern, flags) } catch (e: PatternSyntaxException) { fail(Err.BAD_REGEX, e.description, e) }
        if (running.get() >= 3) fail(Err.REGEX_TIMEOUT)
        var result: Result<List<Match>>? = null
        running.incrementAndGet()
        val t = Thread(null, {
            try { result = runCatching { scan(p, text) } } finally { running.decrementAndGet() }
        }, "regex", 4L shl 20).apply { isDaemon = true; start() }
        t.join(timeoutMs)
        if (t.isAlive) fail(Err.REGEX_TIMEOUT)
        return (result ?: fail(Err.REGEX_TIMEOUT)).getOrElse { if (it is StackOverflowError) fail(Err.REGEX_TIMEOUT) else throw it }
    }

    private fun scan(p: Pattern, text: String): List<Match> {
        val m = p.matcher(text)
        val out = mutableListOf<Match>()
        while (out.size < MAX_MATCHES && m.find()) out += Match(m.start() until m.end(), m.group(), (1..m.groupCount()).map { m.group(it) })
        return out
    }
}

object DiffTool {
    enum class Kind { SAME, ADDED, REMOVED }
    data class Line(val kind: Kind, val text: String)

    fun diff(a: String, b: String): List<Line> {
        // Bo'sh matnda qator yo'q ("" ni bitta bo'sh qator deb sanamaymiz)
        val x = if (a.isEmpty()) emptyList() else a.lines()
        val y = if (b.isEmpty()) emptyList() else b.lines()
        var start = 0
        while (start < x.size && start < y.size && x[start] == y[start]) start++
        var end = 0
        while (end < x.size - start && end < y.size - start && x[x.size - 1 - end] == y[y.size - 1 - end]) end++
        val n = x.size - start - end; val m = y.size - start - end
        if (n.toLong() * m > 4_000_000) fail(Err.TOO_LARGE)
        val lcs = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0)
            lcs[i][j] = if (x[start + i] == y[start + j]) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
        val out = ArrayList<Line>()
        for (i in 0 until start) out += Line(Kind.SAME, x[i])
        var i = 0; var j = 0
        while (i < n || j < m) when {
            i < n && j < m && x[start + i] == y[start + j] -> { out += Line(Kind.SAME, x[start + i]); i++; j++ }
            i < n && (j == m || lcs[i + 1][j] >= lcs[i][j + 1]) -> out += Line(Kind.REMOVED, x[start + i++])
            else -> out += Line(Kind.ADDED, y[start + j++])
        }
        for (k in x.size - end until x.size) out += Line(Kind.SAME, x[k])
        return out
    }
}

enum class Case { CAMEL, PASCAL, SNAKE, KEBAB, CONSTANT, TITLE, UPPER, LOWER }

object TextCase {
    private val word = Regex("\\p{Lu}+(?!\\p{Ll})|\\p{Lu}?\\p{Ll}+|\\p{N}+|\\p{Lo}+")
    private fun cap(s: String) = s.lowercase().replaceFirstChar { it.uppercase() }

    /** Har qator alohida o'giriladi. */
    fun convert(s: String, c: Case): String = when (c) {
        Case.UPPER -> s.uppercase()
        Case.LOWER -> s.lowercase()
        else -> s.lines().joinToString("\n") { line ->
            val w = word.findAll(line).map { it.value }.toList()
            when (c) {
                Case.CAMEL -> w.mapIndexed { i, x -> if (i == 0) x.lowercase() else cap(x) }.joinToString("")
                Case.PASCAL -> w.joinToString("", transform = ::cap)
                Case.SNAKE -> w.joinToString("_") { it.lowercase() }
                Case.KEBAB -> w.joinToString("-") { it.lowercase() }
                Case.CONSTANT -> w.joinToString("_") { it.uppercase() }
                else -> w.joinToString(" ", transform = ::cap)
            }
        }
    }

    data class Stats(val characters: Int, val words: Int, val lines: Int, val bytes: Int)
    fun stats(s: String) = Stats(s.codePointCount(0, s.length), Regex("\\S+").findAll(s).count(), if (s.isEmpty()) 0 else s.lines().size, s.toByteArray().size)
}

/** Ko'rish uchun yetarli Markdown: sarlavha, ro'yxat, iqtibos, kod, chiziq, qalin/kursiv/havola. */
object Markdown {
    sealed interface Block
    data class Heading(val level: Int, val text: String) : Block
    data class Paragraph(val text: String) : Block
    data class Item(val depth: Int, val marker: String, val text: String) : Block
    data class Quote(val text: String) : Block
    data class Code(val text: String) : Block
    data object Rule : Block

    enum class Style { BOLD, ITALIC, CODE, STRIKE, LINK }
    data class Span(val text: String, val styles: Set<Style>, val url: String? = null)

    private val heading = Regex("(#{1,6})\\s+(.*?)\\s*#*")
    private val item = Regex("(\\s*)([-*+]|\\d{1,9}[.)])\\s+(.*)")
    private val rule = Regex("\\s{0,3}([-*_])(\\s*\\1){2,}\\s*")

    fun blocks(src: String): List<Block> {
        val out = mutableListOf<Block>()
        val para = mutableListOf<String>()
        fun flush() { if (para.isNotEmpty()) out += Paragraph(para.joinToString(" ")); para.clear() }
        val lines = src.lines()
        var i = 0
        while (i < lines.size) {
            val l = lines[i]
            val fence = l.trimStart().take(3).takeIf { it == "```" || it == "~~~" }
            when {
                fence != null -> {
                    flush()
                    val code = mutableListOf<String>()
                    while (++i < lines.size && !lines[i].trimStart().startsWith(fence)) code += lines[i]
                    out += Code(code.joinToString("\n"))
                }
                l.isBlank() -> flush()
                rule.matches(l) -> { flush(); out += Rule }
                heading.matches(l) -> { flush(); heading.matchEntire(l)!!.let { out += Heading(it.groupValues[1].length, it.groupValues[2]) } }
                item.matches(l) -> {
                    flush()
                    val (sp, mark, text) = item.matchEntire(l)!!.destructured
                    val check = when { text.startsWith("[ ] ") -> "☐"; text.startsWith("[x] ", true) -> "☑"; else -> null }
                    out += Item(sp.replace("\t", "  ").length / 2, check ?: if (mark[0].isDigit()) mark else "•", if (check != null) text.drop(4) else text)
                }
                l.trimStart().startsWith(">") -> { flush(); out += Quote(l.trimStart().drop(1).trim()) }
                l.trimStart().startsWith("|") -> {
                    flush()
                    val table = mutableListOf(l)
                    while (i + 1 < lines.size && lines[i + 1].trimStart().startsWith("|")) table += lines[++i]
                    out += Code(table.joinToString("\n"))
                }
                else -> para += l.trim()
            }
            i++
        }
        flush()
        return out
    }

    private val inline = Regex("`([^`]+)`|!?\\[([^\\]]*)]\\(([^)\\s]+)[^)]*\\)|\\*\\*(.+?)\\*\\*|~~(.+?)~~|\\*([^*\\s][^*]*)\\*|(?<!\\w)_([^_\\s][^_]*)_(?!\\w)")

    fun spans(text: String, styles: Set<Style> = emptySet(), url: String? = null): List<Span> {
        val out = mutableListOf<Span>()
        var at = 0
        for (m in inline.findAll(text)) {
            if (m.range.first > at) out += Span(text.substring(at, m.range.first), styles, url)
            val g = m.groupValues
            out += when {
                m.groups[1] != null -> listOf(Span(g[1], styles + Style.CODE, url))
                m.groups[3] != null -> spans(g[2].ifEmpty { g[3] }, styles + Style.LINK, g[3])
                m.groups[4] != null -> spans(g[4], styles + Style.BOLD, url)
                m.groups[5] != null -> spans(g[5], styles + Style.STRIKE, url)
                else -> spans(g[6] + g[7], styles + Style.ITALIC, url)
            }
            at = m.range.last + 1
        }
        if (at < text.length) out += Span(text.substring(at), styles, url)
        return out
    }
}
