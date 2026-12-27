package com.ling.notes_android.data.store

import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory [KeyValueStore] used by unit tests. The native MMKV library is never loaded, so the
 * tests run on a plain JVM without Android.
 */
class InMemoryKeyValueStore : KeyValueStore {
    private val values = ConcurrentHashMap<String, Any>()

    override fun getString(key: String): String? = values[key] as? String

    override fun putString(key: String, value: String) {
        values[key] = value
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        values[key] as? Boolean ?: defaultValue

    override fun putBoolean(key: String, value: Boolean) {
        values[key] = value
    }

    override fun remove(key: String) {
        values.remove(key)
    }

    override fun contains(key: String): Boolean = values.containsKey(key)

    /** Read-only snapshot for asserting exactly what a component persisted. */
    fun snapshot(): Map<String, Any> = values.toMap()
}
