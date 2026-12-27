package com.ling.notes_android.domain.model

/**
 * A single Markdown note owned by the user.
 *
 * [content] is the raw Markdown body without front matter. [title] may be blank, in which case
 * [displayTitle] falls back to [UNTITLED]. Timestamps are epoch milliseconds.
 */
data class Note(
    val id: String,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val displayTitle: String
        get() = title.ifBlank { UNTITLED }

    companion object {
        const val UNTITLED = "无标题笔记"
    }
}
