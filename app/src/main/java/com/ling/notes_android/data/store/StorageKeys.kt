package com.ling.notes_android.data.store

/** Every MMKV key used by the data layer, kept in one place for auditing and QA. */
object StorageKeys {
    /** "LIGHT" or "DARK"; missing means LIGHT. */
    const val THEME_MODE = "theme_mode"

    /** Whether the first-launch sample notes have already been seeded. */
    const val NOTES_SEEDED = "notes_seeded"

    /** Opaque demo token with the "moji_" prefix. */
    const val AUTH_TOKEN = "auth_token"

    /** Demo account name ("ling") stored alongside the token. */
    const val AUTH_USERNAME = "auth_username"
}
