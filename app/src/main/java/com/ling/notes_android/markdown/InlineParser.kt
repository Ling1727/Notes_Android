package com.ling.notes_android.markdown

/**
 * Hand-written inline Markdown parser.
 *
 * Supported syntax: backslash escapes, inline code spans, emphasis (`*`/`_`), strong
 * emphasis, GFM strikethrough (`~~`), links, images and soft/hard line breaks.
 * Everything else degrades to literal text. The scanner is iterative and uses a bounded
 * look-ahead budget for link labels, so malformed or adversarial input cannot trigger
 * catastrophic regex backtracking or quadratic blow-ups.
 */
internal object InlineParser {
    private const val MAX_LINK_DEPTH = 12
    private const val MAX_EMPHASIS_DEPTH = 32
    private const val MAX_INLINE_NESTING = 16
    private const val LINK_SCAN_BUDGET = 250_000

    fun parse(text: String): List<MarkdownInline> {
        if (text.isEmpty()) return emptyList()
        val tokens = Tokenizer(text).tokenize(0)
        return resolveEmphasis(tokens, 0)
    }

    /** Flattens inline nodes to plain text (used for image alt text and preview stats). */
    fun plainText(inlines: List<MarkdownInline>): String {
        val sb = StringBuilder()
        appendPlain(inlines, sb)
        return sb.toString()
    }

    private fun appendPlain(inlines: List<MarkdownInline>, sb: StringBuilder) {
        for (inline in inlines) {
            when (inline) {
                is MarkdownInline.Text -> sb.append(inline.text)
                is MarkdownInline.Code -> sb.append(inline.text)
                is MarkdownInline.Emphasis -> appendPlain(inline.children, sb)
                is MarkdownInline.Strong -> appendPlain(inline.children, sb)
                is MarkdownInline.Strikethrough -> appendPlain(inline.children, sb)
                is MarkdownInline.Link -> appendPlain(inline.children, sb)
                is MarkdownInline.Image -> sb.append(inline.alt)
                MarkdownInline.SoftBreak -> sb.append(' ')
                MarkdownInline.HardBreak -> sb.append('\n')
            }
        }
    }

    private fun parseNested(text: String, depth: Int): List<MarkdownInline> {
        if (text.isEmpty()) return emptyList()
        val tokens = Tokenizer(text).tokenize(depth)
        return resolveEmphasis(tokens, 0)
    }

    /** Resulting AST depth of already-resolved inline nodes (used to bound nesting). */
    private fun inlinesDepth(inlines: List<MarkdownInline>): Int {
        var max = 0
        for (inline in inlines) {
            val depth = when (inline) {
                is MarkdownInline.Emphasis -> 1 + inlinesDepth(inline.children)
                is MarkdownInline.Strong -> 1 + inlinesDepth(inline.children)
                is MarkdownInline.Strikethrough -> 1 + inlinesDepth(inline.children)
                is MarkdownInline.Link -> 1 + inlinesDepth(inline.children)
                is MarkdownInline.Image -> 1
                else -> 0
            }
            if (depth > max) max = depth
        }
        return max
    }

    // ---------------------------------------------------------------------------------------
    // Tokens
    // ---------------------------------------------------------------------------------------

    private sealed interface Token {
        data class Text(val text: String) : Token
        data class Code(val text: String) : Token
        data class Break(val hard: Boolean) : Token
        data class Atomic(val inline: MarkdownInline, val depth: Int) : Token
        data class Delim(
            val char: Char,
            val count: Int,
            val canOpen: Boolean,
            val canClose: Boolean,
            val originalCount: Int,
        ) : Token
    }

    private data class Destination(val url: String, val title: String?, val end: Int)

    // ---------------------------------------------------------------------------------------
    // Tokenizer
    // ---------------------------------------------------------------------------------------

    private class Tokenizer(private val text: String) {
        private val tokens = mutableListOf<Token>()
        private val pending = StringBuilder()
        private var linkScanBudget = LINK_SCAN_BUDGET

