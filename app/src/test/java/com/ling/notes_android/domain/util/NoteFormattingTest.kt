package com.ling.notes_android.domain.util

import com.ling.notes_android.domain.model.Note
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class NoteFormattingTest {
    private lateinit var originalTimeZone: TimeZone

    @Before
    fun setUp() {
        originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    private fun note(content: String, title: String = "笔记标题"): Note =
        Note(id = "note-1", title = title, content = content, createdAt = 1L, updatedAt = 2L)

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long =
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai")).apply {
            clear()
            set(year, month - 1, day, hour, minute, second)
        }.timeInMillis

    // --- plainText --------------------------------------------------------

    @Test
    fun `plainText strips block markers and folds whitespace`() {
        val content = """
            # 标题

            > 引用 **重点**

            - [ ] 待办一
            - [x] 待办二
            - 无序项

            1. 有序项
            2. 第二项

            ---
        """.trimIndent()

        assertEquals("标题 引用 重点 待办一 待办二 无序项 有序项 第二项", note(content).plainText())
    }

    @Test
    fun `plainText strips inline markers and keeps link text and image alt`() {
        val content = "**粗体** 与 *斜体*、~~删除线~~、`行内代码`、[链接文字](https://example.com/a)、![图片说明](pic.png)"
        assertEquals("粗体 与 斜体、删除线、行内代码、链接文字、图片说明", note(content).plainText())
    }

    @Test
    fun `plainText keeps fenced code content and drops only the fence lines`() {
        val content = "说明文字\n\n```kotlin\nval answer = 42\nprintln(answer)\n```\n\n结尾"
        assertEquals("说明文字 val answer = 42 println(answer) 结尾", note(content).plainText())
    }

    @Test
    fun `plainText handles empty whitespace only and markdown only content`() {
        assertEquals("", note("").plainText())
        assertEquals("", note("   \n\n\t  ").plainText())
        assertEquals("", note("---\n\n***\n\n___").plainText())
    }

    @Test
    fun `plainText keeps escaped markers literal and protects snake_case`() {
        val content = "\\*不是斜体\\* 和 \\# 井号，变量 snake_case 与 _强调_ 还有 foo_bar_baz"
        assertEquals("*不是斜体* 和 # 井号，变量 snake_case 与 强调 还有 foo_bar_baz", note(content).plainText())
    }

    @Test
    fun `plainText strips nested blockquotes and nested list indentation`() {
        val content = "> > 深层引用\n\n  - 子项一\n    - 更深的子项\n  1. 带缩进的有序项"
        assertEquals("深层引用 子项一 更深的子项 带缩进的有序项", note(content).plainText())
    }

    @Test
    fun `plainText keeps task item text and strips html tags and autolinks`() {
        val content = "- [x] 已完成\n- [ ] 未完成\n\n<b>加粗</b> 与 <https://example.com>"
        assertEquals("已完成 未完成 加粗 与 https://example.com", note(content).plainText())
    }

    @Test
    fun `plainText folds windows and lone carriage return line endings`() {
        val content = "第一行\r\n第二行\r第三行"
        assertEquals("第一行 第二行 第三行", note(content).plainText())
    }

    // --- excerpt ----------------------------------------------------------

    @Test
    fun `excerpt returns empty for notes without text`() {
        assertEquals("", note("").excerpt())
        assertEquals("", note("---\n\n> \n").excerpt())
        assertEquals("", note("   \n\n\t").excerpt())
    }

    @Test
    fun `excerpt returns plain text unchanged when it fits`() {
        val n = note("# 标题\n\n**粗体** 正文")
        assertEquals("标题 粗体 正文", n.excerpt())
        // "标题 粗体 正文" is exactly 8 characters, so maxLength = 8 must not truncate.
        assertEquals("标题 粗体 正文", n.excerpt(maxLength = 8))
        assertEquals("标题 粗体 正文", n.excerpt(maxLength = 100))
    }

    @Test
    fun `excerpt truncates long text to the default 110 characters and appends an ellipsis`() {
        val result = note("字".repeat(150)).excerpt()
        assertEquals("字".repeat(110) + "…", result)
        assertEquals(111, result.length)
        assertTrue(result.endsWith("…"))
    }

    @Test
    fun `excerpt measures length after stripping markdown`() {
        // 110 visible characters wrapped in bold markers must not be truncated.
        assertEquals("字".repeat(110), note("**" + "字".repeat(110) + "**").excerpt())
    }

    @Test
    fun `excerpt honours a custom max length and trims a trailing space before the ellipsis`() {
        assertEquals("abcd…", note("abcdefghij").excerpt(maxLength = 4))
        assertEquals("hello…", note("hello world").excerpt(maxLength = 6))
        assertEquals("…", note("abc").excerpt(0))
        assertEquals("", note("").excerpt(0))
    }

    @Test
    fun `excerpt never splits a surrogate pair`() {
        val result = note("ab😀cd").excerpt(maxLength = 3)
        assertEquals("ab…", result)
        assertTrue(result.none { Character.isSurrogate(it) })
        // An emoji that fits fully inside the limit stays intact.
        assertEquals("ab😀", note("ab😀").excerpt(maxLength = 4))
    }

    @Test
    fun `excerpt skips a leading H1 that repeats the note title`() {
        assertEquals("正文内容", note("# 标题\n\n正文内容", title = "标题").excerpt())
        assertEquals("粗体 正文内容", note("# 标题\n\n**粗体** 正文内容", title = "标题").excerpt())
        // Inline markup inside the heading is stripped before comparing.
        assertEquals("正文内容", note("# **标题**\n\n正文内容", title = "标题").excerpt())
        // Closing hashes are allowed on ATX headings.
        assertEquals("正文内容", note("# 标题 ###\n\n正文内容", title = "标题").excerpt())
        // Blank lines before the heading do not stop it from being the leading heading.
        assertEquals("正文内容", note("\n\n# 标题\n\n正文内容", title = "标题").excerpt())
        // Line endings are normalised before the check.
        assertEquals("正文内容", note("# 标题\r\n\r\n正文内容", title = "标题").excerpt())
    }

    @Test
    fun `excerpt title heading comparison ignores case`() {
        assertEquals("Body text", note("# Welcome to Moji\n\nBody text", title = "welcome to moji").excerpt())
        assertEquals("Body text", note("# WELCOME TO MOJI\n\nBody text", title = "Welcome to Moji").excerpt())
    }

    @Test
    fun `excerpt uses the untitled fallback when comparing the leading H1`() {
        assertEquals("正文", note("# 无标题笔记\n\n正文", title = "").excerpt())
        assertEquals("正文", note("# 无标题笔记\n\n正文", title = "   ").excerpt())
        assertEquals("无标题笔记 正文", note("# 无标题笔记\n\n正文", title = "别的标题").excerpt())
    }

    @Test
    fun `excerpt keeps a leading H1 that differs from the note title`() {
        assertEquals("另一个标题 正文", note("# 另一个标题\n\n正文", title = "标题").excerpt())
        assertEquals("标题 正文", note("# 标题\n\n正文", title = "其他标题").excerpt())
    }

    @Test
    fun `excerpt only skips a heading on the first non blank line`() {
        assertEquals("前言 标题 正文", note("前言\n\n# 标题\n\n正文", title = "标题").excerpt())
        // Lower level headings and quoted headings are never skipped.
        assertEquals("标题 正文", note("## 标题\n\n正文", title = "标题").excerpt())
        assertEquals("标题 正文", note("> # 标题\n\n正文", title = "标题").excerpt())
    }

    @Test
    fun `excerpt is empty when the only content is the repeated title heading`() {
        assertEquals("", note("# 标题", title = "标题").excerpt())
        assertEquals("", note("# 标题\n\n---\n", title = "标题").excerpt())
    }

    @Test
    fun `excerpt applies truncation after skipping the repeated title heading`() {
        val long = note("# 标题\n\n" + "字".repeat(150), title = "标题")
        assertEquals("字".repeat(110) + "…", long.excerpt())
        assertEquals("字字…", long.excerpt(maxLength = 2))
    }

    @Test
    fun `plainText and wordCount are unchanged by the excerpt title skip`() {
        val n = note("# 标题\n\n正文", title = "标题")
        assertEquals("标题 正文", n.plainText())
        assertEquals(4, n.wordCount())
    }

    // --- wordCount --------------------------------------------------------

    @Test
    fun `wordCount counts non whitespace characters of the plain text`() {
        assertEquals(0, note("").wordCount())
        assertEquals(0, note("  \n\n---\n").wordCount())
        assertEquals(4, note("中文 测试").wordCount())
        assertEquals(3, note("a b c").wordCount())
        // "Hello," (6) + "世界!" (3) + "Markdown" (8) + "笔记" (2) = 19
        assertEquals(19, note("Hello, 世界!\n\n**Markdown** 笔记").wordCount())
    }

    // --- relative time ----------------------------------------------------

    @Test
    fun `formatRelativeTime shows just now for under a minute`() {
        val now = millis(2026, 3, 15, 10, 30, 0)
        assertEquals("刚刚", formatRelativeTime(now, now))
        assertEquals("刚刚", formatRelativeTime(now - 1_000L, now))
        assertEquals("刚刚", formatRelativeTime(now - 30_000L, now))
        assertEquals("刚刚", formatRelativeTime(now - 59_999L, now))
        // Small clock skew into the future is also shown as "刚刚".
        assertEquals("刚刚", formatRelativeTime(now + 10_000L, now))
    }

    @Test
    fun `formatRelativeTime shows today with hours and minutes from one minute ago`() {
        val now = millis(2026, 3, 15, 10, 30, 0)
        assertEquals("今天 10:29", formatRelativeTime(now - 60_000L, now))
        assertEquals("今天 08:05", formatRelativeTime(millis(2026, 3, 15, 8, 5, 0), now))
        assertEquals("今天 00:00", formatRelativeTime(millis(2026, 3, 15, 0, 0, 0), now))
    }

    @Test
    fun `formatRelativeTime shows yesterday across midnight`() {
        val now = millis(2026, 3, 15, 10, 0, 0)
        assertEquals("昨天 23:59", formatRelativeTime(millis(2026, 3, 14, 23, 59, 0), now))
        assertEquals("昨天 08:05", formatRelativeTime(millis(2026, 3, 14, 8, 5, 0), now))
        // 30 seconds before midnight is still "刚刚" even though it falls on the previous day.
        assertEquals(
            "刚刚",
            formatRelativeTime(millis(2026, 3, 14, 23, 59, 30), millis(2026, 3, 15, 0, 0, 0)),
        )
    }

    @Test
    fun `formatRelativeTime shows month and day for earlier dates in the same year`() {
        val now = millis(2026, 12, 27, 10, 0, 0)
        assertEquals("3月13日", formatRelativeTime(millis(2026, 3, 13, 9, 0, 0), now))
        assertEquals("1月5日", formatRelativeTime(millis(2026, 1, 5, 23, 59, 0), now))
        assertEquals("12月25日", formatRelativeTime(millis(2026, 12, 25, 0, 0, 0), now))
        // The day before yesterday is not "昨天".
        assertEquals(
            "3月13日",
            formatRelativeTime(millis(2026, 3, 13, 10, 0, 0), millis(2026, 3, 15, 10, 0, 0)),
        )
    }

    @Test
    fun `formatRelativeTime shows the full year for earlier years and yesterday across new year`() {
        assertEquals(
            "2025年12月31日",
            formatRelativeTime(millis(2025, 12, 31, 23, 0, 0), millis(2026, 1, 2, 10, 0, 0)),
        )
        assertEquals(
            "2024年2月29日",
            formatRelativeTime(millis(2024, 2, 29, 12, 0, 0), millis(2026, 3, 1, 12, 0, 0)),
        )
        // New Year's Eve is still "昨天" when viewed on New Year's Day.
        assertEquals(
            "昨天 23:40",
            formatRelativeTime(millis(2025, 12, 31, 23, 40, 0), millis(2026, 1, 1, 0, 30, 0)),
        )
    }

    @Test
    fun `formatRelativeTime uses the default timezone for day boundaries`() {
        // 2026-03-15 23:30 in Asia/Shanghai is 15:30 UTC; one minute earlier is still the same day.
        val now = millis(2026, 3, 15, 23, 30, 0)
        assertEquals("今天 23:29", formatRelativeTime(now - 60_000L, now))
        // 00:05 local is 16:05 UTC of the previous day; the local calendar day decides.
        val earlyMorning = millis(2026, 3, 16, 0, 5, 0)
        assertEquals("今天 00:02", formatRelativeTime(millis(2026, 3, 16, 0, 2, 0), earlyMorning))
        assertEquals("昨天 23:59", formatRelativeTime(millis(2026, 3, 15, 23, 59, 0), earlyMorning))
    }

    // --- full time --------------------------------------------------------

    @Test
    fun `formatFullTime renders chinese date and 24 hour time`() {
        assertEquals("2026年3月5日 09:07", formatFullTime(millis(2026, 3, 5, 9, 7, 0)))
        assertEquals("2025年12月31日 23:59", formatFullTime(millis(2025, 12, 31, 23, 59, 0)))
        assertEquals("2026年1月1日 00:00", formatFullTime(millis(2026, 1, 1, 0, 0, 0)))
        assertEquals("2026年10月30日 18:45", formatFullTime(millis(2026, 10, 30, 18, 45, 0)))
    }
}
