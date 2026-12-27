package com.ling.notes_android.data.store

/**
 * Minimal persistent key/value abstraction. Production code uses [MmkvKeyValueStore]; unit tests
 * substitute a plain in-memory map so they never load the native MMKV library.
 */
interface KeyValueStore {
    fun getString(key: String): String?

    fun putString(key: String, value: String)

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean

    fun putBoolean(key: String, value: Boolean)

    fun remove(key: String)

    fun contains(key: String): Boolean
}
