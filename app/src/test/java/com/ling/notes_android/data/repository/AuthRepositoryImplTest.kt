package com.ling.notes_android.data.repository

import com.ling.notes_android.data.store.InMemoryKeyValueStore
import com.ling.notes_android.data.store.StorageKeys
import com.ling.notes_android.domain.model.AuthSession
import com.ling.notes_android.domain.model.LoginResult
import com.ling.notes_android.domain.model.ThemeMode
import com.ling.notes_android.domain.repository.AuthRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepositoryImplTest {
    private val kv = InMemoryKeyValueStore()

    @Test
    fun `demo credentials match the contract`() {
        assertEquals("ling", AuthRepository.DEMO_USERNAME)
        assertEquals("123456", AuthRepository.DEMO_PASSWORD)
        assertEquals("auth_token", StorageKeys.AUTH_TOKEN)
        assertEquals("auth_username", StorageKeys.AUTH_USERNAME)
    }

    @Test
    fun `successful login publishes a session and persists token and username`() = runTest {
        val repository = AuthRepositoryImpl(kv)
        assertNull(repository.session.value)

        val result = repository.login("ling", "123456")

        assertTrue(result is LoginResult.Success)
        val success = result as LoginResult.Success
        val session = requireNotNull(repository.session.value)
        assertEquals(AuthSession("ling", session.token), session)
        assertEquals(session, success.session)
        assertEquals("ling", session.username)
        assertTrue(session.token.startsWith("moji_"))
        assertTrue(session.token.length > "moji_".length)
        assertTrue(session.token.removePrefix("moji_").all { it in "0123456789abcdef" })
        assertEquals(session.token, kv.getString(StorageKeys.AUTH_TOKEN))
        assertEquals("ling", kv.getString(StorageKeys.AUTH_USERNAME))
    }

    @Test
    fun `login trims surrounding whitespace in the username only`() = runTest {
        val repository = AuthRepositoryImpl(kv)

        val result = repository.login("  ling \t", "123456")

        assertTrue(result is LoginResult.Success)
        assertEquals("ling", repository.session.value?.username)
        assertEquals("ling", kv.getString(StorageKeys.AUTH_USERNAME))
        assertEquals(
            "账号或密码不正确，请检查后重试",
            (repository.login("  ling", " 123456") as LoginResult.InvalidCredentials).message,
        )
        assertEquals("ling", repository.session.value?.username)
    }

    @Test
    fun `wrong credentials are rejected without creating a session or storage entries`() = runTest {
        val repository = AuthRepositoryImpl(kv)
        val badCredentials = listOf(
            "ling" to "wrong",
            "ling" to "",
            "ling" to "123456 ",
            "ling" to " 123456",
            "LING" to "123456",
            "admin" to "123456",
            "" to "123456",
            "ling" to "1234567",
            "lin" to "123456",
        )

        for ((username, password) in badCredentials) {
            val result = repository.login(username, password)
            assertTrue(
                "expected InvalidCredentials for [" + username + "] / [" + password + "] but was " + result,
                result is LoginResult.InvalidCredentials,
            )
            val failure = result as LoginResult.InvalidCredentials
            assertEquals("账号或密码不正确，请检查后重试", failure.message)
        }

        assertNull(repository.session.value)
        assertFalse(kv.contains(StorageKeys.AUTH_TOKEN))
        assertFalse(kv.contains(StorageKeys.AUTH_USERNAME))
        assertTrue(kv.snapshot().isEmpty())
    }

    @Test
    fun `failed login never replaces an existing session or stored token`() = runTest {
        val repository = AuthRepositoryImpl(kv)
        repository.login("ling", "123456")
        val sessionBefore = requireNotNull(repository.session.value)
        val storedTokenBefore = kv.getString(StorageKeys.AUTH_TOKEN)

        val results = listOf(
            repository.login("ling", "bad"),
            repository.login("other", "123456"),
            repository.login("", ""),
        )

        for (result in results) {
            assertTrue(result is LoginResult.InvalidCredentials)
        }
        assertEquals(sessionBefore, repository.session.value)
        assertEquals(storedTokenBefore, kv.getString(StorageKeys.AUTH_TOKEN))
        assertEquals("ling", kv.getString(StorageKeys.AUTH_USERNAME))
    }

    @Test
    fun `session is restored from storage by a new instance`() = runTest {
        val first = AuthRepositoryImpl(kv)
        first.login("ling", "123456")
        val session = requireNotNull(first.session.value)

        // A fresh repository instance simulates the next process start.
        val second = AuthRepositoryImpl(kv)

        assertEquals(session, second.session.value)
        assertEquals("ling", second.session.value?.username)
        assertEquals(session.token, second.session.value?.token)
    }

    @Test
    fun `every successful login issues a fresh moji token and persists the latest one`() = runTest {
        val repository = AuthRepositoryImpl(kv)

        val first = (repository.login("ling", "123456") as LoginResult.Success).session
        val second = (repository.login("ling", "123456") as LoginResult.Success).session

        assertNotEquals(first.token, second.token)
        assertTrue(first.token.startsWith("moji_"))
        assertTrue(second.token.startsWith("moji_"))
        assertEquals(second, repository.session.value)
        assertEquals(second.token, kv.getString(StorageKeys.AUTH_TOKEN))
        assertEquals(second, AuthRepositoryImpl(kv).session.value)
    }

    @Test
    fun `logout clears the session and persisted credentials`() = runTest {
        val repository = AuthRepositoryImpl(kv)
        repository.login("ling", "123456")
        assertNotNull(repository.session.value)
        assertTrue(kv.contains(StorageKeys.AUTH_TOKEN))

        repository.logout()

        assertNull(repository.session.value)
        assertNull(kv.getString(StorageKeys.AUTH_TOKEN))
        assertNull(kv.getString(StorageKeys.AUTH_USERNAME))
        assertFalse(kv.contains(StorageKeys.AUTH_TOKEN))
        assertFalse(kv.contains(StorageKeys.AUTH_USERNAME))
        assertNull(AuthRepositoryImpl(kv).session.value)

        // Logging out again is harmless.
        repository.logout()
        assertNull(repository.session.value)

        // Logging in again after logout works and is persisted again.
        val again = repository.login("ling", "123456")
        assertTrue(again is LoginResult.Success)
        assertNotNull(repository.session.value)
        assertNotNull(AuthRepositoryImpl(kv).session.value)
    }

    @Test
    fun `partial or blank persisted credentials do not restore a session`() {
        val tokenOnly = InMemoryKeyValueStore().apply {
            putString(StorageKeys.AUTH_TOKEN, "moji_orphan")
        }
        assertNull(AuthRepositoryImpl(tokenOnly).session.value)

        val usernameOnly = InMemoryKeyValueStore().apply {
            putString(StorageKeys.AUTH_USERNAME, "ling")
        }
        assertNull(AuthRepositoryImpl(usernameOnly).session.value)

        val blankToken = InMemoryKeyValueStore().apply {
            putString(StorageKeys.AUTH_TOKEN, "   ")
            putString(StorageKeys.AUTH_USERNAME, "ling")
        }
        assertNull(AuthRepositoryImpl(blankToken).session.value)

        val blankUsername = InMemoryKeyValueStore().apply {
            putString(StorageKeys.AUTH_TOKEN, "moji_token")
            putString(StorageKeys.AUTH_USERNAME, "  ")
        }
        assertNull(AuthRepositoryImpl(blankUsername).session.value)
    }

    @Test
    fun `injected token generator is used and persisted`() = runTest {
        val repository = AuthRepositoryImpl(kv) { "moji_fixed-for-tests" }

        val result = repository.login("ling", "123456")

        assertEquals("moji_fixed-for-tests", (result as LoginResult.Success).session.token)
        assertEquals("moji_fixed-for-tests", kv.getString(StorageKeys.AUTH_TOKEN))
        assertEquals("moji_fixed-for-tests", AuthRepositoryImpl(kv).session.value?.token)
    }

    @Test
    fun `default theme is light on a fresh store`() {
        // Listed here as part of the auth/app bootstrap contract: the app starts in light mode.
        val settings = SettingsRepositoryImpl(kv)
        assertEquals(ThemeMode.LIGHT, settings.themeMode.value)
    }
}
