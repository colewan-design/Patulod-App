package com.patulod.customer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.maps.rememberPlaceSearch
import com.patulod.core.model.GeoPoint
import com.patulod.core.model.SavedPlace
import com.patulod.core.network.ApiException
import com.patulod.core.network.NewSavedPlace
import com.patulod.core.network.ServiceAreaDto

/**
 * Saved places (plan §5.1, "saved addresses"): the places this customer uses
 * often, kept to fill a pickup or drop-off in one tap. Added here with the
 * same fields as a stop; removed with the bin.
 */
@Composable
fun SavedPlacesScreen(
    places: List<SavedPlace>,
    areas: List<ServiceAreaDto>,
    onBack: () -> Unit,
    onAdd: (NewSavedPlace, onDone: (ApiException?) -> Unit) -> Unit,
    onOutside: (GeoPoint) -> Unit,
    say: (String) -> Unit,
    onDelete: (id: String) -> Unit,
) {
    val colors = PatulodTheme.colors
    var adding by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(PatulodIcons.Back, "Back", onBack) },
        ) { FrameTitle("Saved places") }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = "Tap one in the errand form to fill in the pickup or drop-off. Only you and the rider you choose see the address.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                )
            }
            items(places, key = { it.id }) { place ->
                MistCard(Modifier.animateItem().fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(place.name, style = MaterialTheme.typography.titleSmall, color = colors.ink)
                            Text(
                                text = listOf(place.label, place.address).distinct().joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.ink,
                            )
                            Text(
                                text = listOfNotNull(place.landmark, place.area).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                            )
                        }
                        IconButton(onClick = { onDelete(place.id) }) {
                            Icon(PatulodIcons.Delete, contentDescription = "Remove ${place.name}", tint = colors.inkSecondary)
                        }
                    }
                }
            }
            item {
                if (adding) {
                    AddPlaceForm(areas = areas, onAdd = onAdd, onOutside = onOutside, say = say, onDone = { adding = false })
                } else {
                    PillButton(if (places.isEmpty()) "Add your first place" else "Add a place", { adding = true })
                }
            }
        }
    }
}

@Composable
private fun AddPlaceForm(
    areas: List<ServiceAreaDto>,
    onAdd: (NewSavedPlace, onDone: (ApiException?) -> Unit) -> Unit,
    onOutside: (GeoPoint) -> Unit,
    say: (String) -> Unit,
    onDone: () -> Unit,
) {
    val colors = PatulodTheme.colors
    var name by rememberSaveable { mutableStateOf("") }
    // The same fields and pin as an errand's stop, so it fills one completely.
    val stop = rememberSaveable(saver = StopForm.Saver) { StopForm() }
    val search = rememberPlaceSearch()
    var saving by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf(emptyMap<String, String>()) }
    var problem by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxWidth()) {
        Text("New place", style = MaterialTheme.typography.titleSmall, color = colors.ink)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
            PatulodTextField(name, { name = it.take(30) }, "Call it, like Home or Office", error = errors["name"])
            StopFields(
                title = "Where it is",
                nameHint = "Place name, like Lopez Bldg",
                stop = stop,
                areas = areas,
                errors = errors.mapKeys { "place.${it.key}" },
                errorPrefix = "place",
                search = search,
                say = say,
                onOutside = onOutside,
            )
            problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.danger) }
            PrimaryButton(
                text = if (saving) "Saving…" else "Save place",
                enabled = !saving && areas.isNotEmpty() && name.isNotBlank() && stop.isComplete,
                onClick = {
                    saving = true
                    val where = stop.toNewStop(areas)
                    onAdd(
                        NewSavedPlace(
                            name = name.trim(),
                            label = where.label,
                            address = where.address,
                            landmark = where.landmark,
                            locality = where.locality,
                            serviceAreaId = where.serviceAreaId,
                            latitude = where.latitude,
                            longitude = where.longitude,
                        ),
                    ) { failure ->
                        saving = false
                        if (failure == null) {
                            onDone()
                        } else {
                            errors = failure.fieldErrors
                            problem = failure.message.takeIf { failure.fieldErrors.isEmpty() }
                        }
                    }
                },
            )
        }
    }
}
