package com.patulod.customer

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.patulod.core.auth.Session

class CustomerApplication : Application() {
    /** The process's one session: the API client, the token behind it and the signed-in account. */
    val session: Session by lazy { Session(this, BuildConfig.API_BASE_URL, appLabel = "PatulodCustomer") }
}

@Composable
internal fun rememberSession(): Session = (LocalContext.current.applicationContext as CustomerApplication).session
