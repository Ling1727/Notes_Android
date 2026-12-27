package com.ling.notes_android.data.repository

import com.ling.notes_android.data.note.MarkdownNoteStore
import com.ling.notes_android.data.note.NoteFileCodec
import com.ling.notes_android.data.seed.SeedNotes
import com.ling.notes_android.data.store.KeyValueStore
import com.ling.notes_android.data.store.StorageKeys
import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.repository.NoteRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * File-backed [NoteRepository]. Notes live in [MarkdownNoteStore] (one .md file each); the
 * StateFlow is a sorted in-memory mirror of what is on disk.
 *
 * Seeding rules:
 * - On the first refresh of a fresh install, when no note files exist and the "notes_seeded"
 *   marker is missing, the two [SeedNotes] samples are written and the marker is set.
 * - If note files already exist but the marker is missing, the files win: nothing is seeded and
 *   the marker is set so deleting all notes later can never resurrect the samples.
 * - Once the marker is set, an empty library stays empty.
 */
class NoteRepositoryImpl(
    private val store: MarkdownNoteStore,
    private val keyValueStore: KeyValueStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) : NoteRepository {
    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    override val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    /** Serialises refresh/save/delete so the published list never races with the files on disk. */
    private val mutex = Mutex()

    override suspend fun refresh() {
        mutex.withLock {
            val loaded = withContext(ioDispatcher) {
                val existing = store.readAll()
                val alreadySeeded = keyValueStore.getBoolean(StorageKeys.NOTES_SEEDED, false)
                when {
                    alreadySeeded -> existing
                    existing.isNotEmpty() -> {
                        // The user already has notes (restored/upgraded install): never duplicate
                        // them, and remember that seeding is done.
                        keyValueStore.putBoolean(StorageKeys.NOTES_SEEDED, true)
                        existing
                    }
                    else -> {
                        val samples = SeedNotes.create(clock())
                        for (sample in samples) store.write(sample)
                        keyValueStore.putBoolean(StorageKeys.NOTES_SEEDED, true)
                        samples
                    }
                }
            }
            _notes.value = sortNotes(loaded)
        }
    }

    override suspend fun getById(id: String): Note? {
        if (!NoteFileCodec.isValidId(id)) return null
        return withContext(ioDispatcher) { store.read(id) }
    }

    override suspend fun save(note: Note): Note {
        require(NoteFileCodec.isValidId(note.id)) { "Invalid note id: " + note.id }
        mutex.withLock {
            withContext(ioDispatcher) { store.write(note) }
            val merged = _notes.value.filterNot { it.id == note.id } + note
            _notes.value = sortNotes(merged)
        }
        return note
    }

    override suspend fun delete(id: String) {
        if (!NoteFileCodec.isValidId(id)) return
        mutex.withLock {
            withContext(ioDispatcher) { store.delete(id) }
            _notes.value = _notes.value.filterNot { it.id == id }
        }
    }

    private fun sortNotes(notes: List<Note>): List<Note> = notes.sortedWith(NOTE_ORDER)

    companion object {
        /** updatedAt descending, then createdAt descending, then id ascending for determinism. */
        private val NOTE_ORDER: Comparator<Note> = compareByDescending<Note> { it.updatedAt }
            .thenByDescending { it.createdAt }
            .thenBy { it.id }
    }
}
