package com.ling.notes_android.data.repository

import com.ling.notes_android.data.store.KeyValueStore
import com.ling.notes_android.data.store.StorageKeys
import com.ling.notes_android.domain.model.ThemeMode
import com.ling.notes_android.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists the appearance mode under the MMKV key "theme_mode" as "LIGHT" or "DARK". A missing
 * or unrecognised value falls back to [ThemeMode.LIGHT].
 */
class SettingsRepositoryImpl(
    private val keyValueStore: KeyValueStore,
) : SettingsRepository {
    private val _themeMode = MutableStateFlow(readThemeMode())
    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        keyValueStore.putString(StorageKeys.THEME_MODE, mode.name)
        _themeMode.value = mode
    }

    override fun toggleTheme() {
        setThemeMode(if (_themeMode.value == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    private fun readThemeMode(): ThemeMode {
        val stored = keyValueStore.getString(StorageKeys.THEME_MODE)?.trim()?.uppercase()
        return if (stored == ThemeMode.DARK.name) ThemeMode.DARK else ThemeMode.LIGHT
    }
}
