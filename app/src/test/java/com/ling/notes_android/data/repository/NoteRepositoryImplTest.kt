package com.ling.notes_android.data.repository

import com.ling.notes_android.data.note.MarkdownNoteStore
import com.ling.notes_android.data.seed.SeedNotes
import com.ling.notes_android.data.store.InMemoryKeyValueStore
import com.ling.notes_android.data.store.StorageKeys
import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.util.excerpt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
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
class NoteRepositoryImplTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var notesDir: File
    private lateinit var store: MarkdownNoteStore
    private lateinit var kv: InMemoryKeyValueStore
    private var now: Long = 1_700_000_000_000L

    @Before
    fun setUp() {
        notesDir = File(tempFolder.root, "notes")
        store = MarkdownNoteStore(notesDir, dispatcher)
        kv = InMemoryKeyValueStore()
    }

    private fun newRepository(clock: () -> Long = { now }): NoteRepositoryImpl =
        NoteRepositoryImpl(store = store, keyValueStore = kv, ioDispatcher = dispatcher, clock = clock)

    private fun markSeeded() {
        kv.putBoolean(StorageKeys.NOTES_SEEDED, true)
    }

    private fun note(
        id: String,
        updatedAt: Long,
        createdAt: Long = updatedAt,
        content: String = "content of " + id,
        title: String = "Title " + id,
    ): Note = Note(id = id, title = title, content = content, createdAt = createdAt, updatedAt = updatedAt)

    // --- seeding ----------------------------------------------------------

    @Test
    fun `notes is empty until refresh is called`() = runTest {
        val repo = newRepository()
        assertTrue(repo.notes.value.isEmpty())
        assertTrue(kv.snapshot().isEmpty())
        assertFalse(notesDir.exists())

        repo.refresh()

        assertEquals(2, repo.notes.value.size)
    }

    @Test
    fun `first refresh seeds two sample notes and persists the seeded marker`() = runTest {
        val repo = newRepository()
        repo.refresh()
        val notes = repo.notes.value

        assertEquals(listOf(SeedNotes.WELCOME_ID, SeedNotes.CHEATSHEET_ID), notes.map { it.id })
        assertEquals("欢迎来到墨记", notes[0].title)
        assertEquals("Markdown 速查", notes[1].title)
        assertEquals(now, notes[0].updatedAt)
        assertTrue(notes[1].updatedAt < notes[0].updatedAt)

        assertTrue(kv.getBoolean(StorageKeys.NOTES_SEEDED, false))
        assertEquals("notes_seeded", StorageKeys.NOTES_SEEDED)
        assertEquals(true, kv.snapshot()[StorageKeys.NOTES_SEEDED])

        assertTrue(File(notesDir, SeedNotes.WELCOME_ID + ".md").isFile)
        assertTrue(File(notesDir, SeedNotes.CHEATSHEET_ID + ".md").isFile)
        assertEquals(2, notesDir.listFiles().orEmpty().count { it.name.endsWith(".md") })
        for (note in notes) {
            assertEquals(note, store.read(note.id))
        }
    }

    @Test
    fun `sample notes keep their markdown showcase elements without duplicating the title`() = runTest {
        val repo = newRepository()
        repo.refresh()
        val welcome = requireNotNull(repo.getById(SeedNotes.WELCOME_ID))
        val cheatsheet = requireNotNull(repo.getById(SeedNotes.CHEATSHEET_ID))

        // Welcome note: quote, bold, checklist, guidance for + and the top-right menu, horizontal rule.
        assertFalse(welcome.content.startsWith("# "))
        assertFalse(welcome.content.contains("# 欢迎来到墨记"))
        assertTrue(welcome.content.contains("> 把想法写下来"))
        assertTrue(welcome.content.contains("**墨记**"))
        assertTrue(welcome.content.contains("## 三步开始"))
        assertTrue(welcome.content.contains("## 小提示"))
        assertTrue(welcome.content.contains("- [ ]"))
        assertTrue(welcome.content.contains("**+**"))
        assertTrue(welcome.content.contains("右上角"))
        assertTrue(welcome.content.contains("---"))

        // Cheatsheet: H2 headings, inline styles, lists, tasks, quote, code fence, link, rule.
        assertFalse(cheatsheet.content.startsWith("# "))
        assertFalse(cheatsheet.content.contains("# Markdown 速查"))
        val markers = listOf(
            "## 标题与强调", "## 列表", "## 引用", "## 代码块", "## 链接与分隔线",
            "**粗体**", "*斜体*", "~~删除线~~", "`行内代码`",
            "`#` 到 `######`",
            "- 苹果", "  - 小香蕉（嵌套一层）", "1. 先写下想法",
            "- [x] 安装墨记", "- [ ] 写下第一篇笔记",
            "> 好的笔记",
            "```kotlin", "fun greet(name: String): String",
            "https://www.markdownguide.org/", "---",
        )
        for (marker in markers) {
            assertTrue("cheatsheet should contain [" + marker + "]", cheatsheet.content.contains(marker))
        }

        // Cards do not repeat the title: there is no leading H1, so excerpts start with the body.
        assertFalse(welcome.excerpt().startsWith("欢迎来到墨记"))
        assertTrue(welcome.excerpt().startsWith("把想法写下来"))
        assertFalse(cheatsheet.excerpt().startsWith("Markdown 速查"))
        assertTrue(cheatsheet.excerpt().startsWith("这份速查覆盖"))
    }

    @Test
    fun `seeding happens once across refreshes and repository instances`() = runTest {
        val first = newRepository()
        first.refresh()
        first.refresh()
        assertEquals(2, first.notes.value.size)

        val second = newRepository()
        second.refresh()
        assertEquals(listOf(SeedNotes.WELCOME_ID, SeedNotes.CHEATSHEET_ID), second.notes.value.map { it.id })
        assertEquals(2, second.notes.value.size)
        assertEquals(2, notesDir.listFiles().orEmpty().count { it.name.endsWith(".md") })
    }

    @Test
    fun `deleting every note never resurrects the samples`() = runTest {
        val repo = newRepository()
        repo.refresh()
        val seedIds = repo.notes.value.map { it.id }
        assertEquals(2, seedIds.size)
        for (id in seedIds) repo.delete(id)
        assertTrue(repo.notes.value.isEmpty())

        repo.refresh()
        assertTrue(repo.notes.value.isEmpty())

        val restarted = newRepository()
        restarted.refresh()
        assertTrue(restarted.notes.value.isEmpty())
        assertTrue(kv.getBoolean(StorageKeys.NOTES_SEEDED, false))
        assertTrue(notesDir.listFiles().orEmpty().none { it.name.endsWith(".md") })
    }

    @Test
    fun `existing notes on disk prevent seeding and mark seeding as done`() = runTest {
        val existing = note(
            id = "user-1",
            updatedAt = 500L,
            title = "我自己的笔记",
            content = "# 我自己的笔记\n\n正文",
        )
        store.write(existing)

        val repo = newRepository()
        repo.refresh()

        assertEquals(listOf(existing), repo.notes.value)
        assertTrue(kv.getBoolean(StorageKeys.NOTES_SEEDED, false))
        assertTrue(notesDir.listFiles().orEmpty().none { it.name == SeedNotes.WELCOME_ID + ".md" })

        // Once the user deletes their own note, seeding still does not kick in.
        repo.delete("user-1")
        repo.refresh()
        assertTrue(repo.notes.value.isEmpty())
    }

    @Test
    fun `sample timestamps come from the injected clock and stay stable after seeding`() = runTest {
        var fakeNow = 5_000_000L
        val repo = newRepository { fakeNow }
        repo.refresh()
        val seeded = repo.notes.value

        assertEquals(5_000_000L, seeded.first().updatedAt)
        assertEquals(5_000_000L, seeded.first().createdAt)
        assertEquals(5_000_000L - 5 * 60 * 1000L, seeded[1].updatedAt)

        fakeNow = 9_999_999L
        repo.refresh()
        assertEquals(seeded, repo.notes.value)
    }

    // --- sorting ----------------------------------------------------------

    @Test
    fun `notes are sorted by updatedAt then createdAt then id regardless of disk order`() = runTest {
        markSeeded()
        val a = note("a", updatedAt = 300L, createdAt = 10L)
        val b = note("b", updatedAt = 500L, createdAt = 60L)
        val c = note("c", updatedAt = 500L, createdAt = 50L)
        val d = note("d", updatedAt = 500L, createdAt = 50L)
        val e = note("e", updatedAt = 400L, createdAt = 30L)
        val f = note("f", updatedAt = 100L, createdAt = 999L)
        // Scramble the write order: refresh must sort by timestamps, not by disk order.
        listOf(e, a, f, c, b, d).forEach { store.write(it) }

        val repo = newRepository()
        repo.refresh()

        // updatedAt desc: b/c/d (500) before e (400), a (300), f (100).
        // createdAt desc inside the tie: b (60) first, then c/d (50); id asc resolves c before d.
        assertEquals(listOf("b", "c", "d", "e", "a", "f"), repo.notes.value.map { it.id })
        assertEquals(listOf(b, c, d, e, a, f), repo.notes.value)
    }

    // --- save -------------------------------------------------------------

    @Test
    fun `save inserts updates and publishes the sorted list`() = runTest {
        markSeeded()
        val repo = newRepository()
        repo.refresh()
        assertTrue(repo.notes.value.isEmpty())

        val first = note("first", updatedAt = 100L, title = "第一篇", content = "第一篇正文")
        val saved = repo.save(first)
        assertEquals(first, saved)
        assertEquals(listOf(first), repo.notes.value)
        assertEquals(first, store.read("first"))
        assertEquals(first, repo.getById("first"))

        val second = note("second", updatedAt = 200L)
        repo.save(second)
        assertEquals(listOf("second", "first"), repo.notes.value.map { it.id })

        val updated = first.copy(title = "改过的标题", content = "改过的正文\n---\n保留", updatedAt = 300L)
        val returned = repo.save(updated)
        assertEquals(updated, returned)
        assertEquals(listOf("first", "second"), repo.notes.value.map { it.id })
        assertEquals(updated, repo.notes.value.first())
        assertEquals(updated, store.read("first"))
        assertEquals(updated, repo.getById("first"))
        assertEquals(2, repo.notes.value.size)
        assertEquals(2, notesDir.listFiles().orEmpty().count { it.name.endsWith(".md") })
    }

    @Test
    fun `save round trips special titles and bodies across a repository restart`() = runTest {
        markSeeded()
        val repo = newRepository()
        repo.refresh()
        val tricky = note(
            id = "tricky-1",
            updatedAt = 1234L,
            createdAt = 1000L,
            title = "标题 \"带引号\"：与\\反斜杠\n和换行",
            content = "---\nid: \"fake\"\n---\n正文\n\n  保留缩进  \n",
        )
        repo.save(tricky)

        val restarted = newRepository()
        restarted.refresh()

        assertEquals(listOf(tricky), restarted.notes.value)
        assertEquals(tricky, restarted.getById("tricky-1"))
        assertEquals(tricky, store.read("tricky-1"))

        val raw = File(notesDir, "tricky-1.md").readText(Charsets.UTF_8)
        assertTrue(raw.startsWith("---\nid: \"tricky-1\"\n"))
        assertTrue(raw.endsWith(tricky.content))
    }

    @Test
    fun `save rejects unsafe ids without touching state or files`() = runTest {
        markSeeded()
        val repo = newRepository()
        repo.refresh()
        val sentinel = File(tempFolder.root, "escape.md").apply { writeText("sentinel") }
        val unsafeIds = listOf("../escape", "..\\escape", "a/b", "a b", "", "note.md", "中文", "a\nb")

        for (badId in unsafeIds) {
            val error = runCatching { repo.save(note(badId, updatedAt = 10L)) }.exceptionOrNull()
            assertTrue(
                "expected IllegalArgumentException for id [" + badId + "] but was " + error,
                error is IllegalArgumentException,
            )
        }

        assertTrue(repo.notes.value.isEmpty())
        assertEquals("sentinel", sentinel.readText())
        assertTrue(notesDir.listFiles().orEmpty().none { it.name.endsWith(".md") })
    }

    // --- delete / getById / refresh --------------------------------------

    @Test
    fun `delete removes a note from disk and state and ignores unknown ids`() = runTest {
        markSeeded()
        val repo = newRepository()
        repo.refresh()
        val a = note("a", updatedAt = 100L)
        val b = note("b", updatedAt = 200L)
        repo.save(a)
        repo.save(b)

        repo.delete("a")
        assertEquals(listOf(b), repo.notes.value)
        assertNull(store.read("a"))
        assertNull(repo.getById("a"))
        assertFalse(File(notesDir, "a.md").exists())

        // Deleting again, missing ids and unsafe ids are all safe no-ops.
        repo.delete("a")
        repo.delete("missing")
        repo.delete("")
        repo.delete("../a")
        repo.delete("bad id")
        assertEquals(listOf(b), repo.notes.value)
        assertEquals(b, store.read("b"))

        val restarted = newRepository()
        restarted.refresh()
        assertEquals(listOf(b), restarted.notes.value)
    }

    @Test
    fun `getById reads complete content from storage even before refresh`() = runTest {
        val onDisk = note(
            id = "disk-1",
            updatedAt = 777L,
            content = "完整正文\n".repeat(100) + "---\n结尾",
        )
        store.write(onDisk)
        val repo = newRepository()
        assertTrue(repo.notes.value.isEmpty())

        val loaded = repo.getById("disk-1")
        assertEquals(onDisk, loaded)
        assertEquals(onDisk.content, loaded?.content)
        assertNull(repo.getById("missing"))
        assertNull(repo.getById("../disk-1"))
        assertNull(repo.getById(""))
        assertNull(repo.getById("disk-1.md"))
    }

    @Test
    fun `concurrent saves are serialized and lose no notes`() = runTest {
        markSeeded()
        val standard = StandardTestDispatcher(testScheduler)
        val concurrentStore = MarkdownNoteStore(notesDir, standard)
        val repo = NoteRepositoryImpl(store = concurrentStore, keyValueStore = kv, ioDispatcher = standard, clock = { now })
        repo.refresh()

        val jobs = (1..10).map { index ->
            async { repo.save(note("concurrent-" + index, updatedAt = index.toLong(), content = "正文 " + index)) }
        }
        val saved = jobs.awaitAll()
        advanceUntilIdle()

        assertEquals(10, saved.size)
        assertEquals((1..10).map { "concurrent-" + it }.toSet(), repo.notes.value.map { it.id }.toSet())
        assertEquals(10, repo.notes.value.size)
        // Newest first, and every note is on disk with its full body.
        assertEquals((1..10).reversed().map { "concurrent-" + it }, repo.notes.value.map { it.id })
        val onDisk = concurrentStore.readAll()
        assertEquals(10, onDisk.size)
        assertEquals((1..10).map { "concurrent-" + it }.toSet(), onDisk.map { it.id }.toSet())
        for (note in repo.notes.value) {
            assertEquals(note, concurrentStore.read(note.id))
        }
    }

    @Test
    fun `refresh picks up notes written directly to disk and drops deleted ones`() = runTest {
        markSeeded()
        val repo = newRepository()
        repo.refresh()
        assertTrue(repo.notes.value.isEmpty())

        val external = note("external-1", updatedAt = 900L, title = "外部写入", content = "# 外部\n\n直接写盘")
        store.write(external)

        repo.refresh()
        assertEquals(listOf(external), repo.notes.value)

        store.delete("external-1")
        repo.refresh()
        assertTrue(repo.notes.value.isEmpty())
    }
}
