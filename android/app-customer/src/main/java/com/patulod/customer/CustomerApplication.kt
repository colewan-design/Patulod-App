package com.patulod.customer

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.patulod.core.auth.Session
import com.patulod.core.auth.SessionState
import com.patulod.core.database.AppPreferences
import com.patulod.core.database.ErrandCache
import com.patulod.core.realtime.Live
import com.patulod.core.realtime.PatulodPush
import com.patulod.core.realtime.PushHost
import com.patulod.customer.update.AppUpdates
import com.patulod.feature.photos.ErrandPhotoLoader
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The process's shared pieces, built by Hilt (di/AppModule.kt): the session
 * (the API client, the token behind it and the signed-in account), the live
 * connection, the errand cache, preferences and the photo loader.
 */
@HiltAndroidApp
class CustomerApplication : Application(), PushHost {

    @Inject
    override lateinit var session: Session

    /** Live updates over Reverb while the app is on screen. */
    @Inject
    lateinit var live: Live

    @Inject
    lateinit var cache: ErrandCache

    @Inject
    lateinit var preferences: AppPreferences

    @Inject
    lateinit var photoLoader: ErrandPhotoLoader

    /** New versions, for the app komyuter.com offers. */
    @Inject
    lateinit var updates: AppUpdates

    override val pushApp: String = "customer"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        PatulodPush.createChannels(this)
        // A shared phone must not show the last person's errands: signing out empties the cache.
        scope.launch {
            session.state.collect { if (it is SessionState.SignedOut) cache.clear() }
        }
    }
}

private val app: CustomerApplication
    @Composable get() = LocalContext.current.applicationContext as CustomerApplication

@Composable
internal fun rememberSession(): Session = app.session

@Composable
internal fun rememberLive(): Live = app.live

@Composable
internal fun rememberPreferences(): AppPreferences = app.preferences

@Composable
internal fun rememberPhotoLoader(): ErrandPhotoLoader = app.photoLoader

@Composable
internal fun rememberUpdates(): AppUpdates = app.updates
