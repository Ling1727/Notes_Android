package com.ling.notes_android.data.repository

import com.ling.notes_android.data.store.KeyValueStore
import com.ling.notes_android.data.store.StorageKeys
import com.ling.notes_android.domain.model.AuthSession
import com.ling.notes_android.domain.model.LoginResult
import com.ling.notes_android.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Fixed demo account (ling / 123456) backed by [KeyValueStore] (MMKV in production).
 *
 * The session is restored synchronously from storage in the constructor, so a fresh process is
 * signed in again without any network round-trip. Tokens are opaque random strings prefixed with
 * "moji_"; they are stored under "auth_token" together with "auth_username".
 *
 * @param tokenGenerator injectable token factory (tests may pin the value); defaults to
 *   [generateToken].
 */
class AuthRepositoryImpl(
    private val keyValueStore: KeyValueStore,
    private val tokenGenerator: () -> String = { generateToken() },
) : AuthRepository {
    private val _session = MutableStateFlow(restoreSession())
    override val session: StateFlow<AuthSession?> = _session.asStateFlow()

    override suspend fun login(username: String, password: String): LoginResult {
        val account = username.trim()
        if (account != AuthRepository.DEMO_USERNAME || password != AuthRepository.DEMO_PASSWORD) {
            // Never touch the current session or the stored credentials on a failed attempt.
            return LoginResult.InvalidCredentials()
        }
        val token = tokenGenerator()
        val newSession = AuthSession(username = account, token = token)
        keyValueStore.putString(StorageKeys.AUTH_USERNAME, account)
        keyValueStore.putString(StorageKeys.AUTH_TOKEN, token)
        _session.value = newSession
        return LoginResult.Success(newSession)
    }

    override fun logout() {
        keyValueStore.remove(StorageKeys.AUTH_TOKEN)
        keyValueStore.remove(StorageKeys.AUTH_USERNAME)
        _session.value = null
    }

    private fun restoreSession(): AuthSession? {
        val token = keyValueStore.getString(StorageKeys.AUTH_TOKEN)?.takeIf { it.isNotBlank() } ?: return null
        val username = keyValueStore.getString(StorageKeys.AUTH_USERNAME)?.takeIf { it.isNotBlank() } ?: return null
        return AuthSession(username = username, token = token)
    }

    companion object {
        const val TOKEN_PREFIX = "moji_"

        /** Creates a random opaque token with the "moji_" prefix. */
        fun generateToken(): String =
            TOKEN_PREFIX + UUID.randomUUID().toString().replace("-", "")
    }
}
