package com.ling.notes_android.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteModelTest {
    private val note = Note(id = "id", title = "标题", content = "正文", createdAt = 1L, updatedAt = 2L)

    @Test
    fun `displayTitle uses the title when present`() {
        assertEquals("标题", note.displayTitle)
        assertEquals("  保留空格  ", note.copy(title = "  保留空格  ").displayTitle)
    }

    @Test
    fun `displayTitle falls back to UNTITLED for blank titles`() {
        assertEquals("无标题笔记", Note.UNTITLED)
        assertEquals("无标题笔记", note.copy(title = "").displayTitle)
        assertEquals("无标题笔记", note.copy(title = "   \t\n ").displayTitle)
    }

    @Test
    fun `note equality covers every field`() {
        assertEquals(note, note.copy())
        assertNotEquals(note, note.copy(content = "别的正文"))
        assertNotEquals(note, note.copy(updatedAt = 3L))
    }

    @Test
    fun `theme modes are exactly light and dark`() {
        assertEquals(listOf(ThemeMode.LIGHT, ThemeMode.DARK), ThemeMode.values().toList())
    }

    @Test
    fun `login result exposes the default message and the success session`() {
        val invalid = LoginResult.InvalidCredentials()
        assertEquals("账号或密码不正确，请检查后重试", invalid.message)
        assertEquals("自定义错误", LoginResult.InvalidCredentials("自定义错误").message)

        val session = AuthSession("ling", "moji_x")
        assertEquals("ling", session.username)
        assertEquals("moji_x", session.token)
        assertEquals(LoginResult.Success(session), LoginResult.Success(AuthSession("ling", "moji_x")))
        assertTrue(LoginResult.Success(session) != invalid)
    }

    @Test
    fun `sync result carries counts timestamps and a reason message`() {
        val success: SyncResult = SyncResult.Success(uploaded = 2, downloaded = 3, syncedAt = 99L)
        assertEquals(SyncResult.Success(2, 3, 99L), success)
        assertEquals(2, (success as SyncResult.Success).uploaded)
        assertEquals(3, success.downloaded)
        assertEquals(99L, success.syncedAt)

        val failure: SyncResult = SyncResult.Failure("网络连接异常")
        assertEquals("网络连接异常", (failure as SyncResult.Failure).message)

        assertEquals(SyncResult.NotConfigured, SyncResult.NotConfigured)
        assertNotEquals(SyncResult.NotConfigured, SyncResult.Failure("x"))
    }
}
