package com.tmplayer.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tmplayer.data.ChatRepository
import com.tmplayer.data.TelegramFile
import com.tmplayer.data.TelegramFileCursors
import com.tmplayer.data.TelegramFileKind
import com.tmplayer.data.TelegramFileSort
import com.tmplayer.data.TelegramFiles
import com.tmplayer.data.Td
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The file browser's state for one Telegram chat. */
data class TelegramFileListState(
    val chatId: Long? = null,
    val files: List<TelegramFile> = emptyList(),
    val cursors: TelegramFileCursors = TelegramFileCursors(),
    val kind: TelegramFileKind? = null,
    val sort: TelegramFileSort = TelegramFileSort.Newest,
    val query: String = "",
    val downloadedOnly: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
) {
    val visibleFiles: List<TelegramFile>
        get() = TelegramFiles.sort(
            TelegramFiles.filter(files, kind, downloadedOnly, query),
            sort,
        )

    val done: Boolean get() = cursors.allDone
}

/**
 * Loads a chat's Telegram attachments a page at a time. The existing video player is not involved
 * in listing or filtering, and remains the playback destination for video entries.
 */
class TelegramFileListViewModel : ViewModel(
    com.tmplayer.platform.JobFailures.viewModelScope("TelegramFiles"),
) {
    private val _state = MutableStateFlow(TelegramFileListState())
    val state: StateFlow<TelegramFileListState> = _state.asStateFlow()

    /** Starts a fresh listing for [chatId]. */
    fun openChat(chatId: Long) {
        if (_state.value.chatId == chatId && (_state.value.loading || _state.value.files.isNotEmpty())) return
        _state.value = TelegramFileListState(chatId = chatId, loading = true)
        viewModelScope.launch { fetch(chatId, TelegramFileCursors(), append = false) }
    }

    /** Requests the next page only when the current one is complete and idle. */
    fun loadMore() {
        val current = _state.value
        val chatId = current.chatId ?: return
        if (current.loading || current.loadingMore || current.done) return
        _state.value = current.copy(loadingMore = true, error = null)
        viewModelScope.launch { fetch(chatId, current.cursors, append = true) }
    }

    /** Re-reads the first page without changing the active filters. */
    fun refresh() {
        val chatId = _state.value.chatId ?: return
        _state.value = _state.value.copy(loading = true, loadingMore = false, error = null)
        viewModelScope.launch { fetch(chatId, TelegramFileCursors(), append = false) }
    }

    fun setKind(kind: TelegramFileKind?) {
        _state.value = _state.value.copy(kind = kind)
    }

    fun setSort(sort: TelegramFileSort) {
        _state.value = _state.value.copy(sort = sort)
    }

    fun setQuery(query: String) {
        _state.value = _state.value.copy(query = query)
    }

    fun setDownloadedOnly(enabled: Boolean) {
        _state.value = _state.value.copy(downloadedOnly = enabled)
    }

    private suspend fun fetch(chatId: Long, cursors: TelegramFileCursors, append: Boolean) {
        try {
            val session = Td.awaitAuthorizedSession()
            val page = ChatRepository(session.client).filePage(chatId, cursors)
            val current = _state.value
            if (current.chatId != chatId) return
            _state.value = current.copy(
                files = if (append) (current.files + page.files).distinctBy { it.id } else page.files,
                cursors = page.next,
                loading = false,
                loadingMore = false,
                error = null,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            val current = _state.value
            if (current.chatId == chatId) {
                _state.value = current.copy(
                    loading = false,
                    loadingMore = false,
                    error = failure.message?.takeIf { it.isNotBlank() } ?: "Could not load Telegram files",
                )
            }
        }
    }
}
