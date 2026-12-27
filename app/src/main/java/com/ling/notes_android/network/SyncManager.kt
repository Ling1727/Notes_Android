package com.ling.notes_android.network

import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.model.SyncResult
import com.ling.notes_android.domain.repository.NoteRepository
import com.ling.notes_android.domain.repository.NoteSyncManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

/**
 * Real two-way merge sync over [SyncApi] (Retrofit + OkHttp + coroutines).
 *
 * Merge policy, last write wins per note id:
 * 1. Refresh the local repository and snapshot the current local notes.
 * 2. Fetch the remote note list. Remote entries with malformed/unsafe ids are skipped; duplicate
 *    remote ids keep the entry with the newest updatedAt.
 * 3. A local note is pushed with PUT when it is missing remotely, strictly newer, or tied on
 *    updatedAt with different title/content (ties keep the local copy so unsynced edits win).
 * 4. A remote note is saved locally when it is missing locally or strictly newer than the local
 *    copy.
 * 5. Return [SyncResult.Success] with the number of successful PUTs, the number of local saves,
 *    and clock() as syncedAt.
 *
 * Deletion propagation is intentionally out of scope for the reserved backend: there are no
 * tombstones, so a note deleted on one device can come back from another device's copy.
 *
 * Errors: [CancellationException] is always rethrown. Everything else becomes a short Chinese
 * [SyncResult.Failure] reason instead of crashing the caller:
 * - HTTP errors: "同步服务返回错误（HTTP <code>），请稍后重试"
 * - transport errors: "网络连接异常，请检查网络后重试"
 * - local disk problems: "本地笔记读写失败，请稍后重试"
 * - anything else: "数据同步出现异常，请稍后重试"
 * Failure messages deliberately omit the "同步失败：" prefix, which the home screen adds once
 * when presenting a notice.
 */
class SyncManager(
    private val api: SyncApi,
    private val noteRepository: NoteRepository,
    private val configured: Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : NoteSyncManager {

    override suspend fun syncNow(): SyncResult {
        if (!configured) return SyncResult.NotConfigured
        return try {
            withContext(ioDispatcher) { mergeWithRemote() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (local: LocalStorageException) {
            SyncResult.Failure("本地笔记读写失败，请稍后重试")
        } catch (http: HttpException) {
            SyncResult.Failure("同步服务返回错误（HTTP " + http.code() + "），请稍后重试")
        } catch (io: IOException) {
            SyncResult.Failure("网络连接异常，请检查网络后重试")
        } catch (error: Exception) {
            SyncResult.Failure("数据同步出现异常，请稍后重试")
        }
    }

    private suspend fun mergeWithRemote(): SyncResult {
        refreshLocal()
        val localById = LinkedHashMap<String, Note>()
        for (note in noteRepository.notes.value) localById[note.id] = note

        val remoteById = LinkedHashMap<String, Note>()
        for (dto in api.getNotes()) {
            // Skip malformed or unsafe ids from the server; remote data can never escape notesDir.
            val remote = dto.toNoteOrNull() ?: continue
            val previous = remoteById[remote.id]
            if (previous == null || remote.updatedAt > previous.updatedAt) {
                remoteById[remote.id] = remote
            }
        }

        var uploaded = 0
        var downloaded = 0

        // Push local notes that are missing remotely or newer (ties keep local edits).
        for (local in localById.values) {
            val remote = remoteById[local.id]
            val needsUpload = remote == null ||
                local.updatedAt > remote.updatedAt ||
                (local.updatedAt == remote.updatedAt && !local.sameContentAs(remote))
            if (needsUpload) {
                api.putNote(local.id, local.toDto())
                uploaded++
            }
        }

        // Pull remote notes that are missing locally or strictly newer.
        for (remote in remoteById.values) {
            val local = localById[remote.id]
            if (local == null || remote.updatedAt > local.updatedAt) {
                saveLocal(remote)
                downloaded++
            }
        }

        return SyncResult.Success(
            uploaded = uploaded,
            downloaded = downloaded,
            syncedAt = clock(),
        )
    }

    private suspend fun refreshLocal() {
        try {
            noteRepository.refresh()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw LocalStorageException(error)
        }
    }

    private suspend fun saveLocal(note: Note) {
        try {
            noteRepository.save(note)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw LocalStorageException(error)
        }
    }

    private fun Note.sameContentAs(other: Note): Boolean =
        title == other.title && content == other.content

    /** Wraps a local repository failure so it is not mistaken for a network error. */
    private class LocalStorageException(cause: Throwable) : Exception(cause)
}
