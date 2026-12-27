package com.ling.notes_android.ui

import com.ling.notes_android.domain.model.AuthSession
import com.ling.notes_android.domain.model.LoginResult
import com.ling.notes_android.domain.model.ThemeMode
import com.ling.notes_android.domain.repository.AuthRepository
import com.ling.notes_android.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeAuthRepository(initial: AuthSession? = null) : AuthRepository {
        private val _session = MutableStateFlow(initial)
        override val session: StateFlow<AuthSession?> = _session
        val loginCalls = mutableListOf<Pair<String, String>>()
        var logoutCalls = 0
        var nextResult: LoginResult = LoginResult.Success(AuthSession("ling", "moji_test_token"))

        override suspend fun login(username: String, password: String): LoginResult {
            loginCalls += username to password
            val result = nextResult
            if (result is LoginResult.Success) _session.value = result.session
            return result
        }

        override fun logout() {
            logoutCalls += 1
            _session.value = null
        }
    }

    private class FakeSettingsRepository(initial: ThemeMode = ThemeMode.LIGHT) : SettingsRepository {
        private val _themeMode = MutableStateFlow(initial)
        override val themeMode: StateFlow<ThemeMode> = _themeMode

        override fun setThemeMode(mode: ThemeMode) {
            _themeMode.value = mode
        }

        override fun toggleTheme() {
            _themeMode.value = if (_themeMode.value == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
        }
    }

    private fun viewModel(
        auth: FakeAuthRepository = FakeAuthRepository(),
        settings: FakeSettingsRepository = FakeSettingsRepository(),
    ) = AppViewModel(auth, settings, loginDelayMillis = 0L)

    @Test
    fun initialState_reflectsPersistedSessionAndTheme() {
        val auth = FakeAuthRepository(AuthSession("ling", "moji_saved"))
        val settings = FakeSettingsRepository(ThemeMode.DARK)

        val state = viewModel(auth, settings).uiState.value

        assertTrue(state.isLoggedIn)
        assertEquals("ling", state.username)
        assertEquals(ThemeMode.DARK, state.themeMode)
        assertNull(state.editorRoute)
    }

    @Test
    fun initialState_defaultsToLoggedOutAndLight() {
        val state = viewModel().uiState.value

        assertFalse(state.isLoggedIn)
        assertNull(state.username)
        assertEquals(ThemeMode.LIGHT, state.themeMode)
        assertFalse(state.isLoggingIn)
        assertNull(state.loginError)
    }

    @Test
    fun login_emptyFields_showSpecificValidationMessagesWithoutCallingRepository() = runTest(mainDispatcherRule.testDispatcher) {
        val auth = FakeAuthRepository()
        val vm = viewModel(auth)

        vm.login("", "")
        assertEquals("请输入账号和密码", vm.uiState.value.loginError)

        vm.login("   ", "123456")
        assertEquals("请输入账号", vm.uiState.value.loginError)

        vm.login("ling", "")
        assertEquals("请输入密码", vm.uiState.value.loginError)

        assertTrue(auth.loginCalls.isEmpty())
        assertFalse(vm.uiState.value.isLoggedIn)
    }

    @Test
    fun login_validCredentials_trimsAccountAndEntersApp() = runTest(mainDispatcherRule.testDispatcher) {
        val auth = FakeAuthRepository()
        val vm = viewModel(auth)
        auth.nextResult = LoginResult.Success(AuthSession("ling", "moji_generated"))

        vm.login("  ling  ", "123456")
        advanceUntilIdle()

        assertEquals(listOf("ling" to "123456"), auth.loginCalls)
        val state = vm.uiState.value
        assertTrue(state.isLoggedIn)
        assertEquals("ling", state.username)
        assertFalse(state.isLoggingIn)
        assertNull(state.loginError)
    }

    @Test
    fun login_invalidCredentials_keepsUserOnLoginWithError() = runTest(mainDispatcherRule.testDispatcher) {
        val auth = FakeAuthRepository()
        val vm = viewModel(auth)
        auth.nextResult = LoginResult.InvalidCredentials("账号或密码不正确，请检查后重试")

        vm.login("ling", "wrong-password")
        advanceUntilIdle()

        assertEquals(listOf("ling" to "wrong-password"), auth.loginCalls)
        val state = vm.uiState.value
        assertFalse(state.isLoggedIn)
        assertFalse(state.isLoggingIn)
        assertEquals("账号或密码不正确，请检查后重试", state.loginError)
    }

    @Test
    fun clearLoginError_removesError() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()
        vm.login("", "")
        assertNotNull(vm.uiState.value.loginError)

        vm.clearLoginError()

        assertNull(vm.uiState.value.loginError)
    }

    @Test
    fun theme_toggleAndSet_persistToSettingsRepository() = runTest(mainDispatcherRule.testDispatcher) {
        val settings = FakeSettingsRepository()
        val vm = viewModel(settings = settings)

        vm.toggleTheme()
        assertEquals(ThemeMode.DARK, vm.uiState.value.themeMode)
        assertEquals(ThemeMode.DARK, settings.themeMode.value)

        vm.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, vm.uiState.value.themeMode)
        assertEquals(ThemeMode.LIGHT, settings.themeMode.value)
    }

    @Test
    fun openEditor_createsFreshEntryIdsAndCloseClearsRoute() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel(auth = FakeAuthRepository(AuthSession("ling", "moji_saved")))

        vm.openEditor("note-1")
        val first = vm.uiState.value.editorRoute
        assertNotNull(first)
        assertEquals("note-1", first!!.noteId)

        vm.openEditor(null)
        val second = vm.uiState.value.editorRoute
        assertNotNull(second)
        assertNull(second!!.noteId)
        assertTrue(second.entryId > first.entryId)

        vm.closeEditor()
        assertNull(vm.uiState.value.editorRoute)
    }

    @Test
    fun openEditor_isIgnoredWhileLoggedOut() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()

        vm.openEditor("note-1")

        assertNull(vm.uiState.value.editorRoute)
    }

    @Test
    fun logout_clearsSessionRouteAndToken() = runTest(mainDispatcherRule.testDispatcher) {
        val auth = FakeAuthRepository(AuthSession("ling", "moji_saved"))
        val settings = FakeSettingsRepository(ThemeMode.DARK)
        val vm = viewModel(auth, settings)
        vm.openEditor("note-1")

        vm.logout()
        advanceUntilIdle()

        assertEquals(1, auth.logoutCalls)
        assertNull(auth.session.value)
        val state = vm.uiState.value
        assertFalse(state.isLoggedIn)
        assertNull(state.username)
        assertNull(state.editorRoute)
        assertNull(state.loginError)
        assertEquals(ThemeMode.DARK, state.themeMode)
    }
}
