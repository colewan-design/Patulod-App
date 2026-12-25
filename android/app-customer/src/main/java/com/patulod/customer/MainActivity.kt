package com.patulod.customer

import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.patulod.core.designsystem.PatulodMotion
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.realtime.PatulodPush
import com.patulod.core.realtime.PushTap
import com.patulod.customer.ui.SplashVideo
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** The errand a tapped notification is about, until the app has opened it. */
    private var tapped by mutableStateOf<PushTap?>(null)

    /** The animated logo is playing. The app itself isn't built until it's over. */
    private var splash by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Recreated (turned, or back after Android let the process go), it still holds the first intent: open that once only.
        if (savedInstanceState == null) tapped = PatulodPush.tapFrom(intent)
        // Not over an errand they tapped to see, nor with "Remove animations" on, nor twice while the app stays in memory.
        splash = savedInstanceState == null && tapped == null && !splashShown && ValueAnimator.areAnimatorsEnabled()
        splashShown = true
        setContent {
            PatulodTheme {
                AnimatedContent(targetState = splash, transitionSpec = { PatulodMotion.screenFade() }, label = "splash") { playing ->
                    if (playing) {
                        SplashVideo(onFinished = { splash = false })
                    } else {
                        CustomerApp(tapped = tapped, onTapOpened = { tapped = null })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        PatulodPush.tapFrom(intent)?.let {
            tapped = it
            splash = false
        }
    }

    private companion object {
        /** Lasts as long as the process does. */
        var splashShown = false
    }
}
