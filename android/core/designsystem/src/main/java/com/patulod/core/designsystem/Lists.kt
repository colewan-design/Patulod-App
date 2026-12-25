package com.patulod.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * What a list says while it has nothing to show: a drawing, a line in bold,
 * a sentence on what will appear here, and optionally a way to go and get some.
 */
@Composable
fun EmptyList(
    art: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = PatulodTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ArtImage(art, Modifier.height(96.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (action != null) {
            SecondaryButton(action, onAction, Modifier.padding(top = 20.dp))
        }
    }
}

/**
 * A list's first item, a sliver of space that never changes. A lazy list keeps
 * its first visible item where it is when rows are inserted before it; with this
 * one always first, rows arriving at the top push the rest down and stay in view.
 */
@Composable
fun ListTop() {
    Spacer(Modifier.height(4.dp))
}

/** Room under a list for the navigation bar, where nothing else has taken it (a tab's bar has). */
@Composable
fun ListEnd() {
    Spacer(Modifier.navigationBarsPadding())
}
