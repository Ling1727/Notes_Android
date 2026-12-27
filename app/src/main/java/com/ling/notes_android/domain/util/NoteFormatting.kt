package com.ling.notes_android.domain.util

import com.ling.notes_android.domain.model.Note
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Renders the note body as compact plain text for list previews: Markdown block and inline
 * markers are removed, fenced-code delimiters are dropped while their code text is kept, and all
 * whitespace runs (including line breaks) collapse to single spaces.
 */
fun Note.plainText(): String {
    if (content.isBlank()) return ""
    val normalized = content.replace("\r\n", "\n").replace('\r', '\n')
    val builder = StringBuilder(normalized.length)
    var inCodeFence = false

    for (rawLine in normalized.split('\n')) {
        val trimmed = rawLine.trim()
        if (FENCE_LINE.matches(trimmed)) {
            inCodeFence = !inCodeFence
            continue
        }
        if (inCodeFence) {
            if (trimmed.isNotEmpty()) builder.append(' ').append(trimmed)
            continue
        }

        var line = rawLine
        var quoteDepth = 0
        while (quoteDepth < MAX_BLOCKQUOTE_DEPTH) {
            val match = BLOCKQUOTE_PREFIX.find(line) ?: break
            line = line.substring(match.range.last + 1)
            quoteDepth++
        }
        line = line.trim()
        if (line.isEmpty() || THEMATIC_BREAK.matches(line) || line in BARE_LIST_MARKERS) continue

        line = HEADING_PREFIX.replace(line, "")
        line = when {
            TASK_PREFIX.containsMatchIn(line) -> TASK_PREFIX.replace(line, "")
            UNORDERED_PREFIX.containsMatchIn(line) -> UNORDERED_PREFIX.replace(line, "")
            ORDERED_PREFIX.containsMatchIn(line) -> ORDERED_PREFIX.replace(line, "")
            else -> line
        }
        val plain = stripInline(line)
        if (plain.isNotBlank()) builder.append(' ').append(plain)
    }

    return WHITESPACE.replace(builder.toString(), " ").trim()
}

/**
 * Preview text derived from [plainText]. Returns an empty string when there is nothing to show;
 * text longer than [maxLength] is cut (without splitting a surrogate pair) and suffixed with "…".
 */
fun Note.excerpt(maxLength: Int = 110): String {
    val plain = excerptText(maxLength)
    if (plain.isEmpty()) return ""
    if (maxLength <= 0) return "…"
    if (plain.length <= maxLength) return plain
    var end = maxLength
    if (Character.isHighSurrogate(plain[end - 1])) end -= 1
    return plain.substring(0, end).trimEnd() + "…"
}

/**
 * Plain text used for list previews. A leading level-1 heading that merely repeats the note
 * title is skipped, so cards do not show the same words twice. Everything else is unchanged.
 */
private fun Note.excerptText(maxLength: Int): String {
    // An excerpt only shows a short prefix, so never scan a whole pathological note (a single
    // 100k-character line) just to render a card. The cap still leaves ample room for markup
    // before the text that ends up in the preview. This keeps list rendering responsive even
    // for pasted/minified content.
    val scanLimit = maxOf(RAW_EXCERPT_PREFIX_CHARS, maxLength * 12 + 512)
    val raw = if (content.length > scanLimit) content.substring(0, scanLimit) else content
    val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
    val lines = normalized.split('\n')
    val firstContentIndex = lines.indexOfFirst { it.isNotBlank() }
    if (firstContentIndex >= 0) {
        val heading = LEADING_H1.find(lines[firstContentIndex].trim())
        if (heading != null) {
            val headingText = stripInline(heading.groupValues[1]).trim()
            if (headingText.equals(displayTitle, ignoreCase = true)) {
                val remainder = lines.filterIndexed { index, _ -> index != firstContentIndex }.joinToString("\n")
                return copy(content = remainder).plainText()
            }
        }
    }
    return copy(content = raw).plainText()
}

/** Number of non-whitespace characters in [plainText]. */
fun Note.wordCount(): Int = plainText().count { !it.isWhitespace() }

