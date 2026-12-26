package com.tapas.redminote12.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tapas.redminote12.model.Post
import com.tapas.redminote12.network.TelegramRepository
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface FeedUiState {
    data object Loading : FeedUiState
    data class Loaded(val posts: List<Post>) : FeedUiState
    data class Error(val message: String) : FeedUiState
}

class FeedViewModel(
    private val repository: TelegramRepository = TelegramRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val uiState: StateFlow<FeedUiState> = _uiState

    private var posts = emptyList<Post>()
    var botUsername = ""
        private set
    private var job: Job? = null

    /** Results of refreshes the user asked for, shown as short messages. */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages
    private var reportResult = false

    init {
        refresh()
    }

    fun refresh(byUser: Boolean = false) {
        if (byUser) reportResult = true
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            if (posts.isEmpty()) _uiState.value = FeedUiState.Loading
            runCatching { repository.fetchFeed() }
                .onSuccess {
                    botUsername = it.botUsername
                    posts = it.posts
                    _uiState.value = FeedUiState.Loaded(posts)
                    report("Refreshed")
                }
                .onFailure {
                    report(
                        if (it is IOException) "Network issue. Check your connection."
                        else "Couldn't refresh. Try again."
                    )
                    if (posts.isEmpty()) {
                        _uiState.value = FeedUiState.Error(it.message ?: "Unknown error")
                    }
                }
        }
    }

    private fun report(message: String) {
        if (reportResult) _messages.tryEmit(message)
        reportResult = false
    }
}
