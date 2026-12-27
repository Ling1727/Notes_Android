package com.ling.notes_android.qa

import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.util.excerpt
import com.ling.notes_android.domain.util.plainText
import com.ling.notes_android.domain.util.wordCount
import com.ling.notes_android.markdown.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * QA stress checks for the plain-text preview pipeline that feeds the home note cards
 * (`Note.excerpt()` / `Note.wordCount()` run inside composition on the main thread).
 *
 * These regressions guard the fix for the original O(n^2) regex blow-up in `NoteFormatting`
 * (unclosed `[` / `![` runs, HTML-like `<` runs, leading-underscore token runs and unclosed
 * autolinks). Budgets are generous enough for slow CI (every call measured 0-120 ms on a dev
 * machine after the fix) while still catching multi-second quadratic stalls.
 * Measured timings are printed as `QA_STRESS ...` lines for the QA report.
 */
class QaFormattingStressTest {

    private fun note(content: String): Note = Note(
        id = "qa-stress",
        title = "QA 压测",
        content = content,
        createdAt = 1L,
        updatedAt = 1L,
    )

    /** Inputs that used to trigger quadratic regex backtracking in `stripInline`. */
    private fun pathologicalCases(): Map<String, String> = linkedMapOf(
        // Original QA cases: unmatched brackets / image brackets / link prefixes / minified JSON.
        "unclosed-link-brackets-20k" to "[".repeat(20_000),
        "unclosed-image-brackets-20k" to "![".repeat(10_000),
        "link-prefixes-32k" to "[a](".repeat(8_000),
        "minified-json-68k" to "{\"items\":[".repeat(4_000) + "1,2,3]}".repeat(4_000),
        // Bracket run followed by a real-looking link: contains `](` and `)` but no match at the first `]`.
        "link-trap-20k" to "[".repeat(20_000) + "]y [a](b)",
        // Unclosed HTML-ish / comparison text.
        "html-open-40k" to "<a".repeat(20_000),
        "math-lt-75k" to "x<y".repeat(25_000),
        // Unclosed autolink runs (with and without a later `>`).
        "autolink-open-50k" to "<https://a".repeat(5_000),
        "autolink-space-gt-50k" to "<https://a".repeat(5_000) + " >",
        "autolink-unclosed-then-gt" to "<https://a".repeat(5_000) + " x>",
        // Control: a complete giant link is consumed linearly.
        "control-closed-link-20k" to "[".repeat(20_000) + "](x)",
    )

    /** Inputs that exercised the lookaround-heavy underscore emphasis and autolink regexes. */
    private fun underscoreAndAutolinkCases(): Map<String, String> = linkedMapOf(
        "underscore-tokens-60k" to " _foo".repeat(12_000),
        "underscore-snake-60k" to " _snake_case".repeat(5_000),
        "star-tokens-72k" to " *foo".repeat(12_000),
        "strong-star-tokens-50k" to " **foo".repeat(10_000),
        "strike-tokens-60k" to "~~foo ".repeat(10_000),
        "strong-underscore-tokens-60k" to "__foo ".repeat(10_000),
        "code-tokens-60k" to "`foo ".repeat(12_000),
        "mixed-markers-65k" to "[a](b) _foo **bar** <https://x > `c` ~~d~~ ".repeat(1_400),
    )

    private fun assertFastPreviews(cases: Map<String, String>, budgetMs: Long) {
        for ((name, content) in cases) {
            val plainStart = System.nanoTime()
            val plain = note(content).plainText()
            val plainMs = (System.nanoTime() - plainStart) / 1_000_000

            val excerptStart = System.nanoTime()
            val excerpt = note(content).excerpt()
            val excerptMs = (System.nanoTime() - excerptStart) / 1_000_000

            val wordsStart = System.nanoTime()
            val words = note(content).wordCount()
            val wordsMs = (System.nanoTime() - wordsStart) / 1_000_000

            println(
                "QA_STRESS note-preview $name chars=" + content.length +
                    " plainText=" + plainMs + "ms excerpt=" + excerptMs +
                    "ms wordCount=" + wordsMs + "ms excerptLen=" + excerpt.length +
                    " words=" + words
            )
            assertNotNull(plain)
            assertTrue("$name plainText took ${plainMs}ms (budget ${budgetMs}ms)", plainMs < budgetMs)
            assertTrue("$name excerpt took ${excerptMs}ms (budget ${budgetMs}ms)", excerptMs < budgetMs)
            assertTrue("$name wordCount took ${wordsMs}ms (budget ${budgetMs}ms)", wordsMs < budgetMs)
        }
    }

    @Test(timeout = 60_000)
    fun bracketAndHtmlHeavySingleLinePreviewsStayFast() {
        assertFastPreviews(pathologicalCases(), budgetMs = 2_000)
    }

    @Test(timeout = 60_000)
    fun underscoreAndAutolinkTrapPreviewsStayFast() {
        assertFastPreviews(underscoreAndAutolinkCases(), budgetMs = 2_000)
    }

    @Test(timeout = 30_000)
    fun veryLongPlainLineStaysLinear() {
        val content = "很长的普通文本，没有 Markdown 标记。".repeat(8_000)
        val start = System.nanoTime()
        val result = note(content).excerpt()
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        println("QA_STRESS plain-line chars=${content.length} excerpt=${elapsedMs}ms")
        assertEquals(110 + 1, result.length) // 110 chars + the ellipsis
        assertTrue(result.endsWith("…"))
        assertTrue("plain line excerpt took ${elapsedMs}ms", elapsedMs < 2_000)
    }

    @Test(timeout = 60_000)
    fun markdownPreviewWordCountOnPathologicalInputStaysFast() {
        // The editor preview computes its live word count via MarkdownParser.plainText() during
        // composition; it must stay fast even where Note.plainText() used to degrade.
        val cases = pathologicalCases() + underscoreAndAutolinkCases()
        for ((name, content) in cases) {
            val start = System.nanoTime()
            val words = MarkdownParser.plainText(content).count { !it.isWhitespace() }
            val elapsedMs = (System.nanoTime() - start) / 1_000_000
            println("QA_STRESS markdown-preview $name chars=" + content.length + " plainText=" + elapsedMs + "ms words=" + words)
            assertTrue("$name markdown preview took ${elapsedMs}ms", elapsedMs < 3_000)
        }
    }
}
