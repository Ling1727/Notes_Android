package com.ling.notes_android.data.note

import com.ling.notes_android.domain.model.Note
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * File-backed note store: one self-contained Markdown file per note inside the notes directory
 * (the app uses filesDir/notes).
 *
 * - Writes go to a temporary sibling file first and are then renamed over the target, so readers
 *   never observe a half-written note. On Android (POSIX) the rename replaces the target
 *   atomically; the extra fallback below only matters on filesystems (e.g. Windows) that refuse
 *   to rename over an existing file.
 * - Reads list only "*.md" files whose name is a valid id and silently skip files that fail to
 *   decode or cannot be read; one corrupt file never breaks loading the rest.
 * - Ids are validated before they are turned into file names, so "../" style ids can never
 *   touch anything outside the notes directory.
 */
class MarkdownNoteStore(
    private val directory: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Reads every valid note. Corrupt files and unrelated files are skipped. */
    suspend fun readAll(): List<Note> = withContext(ioDispatcher) { readAllBlocking() }

    /** Reads a single note, or null when it is missing, unreadable or corrupt. */
    suspend fun read(id: String): Note? = withContext(ioDispatcher) {
        if (!NoteFileCodec.isValidId(id)) return@withContext null
        readFileBlocking(id)
    }

    /**
     * Persists the note atomically. Throws [IllegalArgumentException] for an invalid id and
     * [IOException] when the directory or file cannot be written.
     */
    suspend fun write(note: Note) {
        withContext(ioDispatcher) { writeBlocking(note) }
    }

    /** Deletes a note. Missing notes and invalid ids are ignored. */
    suspend fun delete(id: String) {
        withContext(ioDispatcher) { deleteBlocking(id) }
    }

    private fun readAllBlocking(): List<Note> {
        val files: Array<File> = try {
            if (!directory.isDirectory) return emptyList()
            directory.listFiles { file -> file.isFile && file.name.endsWith(EXTENSION) }
                ?: return emptyList()
        } catch (error: SecurityException) {
            return emptyList()
        }
        val notes = ArrayList<Note>(files.size)
        for (file in files) {
            val id = file.name.removeSuffix(EXTENSION)
            if (!NoteFileCodec.isValidId(id)) continue
            readFileBlocking(id)?.let { notes.add(it) }
        }
        return notes
    }

    private fun readFileBlocking(id: String): Note? {
        if (!NoteFileCodec.isValidId(id)) return null
        val file = File(directory, id + EXTENSION)
        return try {
            if (!file.isFile) return null
            NoteFileCodec.decode(file.readText(Charsets.UTF_8), expectedId = id)
        } catch (error: Exception) {
            // Corrupt or unreadable files are skipped; one bad note must not break the library.
            null
        }
    }

    private fun writeBlocking(note: Note) {
        require(NoteFileCodec.isValidId(note.id)) { "Invalid note id: " + note.id }
        ensureDirectory()
        val encoded = NoteFileCodec.encode(note)
        val target = File(directory, note.id + EXTENSION)
        val temp = File(directory, note.id + EXTENSION + TEMP_SUFFIX)
        try {
            temp.writeText(encoded, Charsets.UTF_8)
            // Fast path: atomic replace on Android/POSIX (and for brand new files elsewhere).
            if (temp.renameTo(target)) return
            // Fallback for filesystems that refuse to rename over an existing target.
            if (target.exists() && !target.delete()) {
                throw IOException("Unable to replace existing note file: " + target.name)
            }
            if (!temp.renameTo(target)) {
                // Last resort when renames are unsupported: overwrite in place, drop the temp.
                target.writeText(encoded, Charsets.UTF_8)
                temp.delete()
            }
        } catch (error: IOException) {
            temp.delete()
            throw error
        }
    }

    private fun deleteBlocking(id: String) {
        if (!NoteFileCodec.isValidId(id)) return
        val file = File(directory, id + EXTENSION)
        try {
            if (file.exists() && !file.delete() && file.exists()) {
                throw IOException("Unable to delete note file: " + file.name)
            }
        } catch (error: SecurityException) {
            throw IOException("Unable to delete note file: " + file.name, error)
        }
    }

    private fun ensureDirectory() {
        if (directory.isDirectory) return
        if (!directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Unable to create notes directory: " + directory.path)
        }
    }

    companion object {
        const val EXTENSION = ".md"
        private const val TEMP_SUFFIX = ".tmp"
    }
}
