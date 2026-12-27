package com.ling.notes_android.domain.model

/**
 * The signed-in session. The token is a locally generated opaque string with the "moji_" prefix;
 * it is persisted so the demo account stays signed in across process restarts.
 */
data class AuthSession(
    val username: String,
    val token: String,
)

/** Outcome of [com.ling.notes_android.domain.repository.AuthRepository.login]. */
sealed interface LoginResult {
    data class Success(val session: AuthSession) : LoginResult

    data class InvalidCredentials(
        val message: String = "账号或密码不正确，请检查后重试",
    ) : LoginResult
}
