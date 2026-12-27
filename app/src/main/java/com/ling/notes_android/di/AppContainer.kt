package com.ling.notes_android.di

import android.content.Context
import com.ling.notes_android.BuildConfig
import com.ling.notes_android.data.note.MarkdownNoteStore
import com.ling.notes_android.data.repository.AuthRepositoryImpl
import com.ling.notes_android.data.repository.NoteRepositoryImpl
import com.ling.notes_android.data.repository.SettingsRepositoryImpl
import com.ling.notes_android.data.store.KeyValueStore
import com.ling.notes_android.data.store.MmkvKeyValueStore
import com.ling.notes_android.domain.repository.AuthRepository
import com.ling.notes_android.domain.repository.NoteRepository
import com.ling.notes_android.domain.repository.NoteSyncManager
import com.ling.notes_android.domain.repository.SettingsRepository
import com.ling.notes_android.network.NetworkClientFactory
import com.ling.notes_android.network.SyncManager
import com.ling.notes_android.network.TokenProvider
import com.tencent.mmkv.MMKV
import java.io.File

/**
 * Manual dependency graph for the whole app, created once by NotesApplication after
 * MMKV.initialize(this) has run.
 *
 * Storage layout:
 * - Notes: filesDir/notes/{id}.md (front matter + raw Markdown).
 * - MMKV: "theme_mode", "notes_seeded", "auth_token", "auth_username" (see StorageKeys).
 */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    /** Shared MMKV-backed key/value store used by auth, settings and the seeding marker. */
    private val keyValueStore: KeyValueStore = MmkvKeyValueStore(
        requireNotNull(MMKV.defaultMMKV()) {
            "MMKV must be initialized before AppContainer is created"
        },
    )

    val authRepository: AuthRepository = AuthRepositoryImpl(keyValueStore)

    val settingsRepository: SettingsRepository = SettingsRepositoryImpl(keyValueStore)

    val noteRepository: NoteRepository = NoteRepositoryImpl(
        store = MarkdownNoteStore(File(appContext.filesDir, NOTES_DIRECTORY)),
        keyValueStore = keyValueStore,
    )

    /**
     * Sync orchestration. The real OkHttp + Retrofit + Gson stack is built here (and its
     * AuthInterceptor reads the current session token lazily), but sync stays switched off while
     * BuildConfig.SYNC_BASE_URL points at the placeholder host: configured = false makes
     * syncNow() return SyncResult.NotConfigured without any network request.
     *
     * To enable cloud sync once a real backend exists:
     * 1. Point SYNC_BASE_URL in app/build.gradle.kts at the backend (https, trailing slash), and
     * 2. Change "configured = false" below to "configured = true".
     * No other code changes are required; SyncManager already implements the pull/push merge.
     */
    val syncManager: NoteSyncManager = SyncManager(
        api = NetworkClientFactory.createSyncApi(
            baseUrl = BuildConfig.SYNC_BASE_URL,
            tokenProvider = TokenProvider { authRepository.session.value?.token },
            enableLogging = BuildConfig.DEBUG,
        ),
        noteRepository = noteRepository,
        configured = false,
    )

    private companion object {
        const val NOTES_DIRECTORY = "notes"
    }
}
