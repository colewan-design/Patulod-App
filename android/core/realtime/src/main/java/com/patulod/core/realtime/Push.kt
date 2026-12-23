package com.patulod.core.realtime

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.patulod.core.auth.Session
import com.patulod.core.network.ApiException
import com.patulod.core.network.PushToken
import com.patulod.core.network.apiCall
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * What the push service needs from the app it runs in. Each app's
 * Application implements it.
 */
interface PushHost {
    val session: Session

    /** "customer" or "rider": which app the server should push this phone's token for. */
    val pushApp: String
}

/**
 * A tapped notification: the errand it is about, and whether it was a
 * message, so the app opens that errand's chat rather than the errand.
 */
data class PushTap(val errandId: String, val chat: Boolean)

/**
 * Push notifications through Firebase Cloud Messaging (stack.md §2).
 *
 * Dormant until the app module has a google-services.json from the Firebase
 * console: without it Firebase never initializes, [isAvailable] is false, and
 * nothing here runs. The notification channels exist either way.
 */
object PatulodPush {

    const val CHANNEL_ERRANDS = "errands"
    const val CHANNEL_MESSAGES = "messages"

    /** Keys of a push's data (the API's SendPushNotices): the errand, and "chat" for a message. */
    private const val DATA_ERRAND_ID = "errand_id"
    private const val DATA_OPEN = "open"

    private const val TAG = "PatulodPush"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Whether this build has Firebase set up (its google-services.json). */
    fun isAvailable(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    /** The two channels people can turn off separately in Android's settings. Call once at start-up. */
    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_ERRANDS, "Errands and offers", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "New offers, when a rider is chosen, and each step of an errand"
                },
                NotificationChannel(CHANNEL_MESSAGES, "Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Messages from the other side of an errand"
                },
            ),
        )
    }

    /** Android 13+ needs the person's yes before notifications show; older versions don't ask. */
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    /**
     * Whether to ask for that yes now: only where pushes can arrive, and only
     * until the person has answered. Android takes a second "Don't allow" as
     * final, so after the first the notifications screen offers it instead.
     */
    fun shouldAsk(activity: Activity): Boolean =
        isAvailable(activity) && needsPermission(activity) &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)

    /** Sends this phone's push token to the API for the signed-in account. Does nothing without Firebase. */
    fun register(context: Context, session: Session, app: String) {
        if (!isAvailable(context)) return
        scope.launch {
            val token = currentToken() ?: return@launch
            send(session, token, app)
        }
    }

    internal fun send(session: Session, token: String, app: String) {
        scope.launch {
            try {
                apiCall { session.api.registerPushToken(PushToken(token, app)) }
            } catch (e: ApiException) {
                // Signed out, or offline: the next sign-in or app start registers it again.
                Log.i(TAG, "Push token not registered: ${e.message}")
            }
        }
    }

    private suspend fun currentToken(): String? = suspendCancellableCoroutine { continuation ->
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            continuation.resume(if (task.isSuccessful) task.result else null)
        }
    }

    /**
     * The errand a tapped notification is about, from the intent that opened
     * or reached the app's activity, or null when it wasn't a notification.
     * Android puts a background push's data in that intent's extras, and
     * [show] does the same for one that arrived while the app was open. A
     * launch from Recents replays the intent the task began with, so it
     * opens nothing.
     */
    fun tapFrom(intent: Intent?): PushTap? {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        val errandId = intent.getStringExtra(DATA_ERRAND_ID)?.takeIf { it.isNotBlank() } ?: return null
        return PushTap(errandId, chat = intent.getStringExtra(DATA_OPEN) == "chat")
    }

    /** Shows a push that arrived while the app was open (Android shows background ones itself). */
    internal fun show(context: Context, title: String, body: String, channel: String, data: Map<String, String>) {
        if (needsPermission(context)) return
        val errandId = data[DATA_ERRAND_ID]
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            // The same extras Android gives a background push's tap, so [tapFrom] reads both alike.
            data.forEach { (key, value) -> putExtra(key, value) }
        }
        val tap = launch?.let {
            PendingIntent.getActivity(context, errandId?.hashCode() ?: 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()
        try {
            NotificationManagerCompat.from(context).notify((errandId ?: title).hashCode(), notification)
        } catch (e: SecurityException) {
            Log.i(TAG, "Notification permission withdrawn")
        }
    }
}

/**
 * Firebase's entry point into the app: new tokens go to the API, and pushes
 * that arrive while the app is open are shown (the live connection has
 * already updated the screen).
 */
class PatulodMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        val host = application as? PushHost ?: return
        PatulodPush.send(host.session, token, host.pushApp)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        PatulodPush.show(
            context = this,
            title = notification.title.orEmpty(),
            body = notification.body.orEmpty(),
            channel = notification.channelId ?: PatulodPush.CHANNEL_ERRANDS,
            data = message.data,
        )
    }
}
