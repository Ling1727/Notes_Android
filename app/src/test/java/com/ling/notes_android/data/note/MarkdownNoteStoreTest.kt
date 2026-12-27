package com.ling.notes_android.data.note

import com.ling.notes_android.domain.model.Note
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class MarkdownNoteStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var notesDir: File
    private lateinit var store: MarkdownNoteStore

    @Before
    fun setUp() {
        notesDir = File(tempFolder.root, "notes")
        store = MarkdownNoteStore(notesDir, dispatcher)
    }

    private fun note(
        id: String = "note-1",
        title: String = "标题",
        content: String = "正文",
        createdAt: Long = 100L,
        updatedAt: Long = 200L,
    ): Note = Note(id = id, title = title, content = content, createdAt = createdAt, updatedAt = updatedAt)

    @Test
    fun `write creates the notes directory and a self contained md file`() = runTest {
        val note = note(content = "# 标题\n\n---\n正文")
        store.write(note)

        val file = File(notesDir, "note-1.md")
        assertTrue(file.isFile)
        assertEquals(NoteFileCodec.encode(note), file.readText(Charsets.UTF_8))
        assertEquals(note, store.read("note-1"))
        assertEquals(listOf(note), store.readAll())
    }

    @Test
    fun `read returns the exact note written including raw body and special title`() = runTest {
        val tricky = note(
            id = "tricky_1",
            title = "标题：\"引号\" 与 \\ 反斜杠\n第二行、---、# 井号",
            content = "第一行\n---\nid: \"fake\"\n---\n\n  缩进  \n---\n结尾\n",
            createdAt = 11L,
            updatedAt = 22L,
        )
        store.write(tricky)

        assertEquals(tricky, store.read("tricky_1"))
        // The body's fake front matter is still physically present in the .md file.
        assertTrue(File(notesDir, "tricky_1.md").readText(Charsets.UTF_8).contains("\nid: \"fake\"\n"))
        assertEquals(tricky, store.readAll().single())
    }

    @Test
    fun `write overwrites an existing note without leaving temp files or duplicates`() = runTest {
        store.write(note(content = "v1"))
        val replacement = note(title = "新标题", content = "v2", createdAt = 100L, updatedAt = 300L)
        store.write(replacement)

        assertEquals(replacement, store.read("note-1"))
        assertEquals(listOf(replacement), store.readAll())
        val files = notesDir.listFiles().orEmpty().map { it.name }.sorted()
        // Exactly one .md file and no leftover .tmp sibling after the atomic rename.
        assertEquals(listOf("note-1.md"), files)
    }

    @Test
    fun `read returns null for missing notes and invalid ids`() = runTest {
        store.write(note())
        assertNull(store.read("missing"))
        assertNull(store.read(""))
        assertNull(store.read("../note-1"))
        assertNull(store.read("note-1.md"))
        assertNull(store.read("bad id"))
        assertNull(store.read("..\\note-1"))
    }

    @Test
    fun `readAll returns empty when the notes directory does not exist yet`() = runTest {
        assertFalse(notesDir.exists())
        assertTrue(store.readAll().isEmpty())
        assertNull(store.read("note-1"))
    }

    @Test
    fun `readAll skips corrupt and unrelated files instead of failing`() = runTest {
        val good = note(id = "good-1", content = "正常正文")
        store.write(good)
        notesDir.resolve("broken.md").writeText("this is not a note")
        notesDir.resolve("empty.md").writeText("")
        notesDir.resolve("no-title.md").writeText("---\nid: \"no-title\"\ncreatedAt: 1\nupdatedAt: 2\n---\nbody")
        notesDir.resolve("bad-id.md").writeText("---\nid: \"../evil\"\ntitle: \"t\"\ncreatedAt: 1\nupdatedAt: 2\n---\nbody")
        notesDir.resolve("mismatch.md").writeText("---\nid: \"other-id\"\ntitle: \"t\"\ncreatedAt: 1\nupdatedAt: 2\n---\nbody")
        notesDir.resolve("garbage.md").writeBytes(byteArrayOf(0, 1, 2, 0xFF.toByte(), 0xFE.toByte()))
        notesDir.resolve("notes.txt").writeText("unrelated")
        notesDir.resolve("bad name.md").writeText("unrelated")
        File(notesDir, "folder.md").mkdirs()

        assertEquals(listOf(good), store.readAll())
        assertNull(store.read("broken"))
        assertNull(store.read("empty"))
        assertNull(store.read("no-title"))
        assertNull(store.read("mismatch"))
        assertNull(store.read("garbage"))
        assertEquals(good, store.read("good-1"))
    }

    @Test
    fun `readAll returns good notes even when a corrupt file sits between them`() = runTest {
        val first = note(id = "a", content = "first")
        val third = note(id = "c", content = "third")
        store.write(first)
        store.write(third)
        notesDir.resolve("b.md").writeText("---\nnot valid at all")

        assertEquals(setOf("a", "c"), store.readAll().map { it.id }.toSet())
    }

    @Test
    fun `readAll ignores leftover temp files`() = runTest {
        val note = note()
        store.write(note)
        notesDir.resolve("note-2.md.tmp").writeText("partial write")
        notesDir.resolve("note-1.md.tmp").writeText("partial write")

        assertEquals(listOf(note), store.readAll())
    }

    @Test
    fun `delete removes the file and safely ignores missing notes and invalid ids`() = runTest {
        val sentinel = File(tempFolder.root, "a.md").apply { writeText("sentinel") }
        val a = note(id = "a")
        val b = note(id = "b")
        store.write(a)
        store.write(b)

        store.delete("a")
        assertNull(store.read("a"))
        assertFalse(File(notesDir, "a.md").exists())
        assertEquals(listOf(b), store.readAll())

        // Missing ids and unsafe ids are ignored and never touch paths outside the notes dir.
        store.delete("a")
        store.delete("missing")
        store.delete("")
        store.delete("../a")
        store.delete("bad id")
        assertEquals(listOf(b), store.readAll())
        assertTrue(sentinel.exists())
        assertEquals("sentinel", sentinel.readText())

        store.delete("b")
        assertTrue(store.readAll().isEmpty())
    }

    @Test
    fun `write rejects unsafe ids and never touches files outside the notes directory`() = runTest {
        val sentinel = File(tempFolder.root, "evil.md").apply { writeText("sentinel") }
        val unsafeIds = listOf("../evil", "..\\evil", "sub/evil", "evil.md", "bad id", "", "中文", "a\\b")

        for (badId in unsafeIds) {
            val error = runCatching { store.write(note(id = badId)) }.exceptionOrNull()
            assertTrue(
                "expected IllegalArgumentException for id [" + badId + "] but was " + error,
                error is IllegalArgumentException,
            )
        }

        assertEquals("sentinel", sentinel.readText())
        assertTrue(notesDir.listFiles().orEmpty().none { it.name.endsWith(".md") })
        assertNull(store.read("../evil"))
        assertNull(store.read("evil"))
        assertEquals(1, tempFolder.root.listFiles().orEmpty().count { it.isFile && it.name == "evil.md" })
    }

    @Test
    fun `two store instances over the same directory see the same notes`() = runTest {
        store.write(note(id = "a", content = "alpha"))
        store.write(note(id = "b", content = "beta"))
        val second = MarkdownNoteStore(notesDir, dispatcher)

        assertEquals(setOf("a", "b"), second.readAll().map { it.id }.toSet())

        second.write(note(id = "c", content = "gamma"))
        assertEquals(setOf("a", "b", "c"), store.readAll().map { it.id }.toSet())
        assertEquals(setOf("a", "b", "c"), store.readAll().map { it.id }.toSet())
    }

    @Test
    fun `a corrupt file is repaired by writing a valid note with the same id`() = runTest {
        store.write(note(id = "x", content = "good"))
        notesDir.resolve("x.md").writeText("corrupted!!!")
        assertNull(store.read("x"))

        val replacement = note(id = "x", title = "新标题", content = "新正文", updatedAt = 999L)
        store.write(replacement)

        assertEquals(replacement, store.read("x"))
        assertEquals(listOf(replacement), store.readAll())
    }

    @Test
    fun `readAll reflects external file deletions`() = runTest {
        val a = note(id = "a")
        val b = note(id = "b")
        store.write(a)
        store.write(b)
        assertEquals(2, store.readAll().size)

        assertTrue(File(notesDir, "a.md").delete())

        assertEquals(listOf(b), store.readAll())
    }
}
