package com.patulod.rider.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.SectionHeader
import com.patulod.core.motorcycle3d.MotorcycleCatalog
import com.patulod.core.motorcycle3d.MotorcyclePaint
import com.patulod.core.motorcycle3d.MotorcycleShowcaseCard
import com.patulod.core.motorcycle3d.PaintSwatches
import com.patulod.core.motorcycle3d.rememberMotorcycleModel
import com.patulod.core.model.Support
import com.patulod.core.network.LicenseDto
import com.patulod.core.network.ServiceAreaDto
import com.patulod.core.network.VehicleDto
import com.patulod.rider.application.formatDate
import java.time.LocalDate

/**
 * Service settings (plan §6, rider "Profile"): the area whose errands the
 * feed shows, kept on this phone, and the motorcycle as customers see it on
 * offers and at the pickup. Make, model, year and colour can change here; the
 * plate was checked against the OR/CR, so it can't. When Komyuter has the
 * bike in 3D, it turns here in the colour being typed, as customers will see it.
 */
@Composable
fun ServiceSettingsScreen(
    areas: List<ServiceAreaDto>,
    selected: String?,
    vehicle: VehicleDto?,
    onSelect: (slug: String?) -> Unit,
    onSaveVehicle: (model: String, year: Int, color: String, onDone: (Boolean) -> Unit) -> Unit,
    onBack: () -> Unit,
    license: LicenseDto? = null,
    onRenewLicense: () -> Unit = {},
) {
    val colors = PatulodTheme.colors
    // Filled once the saved details arrive; kept as typed after that.
    var model by rememberSaveable(vehicle?.vehicleModel) { mutableStateOf(vehicle?.vehicleModel.orEmpty()) }
    var color by rememberSaveable(vehicle?.vehicleColor) { mutableStateOf(vehicle?.vehicleColor.orEmpty()) }
    var year by rememberSaveable(vehicle?.vehicleYear) { mutableStateOf(vehicle?.vehicleYear?.toString().orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    val changed = model.trim() != vehicle?.vehicleModel.orEmpty() || color.trim() != vehicle?.vehicleColor.orEmpty() ||
        year != vehicle?.vehicleYear?.toString().orEmpty()
    val typedYear = year.takeIf { it.length == 4 }?.toInt()
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(PatulodIcons.Back, "Back", onBack) },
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

            SectionHeader("Your motorcycle", modifier = Modifier.padding(top = 16.dp))
            Text(
                text = if (vehicle != null && vehicle.vehicleModel == null) {
                    "Add your motorcycle: customers see it, with your plate, when they choose between offers."
                } else {
                    "Customers see these, with your plate, when they choose between offers and at the pickup."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )
            // The bike as typed, in 3D, before it's saved: customers see this on offers.
            val model3d = rememberMotorcycleModel(model, typedYear)
            AnimatedVisibility(
                visible = model3d != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                model3d?.let { MotorcycleShowcaseCard(it, color, Modifier.padding(vertical = 4.dp)) }
            }
            PatulodTextField(
                value = model,
                onValueChange = { model = it.take(60) },
                placeholder = "Make and model, like Honda Click 125i",
                enabled = !saving,
            )
            PatulodTextField(
                value = year,
                onValueChange = { typed -> year = typed.filter { it in '0'..'9' }.take(4) },
                placeholder = "Model year, like 2024",
                numeric = true,
                enabled = !saving,
            )
            PatulodTextField(
                value = color,
                onValueChange = { color = it.take(30) },
                placeholder = "Colour, like Red",
                enabled = !saving,
            )
            PaintSwatches(selected = color, onPick = { color = it }, enabled = !saving)
            MotorcycleNote(model, typedYear, color, model3d != null)
            vehicle?.plateNumber?.let { InfoRow("Plate", it) }
            PrimaryButton(
                text = if (saving) "Saving…" else "Save motorcycle",
                enabled = changed && model.isNotBlank() && typedYear != null && color.isNotBlank() && !saving,
                onClick = {
                    if (typedYear == null) return@PrimaryButton
                    saving = true
                    onSaveVehicle(model, typedYear, color) { saving = false }
                },
            )
            license?.let {
                InfoRow("License expires", formatDate(LocalDate.parse(it.expiresOn)))
                if (!it.renewalSent) PillButton("Send renewed license", onRenewLicense)
            }
            Text(
                text = "Your plate was checked when you applied. To change it, write to ${Support.EMAIL}.",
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

/**
 * What the 3D model can't show: a motorcycle Komyuter hasn't modelled yet, or
 * a colour it doesn't know. Customers still read both as the rider wrote them.
 */
@Composable
private fun MotorcycleNote(model: String, year: Int?, color: String, modelled: Boolean) {
    val context = LocalContext.current
    val note = when {
        model.isBlank() -> null
        !modelled && MotorcycleCatalog.needsYear(context, model, year) -> "Add the model year: this motorcycle looks different from one version to the next."
        !modelled -> {
            val names = remember { MotorcycleCatalog.all(context).map { m -> m.name + m.minYear?.let { " ($it and later)" }.orEmpty() } }
            val list = if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString() + " and " + names.last()
            if (names.isEmpty()) null else "Only the $list have 3D models so far. Customers see other motorcycles as a drawing."
        }
        color.isNotBlank() && MotorcyclePaint.parse(color) == null ->
            "The 3D model doesn't know the colour “${color.trim()}”, so it shows the factory white. Customers still read it as you wrote it."
        else -> null
    }
    if (note != null) {
        Text(note, style = MaterialTheme.typography.bodySmall, color = PatulodTheme.colors.inkSecondary)
    }
}
