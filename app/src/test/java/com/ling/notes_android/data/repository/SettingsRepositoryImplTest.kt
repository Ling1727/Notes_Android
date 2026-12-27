package com.ling.notes_android.data.repository

import com.ling.notes_android.data.store.InMemoryKeyValueStore
import com.ling.notes_android.data.store.StorageKeys
import com.ling.notes_android.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SettingsRepositoryImplTest {
    private val kv = InMemoryKeyValueStore()

    @Test
    fun `theme mode defaults to light when nothing is persisted`() {
        val repository = SettingsRepositoryImpl(kv)

        assertEquals(ThemeMode.LIGHT, repository.themeMode.value)
        assertEquals("theme_mode", StorageKeys.THEME_MODE)
        assertEquals(ThemeMode.LIGHT, SettingsRepositoryImpl(kv).themeMode.value)
    }

    @Test
    fun `setThemeMode persists the mode name and publishes it immediately`() {
        val repository = SettingsRepositoryImpl(kv)

        repository.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, repository.themeMode.value)
        assertEquals("DARK", kv.getString(StorageKeys.THEME_MODE))

        repository.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, repository.themeMode.value)
        assertEquals("LIGHT", kv.getString(StorageKeys.THEME_MODE))
    }

    @Test
    fun `a new instance restores the persisted dark mode`() {
        SettingsRepositoryImpl(kv).setThemeMode(ThemeMode.DARK)

        val restored = SettingsRepositoryImpl(kv)

        assertEquals(ThemeMode.DARK, restored.themeMode.value)
        assertEquals("DARK", kv.getString(StorageKeys.THEME_MODE))
    }

    @Test
    fun `toggleTheme alternates between light and dark and persists each change`() {
        val repository = SettingsRepositoryImpl(kv)
        assertEquals(ThemeMode.LIGHT, repository.themeMode.value)

        repository.toggleTheme()
        assertEquals(ThemeMode.DARK, repository.themeMode.value)
        assertEquals("DARK", kv.getString(StorageKeys.THEME_MODE))
        assertEquals(ThemeMode.DARK, SettingsRepositoryImpl(kv).themeMode.value)

        repository.toggleTheme()
        assertEquals(ThemeMode.LIGHT, repository.themeMode.value)
        assertEquals("LIGHT", kv.getString(StorageKeys.THEME_MODE))
        assertEquals(ThemeMode.LIGHT, SettingsRepositoryImpl(kv).themeMode.value)
    }

    @Test
    fun `unknown persisted values fall back to light`() {
        kv.putString(StorageKeys.THEME_MODE, "PURPLE")
        assertEquals(ThemeMode.LIGHT, SettingsRepositoryImpl(kv).themeMode.value)

        kv.putString(StorageKeys.THEME_MODE, "")
        assertEquals(ThemeMode.LIGHT, SettingsRepositoryImpl(kv).themeMode.value)

        kv.putString(StorageKeys.THEME_MODE, "   ")
        assertEquals(ThemeMode.LIGHT, SettingsRepositoryImpl(kv).themeMode.value)

        // A corrupt value is overwritten by the next explicit choice.
        val repository = SettingsRepositoryImpl(kv)
        repository.setThemeMode(ThemeMode.DARK)
        assertEquals("DARK", kv.getString(StorageKeys.THEME_MODE))
        assertEquals(ThemeMode.DARK, SettingsRepositoryImpl(kv).themeMode.value)
    }

    @Test
    fun `persisted mode names are matched case insensitively`() {
        kv.putString(StorageKeys.THEME_MODE, "dark")
        assertEquals(ThemeMode.DARK, SettingsRepositoryImpl(kv).themeMode.value)

        kv.putString(StorageKeys.THEME_MODE, " Light ")
        assertEquals(ThemeMode.LIGHT, SettingsRepositoryImpl(kv).themeMode.value)
    }

    @Test
    fun `state flow keeps emitting the latest mode`() {
        val repository = SettingsRepositoryImpl(kv)
        assertEquals(ThemeMode.LIGHT, repository.themeMode.value)

        repository.toggleTheme()
        repository.setThemeMode(ThemeMode.LIGHT)
        repository.toggleTheme()

        assertNotNull(repository.themeMode.value)
        assertEquals(ThemeMode.DARK, repository.themeMode.value)
    }
}
