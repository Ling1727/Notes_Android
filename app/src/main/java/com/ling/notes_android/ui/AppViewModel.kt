package com.ling.notes_android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ling.notes_android.domain.model.LoginResult
import com.ling.notes_android.domain.model.ThemeMode
import com.ling.notes_android.domain.repository.AuthRepository
import com.ling.notes_android.domain.repository.SettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Identifies one opened editor instance. [entryId] makes repeated openings of the same note
 * distinct while staying stable across configuration changes.
 */
data class EditorRoute(
    val noteId: String?,
    val entryId: Long,
)

data class AppUiState(
    val isLoggedIn: Boolean = false,
    val username: String? = null,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val isLoggingIn: Boolean = false,
    val loginError: String? = null,
    val editorRoute: EditorRoute? = null,
)

/**
 * App-level state holder: owns the auth session, persisted appearance and the lightweight
 * in-app navigation stack (Home <-> Editor).
 */
class AppViewModel(
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    private val loginDelayMillis: Long = 350L,
) : ViewModel() {

    private val initialSession = authRepository.session.value
    private val _uiState = MutableStateFlow(
        AppUiState(
            isLoggedIn = initialSession != null,
            username = initialSession?.username,
            themeMode = settingsRepository.themeMode.value,
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private var nextEntryId = 0L

    init {
        viewModelScope.launch {
            authRepository.session.collect { session ->
                _uiState.update { current ->
                    current.copy(
                        isLoggedIn = session != null,
                        username = session?.username,
                    )
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
    }

    fun login(username: String, password: String) {
        if (_uiState.value.isLoggingIn) return

        val account = username.trim()
        when {
            account.isEmpty() && password.isEmpty() -> {
                _uiState.update { it.copy(loginError = "请输入账号和密码") }
                return
            }
            account.isEmpty() -> {
                _uiState.update { it.copy(loginError = "请输入账号") }
                return
            }
            password.isEmpty() -> {
                _uiState.update { it.copy(loginError = "请输入密码") }
                return
            }
        }

        if (_uiState.value.loginError != null) {
            _uiState.update { it.copy(loginError = null) }
        }
        _uiState.update { it.copy(isLoggingIn = true, loginError = null) }

        viewModelScope.launch {
            if (loginDelayMillis > 0L) delay(loginDelayMillis)
            when (val result = authRepository.login(account, password)) {
                is LoginResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoggedIn = true,
                            username = result.session.username,
                            isLoggingIn = false,
                            loginError = null,
                        )
                    }
                }
                is LoginResult.InvalidCredentials -> {
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun clearLoginError() {
        if (_uiState.value.loginError != null) {
            _uiState.update { it.copy(loginError = null) }
        }
    }

    fun logout() {
        authRepository.logout()
        _uiState.update {
            it.copy(
                isLoggedIn = false,
                username = null,
                isLoggingIn = false,
                loginError = null,
                editorRoute = null,
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun toggleTheme() {
        val next = if (_uiState.value.themeMode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
        setThemeMode(next)
    }

    fun openEditor(noteId: String?) {
        if (!_uiState.value.isLoggedIn) return
        nextEntryId += 1L
        _uiState.update { it.copy(editorRoute = EditorRoute(noteId = noteId, entryId = nextEntryId)) }
    }

    fun closeEditor() {
        if (_uiState.value.editorRoute != null) {
            _uiState.update { it.copy(editorRoute = null) }
        }
    }
}