        fun tokenize(depth: Int): List<Token> {
            val n = text.length
            var i = 0
            while (i < n) {
                val c = text[i]
                when {
                    c == '\\' -> {
                        if (i + 1 < n) {
                            val next = text[i + 1]
                            if (next == '\n') {
                                trimTrailingSpaces()
                                flush()
                                tokens += Token.Break(hard = true)
                                i += 2
                            } else if (isAsciiPunctuation(next)) {
                                pending.append(next)
                                i += 2
                            } else {
                                pending.append(c)
                                i += 1
                            }
                        } else {
                            pending.append(c)
                            i += 1
                        }
                    }

                    c == '`' -> {
                        val run = countRunAt(i, '`')
                        val close = findClosingBackticks(i + run, run)
                        if (close >= 0) {
                            flush()
                            tokens += Token.Code(normalizeCodeSpan(text.substring(i + run, close)))
                            i = close + run
                        } else {
                            pending.append(text, i, i + run)
                            i += run
                        }
                    }

                    c == '\n' -> {
                        val spaces = trailingSpaceCount()
                        trimTrailingSpaces()
                        flush()
                        tokens += Token.Break(hard = spaces >= 2)
                        i += 1
                    }

                    c == '*' || c == '_' || c == '~' -> {
                        val run = countRunAt(i, c)
                        val before = if (i > 0) text[i - 1] else '\n'
                        val after = if (i + run < n) text[i + run] else '\n'
                        val beforeWhitespace = before.isWhitespace()
                        val afterWhitespace = after.isWhitespace()
                        val beforePunct = !beforeWhitespace && !before.isLetterOrDigit()
                        val afterPunct = !afterWhitespace && !after.isLetterOrDigit()
                        val leftFlanking = !afterWhitespace && (!afterPunct || beforeWhitespace || beforePunct)
                        val rightFlanking = !beforeWhitespace && (!beforePunct || afterWhitespace || afterPunct)
                        val canOpen: Boolean
                        val canClose: Boolean
                        if (c == '_') {
                            canOpen = leftFlanking && (!rightFlanking || beforePunct)
                            canClose = rightFlanking && (!leftFlanking || afterPunct)
                        } else if (c == '~') {
                            canOpen = run >= 2 && leftFlanking
                            canClose = run >= 2 && rightFlanking
                        } else {
                            canOpen = leftFlanking
                            canClose = rightFlanking
                        }
                        flush()
                        tokens += Token.Delim(c, run, canOpen, canClose, run)
                        i += run
                    }

                    c == '!' && i + 1 < n && text[i + 1] == '[' -> {
                        val parsed = tryParseLinkOrImage(i, image = true, depth = depth)
                        if (parsed != null) {
                            flush()
                            tokens += parsed.first
                            i = parsed.second
                        } else {
                            pending.append('!')
                            i += 1
                        }
                    }

                    c == '[' -> {
                        val parsed = tryParseLinkOrImage(i, image = false, depth = depth)
                        if (parsed != null) {
                            flush()
                            tokens += parsed.first
                            i = parsed.second
                        } else {
                            pending.append('[')
                            i += 1
                        }
                    }

                    else -> {
                        pending.append(c)
                        i += 1
                    }
                }
            }
            flush()
            return tokens
        }

        private fun flush() {
            if (pending.isNotEmpty()) {
                tokens += Token.Text(pending.toString())
                pending.setLength(0)
            }
        }

        private fun trailingSpaceCount(): Int {
            var count = 0
            var i = pending.length - 1
            while (i >= 0 && (pending[i] == ' ' || pending[i] == '\t')) {
                count++
                i--
            }
            return count
        }

        private fun trimTrailingSpaces() {
            val count = trailingSpaceCount()
            if (count > 0) pending.setLength(pending.length - count)
        }

        private fun countRunAt(start: Int, c: Char): Int {
            var j = start
            while (j < text.length && text[j] == c) j++
            return j - start
        }

        /** Returns the index of the closing backtick run, or -1 when there is none. */
        private fun findClosingBackticks(from: Int, run: Int): Int {
            var j = from
            val n = text.length
            while (j < n) {
                if (text[j] == '`') {
                    val closeRun = countRunAt(j, '`')
                    if (closeRun == run) return j
                    j += closeRun
                } else {
                    j++
                }
            }
            return -1
        }

        private fun normalizeCodeSpan(raw: String): String {
            val replaced = raw.replace('\n', ' ')
            if (replaced.length >= 2 && replaced.first() == ' ' && replaced.last() == ' ' && replaced.any { it != ' ' }) {
                return replaced.substring(1, replaced.length - 1)
            }
            return replaced
        }

