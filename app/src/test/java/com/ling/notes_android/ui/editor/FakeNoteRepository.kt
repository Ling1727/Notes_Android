package com.ling.notes_android.ui.editor

import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.repository.NoteRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * In-memory [NoteRepository] for editor ViewModel tests.
 *
 * - Counts and records every call so tests can assert idempotency / duplicate-tap protection.
 * - Optional [getGate] / [saveGate] / [deleteGate] let a test keep a repository call "in flight"
 *   while it inspects intermediate state.
 * - Optional failure hooks ([failGet] / [failSave] / [failDelete]) simulate I/O errors.
 */
internal class FakeNoteRepository(initial: List<Note> = emptyList()) : NoteRepository {
    private val store = LinkedHashMap<String, Note>()
    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    override val notes: StateFlow<List<Note>> = _notes

    var getByIdCalls: Int = 0
        private set
    var saveCalls: Int = 0
        private set
    var deleteCalls: Int = 0
        private set
    val savedNotes: MutableList<Note> = mutableListOf()
    val deletedIds: MutableList<String> = mutableListOf()

    var failGet: Throwable? = null
    var failSave: Throwable? = null
    var failDelete: Throwable? = null

    var getGate: CompletableDeferred<Unit>? = null
    var saveGate: CompletableDeferred<Unit>? = null
    var deleteGate: CompletableDeferred<Unit>? = null

    init {
        initial.forEach { store[it.id] = it }
        publish()
    }

    val noteCount: Int
        get() = store.size

    fun note(id: String): Note? = store[id]

    override suspend fun refresh() {
        publish()
    }

    override suspend fun getById(id: String): Note? {
        getByIdCalls += 1
        getGate?.await()
        failGet?.let { throw it }
        return store[id]
    }

    override suspend fun save(note: Note): Note {
        saveCalls += 1
        savedNotes += note
        saveGate?.await()
        failSave?.let { throw it }
        store[note.id] = note
        publish()
        return note
    }

    override suspend fun delete(id: String) {
        deleteCalls += 1
        deletedIds += id
        deleteGate?.await()
        failDelete?.let { throw it }
        store.remove(id)
        publish()
    }

    private fun publish() {
        _notes.value = store.values.sortedWith(
            compareByDescending<Note> { it.updatedAt }
                .thenByDescending { it.createdAt }
                .thenBy { it.id },
        )
    }
}
