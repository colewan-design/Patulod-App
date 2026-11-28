package com.patulod.feature.messaging

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patulod.core.auth.Session
import com.patulod.core.network.ApiException
import com.patulod.core.network.MessageDto
import com.patulod.core.network.NewMessage
import com.patulod.core.network.ReadUpTo
import com.patulod.core.network.apiCall
import com.patulod.core.network.parseApiTime
import com.patulod.core.realtime.Live
import com.patulod.core.realtime.LiveEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** One message, ready to draw. */
data class ChatMessage(val id: Long, val body: String, val sentAt: LocalDateTime, val mine: Boolean)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val loading: Boolean = true,
    val sending: Boolean = false,
    /** Why the last read or send failed, shown above the input until one works. */
    val problem: String? = null,
)

/**
 * One errand's conversation. A live "message sent" event makes it fetch
 * anything newer than the last message it has; a timer asks too, every few
 * seconds while the live connection is down and rarely while it is up.
 * Whatever it shows counts as read, and it tells the API so the errand's
 * unread count clears.
 */
class ChatViewModel(private val session: Session, private val live: Live, private val errandId: Long) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var polling: Job? = null

    /** The newest message the API has been told this person read. */
    private var markedRead = 0L

    init {
        viewModelScope.launch {
            live.events.collect { event ->
                if ((event is LiveEvent.MessageSent && event.errandId == errandId) || event == LiveEvent.Reconnected) load()
            }
        }
    }

    fun resume() {
        if (polling?.isActive == true) return
        polling = viewModelScope.launch {
            while (isActive) {
                load()
                delay(if (live.connected.value) POLL_LIVE_MS else POLL_MS)
            }
        }
    }

    fun pause() {
        polling?.cancel()
        polling = null
    }

    /** Sends [body]. [onSent] runs once it is saved, so the field can be cleared. */
    fun send(body: String, onSent: () -> Unit) {
        val text = body.trim()
        if (text.isEmpty() || _state.value.sending) return
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            try {
                val sent = apiCall { session.api.sendMessage(errandId, NewMessage(text)) }.toChat()
                _state.update { state -> state.copy(messages = merge(state.messages, listOf(sent)), sending = false, problem = null) }
                onSent()
            } catch (e: ApiException) {
                _state.update { it.copy(sending = false, problem = e.message) }
            }
        }
    }

    private suspend fun load() {
        try {
            val after = _state.value.messages.lastOrNull()?.id
            val fresh = apiCall { session.api.messages(errandId, after) }.map { it.toChat() }
            _state.update { state -> state.copy(messages = merge(state.messages, fresh), loading = false, problem = null) }
            markRead()
        } catch (e: ApiException) {
            _state.update { it.copy(loading = false, problem = if (it.messages.isEmpty()) e.message else null) }
        }
    }

    /** Only while the conversation is on screen: a live event in the background isn't reading. */
    private suspend fun markRead() {
        val newest = _state.value.messages.lastOrNull()?.id ?: return
        if (newest <= markedRead || polling?.isActive != true) return
        try {
            apiCall { session.api.markRead(errandId, ReadUpTo(newest)) }
            markedRead = newest
        } catch (_: ApiException) {
            // The next read tries again.
        }
    }

    /** Old and new together, each message once, oldest first. */
    private fun merge(old: List<ChatMessage>, new: List<ChatMessage>): List<ChatMessage> =
        (old + new).distinctBy { it.id }.sortedBy { it.id }

    private fun MessageDto.toChat() = ChatMessage(id, body, parseApiTime(sentAt) ?: LocalDateTime.now(), mine)

    private companion object {
        const val POLL_MS = 4_000L
        const val POLL_LIVE_MS = 30_000L
    }
}
