package com.patulod.customer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ArtImage
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.ListRow
import com.patulod.core.designsystem.MapSheetScaffold
import com.patulod.core.designsystem.MapStatusPill
import com.patulod.core.designsystem.MapTopBar
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.PatulodArt
import com.patulod.core.designsystem.PatulodGlyphs
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.RouteStop
import com.patulod.core.designsystem.RouteStops
import com.patulod.core.designsystem.StatusBarIcons
import com.patulod.core.maps.PlaceSearch
import com.patulod.core.maps.PlaceSuggestion
import com.patulod.core.maps.RouteMap
import com.patulod.core.maps.rememberRoute
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.FeeGuide
import com.patulod.core.model.GeoPoint
import com.patulod.core.model.SavedPlace
import com.patulod.core.network.ServiceAreaDto
import com.patulod.core.network.box
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which end of the ride the planner's field is filling. */
internal enum class RideField { Pickup, Destination }

/**
 * "Plan your ride", after the reference: a black hero with the pickup above a
 * white "Where to?" field and the scooter riding the curve into the page;
 * under it, the customer's saved places and, with a Mapbox token, places
 * matching what they type. Choosing a place fills the field's end of the
 * ride; once both ends are chosen, [onPlanned] moves on to the confirm step.
 *
 * Without a Mapbox token, what is typed is kept as the place's name and the
 * confirm step asks for its street.
 */
