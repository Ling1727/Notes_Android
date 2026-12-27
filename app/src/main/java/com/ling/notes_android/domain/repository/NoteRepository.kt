package com.ling.notes_android.domain.repository

import com.ling.notes_android.domain.model.Note
import kotlinx.coroutines.flow.StateFlow

/**
 * Single source of truth for notes.
 *
 * [notes] is always ordered by updatedAt descending; equal timestamps fall back to createdAt
 * descending and then id ascending, which keeps the order deterministic.
 */
interface NoteRepository {
    val notes: StateFlow<List<Note>>

    /**
     * Reloads notes from storage. On the very first launch this seeds the two sample notes and
     * records a persistent marker so deleting every note never re-creates them.
     */
    suspend fun refresh()

    /** Reads a note straight from storage, so the returned content is always the complete body. */
    suspend fun getById(id: String): Note?

    /** Inserts or replaces [note] and publishes it to [notes] immediately. Returns what was stored. */
    suspend fun save(note: Note): Note

    /** Deletes a note; a missing (or invalid) id is ignored safely. */
    suspend fun delete(id: String)
}
