package com.patulod.rider.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.SectionHeader
import com.patulod.core.network.ServiceAreaDto

/**
 * Service settings (plan §6, rider "Profile"): the area whose errands the
 * feed shows, kept on this phone, and what Komyuter knows about the vehicle.
 */
@Composable
fun ServiceSettingsScreen(
    areas: List<ServiceAreaDto>,
    selected: String?,
    vehicle: String?,
    onSelect: (slug: String?) -> Unit,
    onBack: () -> Unit,
) {
    val colors = PatulodTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
        ) { FrameTitle("Service settings") }

        Column(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader("Where you take errands")
            Text(
                text = "The feed shows errands that start or end here. You can still change the filter there any time.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AreaOption("Every area Komyuter serves", selected == null) { onSelect(null) }
                areas.forEach { area -> AreaOption(area.name, selected == area.slug) { onSelect(area.slug) } }
            }
            if (areas.isEmpty()) {
                Text("Loading the areas…", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
            }

            SectionHeader("Your vehicle", modifier = Modifier.padding(top = 16.dp))
            InfoRow("Vehicle", vehicle ?: "Motorcycle")
            Text(
                text = "Your plate and license were checked when you applied. To change them, contact Komyuter support.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
            )
        }
    }
}

@Composable
private fun AreaOption(label: String, chosen: Boolean, onChoose: () -> Unit) {
    val colors = PatulodTheme.colors
    MistCard(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onChoose),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(
                selected = chosen,
                onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = colors.ink, unselectedColor = colors.inkTertiary),
            )
            Text(label, style = MaterialTheme.typography.titleSmall, color = colors.ink, modifier = Modifier.padding(start = 12.dp))
        }
    }
}
