package com.patulod.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.BadgeDot
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import com.patulod.core.network.UserDto
import com.patulod.feature.photos.UserAvatar

/** One row of the menu. [badge] dots its icon: something new behind it. */
data class MenuEntry(
    val icon: ImageVector,
    val label: String,
    val detail: String? = null,
    val badge: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * The menu (plan §6, "Profile"): who is signed in, then the app's own entries,
 * then signing out. Each app passes its entries.
 */
@Composable
fun AccountMenuScreen(
    user: UserDto,
    subtitle: String,
    entries: List<MenuEntry>,
    onBack: () -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = PatulodTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
        ) { FrameTitle("Menu") }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                    UserAvatar(user.name ?: user.email, user.avatarUrl, size = 56.dp)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(user.name.orEmpty(), style = MaterialTheme.typography.headlineSmall, color = colors.ink)
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                    }
                }
            }
            items(entries, key = { it.label }) { entry -> MenuRow(entry) }
            item {
                TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text("Sign out", style = MaterialTheme.typography.bodyLarge, color = colors.danger)
                }
            }
        }
    }
}

@Composable
private fun MenuRow(entry: MenuEntry) {
    val colors = PatulodTheme.colors
    MistCard(Modifier.fillMaxWidth(), onClick = entry.onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                Icon(entry.icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(26.dp))
                if (entry.badge) BadgeDot(Modifier.align(Alignment.TopEnd))
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
            ) {
                Text(entry.label, style = MaterialTheme.typography.titleSmall, color = colors.ink)
                entry.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary) }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.inkTertiary)
        }
    }
}
