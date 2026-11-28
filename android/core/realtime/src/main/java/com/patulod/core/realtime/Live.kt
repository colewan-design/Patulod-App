package com.patulod.core.realtime

import android.util.Log
import com.patulod.core.auth.Session
import com.patulod.core.network.ApiException
import com.patulod.core.network.apiCall
import com.pusher.client.Pusher
import com.pusher.client.PusherOptions
import com.pusher.client.channel.PrivateChannelEventListener
import com.pusher.client.channel.PusherEvent
import com.pusher.client.connection.ConnectionEventListener
import com.pusher.client.connection.ConnectionState
import com.pusher.client.connection.ConnectionStateChange
import com.pusher.client.ChannelAuthorizer
import com.pusher.client.AuthorizationFailureException
import java.net.URI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Something changed on the server. Events say what and which errand, never
 * the content: the app re-reads it from the API, which applies the usual
 * privacy rules.
 */
sealed interface LiveEvent {
    data class ErrandChanged(val errandId: Long, val status: String?) : LiveEvent
    data class OfferChanged(val errandId: Long) : LiveEvent
    data class MessageSent(val errandId: Long, val messageId: Long) : LiveEvent

    /** The feed of open errands changed (approved riders only). */
    data object FeedChanged : LiveEvent

    /** Connected again after a gap: anything may have changed, so re-read. */
    data object Reconnected : LiveEvent
}

/**
 * The app's Reverb connection while it is on screen (stack.md §6): this
 * person's private channel and, for approved riders, the feed channel.
 * Pusher-protocol client; it reconnects and resubscribes by itself.
 *
 * When the server doesn't broadcast, or can't be reached, [connected] stays
 * false and the screens keep re-reading on their own timers.
 */
class Live(private val session: Session, apiBaseUrl: String) {

    private val apiHost: String = runCatching { URI(apiBaseUrl).host }.getOrNull() ?: "10.0.2.2"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val _events = MutableSharedFlow<LiveEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<LiveEvent> = _events.asSharedFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private var pusher: Pusher? = null
    private var listeningAs: Pair<Long, Boolean>? = null
    private var starting: Job? = null

    /** Connects for [userId], with the feed channel too when they are an approved [rider]. Safe to call again. */
    @Synchronized
    fun start(userId: Long, rider: Boolean) {
        val wanted = userId to rider
        val current = pusher
        if (current != null && listeningAs == wanted) {
            current.connect()
            return
        }
        stop()
        listeningAs = wanted
        starting = scope.launch {
            val config = try {
                apiCall { session.api.realtime() }.body()
            } catch (e: ApiException) {
                Log.i(TAG, "No live updates: ${e.message}")
                null
            } ?: return@launch

            val options = PusherOptions()
                .setHost(config.host ?: apiHost)
                .setWsPort(config.port)
                .setWssPort(config.port)
                .setUseTLS(config.scheme == "https")
                .setChannelAuthorizer(authorizer)
            val client = Pusher(config.key, options)
            synchronized(this@Live) {
                if (listeningAs != wanted) return@launch
                pusher = client
            }
            client.connect(connectionListener, ConnectionState.ALL)
            client.subscribePrivate("private-users.$userId", channelListener, *USER_EVENTS)
            if (rider) client.subscribePrivate(RIDERS_CHANNEL, channelListener, "errand.changed")
        }
    }

    /** Disconnects, e.g. when the app leaves the screen or the person signs out. */
    @Synchronized
    fun stop() {
        starting?.cancel()
        starting = null
        pusher?.disconnect()
        pusher = null
        listeningAs = null
        _connected.value = false
    }

    /** Signs each private-channel subscription with the person's API token. */
    private val authorizer = ChannelAuthorizer { channelName, socketId ->
        try {
            runBlocking { apiCall { session.api.authorizeChannel(socketId, channelName) }.string() }
        } catch (e: ApiException) {
            throw AuthorizationFailureException(e.message)
        }
    }

    private val connectionListener = object : ConnectionEventListener {
        override fun onConnectionStateChange(change: ConnectionStateChange) {
            val nowConnected = change.currentState == ConnectionState.CONNECTED
            _connected.value = nowConnected
            if (nowConnected) _events.tryEmit(LiveEvent.Reconnected)
        }

        override fun onError(message: String?, code: String?, e: Exception?) {
            Log.w(TAG, "Live connection error: ${message ?: e?.javaClass?.simpleName}")
        }
    }

    private val channelListener = object : PrivateChannelEventListener {
        override fun onEvent(event: PusherEvent) {
            parse(event)?.let { _events.tryEmit(it) }
        }

        override fun onSubscriptionSucceeded(channelName: String) {
            Log.d(TAG, "Listening on $channelName")
        }

        override fun onAuthenticationFailure(message: String?, e: Exception?) {
            Log.w(TAG, "Channel refused: $message")
        }
    }

    private fun parse(event: PusherEvent): LiveEvent? {
        val data = runCatching { json.parseToJsonElement(event.data).jsonObject }.getOrNull() ?: return null
        val errandId = data["errand_id"]?.jsonPrimitive?.longOrNull ?: return null
        return when {
            event.channelName == RIDERS_CHANNEL -> LiveEvent.FeedChanged
            event.eventName == "errand.changed" -> LiveEvent.ErrandChanged(errandId, data["status"]?.jsonPrimitive?.content)
            event.eventName == "offer.changed" -> LiveEvent.OfferChanged(errandId)
            event.eventName == "message.sent" ->
                LiveEvent.MessageSent(errandId, data["message_id"]?.jsonPrimitive?.longOrNull ?: return null)
            else -> null
        }
    }

    private companion object {
        const val TAG = "PatulodLive"
        const val RIDERS_CHANNEL = "private-riders"
        val USER_EVENTS = arrayOf("errand.changed", "offer.changed", "message.sent")
    }
}
