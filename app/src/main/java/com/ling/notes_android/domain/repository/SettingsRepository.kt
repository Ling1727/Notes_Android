package com.ling.notes_android.domain.repository

import com.ling.notes_android.domain.model.ThemeMode
import kotlinx.coroutines.flow.StateFlow

/** Persisted appearance preference. Defaults to [ThemeMode.LIGHT]. */
interface SettingsRepository {
    val themeMode: StateFlow<ThemeMode>

    fun setThemeMode(mode: ThemeMode)

    fun toggleTheme()
}
