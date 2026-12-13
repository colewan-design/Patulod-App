package com.patulod.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.BadgeDot
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.IconDisc
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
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
    /** Null where the menu is a tab of its own, with nothing to go back to. */
    onBack: (() -> Unit)?,
    onSignOut: () -> Unit,
) {
    val colors = PatulodTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { onBack?.let { CircleIconButton(PatulodIcons.Back, "Back", it) } },
        ) { FrameTitle("Account") }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 18.dp)) {
                    UserAvatar(user.name ?: user.email, user.avatarUrl, size = 64.dp)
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.tile))
            .clickable(role = Role.Button, onClick = entry.onClick)
            .padding(vertical = 6.dp),
    ) {
        Box {
            IconDisc(entry.icon, size = 44.dp, container = colors.mist)
            BadgeDot(visible = entry.badge, modifier = Modifier.align(Alignment.TopEnd))
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(entry.label, style = MaterialTheme.typography.titleSmall, color = colors.ink)
            entry.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary) }
        }
        Icon(PatulodIcons.ChevronRight, contentDescription = null, tint = colors.inkTertiary, modifier = Modifier.size(18.dp))
    }
}