        private fun tryParseLinkOrImage(start: Int, image: Boolean, depth: Int): Pair<Token.Atomic, Int>? {
            if (linkScanBudget <= 0) return null
            val n = text.length
            val labelStart = if (image) start + 2 else start + 1
            var j = labelStart
            var bracketDepth = 1
            while (j < n) {
                if (linkScanBudget-- <= 0) return null
                val ch = text[j]
                when {
                    ch == '\\' && j + 1 < n -> j += 2
                    ch == '`' -> {
                        val run = countRunAt(j, '`')
                        val close = findClosingBackticks(j + run, run)
                        j = if (close >= 0) close + run else j + run
                    }
                    ch == '[' -> {
                        bracketDepth++
                        j++
                    }
                    ch == ']' -> {
                        bracketDepth--
                        if (bracketDepth == 0) break
                        j++
                    }
                    else -> j++
                }
            }
            if (bracketDepth != 0 || j >= n) return null
            val labelEnd = j
            if (labelEnd + 1 >= n || text[labelEnd + 1] != '(') return null
            val destination = parseDestination(labelEnd + 2) ?: return null
            val label = text.substring(labelStart, labelEnd)
            val labelInlines: List<MarkdownInline> = when {
                label.isEmpty() -> emptyList()
                depth >= MAX_LINK_DEPTH -> listOf(MarkdownInline.Text(label))
                else -> parseNested(label, depth + 1)
            }
            val node: MarkdownInline = if (image) {
                MarkdownInline.Image(
                    alt = plainText(labelInlines),
                    url = destination.url,
                    title = destination.title,
                )
            } else {
                MarkdownInline.Link(
                    children = labelInlines,
                    url = destination.url,
                    title = destination.title,
                )
            }
            val nodeDepth = 1 + inlinesDepth(labelInlines)
            return Token.Atomic(node, nodeDepth) to destination.end
        }

        /** Parses `url "title")` starting right after the opening parenthesis. */
        private fun parseDestination(startAfterParen: Int): Destination? {
            val n = text.length
            var i = startAfterParen
            while (i < n && text[i].isWhitespace()) i++
            if (i >= n) return null
            if (text[i] == ')') return Destination("", null, i + 1)

            val urlBuilder = StringBuilder()
            if (text[i] == '<') {
                i++
                var closed = false
                while (i < n) {
                    val ch = text[i]
                    if (ch == '\\' && i + 1 < n && isAsciiPunctuation(text[i + 1])) {
                        urlBuilder.append(text[i + 1])
                        i += 2
                        continue
                    }
                    if (ch == '>') {
                        closed = true
                        i++
                        break
                    }
                    if (ch == '<' || ch == '\n') return null
                    urlBuilder.append(ch)
                    i++
                }
                if (!closed) return null
            } else {
                var parenDepth = 0
                while (i < n) {
                    val ch = text[i]
                    if (ch == '\\' && i + 1 < n && isAsciiPunctuation(text[i + 1])) {
                        urlBuilder.append(text[i + 1])
                        i += 2
                        continue
                    }
                    if (ch.isWhitespace()) break
                    if (ch == '(') {
                        parenDepth++
                        if (parenDepth > 32) return null
                        urlBuilder.append(ch)
                        i++
                        continue
                    }
                    if (ch == ')') {
                        if (parenDepth == 0) break
                        parenDepth--
                        urlBuilder.append(ch)
                        i++
                        continue
                    }
                    urlBuilder.append(ch)
                    i++
                }
                if (parenDepth != 0) return null
            }

            val url = urlBuilder.toString()
            val whitespaceStart = i
            while (i < n && text[i].isWhitespace()) i++
            var title: String? = null
            if (i < n && text[i] != ')') {
                if (i == whitespaceStart) return null // a title must be separated by whitespace
                val open = text[i]
                val close = when (open) {
                    '"' -> '"'
                    '\'' -> '\''
                    '(' -> ')'
                    else -> return null
                }
                i++
                val titleBuilder = StringBuilder()
                var closed = false
                while (i < n) {
                    val ch = text[i]
                    if (ch == '\\' && i + 1 < n && isAsciiPunctuation(text[i + 1])) {
                        titleBuilder.append(text[i + 1])
                        i += 2
                        continue
                    }
                    if (ch == close) {
                        closed = true
                        i++
                        break
                    }
                    if (open == '(' && ch == '(') return null
                    titleBuilder.append(ch)
                    i++
                }
                if (!closed) return null
                title = titleBuilder.toString()
                while (i < n && text[i].isWhitespace()) i++
            }
            if (i >= n || text[i] != ')') return null
            return Destination(url, title, i + 1)
        }
    }

