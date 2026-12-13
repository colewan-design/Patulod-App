package com.patulod.customer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.LogoPill
import com.patulod.core.designsystem.OnboardingArt
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.StatusBarIcons

/**
 * The first screen: the lockup, the scooter between a red pickup and a blue
 * drop-off, the promise in two lines, and one black button.
 */
@Composable
fun OnboardingScreen(onStart: () -> Unit) {
    val colors = PatulodTheme.colors
    StatusBarIcons()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.page)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        LogoPill(Modifier.padding(top = 8.dp))
        OnboardingArt(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 16.dp),
        )
        Text(
            text = "Errands.\nDone locally.",
            style = MaterialTheme.typography.displayLarge,
            color = colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Post an errand, compare offers from riders in Baguio and La Trinidad, " +
                "and pay your rider directly. Zero fees.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.inkSecondary,
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton(text = "Get started", onClick = onStart)
    }
}
