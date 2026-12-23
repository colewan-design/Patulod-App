package com.patulod.customer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.realtime.PatulodPush
import com.patulod.core.realtime.PushTap
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** The errand a tapped notification is about, until the app has opened it. */
    private var tapped by mutableStateOf<PushTap?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Recreated (turned, or back after Android let the process go), it still holds the first intent: open that once only.
        if (savedInstanceState == null) tapped = PatulodPush.tapFrom(intent)
        setContent {
            PatulodTheme {
                CustomerApp(tapped = tapped, onTapOpened = { tapped = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        PatulodPush.tapFrom(intent)?.let { tapped = it }
    }
}
