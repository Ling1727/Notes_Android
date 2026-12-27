package com.ling.notes_android.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.repository.NoteRepository
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which pane the editor is currently showing. */
enum class EditorMode { EDIT, PREVIEW }

/** Loading phase of an existing note. A new draft is [Ready] immediately. */
sealed interface EditorLoadState {
    data object Loading : EditorLoadState
    data object Ready : EditorLoadState
    data object NotFound : EditorLoadState
    data class Error(val message: String) : EditorLoadState
}

enum class EditorMessageKind { INFO, SUCCESS, ERROR }

/** One-shot snackbar content. [id] lets the screen consume exactly the message it displayed. */
data class EditorMessage(
    val id: Long,
    val text: String,
    val kind: EditorMessageKind = EditorMessageKind.INFO,
)

/**
 * Complete UI state of the editor.
 *
 * [entryId] identifies one "open session"; [title]/[content] are the live draft and
 * [originalTitle]/[originalContent] are the last persisted values used for dirty tracking.
 * Preview always renders the live draft, including unsaved changes.
 */
data class NoteEditorUiState(
    val entryId: Long? = null,
    val noteId: String? = null,
    val isNew: Boolean = true,
    val loadState: EditorLoadState = EditorLoadState.Loading,
    val mode: EditorMode = EditorMode.EDIT,
    val title: String = "",
    val content: String = "",
    val originalTitle: String = "",
    val originalContent: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val message: EditorMessage? = null,
    /** True once the page should close; the screen turns this into a single [onClose] call. */
    val isClosed: Boolean = false,
) {
    /** True when the draft differs from the last loaded / saved values. */
    val isDirty: Boolean
        get() = title != originalTitle || content != originalContent

    /** True while a save or delete request is in flight. */
    val isBusy: Boolean
        get() = isSaving || isDeleting

    /** Title shown in preview and used for the top bar / accessibility; falls back to 无标题笔记. */
    val displayTitle: String
        get() = title.trim().ifBlank { Note.UNTITLED }

    /** Deletion is only offered for persisted notes that are fully loaded. */
    val canDelete: Boolean
        get() = !isNew && noteId != null && loadState == EditorLoadState.Ready

    /** Editing / mode switching is only possible once the note content is ready. */
    val isReady: Boolean
        get() = loadState == EditorLoadState.Ready
}

/**
 * State holder for the note detail / editor screen.
 *
 * Design notes:
 * - [open] is idempotent per [entryId]: recomposition or rotation (same entryId) never reloads
 *   or overwrites the live draft; a new entryId starts a fresh session.
 * - All repository work happens in [viewModelScope] on [ioDispatcher]; failures are mapped to
 *   user-visible messages and never crash the app.
 * - Closing is expressed as [NoteEditorUiState.isClosed], which flips to true at most once per
 *   session so the screen's onClose callback is invoked exactly once.
 */
