package com.patulod.customer

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.patulod.core.auth.Session
import com.patulod.core.realtime.Live
import com.patulod.core.realtime.PatulodPush
import com.patulod.core.realtime.PushHost

class CustomerApplication : Application(), PushHost {
    /** The process's one session: the API client, the token behind it and the signed-in account. */
    override val session: Session by lazy { Session(this, BuildConfig.API_BASE_URL, appLabel = "PatulodCustomer") }

    /** Live updates over Reverb while the app is on screen. */
    val live: Live by lazy { Live(session, BuildConfig.API_BASE_URL) }

    override val pushApp: String = "customer"

    override fun onCreate() {
        super.onCreate()
        PatulodPush.createChannels(this)
    }
}

@Composable
internal fun rememberSession(): Session = (LocalContext.current.applicationContext as CustomerApplication).session

@Composable
internal fun rememberLive(): Live = (LocalContext.current.applicationContext as CustomerApplication).live
