package com.ling.notes_android.data.note

import com.ling.notes_android.domain.model.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteFileCodecTest {
    private val sample = Note(
        id = "note_1-ok",
        title = "标题",
        content = "正文",
        createdAt = 1000L,
        updatedAt = 2000L,
    )

    private fun roundTrip(note: Note): Note =
        requireNotNull(NoteFileCodec.decode(NoteFileCodec.encode(note), expectedId = note.id)) {
            "round trip failed for note " + note.id
        }

    private fun document(
        id: String = "\"note_1-ok\"",
        title: String = "\"标题\"",
        createdAt: String = "1000",
        updatedAt: String = "2000",
        body: String = "正文",
    ): String = "---\nid: " + id + "\ntitle: " + title + "\ncreatedAt: " + createdAt +
        "\nupdatedAt: " + updatedAt + "\n---\n" + body

    // --- encoding ---------------------------------------------------------

    @Test
    fun `encode writes JSON escaped front matter followed by the raw body`() {
        val expected = "---\nid: \"note_1-ok\"\ntitle: \"标题\"\ncreatedAt: 1000\nupdatedAt: 2000\n---\n正文"
        assertEquals(expected, NoteFileCodec.encode(sample))
    }

    @Test
    fun `encode keeps the front matter on single lines even for a multi line title`() {
        val title = "标题：含 \"双引号\"、'单引号'、反斜杠 \\、换行\n第二行、制表\t、emoji 😀、--- 分隔符、# 井号、<script>"
        val note = sample.copy(title = title)
        val encoded = NoteFileCodec.encode(note)
        val headerLines = encoded.substringBefore("\n---\n").split('\n')
        // Opening delimiter plus id/title/createdAt/updatedAt: the newline in the title is escaped.
        assertEquals(5, headerLines.size)
        assertEquals(note, roundTrip(note))
    }

    @Test
    fun `encode rejects ids that are unsafe as file names`() {
        val unsafeIds = listOf("../evil", "..\\evil", "sub/evil", "a b", "", "note.md", "中文", "a\nb", "a\\b")
        for (badId in unsafeIds) {
            val error = runCatching { NoteFileCodec.encode(sample.copy(id = badId)) }.exceptionOrNull()
            assertTrue(
                "expected IllegalArgumentException for id [" + badId + "] but was " + error,
                error is IllegalArgumentException,
            )
        }
    }

    // --- round trips ------------------------------------------------------

    @Test
    fun `round trip preserves special characters in the title`() {
        val title = "标题：含 \"双引号\"、'单引号'、反斜杠 \\、换行\n第二行、制表\t、emoji 😀、--- 分隔符、# 井号"
        val note = sample.copy(title = title)
        assertEquals(note, roundTrip(note))
        assertEquals(title, roundTrip(note).title)
    }

    @Test
    fun `round trip preserves titles that look like json or markup`() {
        val titles = listOf(
            "  leading and trailing  ",
            "\"",
            "\"quoted\"",
            "back\\slash",
            "line1\nline2",
            "---",
            "title: \"fake\"",
            "<b>&amp;</b>",
            "😀👨‍👩‍👧‍👦",
            "\t",
            "## 不是标题",
        )
        for (title in titles) {
            val note = sample.copy(title = title)
            assertEquals("title [" + title + "]", note, roundTrip(note))
        }
    }

    @Test
    fun `round trip preserves markdown body including horizontal rules and code fences`() {
        val content = "# 标题\n\n> 引用\n\n---\n\n正文含 **粗体** 与 `行内代码`\n\n```kotlin\nval x = 1\n```\n\n---"
        val note = sample.copy(content = content)
        assertEquals(note, roundTrip(note))
        assertEquals(content, roundTrip(note).content)
    }

    @Test
    fun `body containing front matter delimiters is preserved`() {
        val content = "---\nid: \"hacked\"\ntitle: \"伪造\"\ncreatedAt: 1\nupdatedAt: 2\n---\n真实结尾"
        val decoded = roundTrip(sample.copy(content = content))
        assertEquals(content, decoded.content)
        // The real front matter wins over anything that looks like front matter in the body.
        assertEquals(sample.id, decoded.id)
        assertEquals(sample.title, decoded.title)
        assertEquals(1000L, decoded.createdAt)
        assertEquals(2000L, decoded.updatedAt)
    }

    @Test
    fun `body that starts with a delimiter line is preserved`() {
        val content = "---\n---\n---"
        assertEquals(content, roundTrip(sample.copy(content = content)).content)
        val startsWithDelimiter = "---\n第一行\n---\n第二行"
        assertEquals(startsWithDelimiter, roundTrip(sample.copy(content = startsWithDelimiter)).content)
    }

    @Test
    fun `empty body round trips`() {
        val note = sample.copy(content = "")
        val encoded = NoteFileCodec.encode(note)
        assertTrue(encoded.endsWith("---\n"))
        val decoded = roundTrip(note)
        assertEquals("", decoded.content)
        assertEquals(note, decoded)
    }

    @Test
    fun `empty title round trips and stays distinct from a missing title`() {
        val note = sample.copy(title = "", content = "无标题正文")
        val encoded = NoteFileCodec.encode(note)
        assertTrue(encoded.contains("title: \"\"\n"))
        val decoded = roundTrip(note)
        assertEquals("", decoded.title)
        assertEquals(note, decoded)
    }

    @Test
    fun `round trip preserves leading and trailing whitespace in the body`() {
        val content = "\n\n  缩进正文  \n\n\t制表符\t\n   \n\n结尾没有换行"
        assertEquals(content, roundTrip(sample.copy(content = content)).content)

        val trailingNewlines = "以两个换行结尾\n\n"
        assertEquals(trailingNewlines, roundTrip(sample.copy(content = trailingNewlines)).content)

        val onlyWhitespace = "  \n\t\n  "
        assertEquals(onlyWhitespace, roundTrip(sample.copy(content = onlyWhitespace)).content)
    }

    @Test
    fun `body with trailing spaces and delimiter like lines is preserved exactly`() {
        val content = "行尾空格   \n---   \n  ---  \n\t---\n---\nend"
        assertEquals(content, roundTrip(sample.copy(content = content)).content)
    }

    @Test
    fun `round trip is stable when re-encoded`() {
        val note = sample.copy(
            title = "标题 \"引号\" \\ \n ---",
            content = "正文\n---\n\n  \n---\n结尾",
        )
        val first = NoteFileCodec.encode(note)
        val second = NoteFileCodec.encode(roundTrip(note))
        assertEquals(first, second)
        assertEquals(note, roundTrip(note))
    }

    @Test
    fun `large body round trips without truncation`() {
        val content = "长".repeat(50_000) + "\n---\n" + "尾".repeat(1_000) + "\n"
        val note = sample.copy(content = content)
        val decoded = roundTrip(note)
        assertEquals(content.length, decoded.content.length)
        assertEquals(note, decoded)
    }

    // --- tolerant decoding ------------------------------------------------

    @Test
    fun `decode tolerates CRLF front matter and a UTF-8 BOM`() {
        val raw = "\uFEFF---\r\nid: \"note_1-ok\"\r\ntitle: \"旧版标题\"\r\ncreatedAt: 10\r\nupdatedAt: 20\r\n---\r\n正文第一行\r\n---\r\n尾行"
        val decoded = requireNotNull(NoteFileCodec.decode(raw, expectedId = "note_1-ok"))
        assertEquals("旧版标题", decoded.title)
        // The body keeps its original CRLF line endings; only the front matter is normalised.
        assertEquals("正文第一行\r\n---\r\n尾行", decoded.content)
        assertEquals(10L, decoded.createdAt)
        assertEquals(20L, decoded.updatedAt)
    }

    @Test
    fun `decode accepts unquoted values and colons in an unquoted title`() {
        val raw = "---\nid: note_1-ok\ntitle: 你好: 世界\ncreatedAt: 5\nupdatedAt: 6\n---\nbody"
        val decoded = requireNotNull(NoteFileCodec.decode(raw))
        assertEquals("note_1-ok", decoded.id)
        assertEquals("你好: 世界", decoded.title)
        assertEquals("body", decoded.content)
        assertEquals(5L, decoded.createdAt)
        assertEquals(6L, decoded.updatedAt)
    }

    @Test
    fun `decode ignores comments, blank lines and unknown front matter fields`() {
        val raw = "---\n# written by hand\n\nid: \"note_1-ok\"\ntitle: \"t\"\ncreatedAt: 1\nupdatedAt: 2\nextra: whatever\n---\nbody"
        assertEquals(Note("note_1-ok", "t", "body", 1L, 2L), NoteFileCodec.decode(raw))
    }

    @Test
    fun `decode accepts a closing delimiter at end of file without a trailing newline`() {
        val raw = "---\nid: \"note_1-ok\"\ntitle: \"t\"\ncreatedAt: 1\nupdatedAt: 2\n---"
        assertEquals(Note("note_1-ok", "t", "", 1L, 2L), NoteFileCodec.decode(raw))
    }

    // --- malformed input --------------------------------------------------

    @Test
    fun `decode rejects content without front matter`() {
        val documents = listOf(
            "",
            "just markdown",
            "# 标题\n\n正文",
            "---",
            "---\n",
            "----\nid: \"a\"\ntitle: \"t\"\ncreatedAt: 1\nupdatedAt: 2\n---\nbody",
        )
        for (raw in documents) {
            assertNull("should reject: " + raw, NoteFileCodec.decode(raw))
        }
    }

    @Test
    fun `decode rejects unterminated front matter`() {
        assertNull(NoteFileCodec.decode("---\nid: \"note_1-ok\"\ntitle: \"t\"\ncreatedAt: 1\nupdatedAt: 2\n"))
    }

    @Test
    fun `decode rejects missing or malformed fields`() {
        val documents = listOf(
            // title missing
            "---\nid: \"note_1-ok\"\ncreatedAt: 1\nupdatedAt: 2\n---\nbody",
            // id missing
            "---\ntitle: \"t\"\ncreatedAt: 1\nupdatedAt: 2\n---\nbody",
            // createdAt missing
            "---\nid: \"note_1-ok\"\ntitle: \"t\"\nupdatedAt: 2\n---\nbody",
            // updatedAt missing
            "---\nid: \"note_1-ok\"\ntitle: \"t\"\ncreatedAt: 1\n---\nbody",
            // non-numeric timestamps
            "---\nid: \"note_1-ok\"\ntitle: \"t\"\ncreatedAt: abc\nupdatedAt: 2\n---\nbody",
            "---\nid: \"note_1-ok\"\ntitle: \"t\"\ncreatedAt: 1\nupdatedAt: 2.5\n---\nbody",
            // broken JSON string literal for the title
            "---\nid: \"note_1-ok\"\ntitle: \"unterminated\ncreatedAt: 1\nupdatedAt: 2\n---\nbody",
            "---\nid: \"note_1-ok\"\ntitle: \"a\" \"b\"\ncreatedAt: 1\nupdatedAt: 2\n---\nbody",
            // completely empty front matter
            "---\n---\nbody",
        )
        for (raw in documents) {
            assertNull("should reject: " + raw, NoteFileCodec.decode(raw))
        }
    }

    @Test
    fun `decode rejects ids that are unsafe or malformed`() {
        val unsafeIds = listOf(
            "\"../evil\"",
            "\"..\\\\evil\"",
            "\"a/b\"",
            "\"a b\"",
            "\"\"",
            "\"note.md\"",
            "\"中文\"",
            "\"a\\nb\"",
            "..\\\\evil",
            "a/b",
            "a b",
        )
        for (rawId in unsafeIds) {
            val raw = document(id = rawId)
            assertNull("should reject id " + rawId, NoteFileCodec.decode(raw))
        }
    }

    @Test
    fun `decode enforces the expected id when one is provided`() {
        val encoded = NoteFileCodec.encode(sample)
        assertEquals(sample, NoteFileCodec.decode(encoded, expectedId = sample.id))
        assertNull(NoteFileCodec.decode(encoded, expectedId = "another-id"))
        assertNull(NoteFileCodec.decode(encoded, expectedId = ""))
        // Without an expectation the id stored in the front matter is used.
        assertEquals(sample, NoteFileCodec.decode(encoded))
    }

    @Test
    fun `isValidId accepts only the documented ascii charset`() {
        val valid = listOf(
            "a", "A", "0", "-", "_", "welcome-to-moji", "note_1", "ABC-xyz_09",
            "550e8400-e29b-41d4-a716-446655440000",
        )
        for (id in valid) {
            assertTrue("should accept [" + id + "]", NoteFileCodec.isValidId(id))
        }
        val invalid = listOf(
            "", " ", "a b", "a/b", "a\\b", "../x", "a.md", "a:b", "中文",
            "a\n", "a\tb", "a\nb", "id#1", "id?x=1", "id%20", "a\u0000b", "a.b",
        )
        for (id in invalid) {
            assertFalse("should reject [" + id + "]", NoteFileCodec.isValidId(id))
        }
    }

    @Test
    fun `decoding never returns a note for random garbage`() {
        val garbage = listOf(
            "\u0000\u0001\u0002",
            "---\r\n---\r\n",
            "---\n:\n---\nbody",
            "---\nid\n---\nbody",
            "---\nid: \"note_1-ok\"\n",
        )
        for (raw in garbage) {
            assertNull(NoteFileCodec.decode(raw))
        }
        assertNotNull(NoteFileCodec.decode(document()))
    }
}