@Composable
internal fun RidePlanStep(
    pickup: StopForm,
    dropoff: StopForm,
    areas: List<ServiceAreaDto>,
    savedPlaces: List<SavedPlace>,
    search: PlaceSearch?,
    say: (String) -> Unit,
    onOutside: (GeoPoint) -> Unit,
    startWith: RideField,
    onBack: () -> Unit,
    onPlanned: () -> Unit,
) {
    val colors = PatulodTheme.colors
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var field by rememberSaveable { mutableStateOf(startWith) }
    var query by rememberSaveable { mutableStateOf("") }
    var suggestions by remember { mutableStateOf(emptyList<PlaceSuggestion>()) }
    /** The text [suggestions] were found for; they lag the field by the debounce. */
    var suggestedFor by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    val within = remember(areas) { areas.box }
    val stop = if (field == RideField.Pickup) pickup else dropoff

    fun chosen() {
        query = ""
        suggestions = emptyList()
        suggestedFor = ""
        when {
            dropoff.label.isBlank() -> field = RideField.Destination
            pickup.label.isBlank() -> field = RideField.Pickup
            else -> {
                focus.clearFocus()
                onPlanned()
            }
        }
    }

    /** Fills this end of the ride from [suggestion], pin included, and moves on. False when it can't be used. */
    suspend fun pick(suggestion: PlaceSuggestion): Boolean {
        val place = search?.retrieve(suggestion, stop.session)
        if (place == null) {
            say("Couldn't load that place. Try another, or type the name.")
            return false
        }
        val problem = stop.fill(place, fromNameField = true, areas = areas)
        if (problem != null) {
            onOutside(place.point)
            say(problem)
            return false
        }
        chosen()
        return true
    }

    /**
     * The keyboard's Done: the best match, as if it had been tapped, so the stop gets
     * its pin and the confirm step its map and road route. Only a name Mapbox doesn't
     * know is kept as typed (its street is asked for next).
     */
    fun submit() {
        val typed = query.trim()
        if (typed.isEmpty() || picking) return
        if (search == null) {
            stop.useTyped(typed)
            chosen()
            return
        }
        scope.launch {
            picking = true
            val found = suggestions.takeIf { suggestedFor == typed && it.isNotEmpty() }
                ?: search.suggest(typed, stop.session, within)
            // Mapbox may rank a side road named after a mall above the mall: a name that matches what was typed wins.
            val best = found.firstOrNull { it.name.equals(typed, ignoreCase = true) } ?: found.firstOrNull()
            if (best == null) {
                stop.useTyped(typed)
                chosen()
            } else {
                pick(best)
            }
            picking = false
        }
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    // A destination handed in from home: ask where to pick up next.
    LaunchedEffect(dropoff.label) {
        if (dropoff.label.isNotBlank() && pickup.label.isBlank() && query.isEmpty()) field = RideField.Pickup
    }
    LaunchedEffect(query, search, field) {
        val typed = query.trim()
        if (search == null || typed.length < 3) {
            suggestions = emptyList()
            suggestedFor = ""
            return@LaunchedEffect
        }
        delay(300)
        suggestions = search.suggest(typed, stop.session, within)
        suggestedFor = typed
    }

    StatusBarIcons(darkIcons = false)
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.page),
    ) {
        Box {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .padding(start = 8.dp, end = 20.dp, top = 6.dp, bottom = 78.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = "Back", onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(PatulodIcons.Back, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Column(
                        Modifier
                            .padding(start = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClickLabel = "Change pickup") {
                                field = RideField.Pickup
                                query = ""
                                focusRequester.requestFocus()
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Text("Pick up", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = pickup.label.ifBlank { "Choose where" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(PatulodGlyphs.ChevronDown, contentDescription = null, tint = Color.White, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .padding(start = 12.dp)
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(RoundedCornerShape(Radii.tile))
                        .background(Color.White)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (field == RideField.Pickup) colors.pickup else colors.dropoff),
                    )
                    Box(Modifier.weight(1f).padding(start = 14.dp)) {
                        if (query.isEmpty()) {
                            Text(
                                text = if (field == RideField.Pickup) "Pick up at?" else "Where to?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Normal,
                                color = Color(0xFF8A8A8A),
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it.take(80) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(color = Color(0xFF111111), fontWeight = FontWeight.Normal),
                            cursorBrush = SolidColor(Color(0xFF111111)),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            PatulodIcons.Close,
                            contentDescription = "Clear",
                            tint = Color(0xFF6F6F6F),
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { query = "" }
                                .padding(7.dp),
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = if (field == RideField.Pickup) "Where are you?" else "Plan your ride",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .semantics { heading() },
                )
            }
            // The page's edge curves up under the scooter, as in the reference.
            val page = colors.page
            Canvas(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                val w = size.width
                val h = size.height
                val curve = Path().apply {
                    moveTo(0f, h * 0.62f)
                    cubicTo(w * 0.32f, h * 1.08f, w * 0.62f, h * 0.18f, w, h * 0.12f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(curve, page)
                drawRect(page, topLeft = Offset(0f, h - 1f), size = androidx.compose.ui.geometry.Size(w, 2f))
            }
            ArtImage(
                PatulodArt.Scooter,
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp)
                    .offset(y = 30.dp)
                    .width(176.dp),
            )
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
            Spacer(Modifier.height(36.dp))
            if (query.isNotBlank()) {
                suggestions.forEach { suggestion ->
                    ListRow(
                        icon = PatulodIcons.Pin,
                        title = suggestion.name,
                        detail = suggestion.detail,
                        plainIcon = true,
                        onClick = {
                            if (picking || search == null) return@ListRow
                            scope.launch {
                                picking = true
                                pick(suggestion)
                                picking = false
                            }
                        },
                    )
                }
                ListRow(
                    icon = PatulodIcons.Pin,
                    title = "Use “${query.trim()}”",
                    detail = "You'll add the street on the next step",
                    plainIcon = true,
                    divider = false,
                    onClick = {
                        stop.useTyped(query)
                        chosen()
                    },
                )
                if (suggestions.isNotEmpty()) {
                    Text(
                        text = "Search by Mapbox",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkTertiary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
            val shown = savedPlaces.filter { query.isBlank() || it.name.contains(query.trim(), true) || it.label.contains(query.trim(), true) }
            shown.forEachIndexed { index, place ->
                ListRow(
                    icon = PatulodGlyphs.Heart,
                    title = place.name,
                    detail = listOf(place.address, place.area).filter { it.isNotBlank() }.joinToString(", "),
                    plainIcon = true,
                    divider = index < shown.lastIndex,
                    onClick = {
                        if (areas.isEmpty()) {
                            say("Still loading the areas Komyuter serves. Try again in a moment.")
                        } else {
                            stop.fillSaved(place, areas)
                            chosen()
                        }
                    },
                )
            }
            if (savedPlaces.isEmpty() && query.isBlank()) {
                Text(
                    text = if (search != null) {
                        "Search for a place or a street in Baguio City or La Trinidad. Save the places you use most from Saved places in your account."
                    } else {
                        "Type the name of the place. Save the places you use most from Saved places in your account, and they'll show here."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * The confirm step, after the reference's ride chooser: the route on the map,
 * and a sheet with the one kind of ride there is (a motorcycle, one
 * passenger), the two stops, a fare the customer may suggest, a note, how
 * they'll pay and when. "Find riders" posts it. Stops that were typed rather
 * than picked ask for their street here.
 */
@Composable
internal fun RideConfirmStep(
    pickup: StopForm,
    dropoff: StopForm,
    areas: List<ServiceAreaDto>,
    errors: Map<String, String>,
    search: PlaceSearch?,
    say: (String) -> Unit,
    onOutside: (GeoPoint) -> Unit,
    savedPlaces: List<SavedPlace>,
    fees: FeeGuide,
    feeText: String,
    onFeeText: (String) -> Unit,
    note: String,
    onNote: (String) -> Unit,
    timingIndex: Int,
    onTiming: (Int) -> Unit,
    paymentIndex: Int,
    onPayment: (Int) -> Unit,
    busy: Boolean,
    ready: Boolean,
    onBack: () -> Unit,
    onEdit: (RideField) -> Unit,
    onFind: () -> Unit,
) {
    val colors = PatulodTheme.colors
    var choosingTime by remember { mutableStateOf(false) }
    // One road route for the map and for the distance, time and fare shown on the sheet.
    val route = rememberRoute(pickup.pin, dropoff.pin)
    val suggested = route?.let { fees.suggest(it.distanceMeters, ErrandCategory.Ride) }
    val suggestedPesos = suggested?.let { (it.centavos / 100).toString() }

    // The suggestion fills an empty fare, and follows the route when a stop changes,
    // until the customer types a fare of their own.
    var filledWith by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(suggestedPesos) {
        if (suggestedPesos != null && (feeText.isEmpty() || feeText == filledWith)) {
            onFeeText(suggestedPesos)
            filledWith = suggestedPesos
        }
    }

    MapSheetScaffold(
        overlay = {
            MapTopBar(start = { CircleIconButton(PatulodIcons.Back, "Back", onBack, style = CircleButtonStyle.Paper) }) {
                MapStatusPill(text = "${pickup.label.ifBlank { "Pickup" }} → ${dropoff.label.ifBlank { "Destination" }}", trailing = Timings[timingIndex].first.takeIf { timingIndex > 0 })
            }
        },
        map = { modifier, obscuredTop, obscuredBottom ->
            RouteMap(
                pickup = pickup.pin,
                dropoff = dropoff.pin,
                modifier = modifier,
                obscuredTop = obscuredTop,
                obscuredBottom = obscuredBottom,
                description = "Route from ${pickup.label} to ${dropoff.label}",
                route = route,
            )
        },
        sheetMaxFraction = 0.68f,
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(Radii.tile))
                            .background(colors.mist)
                            .clickable(role = Role.Button, onClickLabel = "When: ${Timings[timingIndex].first}") { choosingTime = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(PatulodIcons.Calendar, contentDescription = "When: ${Timings[timingIndex].first}", tint = colors.ink, modifier = Modifier.size(22.dp))
                    }
                    DropdownMenu(expanded = choosingTime, onDismissRequest = { choosingTime = false }) {
                        Timings.forEachIndexed { index, (label, _) ->
                            DropdownMenuItem(
                                text = { Text(label, fontWeight = if (index == timingIndex) FontWeight.SemiBold else FontWeight.Normal) },
                                onClick = {
                                    onTiming(index)
                                    choosingTime = false
                                },
                            )
                        }
                    }
                }
                PrimaryButton(
                    text = when {
                        busy -> "Finding riders…"
                        !ready -> "Add the street and pin for each stop"
                        else -> "Find riders"
                    },
                    enabled = ready && !busy,
                    onClick = onFind,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) {
        Spacer(Modifier.height(14.dp))
        // The one kind of ride there is, shown as the reference shows its chosen car.
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radii.card))
                .border(2.dp, colors.ink, RoundedCornerShape(Radii.card))
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtImage(PatulodArt.Scooter, Modifier.width(84.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Patulod", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text("Motorcycle · 1 passenger", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    // The road the fare is for, once Directions has it.
                    route?.let {
                        Text("${it.distanceLabel} · ${it.durationLabel}", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    }
                }
                // The reference puts the price on the chosen ride: here, the suggested fare.
                if (suggested != null) {
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                        Text(suggested.peso(), style = PatulodTextStyles.money, color = colors.ink)
                        Text("suggested", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
                Tag("Helmet provided")
                Tag("Riders quote", filled = true)
            }
        }

        Spacer(Modifier.height(14.dp))
        OutlinedCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Top) {
                RouteStops(
                    stops = listOf(
                        RouteStop(pickup.label.ifBlank { "Choose a pickup" }, pickup.detail(areas, "Pickup"), colors.pickup),
                        RouteStop(dropoff.label.ifBlank { "Choose a destination" }, dropoff.detail(areas, "Destination"), colors.dropoff),
                    ),
                    modifier = Modifier.weight(1f),
                )
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { onEdit(RideField.Pickup) }) { Text("Change", style = MaterialTheme.typography.labelMedium, color = colors.ink) }
                    TextButton(onClick = { onEdit(RideField.Destination) }) { Text("Change", style = MaterialTheme.typography.labelMedium, color = colors.ink) }
                }
            }
        }

        // A typed stop has a name but no street or pin yet: ask for them here.
        if (!pickup.isComplete) {
            StopFields("Pickup street", "Place name, like Home", pickup, areas, errors, "pickup", search, say, onOutside, savedPlaces)
        }
        if (!dropoff.isComplete) {
            StopFields("Destination street", "Place name, like SM City Baguio", dropoff, areas, errors, "dropoff", search, say, onOutside, savedPlaces)
        }

        FieldLabel("Suggest a fare")
        PatulodTextField(
            value = feeText,
            onValueChange = { onFeeText(it.filter(Char::isDigit).take(4)) },
            placeholder = "Optional",
            prefix = "₱",
            numeric = true,
            textStyle = PatulodTextStyles.money,
            error = errors["suggested_fee"],
        )
        Text(
            text = listOfNotNull(
                if (route != null && suggested != null) {
                    "Suggested for ${route.distanceLabel} by road. Change it if you like."
                } else {
                    null
                },
                "Riders can quote higher or lower. You choose whose offer to take.",
            ).joinToString(" "),
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            modifier = Modifier.padding(top = 6.dp),
        )

        FieldLabel("Note for your rider")
        PatulodTextField(
            value = note,
            onValueChange = { onNote(it.take(500)) },
            placeholder = "Landmark, or what you're carrying (optional)",
            singleLine = false,
            minLines = 2,
            error = errors["description"],
        )

        // The reference's quiet strip, with the rule every passenger should know.
        Row(
            Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radii.tile))
                .background(colors.mist)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(PatulodIcons.Helmet, contentDescription = null, tint = colors.ink, modifier = Modifier.size(22.dp))
            Text(
                text = "One passenger only. Wear the helmet your rider hands you, and check the plate before you get on. Komyuter doesn't insure rides.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.ink,
                modifier = Modifier.padding(start = 12.dp),
            )
        }

        // How they'll pay: the reference's card row, as cash or GCash handed to the rider.
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(PatulodGlyphs.Cash, contentDescription = null, tint = colors.ink, modifier = Modifier.size(20.dp))
            Text("Pay your rider", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary, modifier = Modifier.padding(start = 10.dp).weight(1f))
            PaymentMethods.forEachIndexed { index, (_, label) ->
                val chosen = index == paymentIndex
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (chosen) colors.onAccent else colors.ink,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (chosen) colors.accent else colors.mist)
                        .clickable(role = Role.RadioButton) { onPayment(index) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        Text(
            text = "Komyuter fee ₱0. Komyuter doesn't process or verify payments.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkTertiary,
            modifier = Modifier.padding(top = 10.dp),
        )
        if (areas.isEmpty()) {
            Text(
                text = "Loading the areas Komyuter serves…",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** A small tag on the ride card: outlined, or black for the one that matters. */
@Composable
private fun Tag(text: String, filled: Boolean = false) {
    val colors = PatulodTheme.colors
    val shape = RoundedCornerShape(Radii.chip)
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = if (filled) colors.onAccent else colors.ink,
        modifier = Modifier
            .clip(shape)
            .background(if (filled) colors.accent else colors.surface)
            .then(if (filled) Modifier else Modifier.border(1.dp, colors.line, shape))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