    // ---------------------------------------------------------------------------------------
    // Emphasis resolution (delimiter matching)
    // ---------------------------------------------------------------------------------------

    private fun ruleOfThreeFails(opener: Token.Delim, closer: Token.Delim): Boolean {
        if (opener.char == '~') return false
        if (!(opener.canClose || closer.canOpen)) return false
        val sum = opener.originalCount + closer.originalCount
        if (sum % 3 != 0) return false
        return !(opener.originalCount % 3 == 0 && closer.originalCount % 3 == 0)
    }

    private fun resolveEmphasis(tokens: List<Token>, depth: Int): List<MarkdownInline> {
        if (depth >= MAX_EMPHASIS_DEPTH) return flattenTokens(tokens)
        val list = tokens.toMutableList()
        var i = 0
        while (i < list.size) {
            val closer = list[i] as? Token.Delim
            if (closer == null || !closer.canClose || closer.count <= 0) {
                i++
                continue
            }
            var openerIndex = -1
            var wrapDepth = 0
            var j = i - 1
            while (j >= 0) {
                val candidate = list[j] as? Token.Delim
                if (candidate != null && candidate.char == closer.char && candidate.canOpen && candidate.count > 0) {
                    val compatible = if (candidate.char == '~') candidate.count >= 2 && closer.count >= 2 else true
                    if (compatible && !ruleOfThreeFails(candidate, closer)) {
                        // Bound the resulting AST depth so adversarial input cannot build a
                        // structure that overflows the stack while rendering or flattening.
                        var maxInner = 0
                        for (k in (j + 1) until i) {
                            val token = list[k]
                            if (token is Token.Atomic && token.depth > maxInner) maxInner = token.depth
                        }
                        if (maxInner + 1 > MAX_INLINE_NESTING) break
                        wrapDepth = maxInner + 1
                        openerIndex = j
                        break
                    }
                }
                j--
            }
            if (openerIndex < 0) {
                i++
                continue
            }
            val opener = list[openerIndex] as Token.Delim
            val use = when {
                opener.char == '~' -> 2
                opener.count >= 2 && closer.count >= 2 -> 2
                else -> 1
            }
            val innerTokens = list.subList(openerIndex + 1, i).toList()
            val children = resolveEmphasis(innerTokens, depth + 1)
            val node: MarkdownInline = when {
                opener.char == '~' -> MarkdownInline.Strikethrough(children)
                use == 2 -> MarkdownInline.Strong(children)
                else -> MarkdownInline.Emphasis(children)
            }
            val replacement = ArrayList<Token>(3)
            if (opener.count > use) replacement += opener.copy(count = opener.count - use)
            replacement += Token.Atomic(node, wrapDepth)
            if (closer.count > use) replacement += closer.copy(count = closer.count - use)
            list.subList(openerIndex, i + 1).clear()
            list.addAll(openerIndex, replacement)
            i = openerIndex + replacement.size - 1
            if (list[i] is Token.Atomic) i++
        }
        return flattenTokens(list)
    }

    private fun flattenTokens(tokens: List<Token>): List<MarkdownInline> {
        val out = ArrayList<MarkdownInline>(tokens.size)
        for (token in tokens) {
            when (token) {
                is Token.Text -> appendText(out, token.text)
                is Token.Code -> out += MarkdownInline.Code(token.text)
                is Token.Break -> out += if (token.hard) MarkdownInline.HardBreak else MarkdownInline.SoftBreak
                is Token.Atomic -> out += token.inline
                is Token.Delim -> appendText(out, token.char.toString().repeat(token.count))
            }
        }
        return out
    }

    private fun appendText(out: MutableList<MarkdownInline>, text: String) {
        if (text.isEmpty()) return
        val last = out.lastOrNull()
        if (last is MarkdownInline.Text) {
            out[out.size - 1] = MarkdownInline.Text(last.text + text)
        } else {
            out += MarkdownInline.Text(text)
        }
    }

    private fun isAsciiPunctuation(c: Char): Boolean =
        c in "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"
}
