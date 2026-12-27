package com.ling.notes_android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ling.notes_android.di.AppContainer
import com.ling.notes_android.ui.editor.NoteEditorViewModel
import com.ling.notes_android.ui.home.NotesViewModel

/**
 * Manual DI bridge for the three Activity-scoped ViewModels. A DI framework is deliberately
 * avoided to keep the project small and fully offline-buildable.
 */
class AppViewModelFactory(
    private val container: AppContainer,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(AppViewModel::class.java) ->
            AppViewModel(container.authRepository, container.settingsRepository) as T

        modelClass.isAssignableFrom(NotesViewModel::class.java) ->
            NotesViewModel(container.noteRepository, container.syncManager) as T

        modelClass.isAssignableFrom(NoteEditorViewModel::class.java) ->
            NoteEditorViewModel(container.noteRepository) as T

        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
