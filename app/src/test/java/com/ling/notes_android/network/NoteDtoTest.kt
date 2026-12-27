package com.ling.notes_android.network

import com.google.gson.Gson
import com.ling.notes_android.domain.model.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteDtoTest {
    private val gson = Gson()
    private val note = Note(
        id = "note-1",
        title = "标题：\"引号\"\n第二行",
        content = "# 正文\n\n---\n- [ ] 待办",
        createdAt = 100L,
        updatedAt = 200L,
    )

    @Test
    fun `domain note maps to dto and back without loss`() {
        val dto = note.toDto()

        assertEquals(NoteDto("note-1", note.title, note.content, 100L, 200L), dto)
        assertEquals(note, dto.toNote())
        assertEquals(note, dto.toNoteOrNull())
    }

    @Test
    fun `gson round trip preserves special characters and markdown`() {
        val json = gson.toJson(note.toDto())

        val parsed = gson.fromJson(json, NoteDto::class.java)

        assertEquals(note, parsed.toNote())
        assertTrue(json.contains("\"id\":\"note-1\""))
        assertTrue(json.contains("\"createdAt\":100"))
        assertTrue(json.contains("\"updatedAt\":200"))
    }

    @Test
    fun `backend payload with extra fields maps to a note`() {
        val json = "{\"id\":\"remote-1\",\"title\":\"远端\",\"content\":\"# 标题\\n正文\",\"createdAt\":100,\"updatedAt\":200,\"unknown\":true}"

        val dto = gson.fromJson(json, NoteDto::class.java)

        assertEquals(Note("remote-1", "远端", "# 标题\n正文", 100L, 200L), dto.toNote())
    }

    @Test
    fun `missing optional fields become empty strings and zero timestamps`() {
        val dto = gson.fromJson("{\"id\":\"remote-2\"}", NoteDto::class.java)

        assertEquals(Note("remote-2", "", "", 0L, 0L), dto.toNote())
    }

    @Test
    fun `null strings in a payload never leak into the domain model`() {
        val dto = gson.fromJson(
            "{\"id\":\"remote-3\",\"title\":null,\"content\":null,\"createdAt\":5,\"updatedAt\":6}",
            NoteDto::class.java,
        )

        val result = dto.toNoteOrNull()

        assertNotNull(result)
        assertEquals("", result?.title)
        assertEquals("", result?.content)
        assertEquals(5L, result?.createdAt)
        assertEquals(6L, result?.updatedAt)
    }

    @Test
    fun `unsafe or missing ids are rejected`() {
        val payloads = listOf(
            "{}",
            "{\"id\":null}",
            "{\"id\":\"\"}",
            "{\"id\":\"../evil\"}",
            "{\"id\":\"a/b\"}",
            "{\"id\":\"a b\"}",
            "{\"id\":\"note.md\"}",
            "{\"id\":\"中文\"}",
        )
        for (json in payloads) {
            val dto = gson.fromJson(json, NoteDto::class.java)
            assertNull("payload should be rejected: " + json, dto.toNoteOrNull())
        }
    }

    @Test
    fun `toNote throws for an unsafe payload`() {
        val error = runCatching { NoteDto(id = "../evil").toNote() }.exceptionOrNull()
        assertTrue("expected IllegalArgumentException but was " + error, error is IllegalArgumentException)
        val missing = runCatching { NoteDto().toNote() }.exceptionOrNull()
        assertTrue("expected IllegalArgumentException but was " + missing, missing is IllegalArgumentException)
    }
}
