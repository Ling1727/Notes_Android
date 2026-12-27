package com.ling.notes_android.network

import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.repository.NoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory [NoteRepository] for network tests. It records refresh/save calls so SyncManager's
 * orchestration can be asserted without touching the filesystem.
 */
class FakeNoteRepository(initialNotes: List<Note> = emptyList()) : NoteRepository {
    private val _notes = MutableStateFlow(sort(initialNotes))
    override val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    var refreshCount: Int = 0
    var refreshError: Throwable? = null
    var saveError: Throwable? = null
    val savedNotes: MutableList<Note> = mutableListOf()

    override suspend fun refresh() {
        refreshCount++
        refreshError?.let { throw it }
    }

    override suspend fun getById(id: String): Note? = _notes.value.firstOrNull { it.id == id }

    override suspend fun save(note: Note): Note {
        saveError?.let { throw it }
        savedNotes += note
        _notes.value = sort(_notes.value.filterNot { it.id == note.id } + note)
        return note
    }

    override suspend fun delete(id: String) {
        _notes.value = _notes.value.filterNot { it.id == id }
    }

    private fun sort(notes: List<Note>): List<Note> = notes.sortedWith(
        compareByDescending<Note> { it.updatedAt }
            .thenByDescending { it.createdAt }
            .thenBy { it.id },
    )
}

/**
 * Fake [SyncApi] for unit tests. GET returns the supplied list exactly as given (duplicates
 * preserved, so de-duplication can be tested); PUT records the call and updates the fake server.
 * Errors can be injected to exercise SyncManager's failure mapping; no network is involved.
 */
class FakeSyncApi(remoteNotes: List<NoteDto> = emptyList()) : SyncApi {
    /** What GET api/v1/notes returns, in the exact order supplied (duplicates preserved). */
    val remoteList: MutableList<NoteDto> = remoteNotes.toMutableList()

    /** Last-write-wins fake server state, keyed by id. */
    val remote: LinkedHashMap<String, NoteDto> = LinkedHashMap<String, NoteDto>().apply {
        for (note in remoteNotes) note.id?.let { put(it, note) }
    }

    var getCount: Int = 0
    val putCalls: MutableList<Pair<String, NoteDto>> = mutableListOf()
    val getNoteCalls: MutableList<String> = mutableListOf()
    val deleteCalls: MutableList<String> = mutableListOf()

    var getNotesError: Throwable? = null
    var putError: Throwable? = null
    var onGetNotes: (suspend () -> List<NoteDto>)? = null

    override suspend fun getNotes(): List<NoteDto> {
        getCount++
        getNotesError?.let { throw it }
        onGetNotes?.let { return it() }
        return remoteList.toList()
    }

    override suspend fun getNote(id: String): NoteDto {
        getNoteCalls += id
        getNotesError?.let { throw it }
        return remote[id] ?: throw IllegalStateException("FakeSyncApi has no remote note " + id)
    }

    override suspend fun putNote(id: String, note: NoteDto): NoteDto {
        putCalls += id to note
        putError?.let { throw it }
        remote[id] = note
        remoteList.removeAll { it.id == id }
        remoteList += note
        return note
    }

    override suspend fun deleteNote(id: String) {
        deleteCalls += id
        remote.remove(id)
        remoteList.removeAll { it.id == id }
    }
}
