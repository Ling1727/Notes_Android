package com.ling.notes_android.ui.editor

import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.ui.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Behavioural tests for [NoteEditorViewModel]: session lifecycle, idempotent open, draft editing,
 * save validation/normalization, unsaved-changes confirmation, delete flow, duplicate-tap
 * protection, error handling and snackbar message bookkeeping.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteEditorViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeNoteRepository
    private var now: Long = 1_700_000_000_000L

    @Before
    fun setUp() {
        repository = FakeNoteRepository()
        now = 1_700_000_000_000L
    }

    /** Uses an unconfined IO dispatcher tied to the test scheduler so state changes are deterministic. */
    private fun TestScope.editorViewModel(): NoteEditorViewModel = NoteEditorViewModel(
        noteRepository = repository,
        ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        clock = { now },
    )

    private fun existingNote(
        id: String = "note-1",
        title: String = "已有标题",
        content: String = "# 已有正文",
        createdAt: Long = 1_600_000_000_000L,
        updatedAt: Long = 1_650_000_000_000L,
    ): Note = Note(
        id = id,
        title = title,
        content = content,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    // -- opening sessions -------------------------------------------------------------------

    @Test
    fun openNewNoteStartsBlankDraftInEditMode() = runTest {
        val vm = editorViewModel()
        vm.open(null, 101L)
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(101L, state.entryId)
        assertTrue(state.isNew)
        assertNull(state.noteId)
        assertEquals(EditorLoadState.Ready, state.loadState)
        assertEquals(EditorMode.EDIT, state.mode)
        assertEquals("", state.title)
        assertEquals("", state.content)
        assertFalse(state.isDirty)
        assertFalse(state.isClosed)
        assertFalse(state.isBusy)
        assertFalse(state.canDelete)
        assertEquals(0, repository.getByIdCalls)
    }

    @Test
    fun openExistingNoteShowsLoadingThenPreviewWithFullContent() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val gate = CompletableDeferred<Unit>()
        repository.getGate = gate
        val vm = editorViewModel()

        vm.open(note.id, 201L)
        // Repository has not answered yet: loading state, preview as default mode.
        var state = vm.uiState.value
        assertEquals(EditorLoadState.Loading, state.loadState)
        assertFalse(state.isNew)
        assertEquals(EditorMode.PREVIEW, state.mode)
        assertFalse(state.canDelete)
        vm.requestDelete()
        assertFalse(vm.uiState.value.showDeleteDialog)
        assertFalse(vm.uiState.value.isClosed)
        vm.requestBack()
        assertTrue(vm.uiState.value.isClosed)
        assertFalse(vm.uiState.value.showDiscardDialog)
        assertEquals(1, repository.getByIdCalls)

        // A late load result for a session the user already left must be ignored.
        gate.complete(Unit)
        advanceUntilIdle()
        state = vm.uiState.value
        assertTrue(state.isClosed)
        assertEquals(EditorLoadState.Loading, state.loadState)
        // Reopen the same note in a fresh session for the remaining assertions.
        repository.getGate = null
        vm.open(note.id, 202L)
        advanceUntilIdle()
        state = vm.uiState.value
        assertEquals(2, repository.getByIdCalls)
        assertEquals(202L, state.entryId)
        assertEquals(EditorLoadState.Ready, state.loadState)
        assertEquals(EditorMode.PREVIEW, state.mode)
        assertEquals(note.id, state.noteId)
        assertFalse(state.isNew)
        assertEquals(note.title, state.title)
        assertEquals(note.content, state.content)
        assertEquals(note.createdAt, state.createdAt)
        assertEquals(note.updatedAt, state.updatedAt)
        assertFalse(state.isDirty)
        assertTrue(state.canDelete)
        assertFalse(state.isClosed)
        assertEquals(2, repository.getByIdCalls)
    }

    @Test
    fun openMissingNoteShowsNotFoundAndBackClosesWithoutConfirmation() = runTest {
        val vm = editorViewModel()
        vm.open("ghost-note", 301L)
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(EditorLoadState.NotFound, state.loadState)
        assertFalse(state.isNew)
        assertFalse(state.isClosed)
        assertFalse(state.canDelete)
        assertEquals(1, repository.getByIdCalls)

        vm.requestBack()
        assertTrue(vm.uiState.value.isClosed)
        assertFalse(vm.uiState.value.showDiscardDialog)
        // Closed is sticky: a second back press must not produce another close event.
        vm.requestBack()
        assertTrue(vm.uiState.value.isClosed)
        assertEquals(1, repository.getByIdCalls)
    }

    @Test
    fun openWithSameEntryIdIsIdempotentAndPreservesUnsavedDraft() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 401L)
        advanceUntilIdle()
        assertEquals(1, repository.getByIdCalls)

        vm.setMode(EditorMode.EDIT)
        vm.onTitleChange("修改后的标题")
        vm.onContentChange("修改后的正文")
        // Recomposition / rotation calls open again with the same entryId.
        vm.open(note.id, 401L)
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(1, repository.getByIdCalls)
        assertEquals("修改后的标题", state.title)
        assertEquals("修改后的正文", state.content)
        assertEquals(EditorMode.EDIT, state.mode)
        assertTrue(state.isDirty)
        assertFalse(state.showDiscardDialog)
        assertFalse(state.isClosed)
    }

    @Test
    fun openNewDraftWithSameEntryIdKeepsTypedDraft() = runTest {
        val vm = editorViewModel()
        vm.open(null, 402L)
        vm.onTitleChange("草稿标题")
        vm.onContentChange("草稿正文")
        vm.open(null, 402L)
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals("草稿标题", state.title)
        assertEquals("草稿正文", state.content)
        assertEquals(EditorMode.EDIT, state.mode)
        assertTrue(state.isNew)
        assertTrue(state.isDirty)
    }

    @Test
    fun openWithNewEntryIdResetsDraftAndLoadsTheRequestedNote() = runTest {
        val noteA = existingNote(id = "note-a", title = "A 标题", content = "A 正文")
        val noteB = existingNote(id = "note-b", title = "B 标题", content = "B 正文")
        repository = FakeNoteRepository(listOf(noteA, noteB))
        val vm = editorViewModel()
        vm.open("note-a", 501L)
        advanceUntilIdle()
        vm.setMode(EditorMode.EDIT)
        vm.onTitleChange("未保存的 A 修改")

        vm.open("note-b", 502L)
        advanceUntilIdle()
        var state = vm.uiState.value
        assertEquals(502L, state.entryId)
        assertEquals("note-b", state.noteId)
        assertEquals("B 标题", state.title)
        assertEquals("B 正文", state.content)
        assertEquals(EditorMode.PREVIEW, state.mode)
        assertFalse(state.isDirty)
        assertFalse(state.isClosed)
        assertEquals(2, repository.getByIdCalls)

        // Switching to a brand-new draft resets the session as well.
        vm.open(null, 503L)
        advanceUntilIdle()
        state = vm.uiState.value
        assertEquals(503L, state.entryId)
        assertTrue(state.isNew)
        assertNull(state.noteId)
        assertEquals("", state.title)
        assertEquals("", state.content)
        assertEquals(EditorMode.EDIT, state.mode)
        assertEquals(EditorLoadState.Ready, state.loadState)
        assertEquals(2, repository.getByIdCalls)
    }

    @Test
    fun switchingEntryWhileLoadingIgnoresTheStaleResult() = runTest {
        val noteA = existingNote(id = "note-a", title = "A 标题", content = "A 正文")
        val noteB = existingNote(id = "note-b", title = "B 标题", content = "B 正文")
        repository = FakeNoteRepository(listOf(noteA, noteB))
        val gateA = CompletableDeferred<Unit>()
        repository.getGate = gateA
        val vm = editorViewModel()
        vm.open("note-a", 913L)
        assertEquals(EditorLoadState.Loading, vm.uiState.value.loadState)

        // Switch to another note before the first load completes.
        repository.getGate = null
        vm.open("note-b", 914L)
        advanceUntilIdle()
        var state = vm.uiState.value
        assertEquals(914L, state.entryId)
        assertEquals("note-b", state.noteId)
        assertEquals("B 标题", state.title)
        assertEquals(EditorLoadState.Ready, state.loadState)

        // Letting the stale request finish must not overwrite note B.
        gateA.complete(Unit)
        advanceUntilIdle()
        state = vm.uiState.value
        assertEquals(914L, state.entryId)
        assertEquals("note-b", state.noteId)
        assertEquals("B 标题", state.title)
        assertEquals("B 正文", state.content)
        assertEquals(EditorLoadState.Ready, state.loadState)
    }

    // -- draft editing ----------------------------------------------------------------------

    @Test
    fun editingUpdatesDraftAndPreviewAlwaysRendersTheLiveDraft() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 601L)
        advanceUntilIdle()
        assertEquals(EditorMode.PREVIEW, vm.uiState.value.mode)

        vm.setMode(EditorMode.EDIT)
        vm.onTitleChange("新标题")
        val newBody = "# 新正文\n\n- 项"
        vm.onContentChange(newBody)
        assertEquals(EditorMode.EDIT, vm.uiState.value.mode)
        assertEquals("新标题", vm.uiState.value.title)
        assertEquals(newBody, vm.uiState.value.content)
        assertTrue(vm.uiState.value.isDirty)

        vm.setMode(EditorMode.PREVIEW)
        val state = vm.uiState.value
        assertEquals(EditorMode.PREVIEW, state.mode)
        assertEquals("新标题", state.title)
        assertEquals(newBody, state.content)
        assertEquals("新标题", state.displayTitle)
        assertTrue(state.isDirty)
        // Nothing is persisted until save.
        assertEquals(0, repository.saveCalls)
        assertEquals(note, repository.note(note.id))
    }

    @Test
    fun displayTitleFallsBackToUntitledForBlankDraftTitle() = runTest {
        val vm = editorViewModel()
        vm.open(null, 602L)
        assertEquals(Note.UNTITLED, vm.uiState.value.displayTitle)
        vm.onTitleChange("   ")
        assertEquals(Note.UNTITLED, vm.uiState.value.displayTitle)
        vm.onTitleChange("  我的标题  ")
        assertEquals("我的标题", vm.uiState.value.displayTitle)
        assertEquals("  我的标题  ", vm.uiState.value.title)
    }

    @Test
    fun titleInputCollapsesNewlinesToSpaces() = runTest {
        val vm = editorViewModel()
        vm.open(null, 603L)
        vm.onTitleChange("第一行\n第二行\r\n第三行")
        assertEquals("第一行 第二行 第三行", vm.uiState.value.title)
    }

    // -- save: validation & normalization ----------------------------------------------------

    @Test
    fun saveWithBlankTitleAndContentShowsValidationMessageAndPersistsNothing() = runTest {
        val vm = editorViewModel()
        vm.open(null, 701L)
        vm.save()
        advanceUntilIdle()
        var state = vm.uiState.value
        assertEquals(0, repository.saveCalls)
        assertFalse(state.isClosed)
        assertFalse(state.isSaving)
        assertEquals("写点什么再保存吧", state.message?.text)
        assertEquals(EditorMessageKind.INFO, state.message?.kind)

        // Whitespace-only title and body still count as empty.
        vm.onTitleChange("   ")
        vm.onContentChange("  \n  ")
        vm.save()
        advanceUntilIdle()
        state = vm.uiState.value
        assertEquals(0, repository.saveCalls)
        assertFalse(state.isClosed)
        assertEquals("写点什么再保存吧", state.message?.text)
        assertNotNull(state.message?.id)
    }

    @Test
    fun savingNewNoteWithBlankTitleUsesUntitledKeepsRawBodyAndCloses() = runTest {
        now = 1_700_000_123_456L
        val vm = editorViewModel()
        vm.open(null, 702L)
        val rawBody = "  # 保留原始正文  \n\n- 项一\n- 项二\n"
        vm.onContentChange(rawBody)
        vm.save()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(1, repository.saveCalls)
        val saved = repository.savedNotes.single()
        assertTrue(saved.id.isNotBlank())
        assertEquals(Note.UNTITLED, saved.title)
        assertEquals(rawBody, saved.content)
        assertEquals(now, saved.createdAt)
        assertEquals(now, saved.updatedAt)
        assertEquals(saved, repository.note(saved.id))

        assertEquals(saved.id, state.noteId)
        assertEquals(Note.UNTITLED, state.title)
        assertEquals(rawBody, state.content)
        assertFalse(state.isNew)
        assertFalse(state.isDirty)
        assertFalse(state.isSaving)
        assertEquals(EditorMode.PREVIEW, state.mode)
        assertTrue(state.isClosed)
        assertEquals("已保存", state.message?.text)
        assertEquals(EditorMessageKind.SUCCESS, state.message?.kind)
    }

    @Test
    fun savingNewNoteWithTitleOnlyIsAllowedAndTrimsTheTitle() = runTest {
        val vm = editorViewModel()
        vm.open(null, 703L)
        vm.onTitleChange("  只有标题  ")
        vm.save()
        advanceUntilIdle()
        val saved = repository.savedNotes.single()
        assertEquals("只有标题", saved.title)
        assertEquals("", saved.content)
        assertTrue(vm.uiState.value.isClosed)
        assertEquals("只有标题", vm.uiState.value.title)
    }

    @Test
    fun eachNewNoteSaveUsesAFreshUuid() = runTest {
        val vm = editorViewModel()
        vm.open(null, 704L)
        vm.onTitleChange("笔记一")
        vm.save()
        advanceUntilIdle()
        vm.open(null, 705L)
        vm.onTitleChange("笔记二")
        vm.save()
        advanceUntilIdle()
        assertEquals(2, repository.savedNotes.size)
        val ids = repository.savedNotes.map { it.id }.toSet()
        assertEquals(2, ids.size)
        assertTrue(repository.savedNotes.all { it.id.isNotBlank() })
    }

    // -- save: existing notes ---------------------------------------------------------------

    @Test
    fun savingExistingNoteKeepsCreatedAtUpdatesTimestampStaysOnPreviewAndReportsSaved() = runTest {
        val note = existingNote(createdAt = 1_600_000_000_000L, updatedAt = 1_650_000_000_000L)
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 706L)
        advanceUntilIdle()
        vm.setMode(EditorMode.EDIT)
        now = 1_700_000_555_000L
        val appended = note.content + "\n\n## 新增小节\n\n**加粗** 和 `code`\n"
        vm.onTitleChange("  修改后的标题  ")
        vm.onContentChange(appended)
        vm.save()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(1, repository.saveCalls)
        val saved = repository.savedNotes.single()
        assertEquals(note.id, saved.id)
        assertEquals("修改后的标题", saved.title)
        assertEquals(appended, saved.content)
        assertEquals(note.createdAt, saved.createdAt)
        assertEquals(now, saved.updatedAt)
        assertEquals(saved, repository.note(note.id))

        assertEquals(EditorMode.PREVIEW, state.mode)
        assertFalse(state.isClosed)
        assertEquals("已保存", state.message?.text)
        assertEquals(EditorMessageKind.SUCCESS, state.message?.kind)
        assertFalse(state.isSaving)
        assertFalse(state.isDirty)
        assertEquals("修改后的标题", state.title)
        assertEquals(appended, state.content)
        assertEquals(note.createdAt, state.createdAt)
        assertEquals(now, state.updatedAt)
        assertFalse(state.isNew)
        assertEquals(note.id, state.noteId)
        assertTrue(state.canDelete)

        // Saving again with no further edits works and emits a new message id.
        val firstMessageId = state.message?.id
        now += 5_000L
        vm.save()
        advanceUntilIdle()
        val second = vm.uiState.value
        assertEquals(2, repository.saveCalls)
        assertEquals(now, second.updatedAt)
        assertEquals(note.createdAt, repository.savedNotes.last().createdAt)
        assertNotEquals(firstMessageId, second.message?.id)
        assertEquals("已保存", second.message?.text)
        assertEquals(EditorMode.PREVIEW, second.mode)
        assertFalse(second.isClosed)
    }

    @Test
    fun savingExistingNoteWithBlankTitleFallsBackToUntitledAndKeepsBodyRaw() = runTest {
        val note = existingNote(title = "原标题", content = "原正文")
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 707L)
        advanceUntilIdle()
        vm.setMode(EditorMode.EDIT)
        val rawBody = "  保留前后空白的正文  \n"
        vm.onTitleChange("   ")
        vm.onContentChange(rawBody)
        vm.save()
        advanceUntilIdle()
        val saved = repository.savedNotes.single()
        assertEquals(Note.UNTITLED, saved.title)
        assertEquals(rawBody, saved.content)
        assertFalse(vm.uiState.value.isClosed)
        assertEquals(Note.UNTITLED, vm.uiState.value.title)
        assertEquals(Note.UNTITLED, vm.uiState.value.displayTitle)
        assertFalse(vm.uiState.value.isDirty)
        assertEquals(note.createdAt, saved.createdAt)
        assertEquals(note.id, saved.id)
    }

    @Test
    fun editedExistingNoteCanBeSavedAfterSwitchingBackToPreview() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 708L)
        advanceUntilIdle()
        vm.setMode(EditorMode.PREVIEW)
        // Mode switch on an unchanged draft is harmless; preview keeps showing the draft.
        vm.onTitleChange("仅改标题")
        assertEquals("仅改标题", vm.uiState.value.title)
        assertEquals(EditorMode.PREVIEW, vm.uiState.value.mode)
        assertTrue(vm.uiState.value.isDirty)
        vm.save()
        advanceUntilIdle()
        assertEquals("仅改标题", repository.note(note.id)?.title)
        assertTrue(vm.uiState.value.isClosed.not())
        assertEquals(EditorMode.PREVIEW, vm.uiState.value.mode)
    }

    // -- save: failure & duplicate taps -----------------------------------------------------

    @Test
    fun saveFailureShowsErrorKeepsDraftDirtyAndAllowsRetry() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        repository.failSave = IllegalStateException("disk full")
        val vm = editorViewModel()
        vm.open(note.id, 709L)
        advanceUntilIdle()
        vm.setMode(EditorMode.EDIT)
        vm.onTitleChange("修改标题")
        vm.save()
        advanceUntilIdle()
        var state = vm.uiState.value
        assertFalse(state.isSaving)
        assertFalse(state.isClosed)
        assertEquals(EditorMode.EDIT, state.mode)
        assertTrue(state.isDirty)
        assertEquals("修改标题", state.title)
        assertEquals("保存失败，请重试", state.message?.text)
        assertEquals(EditorMessageKind.ERROR, state.message?.kind)
        assertEquals(note, repository.note(note.id))
        assertEquals(1, repository.saveCalls)

        // Retry after the fault clears.
        repository.failSave = null
        now += 1_000L
        vm.save()
        advanceUntilIdle()
        state = vm.uiState.value
        assertEquals(2, repository.saveCalls)
        assertEquals("已保存", state.message?.text)
        assertEquals(EditorMessageKind.SUCCESS, state.message?.kind)
        assertEquals(EditorMode.PREVIEW, state.mode)
        assertFalse(state.isDirty)
        assertEquals("修改标题", repository.note(note.id)?.title)
        assertEquals(note.createdAt, repository.note(note.id)?.createdAt)
        assertEquals(now, repository.note(note.id)?.updatedAt)
        assertFalse(state.isClosed)
    }

    @Test
    fun newNoteSaveFailureKeepsDraftOpenSoTheUserCanRetry() = runTest {
        repository.failSave = IllegalStateException("io")
        val vm = editorViewModel()
        vm.open(null, 710L)
        vm.onTitleChange("新笔记")
        vm.onContentChange("正文")
        vm.save()
        advanceUntilIdle()
        var state = vm.uiState.value
        assertFalse(state.isClosed)
        assertTrue(state.isNew)
        assertNull(state.noteId)
        assertEquals(0, repository.noteCount)
        assertEquals("保存失败，请重试", state.message?.text)
        assertEquals(EditorMessageKind.ERROR, state.message?.kind)

        repository.failSave = null
        vm.save()
        advanceUntilIdle()
        state = vm.uiState.value
        assertTrue(state.isClosed)
        assertFalse(state.isNew)
        assertNotNull(state.noteId)
        assertEquals(1, repository.noteCount)
        assertEquals(2, repository.saveCalls)
        assertEquals("已保存", state.message?.text)
    }

    @Test
    fun repeatedSaveTapsWhileSavingAreIgnoredAndDraftEditsAreLocked() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.saveGate = gate
        val vm = editorViewModel()
        vm.open(null, 711L)
        vm.onTitleChange("只保存一次")
        vm.save()
        var state = vm.uiState.value
        assertTrue(state.isSaving)
        assertFalse(state.isClosed)

        // Extra taps and edits while the first save is still in flight are ignored.
        vm.save()
        vm.save()
        vm.onTitleChange("保存期间不应生效")
        vm.onContentChange("保存期间不应生效")
        vm.setMode(EditorMode.PREVIEW)
        state = vm.uiState.value
        assertEquals(1, repository.saveCalls)
        assertEquals("只保存一次", state.title)
        assertEquals("", state.content)
        assertEquals(EditorMode.EDIT, state.mode)
        assertTrue(state.isSaving)

        gate.complete(Unit)
        advanceUntilIdle()
        state = vm.uiState.value
        assertEquals(1, repository.saveCalls)
        assertEquals(1, repository.savedNotes.size)
        assertEquals("只保存一次", repository.savedNotes.single().title)
        assertTrue(state.isClosed)
        assertFalse(state.isSaving)
        assertEquals("已保存", state.message?.text)
    }

    // -- back / unsaved changes / discard ---------------------------------------------------

    @Test
    fun backOnCleanNewDraftClosesImmediatelyWithoutDialogAndLocksFurtherActions() = runTest {
        val vm = editorViewModel()
        vm.open(null, 801L)
        vm.requestBack()
        var state = vm.uiState.value
        assertFalse(state.showDiscardDialog)
        assertTrue(state.isClosed)

        // Once closed everything else is a no-op, so only one close can be observed.
        vm.onContentChange("不应生效")
        vm.onTitleChange("不应生效")
        vm.save()
        vm.requestBack()
        advanceUntilIdle()
        state = vm.uiState.value
        assertTrue(state.isClosed)
        assertEquals("", state.content)
        assertEquals("", state.title)
        assertEquals(0, repository.saveCalls)
    }

    @Test
    fun backOnCleanExistingNoteClosesWithoutDialog() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 802L)
        advanceUntilIdle()
        vm.requestBack()
        val state = vm.uiState.value
        assertTrue(state.isClosed)
        assertFalse(state.showDiscardDialog)
        assertEquals(0, repository.saveCalls)
        assertEquals(0, repository.deleteCalls)
        assertEquals(note, repository.note(note.id))
    }

    @Test
    fun backOnDirtyDraftAsksForConfirmationAndSupportsKeepEditingAndDiscard() = runTest {
        val vm = editorViewModel()
        vm.open(null, 803L)
        vm.onTitleChange("新草稿")
        vm.requestBack()
        var state = vm.uiState.value
        assertTrue(state.showDiscardDialog)
        assertFalse(state.isClosed)

        // System back while the dialog is showing dismisses the dialog (keeps editing).
        vm.requestBack()
        state = vm.uiState.value
        assertFalse(state.showDiscardDialog)
        assertFalse(state.isClosed)

        // "继续编辑" keeps the draft.
        vm.requestBack()
        assertTrue(vm.uiState.value.showDiscardDialog)
        vm.dismissDiscardDialog()
        state = vm.uiState.value
        assertFalse(state.showDiscardDialog)
        assertFalse(state.isClosed)
        assertEquals("新草稿", state.title)

        // "放弃" closes without saving and keeps the discarded text only in memory.
        vm.requestBack()
        assertTrue(vm.uiState.value.showDiscardDialog)
        vm.confirmDiscard()
        state = vm.uiState.value
        assertTrue(state.isClosed)
        assertFalse(state.showDiscardDialog)
        assertEquals(0, repository.saveCalls)
        assertEquals(0, repository.noteCount)
        assertEquals("新草稿", state.title)
    }

    @Test
    fun backOnDirtyExistingNoteAsksForConfirmationAndDiscardDropsUnsavedChanges() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 804L)
        advanceUntilIdle()
        vm.setMode(EditorMode.EDIT)
        vm.onContentChange(note.content + "\n未保存的追加")
        vm.requestBack()
        assertTrue(vm.uiState.value.showDiscardDialog)
        assertFalse(vm.uiState.value.isClosed)

        vm.confirmDiscard()
        val state = vm.uiState.value
        assertTrue(state.isClosed)
        assertEquals(0, repository.saveCalls)
        assertEquals(note, repository.note(note.id))

        // After closing, delete requests are ignored.
        vm.requestDelete()
        assertFalse(vm.uiState.value.showDeleteDialog)
    }

    // -- delete -----------------------------------------------------------------------------

    @Test
    fun deleteIsOnlyAvailableForExistingNotes() = runTest {
        val vm = editorViewModel()
        vm.open(null, 901L)
        assertFalse(vm.uiState.value.canDelete)
        vm.requestDelete()
        assertFalse(vm.uiState.value.showDeleteDialog)
        vm.confirmDelete()
        advanceUntilIdle()
        assertEquals(0, repository.deleteCalls)
        assertFalse(vm.uiState.value.isClosed)
    }

    @Test
    fun deleteExistingNoteAsksForConfirmationThenDeletesAndCloses() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 902L)
        advanceUntilIdle()
        vm.requestDelete()
        assertTrue(vm.uiState.value.showDeleteDialog)
        assertFalse(vm.uiState.value.isClosed)

        // "取消" dismisses the dialog and keeps the note.
        vm.dismissDeleteDialog()
        assertFalse(vm.uiState.value.showDeleteDialog)
        assertEquals(0, repository.deleteCalls)
        assertFalse(vm.uiState.value.isClosed)

        // System back while the delete dialog is shown dismisses it instead of closing.
        vm.requestDelete()
        assertTrue(vm.uiState.value.showDeleteDialog)
        vm.requestBack()
        assertFalse(vm.uiState.value.showDeleteDialog)
        assertFalse(vm.uiState.value.showDiscardDialog)
        assertFalse(vm.uiState.value.isClosed)
        assertEquals(0, repository.deleteCalls)

        // Confirming deletes the persisted note and closes the page.
        vm.requestDelete()
        vm.confirmDelete()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(1, repository.deleteCalls)
        assertEquals(listOf(note.id), repository.deletedIds)
        assertNull(repository.note(note.id))
        assertTrue(state.isClosed)
        assertFalse(state.showDeleteDialog)
        assertFalse(state.isDeleting)
        assertEquals("已删除", state.message?.text)
        assertEquals(EditorMessageKind.SUCCESS, state.message?.kind)
        assertEquals(0, repository.saveCalls)
    }

    @Test
    fun deletingADirtyExistingNoteDeletesThePersistedNoteWithoutUnsavedPrompt() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 903L)
        advanceUntilIdle()
        vm.setMode(EditorMode.EDIT)
        vm.onContentChange("未保存的修改")
        vm.requestDelete()
        assertTrue(vm.uiState.value.showDeleteDialog)
        assertFalse(vm.uiState.value.showDiscardDialog)
        vm.confirmDelete()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isClosed)
        assertEquals(1, repository.deleteCalls)
        assertNull(repository.note(note.id))
        assertEquals(0, repository.saveCalls)
    }

    @Test
    fun deleteFailureShowsErrorKeepsPageOpenAndAllowsRetry() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        repository.failDelete = IllegalStateException("disk full")
        val vm = editorViewModel()
        vm.open(note.id, 904L)
        advanceUntilIdle()
        vm.requestDelete()
        vm.confirmDelete()
        advanceUntilIdle()
        var state = vm.uiState.value
        assertFalse(state.isClosed)
        assertFalse(state.isDeleting)
        assertFalse(state.showDeleteDialog)
        assertEquals("删除失败，请重试", state.message?.text)
        assertEquals(EditorMessageKind.ERROR, state.message?.kind)
        assertNotNull(repository.note(note.id))

        repository.failDelete = null
        vm.requestDelete()
        assertTrue(vm.uiState.value.showDeleteDialog)
        vm.confirmDelete()
        advanceUntilIdle()
        state = vm.uiState.value
        assertTrue(state.isClosed)
        assertEquals(2, repository.deleteCalls)
        assertNull(repository.note(note.id))
    }

    @Test
    fun repeatedDeleteTapsWhileDeletingAreIgnored() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val gate = CompletableDeferred<Unit>()
        repository.deleteGate = gate
        val vm = editorViewModel()
        vm.open(note.id, 905L)
        advanceUntilIdle()
        vm.requestDelete()
        vm.confirmDelete()
        var state = vm.uiState.value
        assertTrue(state.isDeleting)
        assertFalse(state.isClosed)
        assertFalse(state.showDeleteDialog)

        // Additional taps and back presses while deleting are ignored.
        vm.requestDelete()
        vm.confirmDelete()
        vm.requestBack()
        vm.dismissDeleteDialog()
        state = vm.uiState.value
        assertEquals(1, repository.deleteCalls)
        assertFalse(state.showDeleteDialog)
        assertFalse(state.showDiscardDialog)
        assertFalse(state.isClosed)
        assertTrue(state.isDeleting)

        gate.complete(Unit)
        advanceUntilIdle()
        state = vm.uiState.value
        assertEquals(1, repository.deleteCalls)
        assertTrue(state.isClosed)
        assertFalse(state.isDeleting)
        assertNull(repository.note(note.id))
        assertEquals("已删除", state.message?.text)
    }

    // -- load failures ----------------------------------------------------------------------

    @Test
    fun loadFailureShowsErrorStateAndRetryLoadsTheNote() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        repository.failGet = IllegalStateException("corrupt file")
        val vm = editorViewModel()
        vm.open(note.id, 906L)
        advanceUntilIdle()
        var state = vm.uiState.value
        val error = state.loadState as EditorLoadState.Error
        assertEquals("加载失败，请重试", error.message)
        assertFalse(state.isClosed)
        assertFalse(state.canDelete)
        assertEquals(1, repository.getByIdCalls)

        // Retry while still failing.
        vm.retryLoad()
        advanceUntilIdle()
        state = vm.uiState.value
        assertTrue(state.loadState is EditorLoadState.Error)
        assertEquals(2, repository.getByIdCalls)

        // Retry after the fault clears.
        repository.failGet = null
        vm.retryLoad()
        advanceUntilIdle()
        state = vm.uiState.value
        assertEquals(EditorLoadState.Ready, state.loadState)
        assertEquals(EditorMode.PREVIEW, state.mode)
        assertEquals(note.title, state.title)
        assertEquals(note.content, state.content)
        assertEquals(3, repository.getByIdCalls)
        assertTrue(state.canDelete)
    }

    @Test
    fun backOnFailedLoadClosesWithoutConfirmation() = runTest {
        repository.failGet = IllegalStateException("boom")
        val vm = editorViewModel()
        vm.open("some-id", 907L)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.loadState is EditorLoadState.Error)
        vm.requestBack()
        assertTrue(vm.uiState.value.isClosed)
        assertFalse(vm.uiState.value.showDiscardDialog)
    }

    // -- messages & terminal state ----------------------------------------------------------

    @Test
    fun consumeMessageOnlyClearsTheMatchingMessageAndNewEventsGetFreshIds() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val vm = editorViewModel()
        vm.open(note.id, 908L)
        advanceUntilIdle()
        vm.setMode(EditorMode.EDIT)
        vm.onContentChange("更新")
        vm.save()
        advanceUntilIdle()
        val first = vm.uiState.value.message
        assertNotNull(first)
        assertEquals("已保存", first!!.text)

        vm.consumeMessage(first.id + 999L)
        assertEquals(first, vm.uiState.value.message)
        vm.consumeMessage(first.id)
        assertNull(vm.uiState.value.message)

        now += 1_000L
        vm.onContentChange("再次更新")
        vm.save()
        advanceUntilIdle()
        val second = vm.uiState.value.message
        assertNotNull(second)
        assertNotEquals(first.id, second!!.id)
        assertEquals("已保存", second.text)
    }

    @Test
    fun closedNewNoteStaysClosedAndUnchangedWhenOpenIsCalledAgainWithSameEntryId() = runTest {
        val vm = editorViewModel()
        vm.open(null, 909L)
        vm.onContentChange("保存后关闭")
        vm.save()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isClosed)
        val closed = vm.uiState.value

        // Recomposition after the close must not reopen the session or reload anything.
        vm.open(null, 909L)
        advanceUntilIdle()
        assertEquals(closed, vm.uiState.value)
        vm.requestBack()
        assertEquals(closed, vm.uiState.value)
        assertEquals(1, repository.saveCalls)
    }

    @Test
    fun modeSwitchingIsIgnoredUntilTheNoteIsReady() = runTest {
        val note = existingNote()
        repository = FakeNoteRepository(listOf(note))
        val gate = CompletableDeferred<Unit>()
        repository.getGate = gate
        val vm = editorViewModel()
        vm.open(note.id, 910L)
        assertEquals(EditorMode.PREVIEW, vm.uiState.value.mode)
        vm.setMode(EditorMode.EDIT)
        assertEquals(EditorMode.PREVIEW, vm.uiState.value.mode)
        vm.onTitleChange("加载中不应生效")
        assertEquals("", vm.uiState.value.title)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(EditorLoadState.Ready, vm.uiState.value.loadState)
        vm.setMode(EditorMode.EDIT)
        assertEquals(EditorMode.EDIT, vm.uiState.value.mode)
    }
}
