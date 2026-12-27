package com.ling.notes_android.domain.repository

import com.ling.notes_android.domain.model.AuthSession
import com.ling.notes_android.domain.model.LoginResult
import kotlinx.coroutines.flow.StateFlow

/**
 * Demo authentication for the single fixed account, plus local session persistence.
 */
interface AuthRepository {
    val session: StateFlow<AuthSession?>

    /**
     * Signs in against the fixed demo account. Leading/trailing whitespace in [username] is
     * ignored; [password] must match exactly.
     *
     * On success a fresh random token with the "moji_" prefix is generated, the token and
     * username are persisted and the session is published. On failure
     * [LoginResult.InvalidCredentials] is returned and neither the existing session nor the
     * stored credentials are modified.
     */
    suspend fun login(username: String, password: String): LoginResult

    /** Clears the persisted token and username and publishes a null session. */
    fun logout()

    companion object {
        const val DEMO_USERNAME = "ling"
        const val DEMO_PASSWORD = "123456"
    }
}
