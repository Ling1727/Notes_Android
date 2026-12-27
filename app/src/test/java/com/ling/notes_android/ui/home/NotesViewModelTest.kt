package com.ling.notes_android.ui.home

import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.model.SyncResult
import com.ling.notes_android.domain.repository.NoteRepository
import com.ling.notes_android.domain.repository.NoteSyncManager
import com.ling.notes_android.ui.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NotesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeNoteRepository(initial: List<Note> = emptyList()) : NoteRepository {
        private val _notes = MutableStateFlow(initial)
        override val notes: StateFlow<List<Note>> = _notes
        var refreshCalls = 0
        var refreshError: Exception? = null
        var notesAfterRefresh: List<Note> = initial

        override suspend fun refresh() {
            refreshCalls += 1
            refreshError?.let { throw it }
            _notes.value = notesAfterRefresh
        }

        override suspend fun getById(id: String): Note? = _notes.value.firstOrNull { it.id == id }

        override suspend fun save(note: Note): Note {
            _notes.value = (_notes.value.filterNot { it.id == note.id } + note).sortedByDescending { it.updatedAt }
            return note
        }

        override suspend fun delete(id: String) {
            _notes.value = _notes.value.filterNot { it.id == id }
        }
    }

    private class FakeSyncManager(var result: SyncResult = SyncResult.NotConfigured) : NoteSyncManager {
        var calls = 0
        var error: Exception? = null
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun syncNow(): SyncResult {
            calls += 1
            gate?.await()
            error?.let { throw it }
            return result
        }
    }

    private fun note(id: String, title: String, updatedAt: Long = 1_000L) = Note(
        id = id,
        title = title,
        content = "content-$id",
        createdAt = updatedAt,
        updatedAt = updatedAt,
    )

    private fun viewModel(repo: FakeNoteRepository, sync: FakeSyncManager = FakeSyncManager()) =
        NotesViewModel(repo, sync)

    @Test
    fun init_loadsNotesAndClearsLoading() = runTest(mainDispatcherRule.testDispatcher) {
        val repo = FakeNoteRepository()
        val notes = listOf(note("a", "第一篇"), note("b", "第二篇"))
        repo.notesAfterRefresh = notes

        val vm = viewModel(repo)
        advanceUntilIdle()

        assertEquals(1, repo.refreshCalls)
        val state = vm.uiState.value
        assertEquals(notes, state.notes)
        assertFalse(state.isLoading)
        assertNull(state.syncNotice)
    }

    @Test
    fun init_refreshFailure_stopsLoadingAndShowsNotice() = runTest(mainDispatcherRule.testDispatcher) {
        val repo = FakeNoteRepository()
        repo.refreshError = IllegalStateException("disk unavailable")

        val vm = viewModel(repo)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.notes.isEmpty())
        assertEquals("笔记加载失败，请稍后重试", state.syncNotice)
    }

    @Test
    fun syncNow_whenNotConfigured_explainsLocalStorage() = runTest(mainDispatcherRule.testDispatcher) {
        val sync = FakeSyncManager(SyncResult.NotConfigured)
        val vm = viewModel(FakeNoteRepository(), sync)

        vm.syncNow()
        advanceUntilIdle()

        assertEquals(1, sync.calls)
        val state = vm.uiState.value
        assertFalse(state.isSyncing)
        assertEquals("同步服务尚未配置，笔记已安全保存在本机", state.syncNotice)

        vm.consumeSyncNotice()
        assertNull(vm.uiState.value.syncNotice)
    }

    @Test
    fun syncNow_success_reportsUploadAndDownloadCounts() = runTest(mainDispatcherRule.testDispatcher) {
        val sync = FakeSyncManager(SyncResult.Success(uploaded = 2, downloaded = 1, syncedAt = 42L))
        val vm = viewModel(FakeNoteRepository(), sync)

        vm.syncNow()
        advanceUntilIdle()

        assertEquals("同步完成：上传 2 篇，下载 1 篇", vm.uiState.value.syncNotice)
        assertFalse(vm.uiState.value.isSyncing)
    }

    @Test
    fun syncNow_successWithoutChanges_reportsUpToDate() = runTest(mainDispatcherRule.testDispatcher) {
        val sync = FakeSyncManager(SyncResult.Success(uploaded = 0, downloaded = 0, syncedAt = 42L))
        val vm = viewModel(FakeNoteRepository(), sync)

        vm.syncNow()
        advanceUntilIdle()

        assertEquals("同步完成，本地笔记已是最新", vm.uiState.value.syncNotice)
    }

    @Test
    fun syncNow_failureAndException_areReportedGracefully() = runTest(mainDispatcherRule.testDispatcher) {
        val sync = FakeSyncManager(SyncResult.Failure("网络不可用"))
        val vm = viewModel(FakeNoteRepository(), sync)

        vm.syncNow()
        advanceUntilIdle()
        assertEquals("同步失败：网络不可用", vm.uiState.value.syncNotice)
        assertFalse(vm.uiState.value.isSyncing)

        val throwingSync = FakeSyncManager().apply { error = IllegalStateException("boom") }
        val vm2 = viewModel(FakeNoteRepository(), throwingSync)
        vm2.syncNow()
        advanceUntilIdle()
        assertEquals("同步失败：boom", vm2.uiState.value.syncNotice)
        assertFalse(vm2.uiState.value.isSyncing)
    }

    @Test
    fun syncNow_ignoresSecondTapWhileSyncing() = runTest(mainDispatcherRule.testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        val sync = FakeSyncManager(SyncResult.Success(0, 0, 1L)).apply { this.gate = gate }
        val vm = viewModel(FakeNoteRepository(), sync)

        vm.syncNow()
        assertTrue(vm.uiState.value.isSyncing)
        vm.syncNow()
        vm.syncNow()

        assertEquals(1, sync.calls)

        gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isSyncing)
        assertEquals("同步完成，本地笔记已是最新", vm.uiState.value.syncNotice)
    }
}
