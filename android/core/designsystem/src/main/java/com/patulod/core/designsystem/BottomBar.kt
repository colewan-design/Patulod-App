package com.patulod.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** One destination in the [BottomBar]. [badge] dots its icon: something new there. */
data class BottomBarItem(val icon: ImageVector, val label: String, val badge: Boolean = false)

/**
 * The reference's tab bar: a white capsule floating over the bottom of the
 * page, each tab an icon over its name, the chosen one on a grey pill. Pads
 * itself above the navigation bar.
 */
@Composable
fun BottomBar(
    items: List<BottomBarItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PatulodTheme.colors
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier
            .fillMaxWidth()
            .background(colors.page)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .floating(shape, 12.dp)
                .clip(shape)
                .background(colors.surface)
                .padding(6.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val chosen = index == selected
                val interaction = remember { MutableInteractionSource() }
                val ground by animateColorAsState(if (chosen) colors.mist else colors.surface, PatulodMotion.change(), label = "tab")
                val tint by animateColorAsState(if (chosen) colors.ink else colors.inkSecondary, PatulodMotion.change(), label = "tab tint")
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .pressScale(interaction, pressedScale = 0.92f)
                        .clip(RoundedCornerShape(27.dp))
                        .background(ground)
                        .selectable(
                            selected = chosen,
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Box {
                        Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                        BadgeDot(visible = item.badge, modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-3).dp))
                    }
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
                        color = tint,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}
