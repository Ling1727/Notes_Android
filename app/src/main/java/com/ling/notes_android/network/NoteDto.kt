package com.ling.notes_android.network

import com.google.gson.annotations.SerializedName
import com.ling.notes_android.data.note.NoteFileCodec
import com.ling.notes_android.domain.model.Note

/**
 * Wire representation of a note for the reserved sync backend.
 *
 * String fields are nullable on purpose: Gson bypasses Kotlin null-safety, so a payload such as
 * {"title": null} would otherwise inject null into the non-null domain model. Mapping through
 * [toNoteOrNull] normalises nulls to empty strings and rejects unsafe ids.
 */
data class NoteDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("createdAt") val createdAt: Long = 0L,
    @SerializedName("updatedAt") val updatedAt: Long = 0L,
)

/** Maps a domain note to its wire representation. */
fun Note.toDto(): NoteDto = NoteDto(
    id = id,
    title = title,
    content = content,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

/**
 * Maps a wire DTO to a domain note, or null when the payload is unusable (missing id or an id
 * that is not safe to use as a file name). Missing title/content become empty strings.
 */
fun NoteDto.toNoteOrNull(): Note? {
    val safeId = id ?: return null
    if (!NoteFileCodec.isValidId(safeId)) return null
    return Note(
        id = safeId,
        title = title.orEmpty(),
        content = content.orEmpty(),
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

/** Like [toNoteOrNull] but throws [IllegalArgumentException] for an unusable payload. */
fun NoteDto.toNote(): Note =
    requireNotNull(toNoteOrNull()) { "Invalid note payload: id=" + id }
