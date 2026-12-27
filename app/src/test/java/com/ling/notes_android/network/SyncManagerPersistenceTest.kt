package com.ling.notes_android.network

import com.ling.notes_android.data.note.MarkdownNoteStore
import com.ling.notes_android.data.repository.NoteRepositoryImpl
import com.ling.notes_android.data.store.InMemoryKeyValueStore
import com.ling.notes_android.data.store.StorageKeys
import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.model.SyncResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Integration of SyncManager with the real file-backed NoteRepository: downloaded notes must end
 * up as .md files on disk and survive a simulated restart. Network is a fake SyncApi.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SyncManagerPersistenceTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `downloads are written as md files and uploads come from local storage`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val notesDir = File(tempFolder.root, "notes")
        val kv = InMemoryKeyValueStore().apply { putBoolean(StorageKeys.NOTES_SEEDED, true) }
        val store = MarkdownNoteStore(notesDir, dispatcher)
        val repo = NoteRepositoryImpl(
            store = store,
            keyValueStore = kv,
            ioDispatcher = dispatcher,
            clock = { 1_000L },
        )

        val local = Note("local-1", "本地笔记", "# 本地\n\n---\n正文", 100L, 100L)
        repo.save(local)
        val remote = Note("remote-1", "远端笔记", "# 远端\n\n- [ ] 待办", 500L, 500L)
        val api = FakeSyncApi(listOf(remote.toDto()))
        val manager = SyncManager(api, repo, configured = true, clock = { 9_000L }, ioDispatcher = dispatcher)

        val result = manager.syncNow()

        assertTrue("expected Success but was " + result, result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(1, success.uploaded)
        assertEquals(1, success.downloaded)
        assertEquals(9_000L, success.syncedAt)

        // The local note was read from disk and uploaded with its full raw body.
        assertEquals(listOf("local-1"), api.putCalls.map { it.first })
        assertEquals(local.toDto(), api.putCalls.single().second)

        // The remote note was persisted as a real .md file and published to the StateFlow;
        // the uploaded local note is still present locally as well.
        assertEquals(listOf("remote-1", "local-1"), repo.notes.value.map { it.id })
        assertEquals(remote, repo.notes.value.first())
        assertEquals(remote, store.read("remote-1"))
        assertEquals(local, store.read("local-1"))
        assertTrue(File(notesDir, "remote-1.md").isFile)
        assertTrue(File(notesDir, "local-1.md").isFile)

        // A fresh repository over the same directory (simulated app restart) sees both notes.
        val restarted = NoteRepositoryImpl(
            store = MarkdownNoteStore(notesDir, dispatcher),
            keyValueStore = kv,
            ioDispatcher = dispatcher,
            clock = { 2_000L },
        )
        restarted.refresh()
        assertEquals(listOf("remote-1", "local-1"), restarted.notes.value.map { it.id })
        assertEquals(remote, restarted.getById("remote-1"))
        assertEquals(local, restarted.getById("local-1"))
    }

    @Test
    fun `a remote note with an unsafe id never reaches the notes directory`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val notesDir = File(tempFolder.root, "notes")
        val kv = InMemoryKeyValueStore().apply { putBoolean(StorageKeys.NOTES_SEEDED, true) }
        val store = MarkdownNoteStore(notesDir, dispatcher)
        val repo = NoteRepositoryImpl(store = store, keyValueStore = kv, ioDispatcher = dispatcher, clock = { 1_000L })
        val safe = Note("safe-1", "安全", "正文", 10L, 10L)
        val api = FakeSyncApi(
            listOf(
                NoteDto(id = "../escape", title = "恶意", content = "x", createdAt = 1L, updatedAt = 99L),
                NoteDto(id = "safe-1", title = "安全", content = "正文", createdAt = 10L, updatedAt = 10L),
            ),
        )
        val manager = SyncManager(api, repo, configured = true, clock = { 9_000L }, ioDispatcher = dispatcher)

        val result = manager.syncNow()

        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(0, success.uploaded)
        assertEquals(1, success.downloaded)
        assertEquals(listOf(safe), repo.notes.value)
        assertTrue(notesDir.listFiles().orEmpty().none { it.name.contains("escape") })
        assertTrue(File(tempFolder.root, "escape.md").let { !it.exists() })
    }
}
