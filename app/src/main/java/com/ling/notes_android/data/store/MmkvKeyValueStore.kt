package com.ling.notes_android.data.store

import com.tencent.mmkv.MMKV

/**
 * [KeyValueStore] backed by the default MMKV instance. MMKV must already be initialised
 * (NotesApplication calls MMKV.initialize(this) before constructing AppContainer).
 */
class MmkvKeyValueStore(
    private val mmkv: MMKV,
) : KeyValueStore {
    override fun getString(key: String): String? = mmkv.decodeString(key)

    override fun putString(key: String, value: String) {
        mmkv.encode(key, value)
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        mmkv.decodeBool(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean) {
        mmkv.encode(key, value)
    }

    override fun remove(key: String) {
        mmkv.removeValueForKey(key)
    }

    override fun contains(key: String): Boolean = mmkv.containsKey(key)
}