class NoteEditorViewModel(
    private val noteRepository: NoteRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoteEditorUiState())
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var saveJob: Job? = null
    private var deleteJob: Job? = null
    private var messageSeq: Long = 0L

    /**
     * Opens an editor session. For the same [entryId] this is a no-op. For a new [entryId] it
     * cancels any in-flight work and initializes either a blank draft ([noteId] == null) or
     * loads the persisted note (default mode: preview).
     */
    fun open(noteId: String?, entryId: Long) {
        val current = _uiState.value
        if (current.entryId == entryId) return

        loadJob?.cancel()
        saveJob?.cancel()
        deleteJob?.cancel()
        loadJob = null
        saveJob = null
        deleteJob = null

        if (noteId == null) {
            _uiState.value = NoteEditorUiState(
                entryId = entryId,
                noteId = null,
                isNew = true,
                loadState = EditorLoadState.Ready,
                mode = EditorMode.EDIT,
            )
            return
        }

        _uiState.value = NoteEditorUiState(
            entryId = entryId,
            noteId = noteId,
            isNew = false,
            loadState = EditorLoadState.Loading,
            mode = EditorMode.PREVIEW,
        )
        startLoad(entryId = entryId, noteId = noteId)
    }

    private fun startLoad(entryId: Long, noteId: String) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val result: Result<Note?> = try {
                Result.success(withContext(ioDispatcher) { noteRepository.getById(noteId) })
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                Result.failure(error)
            }
            val current = _uiState.value
            if (current.entryId != entryId || current.isClosed) return@launch
            result.fold(
                onSuccess = { note ->
                    if (note == null) {
                        _uiState.update {
                            it.copy(
                                loadState = EditorLoadState.NotFound,
                                isNew = false,
                                noteId = noteId,
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                noteId = note.id,
                                isNew = false,
                                loadState = EditorLoadState.Ready,
                                mode = EditorMode.PREVIEW,
                                title = note.title,
                                content = note.content,
                                originalTitle = note.title,
                                originalContent = note.content,
                                createdAt = note.createdAt,
                                updatedAt = note.updatedAt,
                            )
                        }
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(loadState = EditorLoadState.Error(MSG_LOAD_FAILED))
                    }
                },
            )
        }
    }

    /** Retries a failed (or missing-note) load for the current session. */
    fun retryLoad() {
        val current = _uiState.value
        if (current.isClosed || current.isNew || current.isBusy) return
        if (current.loadState == EditorLoadState.Ready || current.loadState == EditorLoadState.Loading) return
        val entryId = current.entryId ?: return
        val noteId = current.noteId ?: return
        _uiState.update { it.copy(loadState = EditorLoadState.Loading) }
        startLoad(entryId = entryId, noteId = noteId)
    }

    // -- Draft editing ------------------------------------------------------------------------

    fun onTitleChange(value: String) {
        val current = _uiState.value
        if (current.isClosed || !current.isReady || current.isBusy) return
        // Titles are single-line: newlines (e.g. from paste) collapse to spaces.
        val sanitized = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        if (sanitized == current.title) return
        _uiState.update { it.copy(title = sanitized) }
    }

    fun onContentChange(value: String) {
        val current = _uiState.value
        if (current.isClosed || !current.isReady || current.isBusy) return
        if (value == current.content) return
        // Body is stored exactly as typed so Markdown formatting is never destroyed.
        _uiState.update { it.copy(content = value) }
    }

    fun setMode(mode: EditorMode) {
        val current = _uiState.value
        if (current.isClosed || !current.isReady || current.isBusy) return
        if (current.mode == mode) return
        _uiState.update { it.copy(mode = mode) }
    }

    // -- Save ---------------------------------------------------------------------------------

    /**
     * Validates and persists the draft.
     * - Both title and body blank -> validation message, nothing saved.
     * - Blank title with a body -> saved as 无标题笔记.
     * - New note -> closes after a successful save.
     * - Existing note -> stays on the page, switches to preview and reports 已保存.
     * Repeated taps while a save is in flight are ignored.
     */
    fun save() {
        val current = _uiState.value
        if (current.isClosed || current.isBusy || !current.isReady) return
        if (current.title.isBlank() && current.content.isBlank()) {
            _uiState.update {
                it.copy(
                    message = nextMessage(MSG_EMPTY, EditorMessageKind.INFO),
                    showDiscardDialog = false,
                    showDeleteDialog = false,
                )
            }
            return
        }
        val entryId = current.entryId ?: return
        val wasNew = current.isNew
        val now = clock()
        val normalizedTitle = current.title.trim().ifBlank { Note.UNTITLED }
        val note = Note(
            id = if (wasNew) UUID.randomUUID().toString() else (current.noteId ?: UUID.randomUUID().toString()),
            title = normalizedTitle,
            content = current.content,
            createdAt = current.createdAt ?: now,
            updatedAt = now,
        )

        _uiState.update {
            it.copy(isSaving = true, showDiscardDialog = false, showDeleteDialog = false)
        }
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            val result: Result<Note> = try {
                Result.success(withContext(ioDispatcher) { noteRepository.save(note) })
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                Result.failure(error)
            }
            val latest = _uiState.value
            if (latest.entryId != entryId || latest.isClosed) return@launch
            result.fold(
                onSuccess = { saved ->
                    val savedTitle = saved.title
                    val savedContent = saved.content
                    _uiState.update { state ->
                        state.copy(
                            isSaving = false,
                            isNew = false,
                            noteId = saved.id,
                            title = savedTitle,
                            content = savedContent,
                            originalTitle = savedTitle,
                            originalContent = savedContent,
                            createdAt = saved.createdAt,
                            updatedAt = saved.updatedAt,
                            mode = EditorMode.PREVIEW,
                            showDiscardDialog = false,
                            showDeleteDialog = false,
                            message = nextMessage(MSG_SAVED, EditorMessageKind.SUCCESS),
                            // A brand-new note is closed right after its first successful save.
                            isClosed = wasNew || state.isClosed,
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            message = nextMessage(MSG_SAVE_FAILED, EditorMessageKind.ERROR),
                        )
                    }
                },
            )
        }
    }

    // -- Back / discard / close ---------------------------------------------------------------

    /**
     * Handles the top-bar back arrow and the system back gesture.
     * Dirty drafts ask for confirmation; clean drafts close immediately. If a dialog is
     * already showing, back dismisses the dialog instead.
     */
    fun requestBack() {
        val current = _uiState.value
        if (current.isClosed || current.isBusy) return
        if (current.showDiscardDialog) {
            _uiState.update { it.copy(showDiscardDialog = false) }
            return
        }
        if (current.showDeleteDialog) {
            _uiState.update { it.copy(showDeleteDialog = false) }
            return
        }
        if (current.isReady && current.isDirty) {
            _uiState.update { it.copy(showDiscardDialog = true) }
        } else {
            closeNow()
        }
    }

    fun dismissDiscardDialog() {
        val current = _uiState.value
        if (current.isClosed || current.isBusy || !current.showDiscardDialog) return
        _uiState.update { it.copy(showDiscardDialog = false) }
    }

    /** "放弃" on the unsaved-changes dialog: discard the draft and close without saving. */
    fun confirmDiscard() {
        val current = _uiState.value
        if (current.isClosed) return
        _uiState.update { it.copy(showDiscardDialog = false, showDeleteDialog = false) }
        closeNow()
    }

    private fun closeNow() {
        val current = _uiState.value
        if (current.isClosed) return
        loadJob?.cancel()
        loadJob = null
        _uiState.update {
            if (it.isClosed) {
                it
            } else {
                it.copy(isClosed = true, showDiscardDialog = false, showDeleteDialog = false)
            }
        }
    }

    // -- Delete -------------------------------------------------------------------------------

    /** Opens the delete confirmation dialog. Only available for persisted notes. */
    fun requestDelete() {
        val current = _uiState.value
        if (current.isClosed || current.isBusy || !current.canDelete) return
        _uiState.update { it.copy(showDeleteDialog = true) }
    }

    fun dismissDeleteDialog() {
        val current = _uiState.value
        if (current.isClosed || current.isBusy || !current.showDeleteDialog) return
        _uiState.update { it.copy(showDeleteDialog = false) }
    }

    /** "删除" on the confirmation dialog: deletes and closes once; failures keep the page open. */
    fun confirmDelete() {
        val current = _uiState.value
        if (current.isClosed || current.isBusy || !current.canDelete) return
        val entryId = current.entryId ?: return
        val noteId = current.noteId ?: return
        _uiState.update { it.copy(showDeleteDialog = false, isDeleting = true) }
        deleteJob?.cancel()
        deleteJob = viewModelScope.launch {
            val result: Result<Unit> = try {
                withContext(ioDispatcher) { noteRepository.delete(noteId) }
                Result.success(Unit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                Result.failure(error)
            }
            val latest = _uiState.value
            if (latest.entryId != entryId || latest.isClosed) return@launch
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            isClosed = true,
                            showDiscardDialog = false,
                            showDeleteDialog = false,
                            message = nextMessage(MSG_DELETED, EditorMessageKind.SUCCESS),
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            message = nextMessage(MSG_DELETE_FAILED, EditorMessageKind.ERROR),
                        )
                    }
                },
            )
        }
    }

    // -- Snackbar messages --------------------------------------------------------------------

    /** Clears [message] once the screen has shown it (matching id prevents dropping a newer one). */
    fun consumeMessage(id: Long) {
        _uiState.update { state ->
            if (state.message?.id == id) state.copy(message = null) else state
        }
    }

    private fun nextMessage(text: String, kind: EditorMessageKind): EditorMessage {
        messageSeq += 1L
        return EditorMessage(id = messageSeq, text = text, kind = kind)
    }

    companion object {
        const val MSG_EMPTY = "写点什么再保存吧"
        const val MSG_SAVED = "已保存"
        const val MSG_SAVE_FAILED = "保存失败，请重试"
        const val MSG_DELETE_FAILED = "删除失败，请重试"
        const val MSG_DELETED = "已删除"
        const val MSG_LOAD_FAILED = "加载失败，请重试"
    }
}
