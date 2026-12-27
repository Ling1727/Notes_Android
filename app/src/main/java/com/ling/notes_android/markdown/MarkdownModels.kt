package com.ling.notes_android.markdown

/**
 * Inline-level nodes produced by [MarkdownParser.parseInline].
 *
 * The AST is intentionally small, immutable and free of Android dependencies so it can be
 * exercised from plain JVM unit tests and rendered by any UI layer.
 */
sealed interface MarkdownInline {
    /** Literal text. Adjacent text fragments are merged by the parser. */
    data class Text(val text: String) : MarkdownInline

    /** Inline code span (already unescaped; surrounding spaces trimmed per CommonMark). */
    data class Code(val text: String) : MarkdownInline

    /** Single emphasis: \*italic\* or \_italic\_. */
    data class Emphasis(val children: List<MarkdownInline>) : MarkdownInline

    /** Strong emphasis: \*\*bold\*\* or \_\_bold\_\_. */
    data class Strong(val children: List<MarkdownInline>) : MarkdownInline

    /** GFM strikethrough: \~\~strike\~\~. */
    data class Strikethrough(val children: List<MarkdownInline>) : MarkdownInline

    /** Inline link: [text](url "optional title"). */
    data class Link(
        val children: List<MarkdownInline>,
        val url: String,
        val title: String? = null,
    ) : MarkdownInline

    /** Inline image: ![alt](url "optional title"). The renderer shows a placeholder. */
    data class Image(
        val alt: String,
        val url: String,
        val title: String? = null,
    ) : MarkdownInline

    /** A single newline inside a paragraph that carries no hard-break meaning. */
    data object SoftBreak : MarkdownInline

    /** Two trailing spaces or a trailing backslash before a newline. */
    data object HardBreak : MarkdownInline
}

/** State of a GFM task-list item. */
enum class MarkdownTaskState { TODO, DONE }

/** One item inside a [MarkdownBlock.ListBlock]. */
data class MarkdownListItem(
    /** Content blocks of the item. The first block is usually a paragraph. */
    val blocks: List<MarkdownBlock>,
    /** Non-null when the item started with `- [ ]` or `- [x]`. */
    val taskState: MarkdownTaskState? = null,
)

/**
 * Block-level nodes produced by [MarkdownParser.parse].
 */
sealed interface MarkdownBlock {
    /** ATX heading, [level] is 1..6. */
    data class Heading(val level: Int, val inlines: List<MarkdownInline>) : MarkdownBlock

    /** A paragraph. Soft/hard line breaks are represented as inline nodes. */
    data class Paragraph(val inlines: List<MarkdownInline>) : MarkdownBlock

    /** Nested unordered/ordered list, including GFM task items. */
    data class ListBlock(
        val ordered: Boolean,
        val startNumber: Int = 1,
        val items: List<MarkdownListItem>,
    ) : MarkdownBlock

    /** Block quote containing recursively parsed blocks. */
    data class BlockQuote(val blocks: List<MarkdownBlock>) : MarkdownBlock

    /** Fenced code block. [language] is the first word of the info string, if any. */
    data class CodeBlock(val language: String?, val code: String) : MarkdownBlock

    /** Horizontal rule: ---, *** or ___ (spaces allowed between markers). */
    data class ThematicBreak(val marker: Char = '-') : MarkdownBlock
}