/**
 * Chinese relative timestamp:
 * - less than one minute ago: "刚刚"
 * - same calendar day: "今天 HH:mm"
 * - previous calendar day: "昨天 HH:mm"
 * - earlier in the same year: "M月d日"
 * - any earlier year: "yyyy年M月d日"
 *
 * A timestamp slightly in the future (clock skew) is rendered as "刚刚".
 */
fun formatRelativeTime(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    if (nowMillis - epochMillis < MINUTE_MILLIS) return "刚刚"
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val then = Calendar.getInstance().apply { timeInMillis = epochMillis }
    if (isSameDay(then, now)) return "今天 " + formatTime(epochMillis, "HH:mm")
    val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (isSameDay(then, yesterday)) return "昨天 " + formatTime(epochMillis, "HH:mm")
    if (then.get(Calendar.YEAR) == now.get(Calendar.YEAR)) return formatTime(epochMillis, "M月d日")
    return formatTime(epochMillis, "yyyy年M月d日")
}

/** Full timestamp such as "2026年3月5日 09:07" in the Chinese locale. */
fun formatFullTime(epochMillis: Long): String = formatTime(epochMillis, "yyyy年M月d日 HH:mm")

private fun isSameDay(first: Calendar, second: Calendar): Boolean =
    first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
        first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)

private fun formatTime(epochMillis: Long, pattern: String): String =
    SimpleDateFormat(pattern, Locale.CHINA).format(Date(epochMillis))

private fun stripInline(input: String): String {
    if (input.isEmpty()) return ""
    val placeholders = ArrayList<String>()

    fun protect(value: String): String {
        placeholders.add(value)
        return "\u0001" + (placeholders.size - 1) + "\u0002"
    }

    // Control characters used as placeholder delimiters must not occur in user text.
    var text = input.replace("\u0001", "").replace("\u0002", "")
    // Inline code is protected first so emphasis/link/HTML rules never rewrite code content.
    // Every pass is guarded by a cheap character check: for plain prose most passes are skipped
    // entirely, and bracket-heavy input without a complete `](...)` never enters the link/image
    // regexes (those can backtrack quadratically on thousands of unmatched brackets).
    if ('`' in text) {
        text = INLINE_CODE.replace(text) { protect(it.groupValues[1]) }
    }
    // Backslash escapes stay literal: \* is an asterisk, not emphasis.
    if ('\\' in text) {
        text = ESCAPE_SEQUENCE.replace(text) { protect(it.groupValues[1]) }
    }
    if ('<' in text && '>' in text) {
        text = replaceAutolinks(text)
    }
    // Images are resolved before links (so an image inside a link label survives as its alt text),
    // then links. Both helpers are linear scans using precomputed next-']'/next-')' tables; the
    // old regexes were quadratic on long runs of unmatched brackets, which matters because the
    // list and profile screens compute previews/word counts for every note.
    if (text.contains("![")) {
        text = replaceImageMarkdown(text)
    }
    if (text.contains('[') && text.contains("](") && ')' in text) {
        text = replaceLinkMarkdown(text)
    }
    if (text.contains("**")) {
        text = STRONG_STAR.replace(text) { it.groupValues[1] }
    }
    if (text.contains("__")) {
        text = STRONG_UNDERSCORE.replace(text) { it.groupValues[1] }
    }
    if (text.contains("~~")) {
        text = STRIKE.replace(text) { it.groupValues[1] }
    }
    if ('*' in text) {
        text = EMPHASIS_STAR.replace(text) { it.groupValues[1] }
    }
    if ('_' in text) {
        text = replaceUnderscoreEmphasis(text)
    }
    // Unpaired emphasis/strike/code markers are markup noise rather than readable text.
    if (text.contains("**") || text.contains("~~") || text.contains("__") || '`' in text) {
        text = LEFTOVER_MARKERS.replace(text, "")
    }
    if ('<' in text) {
        text = stripHtmlTags(text)
    }
    if (placeholders.isNotEmpty()) {
        text = PLACEHOLDER.replace(text) { match ->
            val index = match.groupValues[1].toIntOrNull()
            if (index != null && index in placeholders.indices) placeholders[index] else ""
        }
    }
    return text
}

