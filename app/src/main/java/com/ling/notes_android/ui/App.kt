package com.ling.notes_android.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ling.notes_android.domain.model.ThemeMode
import com.ling.notes_android.ui.editor.NoteEditorScreen
import com.ling.notes_android.ui.editor.NoteEditorViewModel
import com.ling.notes_android.ui.home.HomeScreen
import com.ling.notes_android.ui.home.NotesViewModel
import com.ling.notes_android.ui.login.LoginScreen
import com.ling.notes_android.ui.theme.MojiTheme

/**
 * Root composable: session gate and light in-app navigation.
 *
 * Navigation is intentionally tiny (Home <-> Editor) and driven by [AppViewModel], so no
 * navigation library is required. All screen content is rendered inside [MojiTheme].
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun NotesApp(
    appViewModel: AppViewModel,
    notesViewModel: NotesViewModel,
    editorViewModel: NoteEditorViewModel,
) {
    val appState by appViewModel.uiState.collectAsStateWithLifecycle()
    val homeState by notesViewModel.uiState.collectAsStateWithLifecycle()
    val darkTheme = appState.themeMode == ThemeMode.DARK

    MojiTheme(darkTheme = darkTheme) {
        Surface(
            // Expose Compose testTags as resource ids so UiAutomator / Appium style tooling can
            // drive the same stable selectors used by Compose UI tests.
            modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
            color = MojiTheme.colors.background,
        ) {
            val route = appState.editorRoute
            when {
                !appState.isLoggedIn -> {
                    LoginScreen(
                        isLoggingIn = appState.isLoggingIn,
                        errorMessage = appState.loginError,
                        onLogin = appViewModel::login,
                        onClearError = appViewModel::clearLoginError,
                    )
                }

                route != null -> {
                    NoteEditorScreen(
                        viewModel = editorViewModel,
                        noteId = route.noteId,
                        entryId = route.entryId,
                        onClose = appViewModel::closeEditor,
                    )
                }

                else -> {
                    HomeScreen(
                        notes = homeState.notes,
                        isLoading = homeState.isLoading,
                        isSyncing = homeState.isSyncing,
                        syncNotice = homeState.syncNotice,
                        username = appState.username ?: "ling",
                        themeMode = appState.themeMode,
                        onAddNote = { appViewModel.openEditor(null) },
                        onOpenNote = { noteId -> appViewModel.openEditor(noteId) },
                        onToggleTheme = appViewModel::toggleTheme,
                        onSetThemeMode = appViewModel::setThemeMode,
                        onSyncNow = notesViewModel::syncNow,
                        onSyncNoticeShown = notesViewModel::consumeSyncNotice,
                        onLogout = appViewModel::logout,
                    )
                }
            }
        }
    }
}
