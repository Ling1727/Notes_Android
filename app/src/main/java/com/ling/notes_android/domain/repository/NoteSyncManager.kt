package com.ling.notes_android.domain.repository

import com.ling.notes_android.domain.model.SyncResult

/**
 * Orchestrates cloud sync. When sync is not configured [syncNow] returns
 * [SyncResult.NotConfigured] immediately, without touching the network or the note repository.
 */
interface NoteSyncManager {
    suspend fun syncNow(): SyncResult
}
