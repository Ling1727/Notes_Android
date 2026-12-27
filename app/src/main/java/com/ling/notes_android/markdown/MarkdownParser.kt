package com.ling.notes_android.markdown

/**
 * Pure-Kotlin Markdown parser for 墨记.
 *
 * Supported block syntax: ATX headings (`#`..`######`), paragraphs with soft/hard breaks,
 * nested unordered/ordered lists, GFM task list items, block quotes, fenced code blocks
 * (backtick or tilde), and thematic breaks.
 *
 * Supported inline syntax: bold (`**`/`__`), italic (`*`/`_`), strikethrough (`~~`),
 * inline code, links, images, backslash escapes and line breaks.
 *
 * The parser never throws on malformed input: unmatched markers degrade to literal text,
 * unclosed fences extend to the end of the document, and nesting depth plus link look-ahead
 * are bounded so oversized or hostile input stays linear-ish and stack-safe.
 */
object MarkdownParser {
    /** Parses a full Markdown document into block nodes. Never throws. */
    fun parse(markdown: String): List<MarkdownBlock> {
        val normalized = normalizeSource(markdown)
        if (normalized.isBlank()) return emptyList()
        return BlockParser(normalized.split('\n')).parseAll()
    }

    /** Parses a single line / fragment of inline Markdown. Never throws. */
    fun parseInline(text: String): List<MarkdownInline> = InlineParser.parse(text)

    /**
     * Flattens a Markdown document to readable plain text (markers removed, blocks separated
     * by newlines). Useful for preview statistics; not a word-counting spec by itself.
     */
    fun plainText(markdown: String): String {
        val sb = StringBuilder()
        appendBlocks(parse(markdown), sb)
        return sb.toString()
    }

    private fun appendBlocks(blocks: List<MarkdownBlock>, sb: StringBuilder) {
        for ((index, block) in blocks.withIndex()) {
            when (block) {
                is MarkdownBlock.Heading -> {
                    if (index > 0 && sb.isNotEmpty()) sb.append('\n')
                    InlineParser.plainText(block.inlines).let { sb.append(it) }
                }
                is MarkdownBlock.Paragraph -> {
                    if (index > 0 && sb.isNotEmpty()) sb.append('\n')
                    InlineParser.plainText(block.inlines).let { sb.append(it) }
                }
                is MarkdownBlock.ListBlock -> {
                    if (index > 0 && sb.isNotEmpty()) sb.append('\n')
                    block.items.forEachIndexed { itemIndex, item ->
                        if (itemIndex > 0) sb.append('\n')
                        appendBlocks(item.blocks, sb)
                    }
                }
                is MarkdownBlock.BlockQuote -> {
                    if (index > 0 && sb.isNotEmpty()) sb.append('\n')
                    appendBlocks(block.blocks, sb)
                }
                is MarkdownBlock.CodeBlock -> {
                    if (index > 0 && sb.isNotEmpty()) sb.append('\n')
                    sb.append(block.code)
                }
                is MarkdownBlock.ThematicBreak -> Unit
            }
        }
    }

    /** Normalizes line endings, tabs, BOM and NUL characters before block parsing. */
    internal fun normalizeSource(source: String): String {
        if (source.isEmpty()) return ""
        val sb = StringBuilder(source.length)
        var i = if (source[0] == '\uFEFF') 1 else 0
        while (i < source.length) {
            when (val c = source[i]) {
                '\r' -> {
                    sb.append('\n')
                    if (i + 1 < source.length && source[i + 1] == '\n') i++
                }
                '\t' -> sb.append("    ")
                '\u0000' -> sb.append('\uFFFD')
                else -> sb.append(c)
            }
            i++
        }
        return sb.toString()
    }
}

// ---------------------------------------------------------------------------------------------
// Block parser
// ---------------------------------------------------------------------------------------------

private const val MAX_BLOCK_DEPTH = 64

private data class Fence(val char: Char, val length: Int, val indent: Int, val info: String)

private data class ListMarker(
    val ordered: Boolean,
    val markerChar: Char,
    val startNumber: Int,
    val indent: Int,
    val contentStart: Int,
    val firstLineContent: String,
)

