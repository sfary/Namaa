package com.sfary.namaa.domain.text

/**
 * The lightweight rich-text format used by notes: a Markdown subset that stays readable as plain
 * text, survives backups unchanged, and is easy to search.
 *
 * Blocks: `# `/`## `/`### ` headings, `- `/`* ` bullets, `- [ ] `/`- [x] ` checklist items,
 * `1. ` numbered items, `> ` quotes, blank-line separated paragraphs.
 * Inline: `**bold**`, `*italic*` or `_italic_`, `~~strike~~`, `` `code` ``.
 */
object Markdown {
    sealed interface Block { val line: Int }
    data class Heading(val level: Int, val spans: List<Span>, override val line: Int) : Block
    data class Bullet(val spans: List<Span>, override val line: Int) : Block
    data class Numbered(val number: Int, val spans: List<Span>, override val line: Int) : Block
    data class Check(val checked: Boolean, val spans: List<Span>, override val line: Int) : Block
    data class Quote(val spans: List<Span>, override val line: Int) : Block
    data class Paragraph(val spans: List<Span>, override val line: Int) : Block
    data class Blank(override val line: Int) : Block

    data class Span(val text: String, val bold: Boolean = false, val italic: Boolean = false, val code: Boolean = false, val strike: Boolean = false)

    private val heading = Regex("""^(#{1,3})\s+(.*)$""")
    private val check = Regex("""^\s*[-*]\s+\[([ xX])]\s?(.*)$""")
    private val bullet = Regex("""^\s*[-*•]\s+(.*)$""")
    private val numbered = Regex("""^\s*(\d{1,4})[.)]\s+(.*)$""")
    private val quote = Regex("""^>\s?(.*)$""")

    fun parse(text: String): List<Block> = text.split('\n').mapIndexed { i, raw ->
        val l = raw.trimEnd('\r')
        heading.matchEntire(l)?.let { return@mapIndexed Heading(it.groupValues[1].length, inline(it.groupValues[2]), i) }
        check.matchEntire(l)?.let { return@mapIndexed Check(it.groupValues[1] != " ", inline(it.groupValues[2]), i) }
        bullet.matchEntire(l)?.let { return@mapIndexed Bullet(inline(it.groupValues[1]), i) }
        numbered.matchEntire(l)?.let { return@mapIndexed Numbered(it.groupValues[1].toInt(), inline(it.groupValues[2]), i) }
        quote.matchEntire(l)?.let { return@mapIndexed Quote(inline(it.groupValues[1]), i) }
        if (l.isBlank()) Blank(i) else Paragraph(inline(l), i)
    }

    /** Parses inline emphasis. Unmatched markers are kept as literal text. */
    fun inline(s: String): List<Span> {
        val out = mutableListOf<Span>()
        val sb = StringBuilder()
        var bold = false; var italic = false; var strike = false
        fun flush() { if (sb.isNotEmpty()) { out += Span(sb.toString(), bold, italic, false, strike); sb.clear() } }
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '`' -> {
                    val end = s.indexOf('`', i + 1)
                    if (end > i + 1) { flush(); out += Span(s.substring(i + 1, end), code = true); i = end + 1; continue }
                    sb.append(c); i++
                }
                s.startsWith("**", i) && (bold || s.indexOf("**", i + 2) > i + 2) -> { flush(); bold = !bold; i += 2 }
                s.startsWith("~~", i) && (strike || s.indexOf("~~", i + 2) > i + 2) -> { flush(); strike = !strike; i += 2 }
                (c == '*' || c == '_') && (italic || hasClosing(s, c, i)) && !isIntraword(s, i, c) -> { flush(); italic = !italic; i++ }
                else -> { sb.append(c); i++ }
            }
        }
        flush()
        return out
    }

    private fun hasClosing(s: String, c: Char, i: Int): Boolean {
        val end = s.indexOf(c, i + 1)
        return end > i + 1 && !(c == '*' && s.startsWith("**", end))
    }

    // snake_case words should not turn italic.
    private fun isIntraword(s: String, i: Int, c: Char) =
        c == '_' && i > 0 && i < s.length - 1 && s[i - 1].isLetterOrDigit() && s[i + 1].isLetterOrDigit()

    /** Plain text without markers (for list previews and search snippets). */
    fun toPlain(text: String): String = parse(text).joinToString("\n") { b ->
        val spans = when (b) {
            is Heading -> b.spans; is Bullet -> b.spans; is Numbered -> b.spans; is Check -> b.spans
            is Quote -> b.spans; is Paragraph -> b.spans; is Blank -> emptyList()
        }
        spans.joinToString("") { it.text }
    }.replace(Regex("\n{2,}"), "\n").trim()

    /** Toggles the checklist item on [line], returning the new text (unchanged if not a checklist line). */
    fun toggleCheck(text: String, line: Int): String {
        val lines = text.split('\n').toMutableList()
        if (line !in lines.indices) return text
        val m = check.matchEntire(lines[line]) ?: return text
        val mark = m.groups[1]!!
        val replacement = if (mark.value == " ") "x" else " "
        lines[line] = lines[line].replaceRange(mark.range, replacement)
        return lines.joinToString("\n")
    }
}
