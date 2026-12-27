package com.ling.notes_android.network

import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.model.SyncResult
import com.ling.notes_android.domain.repository.NoteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SyncManagerTest {
    private val dispatcher = UnconfinedTestDispatcher()

    private fun manager(
        api: SyncApi,
        repo: NoteRepository,
        configured: Boolean = true,
        now: Long = 5_000L,
        ioDispatcher: CoroutineDispatcher = dispatcher,
    ): SyncManager = SyncManager(
        api = api,
        noteRepository = repo,
        configured = configured,
        clock = { now },
        ioDispatcher = ioDispatcher,
    )

    private fun note(
        id: String,
        updatedAt: Long,
        title: String = "Title " + id,
        content: String = "content-" + id,
        createdAt: Long = updatedAt,
    ): Note = Note(id = id, title = title, content = content, createdAt = createdAt, updatedAt = updatedAt)

    private fun failureOf(result: SyncResult): SyncResult.Failure {
        assertTrue("expected Failure but was " + result, result is SyncResult.Failure)
        return result as SyncResult.Failure
    }

    // --- not configured ---------------------------------------------------

    @Test
    fun `not configured returns NotConfigured without touching network or repository`() = runTest {
        val api = FakeSyncApi(listOf(note("remote-1", 10L).toDto())).apply {
            getNotesError = IOException("must not be called")
        }
        val repo = FakeNoteRepository(listOf(note("local-1", 20L)))
        val sync = manager(api, repo, configured = false)

        val result = sync.syncNow()

        assertSame(SyncResult.NotConfigured, result)
        assertEquals(0, api.getCount)
        assertTrue(api.putCalls.isEmpty())
        assertTrue(api.deleteCalls.isEmpty())
        assertEquals(0, repo.refreshCount)
        assertTrue(repo.savedNotes.isEmpty())
        assertEquals(listOf("local-1"), repo.notes.value.map { it.id })
    }

    // --- successful merges ------------------------------------------------

    @Test
    fun `configured sync merges both directions by newest updatedAt and reports counts`() = runTest {
        val localOnly = note("local-only", updatedAt = 100L, content = "local only body")
        val localNewer = note("shared-local-newer", updatedAt = 300L, title = "Local title", content = "local new")
        val localOlder = note("shared-remote-newer", updatedAt = 350L, title = "Old title", content = "old local")
        val same = note("same-1", updatedAt = 250L, title = "Same", content = "same body")
        val remoteOldCopy = note("shared-local-newer", updatedAt = 200L, title = "Remote title", content = "remote old")
        val remoteOnly = note("remote-only", updatedAt = 150L, title = "Remote only", content = "remote body")
        val remoteNewer = note("shared-remote-newer", updatedAt = 400L, title = "New title", content = "new remote")
        val sameRemote = note("same-1", updatedAt = 250L, title = "Same", content = "same body")

        val api = FakeSyncApi(listOf(remoteOldCopy.toDto(), remoteOnly.toDto(), remoteNewer.toDto(), sameRemote.toDto()))
        val repo = FakeNoteRepository(listOf(localOnly, localNewer, localOlder, same))

        val result = manager(api, repo, now = 9_000L).syncNow()

        assertTrue("expected Success but was " + result, result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(2, success.uploaded)
        assertEquals(2, success.downloaded)
        assertEquals(9_000L, success.syncedAt)
        assertEquals(1, repo.refreshCount)
        assertEquals(1, api.getCount)
        assertTrue(api.deleteCalls.isEmpty())

        // Uploads: local-only, plus shared-local-newer because the local copy is newer.
        // Local notes are visited in updatedAt-descending order.
        assertEquals(listOf("shared-local-newer", "local-only"), api.putCalls.map { it.first })
        assertEquals(localNewer.toDto(), api.putCalls.first { it.first == "shared-local-newer" }.second)
        assertEquals(localOnly.toDto(), api.putCalls.first { it.first == "local-only" }.second)

        // Downloads: remote-only, plus shared-remote-newer because the remote copy is newer.
        assertEquals(listOf("remote-only", "shared-remote-newer"), repo.savedNotes.map { it.id })
        assertEquals(remoteOnly, repo.savedNotes[0])
        assertEquals(remoteNewer, repo.savedNotes[1])

        val merged = repo.notes.value.associateBy { it.id }
        assertEquals(
            setOf("local-only", "shared-local-newer", "shared-remote-newer", "same-1", "remote-only"),
            merged.keys,
        )
        assertEquals("local only body", merged.getValue("local-only").content)
        assertEquals("local new", merged.getValue("shared-local-newer").content)
        assertEquals("new remote", merged.getValue("shared-remote-newer").content)
        assertEquals("same body", merged.getValue("same-1").content)
        assertEquals("remote body", merged.getValue("remote-only").content)

        // The repository keeps its updatedAt-descending order after the merge.
        assertEquals(
            listOf("shared-remote-newer", "shared-local-newer", "same-1", "remote-only", "local-only"),
            repo.notes.value.map { it.id },
        )
    }

    @Test
    fun `local notes are uploaded when the server has none`() = runTest {
        val a = note("a", updatedAt = 200L)
        val b = note("b", updatedAt = 100L)
        val api = FakeSyncApi()
        val repo = FakeNoteRepository(listOf(b, a))

        val success = manager(api, repo).syncNow() as SyncResult.Success

        assertEquals(2, success.uploaded)
        assertEquals(0, success.downloaded)
        // Local notes are pushed newest first; the PUT path id and body id both carry the note id.
        assertEquals(listOf("a", "b"), api.putCalls.map { it.first })
        assertEquals(a.toDto(), api.putCalls[0].second)
        assertEquals(b.toDto(), api.putCalls[1].second)
        assertEquals(listOf("a", "b"), api.remote.keys.toList())
        assertTrue(repo.savedNotes.isEmpty())
        assertEquals(listOf(a, b), repo.notes.value)
    }

    @Test
    fun `remote only notes are saved locally`() = runTest {
        val r2 = note("r2", updatedAt = 100L, content = "remote second")
        val r1 = note("r1", updatedAt = 300L, content = "remote first")
        val api = FakeSyncApi(listOf(r2.toDto(), r1.toDto()))
        val repo = FakeNoteRepository()

        val success = manager(api, repo).syncNow() as SyncResult.Success

        assertEquals(0, success.uploaded)
        assertEquals(2, success.downloaded)
        assertTrue(api.putCalls.isEmpty())
        assertEquals(listOf("r2", "r1"), repo.savedNotes.map { it.id })
        assertEquals(listOf(r1, r2), repo.notes.value)
    }

    @Test
    fun `a sync with no local or remote notes succeeds with zero counts`() = runTest {
        val api = FakeSyncApi()
        val repo = FakeNoteRepository()

        val result = manager(api, repo, now = 42L).syncNow()

        assertEquals(SyncResult.Success(uploaded = 0, downloaded = 0, syncedAt = 42L), result)
        assertEquals(1, repo.refreshCount)
        assertEquals(1, api.getCount)
        assertTrue(api.putCalls.isEmpty())
        assertTrue(repo.savedNotes.isEmpty())
    }

    @Test
    fun `equal timestamp and identical content is a no op`() = runTest {
        val local = note("same-1", updatedAt = 250L, title = "Same", content = "same body", createdAt = 111L)
        // createdAt differs, but the payload (title/content) and updatedAt are identical.
        val remote = local.copy(createdAt = 222L)
        val api = FakeSyncApi(listOf(remote.toDto()))
        val repo = FakeNoteRepository(listOf(local))

        val success = manager(api, repo).syncNow() as SyncResult.Success

        assertEquals(0, success.uploaded)
        assertEquals(0, success.downloaded)
        assertTrue(api.putCalls.isEmpty())
        assertTrue(repo.savedNotes.isEmpty())
        assertEquals(listOf(local), repo.notes.value)
    }

    @Test
    fun `equal timestamp with different content keeps the local copy and uploads it`() = runTest {
        val local = note("tie-1", updatedAt = 100L, title = "Local", content = "local body")
        val remote = note("tie-1", updatedAt = 100L, title = "Remote", content = "remote body")
        val api = FakeSyncApi(listOf(remote.toDto()))
        val repo = FakeNoteRepository(listOf(local))

        val success = manager(api, repo).syncNow() as SyncResult.Success

        assertEquals(1, success.uploaded)
        assertEquals(0, success.downloaded)
        assertEquals(listOf("tie-1"), api.putCalls.map { it.first })
        assertEquals(local.toDto(), api.putCalls.single().second)
        assertTrue(repo.savedNotes.isEmpty())
        assertEquals(listOf(local), repo.notes.value)
        // The server copy now matches the local note.
        assertEquals(local.toDto(), api.remote["tie-1"])
    }

    @Test
    fun `remote payloads with unsafe or missing ids are ignored`() = runTest {
        val valid = note("valid-1", updatedAt = 100L)
        val api = FakeSyncApi(
            listOf(
                NoteDto(id = "../evil", title = "x", content = "x", createdAt = 1L, updatedAt = 999L),
                NoteDto(id = "..\\evil", title = "x", content = "x", createdAt = 1L, updatedAt = 999L),
                NoteDto(id = "bad id", title = "x", content = "x", createdAt = 1L, updatedAt = 999L),
                NoteDto(id = "", title = "x", content = "x", createdAt = 1L, updatedAt = 999L),
                NoteDto(id = null, title = "x", content = "x", createdAt = 1L, updatedAt = 999L),
                valid.toDto(),
            ),
        )
        val repo = FakeNoteRepository()

        val success = manager(api, repo).syncNow() as SyncResult.Success

        assertEquals(0, success.uploaded)
        assertEquals(1, success.downloaded)
        assertEquals(listOf("valid-1"), repo.savedNotes.map { it.id })
        assertEquals(listOf("valid-1"), repo.notes.value.map { it.id })
    }

    @Test
    fun `duplicate remote ids keep the newest remote copy`() = runTest {
        val older = note("dup-1", updatedAt = 100L, content = "older remote")
        val newer = note("dup-1", updatedAt = 300L, content = "newer remote")
        val api = FakeSyncApi(listOf(older.toDto(), newer.toDto(), older.toDto()))
        val repo = FakeNoteRepository()

        val success = manager(api, repo).syncNow() as SyncResult.Success

        assertEquals(0, success.uploaded)
        assertEquals(1, success.downloaded)
        assertEquals(listOf(newer), repo.savedNotes)
        assertEquals(listOf(newer), repo.notes.value)
    }

    // --- failure mapping --------------------------------------------------

    @Test
    fun `network io failure maps to a failure result without throwing`() = runTest {
        val api = FakeSyncApi().apply { getNotesError = IOException("connection reset") }
        val repo = FakeNoteRepository(listOf(note("local-1", 10L)))

        val result = manager(api, repo).syncNow()

        val failure = failureOf(result)
        assertEquals("网络连接异常，请检查网络后重试", failure.message)
        // The home screen adds the "同步失败：" prefix itself, so the reason must not repeat it.
        assertFalse(failure.message.startsWith("同步失败"))
        assertTrue(api.putCalls.isEmpty())
        assertTrue(repo.savedNotes.isEmpty())
    }

    @Test
    fun `http failure maps to a failure result that includes the status code`() = runTest {
        val body = "{\"error\":\"unavailable\"}".toResponseBody("application/json".toMediaType())
        val api = FakeSyncApi().apply { getNotesError = HttpException(Response.error<Any>(503, body)) }
        val repo = FakeNoteRepository()

        val result = manager(api, repo).syncNow()

        val failure = failureOf(result)
        assertTrue("message should mention the status: " + failure.message, failure.message.contains("503"))
        assertTrue(failure.message.startsWith("同步服务返回错误"))
        assertFalse(failure.message.startsWith("同步失败"))
    }

    @Test
    fun `unexpected failures map to a generic failure`() = runTest {
        val api = FakeSyncApi().apply { getNotesError = IllegalStateException("boom") }
        val repo = FakeNoteRepository()

        val result = manager(api, repo).syncNow()

        val failure = failureOf(result)
        assertEquals("数据同步出现异常，请稍后重试", failure.message)
    }

    @Test
    fun `a failing put aborts the sync and maps to a failure`() = runTest {
        val api = FakeSyncApi().apply { putError = IOException("write refused") }
        val repo = FakeNoteRepository(listOf(note("a", 200L), note("b", 100L)))

        val result = manager(api, repo).syncNow()

        val failure = failureOf(result)
        assertEquals("网络连接异常，请检查网络后重试", failure.message)
        // The first PUT failed, so the second note was never attempted and nothing was downloaded.
        assertEquals(1, api.putCalls.size)
        assertEquals("a", api.putCalls.single().first)
        assertTrue(repo.savedNotes.isEmpty())
    }

    @Test
    fun `a failing local refresh maps to a local storage failure before any network call`() = runTest {
        val api = FakeSyncApi()
        val repo = FakeNoteRepository().apply { refreshError = IOException("disk unavailable") }

        val result = manager(api, repo).syncNow()

        val failure = failureOf(result)
        assertEquals("本地笔记读写失败，请稍后重试", failure.message)
        assertEquals(0, api.getCount)
        assertTrue(api.putCalls.isEmpty())
    }

    @Test
    fun `a failing local save maps to a local storage failure`() = runTest {
        val api = FakeSyncApi(listOf(note("remote-1", 10L).toDto()))
        val repo = FakeNoteRepository().apply { saveError = IOException("disk full") }

        val result = manager(api, repo).syncNow()

        val failure = failureOf(result)
        assertEquals("本地笔记读写失败，请稍后重试", failure.message)
        assertTrue(api.putCalls.isEmpty())
        assertTrue(repo.savedNotes.isEmpty())
        assertTrue(repo.notes.value.isEmpty())
    }

    // --- cancellation -----------------------------------------------------

    @Test
    fun `a cancellation exception from the api is rethrown`() = runTest {
        val api = FakeSyncApi().apply { getNotesError = CancellationException("cancelled by caller") }
        val repo = FakeNoteRepository(listOf(note("local-1", 10L)))

        val error = runCatching { manager(api, repo).syncNow() }.exceptionOrNull()

        assertTrue("expected CancellationException but was " + error, error is CancellationException)
        assertTrue(repo.savedNotes.isEmpty())
        assertTrue(api.putCalls.isEmpty())
    }

    @Test
    fun `cancelling the calling coroutine cancels the in-flight sync`() = runTest {
        val api = FakeSyncApi().apply { onGetNotes = { awaitCancellation() } }
        val repo = FakeNoteRepository(listOf(note("local-1", 10L)))
        val sync = manager(api, repo, ioDispatcher = UnconfinedTestDispatcher(testScheduler))

        val job = launch { sync.syncNow() }
        runCurrent()

        assertEquals(1, api.getCount)
        assertEquals(1, repo.refreshCount)
        assertTrue(job.isActive)

        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertTrue(repo.savedNotes.isEmpty())
        assertTrue(api.putCalls.isEmpty())
    }
}
