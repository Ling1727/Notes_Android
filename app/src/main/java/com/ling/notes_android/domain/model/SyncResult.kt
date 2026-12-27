package com.ling.notes_android.domain.model

/**
 * Outcome of [com.ling.notes_android.domain.repository.NoteSyncManager.syncNow].
 *
 * [Failure.message] is a short Chinese reason phrase without the "同步失败：" prefix, so callers
 * (for example the home screen snackbar) can add their own framing exactly once.
 */
sealed interface SyncResult {
    data class Success(
        val uploaded: Int,
        val downloaded: Int,
        val syncedAt: Long,
    ) : SyncResult

    data class Failure(val message: String) : SyncResult

    data object NotConfigured : SyncResult
}