/** First index >= i holding [char], or -1. Built in one backwards pass: O(n). */
private fun nextCharIndex(text: String, char: Char): IntArray {
    val next = IntArray(text.length + 1) { -1 }
    for (i in text.length - 1 downTo 0) {
        next[i] = if (text[i] == char) i else next[i + 1]
    }
    return next
}

/**
 * Replaces `![alt](url)` with `alt` in O(n). Mirrors `Regex("!\\[([^\\]]*)\\]\\([^)]*\\)")`:
 * alt may be empty, the target runs to the first `)` and nested brackets are not supported.
 */
private fun replaceImageMarkdown(text: String): String {
    val closeBrackets = nextCharIndex(text, ']')
    val closeParens = nextCharIndex(text, ')')
    val out = StringBuilder(text.length)
    var i = 0
    while (i < text.length) {
        if (text[i] == '!' && i + 1 < text.length && text[i + 1] == '[') {
            val closeBracket = closeBrackets[i + 2]
            if (closeBracket >= 0 && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                val closeParen = closeParens[closeBracket + 2]
                if (closeParen >= 0) {
                    out.append(text, i + 2, closeBracket)
                    i = closeParen + 1
                    continue
                }
            }
        }
        out.append(text[i])
        i++
    }
    return out.toString()
}

/**
 * Replaces `[label](url)` with `label` in O(n). Mirrors
 * `Regex("\\[([^\\]]+)\\]\\([^)]*\\)")`: the label must be non-empty and ends at the first `]`.
 */
private fun replaceLinkMarkdown(text: String): String {
    val closeBrackets = nextCharIndex(text, ']')
    val closeParens = nextCharIndex(text, ')')
    val out = StringBuilder(text.length)
    var i = 0
    while (i < text.length) {
        if (text[i] == '[') {
            val closeBracket = closeBrackets[i + 1]
            if (closeBracket > i + 1 && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                val closeParen = closeParens[closeBracket + 2]
                if (closeParen >= 0) {
                    out.append(text, i + 1, closeBracket)
                    i = closeParen + 1
                    continue
                }
            }
        }
        out.append(text[i])
        i++
    }
    return out.toString()
}

/**
 * Strips tags matching `</?[A-Za-z][^>]*>` and replaces each with a space, in O(n). A `<`
 * without a later `>` is left untouched. This avoids the quadratic regex scan on prose that
 * contains many `<` characters (for example "x<y").
 */
private fun stripHtmlTags(text: String): String {
    if ('<' !in text || '>' !in text) return text
    val closeAngles = nextCharIndex(text, '>')
    val out = StringBuilder(text.length)
    var i = 0
    while (i < text.length) {
        if (text[i] == '<') {
            var nameStart = i + 1
            if (nameStart < text.length && text[nameStart] == '/') nameStart++
            if (nameStart < text.length && text[nameStart].isAsciiLetter()) {
                val close = closeAngles[nameStart + 1]
                if (close >= 0) {
                    out.append(' ')
                    i = close + 1
                    continue
                }
            }
        }
        out.append(text[i])
        i++
    }
    return out.toString()
}

private fun Char.isAsciiLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

private fun Char.isAsciiWordChar(): Boolean =
    this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this == '_'

/**
 * Replaces `<https://…>`, `<http://…>` and `<mailto:…>` with their bare target in O(n). Mirrors
 * `Regex("<((?:https?://|mailto:)[^>\\s]+)>")`. A next-stop table (next `>` or whitespace) is
 * shared by all candidates, so long runs of unterminated `<https://` never scan to the end
 * repeatedly.
 */
