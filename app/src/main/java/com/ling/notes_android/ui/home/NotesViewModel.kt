package com.ling.notes_android.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ling.notes_android.domain.model.Note
import com.ling.notes_android.domain.model.SyncResult
import com.ling.notes_android.domain.repository.NoteRepository
import com.ling.notes_android.domain.repository.NoteSyncManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val notes: List<Note> = emptyList(),
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val syncNotice: String? = null,
)

/**
 * State holder for the home shell: observes the note repository and orchestrates the
 * reserved cloud-sync check. Notes stay on disk and remain available when sync is unconfigured.
 */
class NotesViewModel(
    private val noteRepository: NoteRepository,
    private val syncManager: NoteSyncManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            noteRepository.notes.collect { notes ->
                _uiState.update { it.copy(notes = notes) }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                noteRepository.refresh()
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        syncNotice = "笔记加载失败，请稍后重试",
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun syncNow() {
        if (_uiState.value.isSyncing) return
        _uiState.update { it.copy(isSyncing = true) }
        viewModelScope.launch {
            val result = try {
                syncManager.syncNow()
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(isSyncing = false) }
                throw cancelled
            } catch (error: Exception) {
                SyncResult.Failure(error.message ?: "未知错误")
            }
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    syncNotice = noticeFor(result),
                )
            }
        }
    }

    fun consumeSyncNotice() {
        if (_uiState.value.syncNotice != null) {
            _uiState.update { it.copy(syncNotice = null) }
        }
    }

    private fun noticeFor(result: SyncResult): String = when (result) {
        SyncResult.NotConfigured -> "同步服务尚未配置，笔记已安全保存在本机"
        is SyncResult.Success -> {
            if (result.uploaded == 0 && result.downloaded == 0) {
                "同步完成，本地笔记已是最新"
            } else {
                "同步完成：上传 ${result.uploaded} 篇，下载 ${result.downloaded} 篇"
            }
        }
        is SyncResult.Failure -> "同步失败：${result.message.ifBlank { "未知错误" }}"
    }
}
