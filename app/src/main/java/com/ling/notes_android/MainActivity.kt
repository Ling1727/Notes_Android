package com.ling.notes_android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.ling.notes_android.ui.AppViewModel
import com.ling.notes_android.ui.AppViewModelFactory
import com.ling.notes_android.ui.NotesApp
import com.ling.notes_android.ui.editor.NoteEditorViewModel
import com.ling.notes_android.ui.home.NotesViewModel

/**
 * Single-activity host. Screen-level state is owned by Activity-scoped ViewModels so that
 * configuration changes (for example rotating while editing a draft) do not lose state.
 */
class MainActivity : ComponentActivity() {
    private val container by lazy { (application as NotesApplication).container }
    private val appViewModel: AppViewModel by viewModels { AppViewModelFactory(container) }
    private val notesViewModel: NotesViewModel by viewModels { AppViewModelFactory(container) }
    private val editorViewModel: NoteEditorViewModel by viewModels { AppViewModelFactory(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            NotesApp(
                appViewModel = appViewModel,
                notesViewModel = notesViewModel,
                editorViewModel = editorViewModel,
            )
        }
    }
}
