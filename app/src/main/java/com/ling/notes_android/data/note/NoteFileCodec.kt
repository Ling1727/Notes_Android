package com.ling.notes_android.data.note

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.ling.notes_android.domain.model.Note

/**
 * Self-contained Markdown file codec: YAML-style front matter followed by the raw body.
 *
 * File layout (UTF-8, LF line endings):
 * ```
 * ---
 * id: "welcome-to-moji"
 * title: "欢迎来到墨记"
 * createdAt: 1700000000000
 * updatedAt: 1700000000000
 * ---
 * <raw Markdown body>
 * ```
 *
 * The id and title values are JSON string literals, so quotes, backslashes, tabs, newlines, emoji
 * and control characters survive a round trip; timestamps are plain epoch milliseconds. The
 * decoder splits at the first closing "---" line: everything after the single newline that
 * follows the closing delimiter is the body, character for character. The body may therefore be
 * empty, start with "---", contain front-matter-looking blocks, or keep any leading/trailing
 * blank lines.
 */
object NoteFileCodec {
    const val DELIMITER = "---"

    private const val BOM = "\uFEFF"
    private const val KEY_ID = "id"
    private const val KEY_TITLE = "title"
    private const val KEY_CREATED_AT = "createdAt"
    private const val KEY_UPDATED_AT = "updatedAt"

    /** Only these ASCII characters are legal in a note id; dots and slashes are not. */
    private val ID_PATTERN = Regex("[A-Za-z0-9_-]+")

    private val gson = Gson()

    /** True when the id consists solely of ASCII letters, digits, underscore and hyphen. */
    fun isValidId(id: String): Boolean = ID_PATTERN.matches(id)

    /** Serialises the note to the on-disk format. Rejects ids that are unsafe as file names. */
    fun encode(note: Note): String {
        require(isValidId(note.id)) { "Invalid note id: " + note.id }
        return buildString {
            append(DELIMITER).append('\n')
            append(KEY_ID).append(": ").append(gson.toJson(note.id)).append('\n')
            append(KEY_TITLE).append(": ").append(gson.toJson(note.title)).append('\n')
            append(KEY_CREATED_AT).append(": ").append(note.createdAt).append('\n')
            append(KEY_UPDATED_AT).append(": ").append(note.updatedAt).append('\n')
            append(DELIMITER).append('\n')
            append(note.content)
        }
    }

    /**
     * Parses a note file. Returns null for anything that is not a decodable note file: no front
     * matter, an unterminated block, missing or malformed fields, an invalid id, or (when
     * expectedId is non-null) an id that does not match the expected file id.
     */
    fun decode(raw: String, expectedId: String? = null): Note? {
        val text = if (raw.startsWith(BOM)) raw.substring(1) else raw
        val firstLineEnd = text.indexOf('\n')
        if (firstLineEnd < 0) return null
        if (text.substring(0, firstLineEnd).trimEnd() != DELIMITER) return null

        var cursor = firstLineEnd + 1
        while (cursor <= text.length) {
            val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
            val line = text.substring(cursor, lineEnd).trimEnd()
            if (line == DELIMITER) {
                val header = text.substring(firstLineEnd + 1, cursor)
                val bodyStart = if (lineEnd < text.length) lineEnd + 1 else text.length
                return decodeNote(text, header, bodyStart, expectedId)
            }
            if (lineEnd >= text.length) break
            cursor = lineEnd + 1
        }
        return null
    }

    private fun decodeNote(text: String, header: String, bodyStart: Int, expectedId: String?): Note? {
        val fields = HashMap<String, String>()
        for (rawLine in header.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val key = line.substring(0, colon).trim()
            val value = line.substring(colon + 1).trim()
            if (key.isNotEmpty()) fields[key] = value
        }

        val id = fields[KEY_ID]?.let(::decodeString) ?: return null
        if (!isValidId(id)) return null
        if (expectedId != null && id != expectedId) return null
        val title = fields[KEY_TITLE]?.let(::decodeString) ?: return null
        val createdAt = fields[KEY_CREATED_AT]?.toLongOrNull() ?: return null
        val updatedAt = fields[KEY_UPDATED_AT]?.toLongOrNull() ?: return null
        val content = if (bodyStart >= text.length) "" else text.substring(bodyStart)

        return Note(
            id = id,
            title = title,
            content = content,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    /**
     * Decodes a front-matter value: a JSON string literal when quoted, otherwise the trimmed raw
     * text (hand-edited files may omit the quotes). A malformed quoted literal is treated as a
     * corrupt file by returning null.
     */
    private fun decodeString(raw: String): String? {
        val value = raw.trim()
        // Unquoted values are accepted for hand-edited files; anything touching a double quote must
        // be a complete, parseable JSON string literal or the file is treated as corrupt.
        if (value.startsWith("\"") || value.endsWith("\"")) {
            if (value.length < 2 || !value.endsWith("\"")) return null
            return try {
                val element = JsonParser.parseString(value)
                if (element.isJsonPrimitive && element.asJsonPrimitive.isString) element.asString else null
            } catch (error: RuntimeException) {
                null
            }
        }
        return value
    }
}
