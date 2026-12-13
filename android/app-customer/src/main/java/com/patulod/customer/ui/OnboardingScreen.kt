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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.OnboardingArt
import com.patulod.core.designsystem.PatulodMark
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.StatusBarIcons

/**
 * The first screen: lime in both themes, because it is the brand's one full
 * page of colour. The button is pinned black for the same reason.
 */
@Composable
fun OnboardingScreen(onStart: () -> Unit) {
    val colors = PatulodTheme.colors
    StatusBarIcons(darkIcons = true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.lime)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        PatulodMark(
            height = 56.dp,
            tint = Color.Black,
            contentDescription = "Komyuter",
            modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(28.dp))
        Text(
            text = "Errands.\nDone locally.",
            style = MaterialTheme.typography.displayLarge,
            color = Color.Black,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Post an errand, compare offers from riders in Baguio and La Trinidad, " +
                "and pay your rider directly. Zero fees.",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.Black,
        )
        OnboardingArt(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 12.dp),
        )
        PrimaryButton(
            text = "Get started",
            onClick = onStart,
            containerColor = Color.Black,
            contentColor = Color.White,
        )
    }
}
