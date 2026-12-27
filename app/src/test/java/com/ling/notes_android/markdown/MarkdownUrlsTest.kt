package com.ling.notes_android.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the link URL policy used by the Markdown renderer. */
class MarkdownUrlsTest {

    @Test
    fun allowsHttpHttpsAndMailto() {
        assertTrue(MarkdownUrls.isSafeForOpening("https://example.com"))
        assertTrue(MarkdownUrls.isSafeForOpening("http://example.com/a?b=c#d"))
        assertTrue(MarkdownUrls.isSafeForOpening("HTTPS://EXAMPLE.COM"))
        assertTrue(MarkdownUrls.isSafeForOpening("mailto:ling@example.com"))
        assertTrue(MarkdownUrls.isSafeForOpening("  https://example.com/path  "))
        assertTrue(MarkdownUrls.isSafeForOpening("https://example.com/中文路径"))
    }

    @Test
    fun rejectsDangerousOrUnsupportedSchemes() {
        val rejected = listOf(
            "",
            "   ",
            "javascript:alert(1)",
            "JavaScript:alert(1)",
            "file:///etc/passwd",
            "data:text/html,<script>alert(1)</script>",
            "intent://scan/#Intent;scheme=zxing;end",
            "content://media/1",
            "ftp://example.com",
            "//example.com",
            "example.com",
            "https://",
            "http://",
            "mailto:",
            "mailto:   ",
            "https://exa mple.com",
            "https://example.com/\nnext",
            "java\tscript:alert(1)",
            "vbscript:msgbox(1)",
        )
        rejected.forEach { url ->
            assertFalse("should reject: " + url, MarkdownUrls.isSafeForOpening(url))
        }
    }

    @Test
    fun sanitizeTrimsAndRejectsUnsafeUrls() {
        assertEquals("https://example.com", MarkdownUrls.sanitize("  https://example.com  "))
        assertNull(MarkdownUrls.sanitize("javascript:alert(1)"))
        assertNull(MarkdownUrls.sanitize(""))
    }
}
