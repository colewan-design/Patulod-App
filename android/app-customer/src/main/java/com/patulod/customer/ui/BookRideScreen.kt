package com.patulod.customer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SportsMotorsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ChoiceChips
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.model.Money
import com.patulod.core.model.Place

/**
 * Asking for a ride: where from, where to, a note for the rider, and an
 * optional fare suggestion. Riders nearby answer with their own fares.
 *
 * Pickups are the customer's saved places and destinations are well-known
 * places or a typed address, until place search and map pins arrive.
 */
@Composable
fun BookRideScreen(
    pickups: List<Place>,
    destinations: List<Place>,
    areas: List<String>,
    onBack: () -> Unit,
    onRequest: (pickup: Place, destination: Place, notes: String, fare: Money?) -> Unit,
) {
    val colors = PatulodTheme.colors

    var pickupIndex by rememberSaveable { mutableIntStateOf(0) }
    var destinationText by rememberSaveable { mutableStateOf("") }
    // Which suggestion the text came from; -1 once the customer types their own.
    var suggestionIndex by rememberSaveable { mutableIntStateOf(-1) }
    var areaIndex by rememberSaveable { mutableIntStateOf(0) }
    var notes by rememberSaveable { mutableStateOf("") }
    var fareText by rememberSaveable { mutableStateOf("") }

    val pickup = pickups[pickupIndex]
    val typed = destinationText.trim()
    val destination: Place? = when {
        suggestionIndex >= 0 -> destinations[suggestionIndex]
        typed.isNotEmpty() -> Place(label = typed, address = typed, area = areas[areaIndex])
        else -> null
    }
    val fare = fareText.toLongOrNull()?.takeIf { it in 1..9_999 }?.let(Money::pesos)

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
        ) { FrameTitle("Patulod") }

        Column(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(22.dp))
                Text("Where to?", style = MaterialTheme.typography.headlineMedium, color = colors.ink)
                Text(
                    text = "A motorcycle ride for one. Riders nearby quote a fare, and you choose who takes you.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                )

                Spacer(Modifier.height(18.dp))
                MistCard(Modifier.fillMaxWidth()) {
                    Row {
                        StopDot(filled = true)
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(start = 12.dp),
                        ) {
                            Text("Pickup", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            ChoiceChips(
                                options = pickups.map { it.label },
                                selected = pickupIndex,
                                onSelect = { pickupIndex = it },
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Text(
                                text = listOfNotNull(pickup.address, pickup.area).joinToString(", "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.ink,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    Box(
                        Modifier
                            .padding(start = 5.dp, top = 6.dp, bottom = 6.dp)
                            .size(width = 2.dp, height = 18.dp)
                            .background(colors.line),
                    )
                    Row {
                        StopDot(filled = false)
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(start = 12.dp),
                        ) {
                            Text("Destination", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            PatulodTextField(
                                value = destinationText,
                                onValueChange = {
                                    destinationText = it.take(120)
                                    suggestionIndex = -1
                                },
                                placeholder = "Type an address or pick below",
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(0.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(destinations, key = { _, place -> place.label }) { index, place ->
                        val chosen = index == suggestionIndex
                        Column(
                            Modifier
                                .width(150.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (chosen) colors.lime else colors.mist)
                                .selectable(
                                    selected = chosen,
                                    role = Role.RadioButton,
                                    onClick = {
                                        suggestionIndex = index
                                        destinationText = place.label
                                    },
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(place.label, style = MaterialTheme.typography.titleSmall, color = if (chosen) colors.onLime else colors.ink, maxLines = 1)
                            Text(place.area, style = MaterialTheme.typography.bodySmall, color = if (chosen) colors.onLimeMuted else colors.inkSecondary, maxLines = 1)
                        }
                    }
                }

                if (suggestionIndex < 0 && typed.isNotEmpty()) {
                    Text(
                        text = "Which area is it in?",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    )
                    ChoiceChips(options = areas, selected = areaIndex, onSelect = { areaIndex = it })
                }

                Text(
                    text = "Note for your rider",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                )
                PatulodTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    placeholder = "Landmark, or what you're carrying (optional)",
                    singleLine = false,
                    minLines = 2,
                )

                Text(
                    text = "Suggested fare",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                )
                PatulodTextField(
                    value = fareText,
                    onValueChange = { fareText = it.filter(Char::isDigit).take(4) },
                    placeholder = "Optional",
                    prefix = "₱",
                    numeric = true,
                    textStyle = PatulodTextStyles.money,
                )
                Text(
                    text = "Riders can quote higher or lower. You pay your rider directly; Patulod takes nothing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 6.dp),
                )

                Spacer(Modifier.height(18.dp))
                MistCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.SportsMotorsports, contentDescription = null, tint = colors.ink, modifier = Modifier.size(28.dp))
                        Text(
                            text = "One passenger only. Wear the helmet your rider hands you, and check the plate number before you get on.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.ink,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                PrimaryButton(
                    text = if (destination == null) "Choose a destination" else "Find riders",
                    enabled = destination != null,
                    onClick = { destination?.let { onRequest(pickup, it, notes.trim(), fare) } },
                )
            }
        }
    }
}

/** The pickup (black) and destination (lime, ringed) markers, matching the route drawing. */
@Composable
private fun StopDot(filled: Boolean) {
    val colors = PatulodTheme.colors
    Box(
        Modifier
            .padding(top = 4.dp)
            .size(12.dp)
            .clip(CircleShape)
            .background(if (filled) colors.ink else colors.lime)
            .border(2.dp, colors.ink, CircleShape),
    )
}