private fun replaceAutolinks(text: String): String {
    val length = text.length
    val nextStops = IntArray(length + 1) { length }
    for (k in length - 1 downTo 0) {
        val c = text[k]
        nextStops[k] = if (c == '>' || c.isWhitespace()) k else nextStops[k + 1]
    }
    val out = StringBuilder(length)
    var i = 0
    while (i < length) {
        if (text[i] == '<') {
            val contentStart = i + 1
            val prefixEnd = when {
                text.startsWith("https://", contentStart) -> contentStart + 8
                text.startsWith("http://", contentStart) -> contentStart + 7
                text.startsWith("mailto:", contentStart) -> contentStart + 7
                else -> -1
            }
            if (prefixEnd in 0..length) {
                val stop = nextStops[prefixEnd]
                // `[^>\s]+` requires at least one character between the scheme and the `>`.
                if (stop < length && text[stop] == '>' && stop > prefixEnd) {
                    out.append(text, contentStart, stop)
                    i = stop + 1
                    continue
                }
            }
        }
        out.append(text[i])
        i++
    }
    return out.toString()
}

/**
 * Replaces `_emphasis_` in O(n), mirroring
 * `Regex("(?<![A-Za-z0-9_])_(?!_)(.+?)(?<!_)_(?![A-Za-z0-9_])")`: underscores inside words such
 * as `snake_case` are left alone. Valid closing markers are indexed up front so an opening `_`
 * that never closes (for example `" _foo".repeat(12_000)`) cannot trigger repeated rescans.
 */
private fun replaceUnderscoreEmphasis(text: String): String {
    val length = text.length
    val nextClose = IntArray(length + 1) { -1 }
    for (k in length - 1 downTo 0) {
        val candidate = text[k] == '_' && k > 0 && text[k - 1] != '_' &&
            (k + 1 == length || !text[k + 1].isAsciiWordChar())
        nextClose[k] = if (candidate) k else nextClose[k + 1]
    }
    val out = StringBuilder(length)
    var i = 0
    while (i < length) {
        if (text[i] == '_') {
            val previousIsWord = i > 0 && text[i - 1].isAsciiWordChar()
            val nextIsUnderscore = i + 1 < length && text[i + 1] == '_'
            if (!previousIsWord && !nextIsUnderscore) {
                // `(.+?)` requires at least one character, so the closing marker is at i + 2+.
                val close = if (i + 2 <= length) nextClose[i + 2] else -1
                if (close >= 0) {
                    out.append(text, i + 1, close)
                    i = close + 1
                    continue
                }
            }
        }
        out.append(text[i])
        i++
    }
    return out.toString()
}

private const val MINUTE_MILLIS = 60_000L
private const val MAX_BLOCKQUOTE_DEPTH = 16
private const val RAW_EXCERPT_PREFIX_CHARS = 2_000
private val BARE_LIST_MARKERS = setOf("-", "*", "+")

private val FENCE_LINE = Regex("^(?:```|~~~).*$")
private val THEMATIC_BREAK = Regex("^(?:(?:-\\s*){3,}|(?:\\*\\s*){3,}|(?:_\\s*){3,})$")
private val BLOCKQUOTE_PREFIX = Regex("^\\s{0,3}>\\s?")
private val HEADING_PREFIX = Regex("^#{1,6}\\s*")
private val LEADING_H1 = Regex("^#\\s+(.+?)\\s*#*\\s*$")
private val TASK_PREFIX = Regex("^(?:[-*+]|\\d+[.)])\\s+\\[[ xX]\\](?:\\s+|$)")
private val UNORDERED_PREFIX = Regex("^[-*+]\\s+")
private val ORDERED_PREFIX = Regex("^\\d+[.)]\\s+")
private val WHITESPACE = Regex("\\s+")

private val INLINE_CODE = Regex("`+([^`]*)`+")
private val ESCAPE_SEQUENCE = Regex("\\\\([\\\\`*_{}\\[\\]()#+\\-.!<>~|])")
private val STRONG_STAR = Regex("\\*\\*(.+?)\\*\\*")
private val STRONG_UNDERSCORE = Regex("__(.+?)__")
private val STRIKE = Regex("~~(.+?)~~")
private val EMPHASIS_STAR = Regex("\\*(.+?)\\*")
private val LEFTOVER_MARKERS = Regex("\\*\\*|~~|__|`+")
private val PLACEHOLDER = Regex("\u0001(\\d+)\u0002")
