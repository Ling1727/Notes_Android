package com.ling.notes_android.markdown

import java.util.Locale

/**
 * URL policy for links found in Markdown content.
 *
 * Only explicit, safe URI schemes are allowed to be handed to the platform handler.
 * Everything else (javascript:, file:, data:, intent:, content:, missing scheme, ...) is
 * rejected so a malicious note can never trigger an arbitrary intent or local file access.
 */
object MarkdownUrls {
    private val SAFE_SCHEMES = setOf("http", "https", "mailto")

    /** Returns true when [url] is an absolute http(s)/mailto URI that is safe to open. */
    fun isSafeForOpening(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.any { it.isISOControl() || it.isWhitespace() }) return false
        val schemeEnd = trimmed.indexOf(':')
        if (schemeEnd <= 0) return false
        val scheme = trimmed.substring(0, schemeEnd).lowercase(Locale.ROOT)
        if (scheme !in SAFE_SCHEMES) return false
        val rest = trimmed.substring(schemeEnd + 1)
        return when (scheme) {
            "http", "https" -> rest.startsWith("//") && rest.length > 2
            "mailto" -> rest.isNotBlank()
            else -> false
        }
    }

    /** Returns the trimmed URL when it is safe to open, otherwise null. */
    fun sanitize(url: String): String? = url.trim().takeIf { isSafeForOpening(it) }
}