private class BlockParser(
    private val lines: List<String>,
    private val depth: Int = 0,
) {
    private var pos = 0

    fun parseAll(): List<MarkdownBlock> {
        if (depth >= MAX_BLOCK_DEPTH) return parsePlainAtMaxDepth()
        val blocks = mutableListOf<MarkdownBlock>()
        while (pos < lines.size) {
            val line = lines[pos]
            if (line.isBlank()) {
                pos++
                continue
            }
            val fence = parseFenceStart(line)
            if (fence != null) {
                blocks += parseFence(fence)
                continue
            }
            val heading = parseAtxHeading(line)
            if (heading != null) {
                blocks += MarkdownBlock.Heading(heading.first, InlineParser.parse(heading.second))
                pos++
                continue
            }
            if (isThematicBreak(line)) {
                blocks += MarkdownBlock.ThematicBreak(thematicBreakMarker(line))
                pos++
                continue
            }
            if (isBlockQuoteLine(line)) {
                blocks += parseBlockQuote()
                continue
            }
            if (parseListMarker(line) != null) {
                blocks += parseList()
                continue
            }
            blocks += parseParagraph()
        }
        return blocks
    }

    /** Degrades pathological deep nesting to plain paragraph text instead of recursing further. */
    private fun parsePlainAtMaxDepth(): List<MarkdownBlock> {
        val blocks = mutableListOf<MarkdownBlock>()
        while (pos < lines.size) {
            while (pos < lines.size && lines[pos].isBlank()) pos++
            if (pos >= lines.size) break
            val sb = StringBuilder()
            while (pos < lines.size && lines[pos].isNotBlank()) {
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(lines[pos].trimStart())
                pos++
            }
            if (sb.isNotEmpty()) blocks += MarkdownBlock.Paragraph(InlineParser.parse(sb.toString()))
        }
        return blocks
    }

    // -- paragraphs ------------------------------------------------------------------------

    private fun parseParagraph(): MarkdownBlock {
        val sb = StringBuilder()
        var consumed = 0
        while (pos < lines.size) {
            val line = lines[pos]
            if (line.isBlank()) break
            if (consumed > 0 && startsNewBlock(line)) break
            if (consumed > 0) sb.append('\n')
            sb.append(line.trimStart())
            consumed++
            pos++
        }
        if (consumed == 0 && pos < lines.size) {
            // Defensive: callers only invoke this for non-block lines, but never stall.
            sb.append(lines[pos].trimStart())
            pos++
        }
        return MarkdownBlock.Paragraph(InlineParser.parse(sb.toString()))
    }

    private fun startsNewBlock(line: String): Boolean {
        if (line.isBlank()) return true
        if (parseFenceStart(line) != null) return true
        if (parseAtxHeading(line) != null) return true
        if (isThematicBreak(line)) return true
        if (isBlockQuoteLine(line)) return true
        val marker = parseListMarker(line)
        if (marker != null) {
            // CommonMark: only an ordered list starting at 1 may interrupt a paragraph.
            if (marker.ordered && marker.startNumber != 1) return false
            return true
        }
        return false
    }

    // -- fenced code -----------------------------------------------------------------------

    private fun parseFence(fence: Fence): MarkdownBlock.CodeBlock {
        pos++ // consume opening fence
        val codeLines = mutableListOf<String>()
        while (pos < lines.size) {
            val line = lines[pos]
            if (isFenceClose(line, fence)) {
                pos++
                break
            }
            codeLines += stripIndent(line, fence.indent)
            pos++
        }
        val language = fence.info.split(' ', '\t').firstOrNull { it.isNotBlank() }
        return MarkdownBlock.CodeBlock(language = language, code = codeLines.joinToString("\n"))
    }

    // -- block quotes ----------------------------------------------------------------------

    private fun parseBlockQuote(): MarkdownBlock.BlockQuote {
        val inner = mutableListOf<String>()
        while (pos < lines.size) {
            val line = lines[pos]
            if (!isBlockQuoteLine(line)) break
            inner += stripBlockQuoteMarker(line)
            pos++
        }
        return MarkdownBlock.BlockQuote(BlockParser(inner, depth + 1).parseAll())
    }

    // -- lists -----------------------------------------------------------------------------

    private fun parseList(): MarkdownBlock.ListBlock {
        val first = parseListMarker(lines[pos])
            ?: return MarkdownBlock.ListBlock(ordered = false, items = emptyList()).also { pos++ }
        val ordered = first.ordered
        val markerChar = first.markerChar
        val baseIndent = first.indent
        val items = mutableListOf<MarkdownListItem>()

        while (pos < lines.size) {
            val marker = parseListMarker(lines[pos]) ?: break
            if (marker.ordered != ordered || marker.markerChar != markerChar || marker.indent != baseIndent) break

            val contentIndent = marker.contentStart
            val itemLines = mutableListOf<String>()
            itemLines += marker.firstLineContent
            pos++

            var pendingBlank = false
            while (pos < lines.size) {
                val line = lines[pos]
                if (line.isBlank()) {
                    pendingBlank = true
                    pos++
                    continue
                }
                val indent = leadingSpaces(line)
                if (pendingBlank) {
                    if (indent >= contentIndent) {
                        itemLines += ""
                        itemLines += stripIndent(line, contentIndent)
                        pendingBlank = false
                        pos++
                        continue
                    }
                    // A blank line followed by a non-indented line always ends the item.
                    break
                }
                if (indent >= contentIndent) {
                    itemLines += stripIndent(line, contentIndent)
                    pos++
                    continue
                }
                if (indent > baseIndent) {
                    // Slightly under-indented continuation or nested marker: keep it in the item.
                    itemLines += stripIndent(line, contentIndent)
                    pos++
                    continue
                }
                // indent <= baseIndent from here on.
                val sibling = parseListMarker(line)
                if (sibling != null) break // same or different list at this level; outer loop decides
                if (startsNewBlock(line)) break
                val lastContent = itemLines.lastOrNull { it.isNotBlank() }
                if (lastContent != null && isParagraphish(lastContent)) {
                    // Lazy continuation of the item's paragraph.
                    itemLines += line.trimStart()
                    pos++
                    continue
                }
                break
            }

            while (itemLines.isNotEmpty() && itemLines.last().isBlank()) itemLines.removeAt(itemLines.size - 1)

            var taskState: MarkdownTaskState? = null
            if (itemLines.isNotEmpty()) {
                val task = parseTaskMarker(itemLines[0])
                if (task != null) {
                    taskState = task.first
                    itemLines[0] = task.second
                }
            }
            val itemBlocks = BlockParser(itemLines, depth + 1).parseAll()
            items += MarkdownListItem(blocks = itemBlocks, taskState = taskState)
        }

        return MarkdownBlock.ListBlock(
            ordered = ordered,
            startNumber = if (ordered) first.startNumber else 1,
            items = items,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Low-level line helpers (pure functions, no regex -> no backtracking risk)
// ---------------------------------------------------------------------------------------------

private fun leadingSpaces(line: String): Int {
    var i = 0
    while (i < line.length && line[i] == ' ') i++
    return i
}

private fun stripIndent(line: String, count: Int): String {
    var i = 0
    val limit = minOf(count, line.length)
    while (i < limit && line[i] == ' ') i++
    return line.substring(i)
}

private fun parseFenceStart(line: String): Fence? {
    val indent = leadingSpaces(line)
    if (indent > 3 || indent >= line.length) return null
    val c = line[indent]
    if (c != '`' && c != '~') return null
    var j = indent
    while (j < line.length && line[j] == c) j++
    val count = j - indent
    if (count < 3) return null
    val info = line.substring(j).trim()
    if (c == '`' && info.contains('`')) return null
    return Fence(c, count, indent, info)
}

private fun isFenceClose(line: String, fence: Fence): Boolean {
    val indent = leadingSpaces(line)
    if (indent > 3 || indent >= line.length || line[indent] != fence.char) return false
    var j = indent
    while (j < line.length && line[j] == fence.char) j++
    if (j - indent < fence.length) return false
    return line.substring(j).isBlank()
}

/** Returns (level, content) for an ATX heading line, or null. */
private fun parseAtxHeading(line: String): Pair<Int, String>? {
    val indent = leadingSpaces(line)
    if (indent > 3 || indent >= line.length) return null
    var i = indent
    var level = 0
    while (i < line.length && line[i] == '#' && level < 8) {
        i++
        level++
    }
    if (level !in 1..6) return null
    if (i < line.length && line[i] != ' ' && line[i] != '\t') return null
    var content = line.substring(i).trim()
    var end = content.length
    while (end > 0 && content[end - 1] == '#') end--
    if (end < content.length) {
        content = if (end == 0) {
            ""
        } else if (content[end - 1] == ' ' || content[end - 1] == '\t') {
            content.substring(0, end).trimEnd()
        } else {
            content
        }
    }
    return level to content
}

private fun isThematicBreak(line: String): Boolean {
    val indent = leadingSpaces(line)
    if (indent > 3 || indent >= line.length) return false
    val c = line[indent]
    if (c != '-' && c != '*' && c != '_') return false
    var count = 0
    for (k in indent until line.length) {
        val ch = line[k]
        if (ch == c) {
            count++
        } else if (ch != ' ' && ch != '\t') {
            return false
        }
    }
    return count >= 3
}

private fun thematicBreakMarker(line: String): Char {
    val indent = leadingSpaces(line)
    return if (indent < line.length) line[indent] else '-'
}

private fun isBlockQuoteLine(line: String): Boolean {
    val indent = leadingSpaces(line)
    if (indent > 3 || indent >= line.length) return false
    return line[indent] == '>'
}

private fun stripBlockQuoteMarker(line: String): String {
    var i = leadingSpaces(line)
    if (i < line.length && line[i] == '>') i++
    if (i < line.length && line[i] == ' ') i++
    return line.substring(i)
}

private fun parseListMarker(line: String): ListMarker? {
    val indent = leadingSpaces(line)
    if (indent > 3 || indent >= line.length) return null
    val c = line[indent]
    val markerLen: Int
    val ordered: Boolean
    val startNumber: Int
    var afterMarker: Int
    if (c == '-' || c == '*' || c == '+') {
        ordered = false
        startNumber = 0
        markerLen = 1
        afterMarker = indent + 1
        if (afterMarker < line.length && line[afterMarker] != ' ' && line[afterMarker] != '\t') return null
    } else if (c.isDigit()) {
        var d = indent
        while (d < line.length && line[d].isDigit() && d - indent < 9) d++
        val digits = d - indent
        if (digits == 0 || d >= line.length) return null
        val delimiter = line[d]
        if (delimiter != '.' && delimiter != ')') return null
        val start = line.substring(indent, d).toIntOrNull() ?: return null
        ordered = true
        startNumber = start
        markerLen = digits + 1
        afterMarker = d + 1
        if (afterMarker < line.length && line[afterMarker] != ' ' && line[afterMarker] != '\t') return null
    } else {
        return null
    }

    var j = afterMarker
    while (j < line.length && (line[j] == ' ' || line[j] == '\t')) j++
    val spaces = j - afterMarker
    if (j >= line.length) {
        // Empty list item: "-" or "1." with nothing after it.
        return ListMarker(
            ordered = ordered,
            markerChar = if (ordered) line[indent + markerLen - 1] else c,
            startNumber = startNumber,
            indent = indent,
            contentStart = indent + markerLen + 1,
            firstLineContent = "",
        )
    }
    val effectiveSpaces = if (spaces in 1..4) spaces else 1
    val contentStart = indent + markerLen + effectiveSpaces
    val content = if (contentStart <= line.length) line.substring(contentStart) else ""
    return ListMarker(
        ordered = ordered,
        markerChar = if (ordered) line[indent + markerLen - 1] else c,
        startNumber = startNumber,
        indent = indent,
        contentStart = contentStart,
        firstLineContent = content,
    )
}

private fun parseTaskMarker(text: String): Pair<MarkdownTaskState, String>? {
    if (text.length < 3 || text[0] != '[' || text[2] != ']') return null
    val state = when (text[1]) {
        ' ' -> MarkdownTaskState.TODO
        'x', 'X' -> MarkdownTaskState.DONE
        else -> return null
    }
    if (text.length == 3) return state to ""
    val next = text[3]
    if (next != ' ' && next != '\t') return null
    return state to text.substring(4).trimStart()
}

private fun isParagraphish(line: String): Boolean = !line.isBlank() &&
    parseFenceStart(line) == null &&
    parseAtxHeading(line) == null &&
    !isThematicBreak(line) &&
    !isBlockQuoteLine(line) &&
    parseListMarker(line) == null
