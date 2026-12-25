package com.patulod.customer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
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
import com.patulod.core.designsystem.IconDisc
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodMotion
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.errand.icon
import com.patulod.core.designsystem.pressScale
import com.patulod.core.maps.FoundPlace
import com.patulod.core.maps.PinPicker
import com.patulod.core.maps.PlaceSearch
import com.patulod.core.maps.rememberPlaceSearch
import com.patulod.core.maps.rememberRoute
import com.patulod.core.model.GeoPoint
import com.patulod.core.network.areaAt
import com.patulod.core.network.box
import com.patulod.core.network.notThereYet
import com.patulod.core.network.outline
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandRules
import com.patulod.core.model.Money
import com.patulod.core.model.PurchaseFunding
import com.patulod.core.model.SafetyCopy
import com.patulod.feature.account.TipCard
import com.patulod.core.network.ApiException
import com.patulod.core.network.NewErrand
import com.patulod.core.network.NewStop
import com.patulod.core.network.ServiceAreaDto
import com.patulod.core.network.toApiTime
import com.patulod.core.model.MAX_PHOTOS_PER_KIND
import com.patulod.core.model.SavedPlace
import com.patulod.feature.photos.DraftPhotoStrip
import com.patulod.feature.photos.Photo
import com.patulod.feature.photos.PhotoAdd
import com.patulod.feature.photos.PhotoSourceDialog
import com.patulod.feature.photos.rememberPhotoTaker
import android.net.Uri
import androidx.activity.compose.BackHandler
import java.time.LocalDateTime
import java.util.UUID
import kotlin.math.roundToInt

/** How soon the customer needs it, as hours from now; null is "right away". */
internal val Timings: List<Pair<String, Long?>> = listOf("Right away" to null, "Within 2 h" to 2L, "Within 4 h" to 4L)

internal val PaymentMethods = listOf("cash" to "Cash", "gcash" to "GCash")

/**
 * Posting an errand or a ride (plan §5.1, "Post an errand"): the category,
 * what to do, the pickup and the drop-off with a landmark and an area, when,
 * a fee suggestion, and for pabili the purchase budget and who pays for the
 * goods first, and up to three optional reference photos (not for rides).
 * Then a review step, then post.
 *
 * Places are searched with Mapbox as the customer types, and picking one sets
 * its map pin and area; a spot no search knows is pinned on the map by hand.
 * Both stops need a pin inside an area Komyuter serves, so a build without a
 * Mapbox token can't post.
 */
@Composable
fun PostErrandScreen(
    initialCategory: ErrandCategory,
    areas: List<ServiceAreaDto>,
    onBack: () -> Unit,
    onPost: (body: NewErrand, key: String, onResult: (Result<String>) -> Unit) -> Unit,
    onPosted: (errandId: String) -> Unit,
    say: (String) -> Unit,
    photos: List<Photo> = emptyList(),
    preparingPhoto: Boolean = false,
    onAddPhoto: (Uri) -> Unit = {},
    onRemovePhoto: (index: Int) -> Unit = {},
    savedPlaces: List<SavedPlace> = emptyList(),
    /** A saved place chosen on the home screen: the drop-off or destination, filled in once. */
    initialDropoff: SavedPlace? = null,
    rules: ErrandRules = ErrandRules(),
    /** A place outside every area was chosen. */
    onOutside: (GeoPoint) -> Unit = {},
) {
    val colors = PatulodTheme.colors
    var choosingPhoto by rememberSaveable { mutableStateOf(false) }
    val photoTaker = rememberPhotoTaker(
        name = "reference",
        onPicked = onAddPhoto,
        onNoCamera = { say("There's no camera app on this phone.") },
    )

    var categoryWire by rememberSaveable { mutableStateOf(initialCategory.wire) }
    val category = ErrandCategory.fromWire(categoryWire) ?: initialCategory
    val copy = copyFor(category)
    val ride = category.isRide

    var description by rememberSaveable { mutableStateOf("") }
    val pickup = rememberSaveable(saver = StopForm.Saver) { StopForm() }
    val dropoff = rememberSaveable(saver = StopForm.Saver) { StopForm() }
    var timingIndex by rememberSaveable { mutableIntStateOf(0) }
    var feeText by rememberSaveable { mutableStateOf("") }
    var budgetText by rememberSaveable { mutableStateOf("") }
    var fundingIndex by rememberSaveable { mutableIntStateOf(0) }
    var paymentIndex by rememberSaveable { mutableIntStateOf(0) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    // One key per form: a retry after a dropped connection can't post twice.
    val key = rememberSaveable { UUID.randomUUID().toString() }
    var busy by remember { mutableStateOf(false) }
    // Mapbox place suggestions under the address fields; null in a build without a token.
    val search = rememberPlaceSearch()
    var errors by remember { mutableStateOf(emptyMap<String, String>()) }

    val fee = feeText.toLongOrNull()?.takeIf { it in 1..9_999 }?.let(Money::pesos)
    val maxBudget = rules.items.maxPurchaseBudget
    val typedBudget = budgetText.toLongOrNull()?.let(Money::pesos)
    val budget = typedBudget?.takeIf { it.centavos in 1..maxBudget.centavos }
    val ready = areas.isNotEmpty() &&
        (ride || description.trim().length >= 3) &&
        pickup.isComplete && dropoff.isComplete &&
        (!category.isPurchase || budget != null)

    fun body(): NewErrand = NewErrand(
        category = category.wire,
        description = description.trim().ifBlank { "One passenger" },
        pickup = pickup.toNewStop(areas),
        dropoff = dropoff.toNewStop(areas),
        suggestedFee = fee?.centavos,
        purchaseBudget = if (category.isPurchase) budget?.centavos else null,
        purchaseFunding = if (category.isPurchase) PurchaseFunding.entries[fundingIndex].wire else null,
        paymentMethod = PaymentMethods[paymentIndex].first,
        neededBy = Timings[timingIndex].second?.let { LocalDateTime.now().plusHours(it).toApiTime() },
    )

    // A saved place handed in from home fills the drop-off once the areas are known.
    var seeded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initialDropoff, areas.isNotEmpty()) {
        if (!seeded && initialDropoff != null && areas.isNotEmpty()) {
            dropoff.fillSaved(initialDropoff, areas)
            seeded = true
        }
    }
    var rideStep by rememberSaveable { mutableIntStateOf(0) }
    var rideField by rememberSaveable { mutableStateOf(RideField.Destination) }

    // Once both pins are set: the distance riders see, and what the suggested fee is worked out from.
    val settled = !ride || rideStep == 1
    val route = rememberRoute(pickup.pin.takeIf { settled }, dropoff.pin.takeIf { settled })
    // The suggestion fills an empty fee, and follows the route and the category, until the
    // customer types a fee of their own. The ride's confirm step does the same for itself.
    val suggestedPesos = if (ride) null else route?.let { rules.fees.suggest(it.distanceMeters, category) }?.let { (it.centavos / 100).toString() }
    var filledWith by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(suggestedPesos) {
        if (suggestedPesos != null && (feeText.isEmpty() || feeText == filledWith)) {
            feeText = suggestedPesos
            filledWith = suggestedPesos
        }
    }

    fun submit() {
        busy = true
        onPost(body().copy(distanceMeters = route?.distanceMeters?.roundToInt()?.takeIf { it > 0 }), key) { result ->
            busy = false
            result.onSuccess(onPosted).onFailure { failure ->
                val problem = failure as? ApiException
                errors = problem?.fieldErrors.orEmpty()
                if (errors.isNotEmpty()) reviewing = false
                say(problem?.message ?: "Couldn't post it. Try again.")
            }
        }
    }

    if (ride) {
        // A ride is planned on the hero, then confirmed over the map; back steps between them.
        BackHandler(enabled = rideStep == 1) { rideStep = 0 }
        if (rideStep == 0) {
            RidePlanStep(
                pickup = pickup,
                dropoff = dropoff,
                areas = areas,
                savedPlaces = savedPlaces,
                search = search,
                say = say,
                onOutside = onOutside,
                startWith = rideField,
                onBack = onBack,
                onPlanned = { rideStep = 1 },
            )
        } else {
            RideConfirmStep(
                pickup = pickup,
                dropoff = dropoff,
                areas = areas,
                errors = errors,
                search = search,
                say = say,
                onOutside = onOutside,
                savedPlaces = savedPlaces,
                fees = rules.fees,
                feeText = feeText,
                onFeeText = { feeText = it },
                note = description,
                onNote = { description = it },
                timingIndex = timingIndex,
                onTiming = { timingIndex = it },
                paymentIndex = paymentIndex,
                onPayment = { paymentIndex = it },
                busy = busy,
                ready = ready,
                onBack = { rideStep = 0 },
                onEdit = {
                    rideField = it
                    rideStep = 0
                },
                onFind = ::submit,
            )
        }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = {
                CircleIconButton(
                    icon = PatulodIcons.Back,
                    description = "Back",
                    onClick = { if (reviewing) reviewing = false else onBack() },
                )
            },
        ) { FrameTitle(if (reviewing) "Review" else copy.title) }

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
                if (reviewing) {
                    Review(
                        category = category,
                        description = description.trim().ifBlank { "One passenger" },
                        pickup = pickup,
                        dropoff = dropoff,
                        areas = areas,
                        timing = Timings[timingIndex].first,
                        fee = fee,
                        budget = budget,
                        funding = PurchaseFunding.entries[fundingIndex],
                        payment = PaymentMethods[paymentIndex].second,
                        photoCount = if (ride) 0 else photos.size,
                    )
                } else {
                    Text(copy.heading, style = MaterialTheme.typography.headlineMedium, color = colors.ink)
                    Text(copy.intro, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)

                    if (!ride) {
                        Spacer(Modifier.height(16.dp))
                        CategoryPicker(selected = category, onSelect = { categoryWire = it.wire })
                    }

                    FieldLabel(copy.describeLabel)
                    PatulodTextField(
                        value = description,
                        onValueChange = { description = it.take(500) },
                        placeholder = copy.describeHint,
                        singleLine = false,
                        minLines = 2,
                        error = errors["description"],
                    )
                    if (!ride) {
                        Text(
                            text = rules.items.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    if (!ride) {
                        FieldLabel("Photos")
                        Text(
                            text = "Optional: the item, the shelf, the queue. Riders who browse see these, so leave out faces, IDs and addresses.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        DraftPhotoStrip(
                            photos = photos,
                            onRemove = onRemovePhoto,
                            add = if (photos.size < MAX_PHOTOS_PER_KIND) {
                                PhotoAdd(label = "Add photo", busy = preparingPhoto, onClick = { choosingPhoto = true })
                            } else {
                                null
                            },
                        )
                    }

                    if (category.isPurchase) {
                        FieldLabel("Spend up to")
                        PatulodTextField(
                            value = budgetText,
                            onValueChange = { budgetText = it.filter(Char::isDigit).take(5) },
                            placeholder = "0",
                            prefix = "₱",
                            numeric = true,
                            textStyle = PatulodTextStyles.money,
                            error = errors["purchase_budget"] ?: if (typedBudget != null && budget == null) "Between ₱1 and ${maxBudget.peso()}." else null,
                        )
                        Text(
                            text = "This is your money for the items, not the rider's fee. Who pays first?",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                        )
                        ChoiceChips(
                            options = listOf("I send it first", "Rider pays first"),
                            selected = fundingIndex,
                            onSelect = { fundingIndex = it },
                        )
                        Text(
                            text = if (PurchaseFunding.entries[fundingIndex] == PurchaseFunding.CustomerFirst) {
                                "You send or hand the money to your rider before they buy."
                            } else {
                                "Only riders willing to pay first will offer. You repay them at the drop-off."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    StopFields(copy.pickupTitle, copy.pickupHint, pickup, areas, errors, "pickup", search, say, onOutside, savedPlaces)
                    StopFields(copy.dropoffTitle, copy.dropoffHint, dropoff, areas, errors, "dropoff", search, say, onOutside, savedPlaces)

                    FieldLabel("When")
                    ChoiceChips(options = Timings.map { it.first }, selected = timingIndex, onSelect = { timingIndex = it })

                    FieldLabel("Suggested ${ErrandCopy.feeWord(category)}")
                    PatulodTextField(
                        value = feeText,
                        onValueChange = { feeText = it.filter(Char::isDigit).take(4) },
                        placeholder = "Optional",
                        prefix = "₱",
                        numeric = true,
                        textStyle = PatulodTextStyles.money,
                        error = errors["suggested_fee"],
                    )
                    Text(
                        text = listOfNotNull(
                            if (route != null && feeText == filledWith) "Suggested for ${route.distanceLabel} by road. Change it if you like." else null,
                            "Riders can quote higher or lower. You choose whose offer to take.",
                        ).joinToString(" "),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(top = 6.dp),
                    )

                    FieldLabel("You'll pay your rider with")
                    ChoiceChips(
                        options = PaymentMethods.map { it.second },
                        selected = paymentIndex,
                        onSelect = { paymentIndex = it },
                    )

                    if (ride) {
                        Spacer(Modifier.height(18.dp))
                        MistCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(PatulodIcons.Helmet, contentDescription = null, tint = colors.ink, modifier = Modifier.size(28.dp))
                                Text(
                                    text = "One passenger only. Wear the helmet your rider hands you, and check the plate number before you get on. Komyuter doesn't insure rides.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.ink,
                                    modifier = Modifier.padding(start = 12.dp),
                                )
                            }
                        }
                    }
                    if (areas.isEmpty()) {
                        Text(
                            text = "Loading the areas Komyuter serves…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(top = 12.dp),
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
                if (reviewing) {
                    PrimaryButton(
                        text = if (busy) "Posting…" else if (ride) "Find riders" else "Post errand",
                        enabled = !busy && !preparingPhoto,
                        onClick = ::submit,
                    )
                    TextButton(onClick = { reviewing = false }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("Edit", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                    }
                } else {
                    PrimaryButton(
                        text = when {
                            ready -> "Review"
                            pickup.needsOnlyPin || dropoff.needsOnlyPin -> "Set the pin on the map"
                            else -> copy.incompleteHint
                        },
                        enabled = ready,
                        onClick = {
                            errors = emptyMap()
                            reviewing = true
                        },
                    )
                }
            }
        }
    }

    if (choosingPhoto) {
        PhotoSourceDialog(
            title = "Add a photo",
            onCamera = {
                choosingPhoto = false
                photoTaker.take()
            },
            onGallery = {
                choosingPhoto = false
                photoTaker.choose()
            },
            onDismiss = { choosingPhoto = false },
        )
    }
}

/** What the customer is about to post, and who will see what. */
@Composable
private fun Review(
    category: ErrandCategory,
    description: String,
    pickup: StopForm,
    dropoff: StopForm,
    areas: List<ServiceAreaDto>,
    timing: String,
    fee: Money?,
    budget: Money?,
    funding: PurchaseFunding,
    payment: String,
    photoCount: Int,
) {
    val colors = PatulodTheme.colors
    Text("Check it over", style = MaterialTheme.typography.headlineMedium, color = colors.ink)
    Text(
        text = "Riders nearby see the areas and what to do. Your address, name and number go only to the rider you choose.",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.inkSecondary,
    )
    Spacer(Modifier.height(14.dp))
    InfoRow("Category", category.label)
    InfoRow(if (category.isRide) "Notes" else "Errand", description)
    InfoRow("Pickup", pickup.summary(areas))
    InfoRow(ErrandCopy.dropoffLabel(category), dropoff.summary(areas))
    InfoRow("When", timing)
    if (photoCount > 0) InfoRow("Photos", "$photoCount, seen by riders nearby")
    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.line)
    InfoRow("Your suggestion", fee?.peso() ?: "None: riders quote")
    if (category.isPurchase && budget != null) {
        InfoRow("Purchase", "Up to ${budget.peso()}")
        InfoRow("Paid first by", if (funding == PurchaseFunding.CustomerFirst) "You" else "The rider, repaid by you")
    }
    InfoRow("Komyuter fee", Money.Zero.peso())
    InfoRow("Payment", "$payment, directly to your rider", emphasize = true)
    Text(
        text = "Komyuter doesn't process or verify payments.",
        style = MaterialTheme.typography.bodySmall,
        color = colors.inkTertiary,
        modifier = Modifier.padding(top = 4.dp),
    )
    if (!category.isRide) {
        TipCard("Not allowed", SafetyCopy.notAllowed, Modifier.padding(top = 14.dp))
        Text(
            text = "Riders can turn these down and report them, and Komyuter takes them off.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/**
 * Name, street, landmark and map pin for one end of the errand. The name and
 * street fields suggest places as the customer types; picking one fills the
 * street and barangay and sets the pin, which can also be set or moved on the
 * map. The pin decides the area. [onOutside] hears of a place in no area.
 */
@Composable
internal fun StopFields(
    title: String,
    nameHint: String,
    stop: StopForm,
    areas: List<ServiceAreaDto>,
    errors: Map<String, String>,
    errorPrefix: String,
    search: PlaceSearch?,
    say: (String) -> Unit,
    onOutside: (GeoPoint) -> Unit,
    saved: List<SavedPlace> = emptyList(),
) {
    val colors = PatulodTheme.colors
    val within = remember(areas) { areas.box }
    val pick: (FoundPlace, Boolean) -> Unit = { place, fromName ->
        stop.fill(place, fromNameField = fromName, areas = areas)?.let {
            say(it)
            onOutside(place.point)
        }
    }
    val pickFailed = { say("Couldn't load that place. Type the address and set the pin on the map.") }
    var pinning by rememberSaveable(errorPrefix) { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .padding(top = 12.dp, end = 8.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(if (errorPrefix == "pickup") colors.pickup else colors.dropoff),
        )
        FieldLabel(title)
    }
    // Saved places fill the whole stop in one tap.
    if (saved.isNotEmpty() && areas.isNotEmpty()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            items(saved, key = { it.id }) { place ->
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.mist)
                        .selectable(selected = false, role = Role.Button, onClick = { stop.fillSaved(place, areas) })
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
    MistCard(Modifier.fillMaxWidth()) {
        PlaceField(
            value = stop.label,
            onValueChange = { stop.label = it.take(80) },
            placeholder = nameHint,
            search = search,
            within = within,
            session = { stop.session },
            onPick = { pick(it, true) },
            onPickFailed = pickFailed,
            error = errors["$errorPrefix.label"],
        )
        PlaceField(
            value = stop.address,
            onValueChange = {
                stop.address = it.take(160)
                // Adding a house number keeps the pin; starting over doesn't.
                if (it.isBlank()) stop.clearPin()
            },
            placeholder = if (search != null) "Street address, or search for it" else "Street address",
            search = search,
            within = within,
            session = { stop.session },
            onPick = { pick(it, false) },
            onPickFailed = pickFailed,
            error = errors["$errorPrefix.address"],
            modifier = Modifier.padding(top = 8.dp),
        )
        PatulodTextField(
            value = stop.locality,
            onValueChange = { stop.locality = it.take(60) },
            placeholder = "Barangay, like Aurora Hill (optional)",
            error = errors["$errorPrefix.locality"],
            modifier = Modifier.padding(top = 8.dp),
        )
        PatulodTextField(
            value = stop.landmark,
            onValueChange = { stop.landmark = it.take(160) },
            placeholder = "Landmark, like the green gate (optional)",
            error = errors["$errorPrefix.landmark"],
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Icon(PatulodIcons.Pin, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
            Text(
                text = when {
                    search == null -> "This build has no map, so it can't set pins."
                    stop.pin != null -> "Pinned in ${areas.getOrNull(stop.areaIndex)?.name ?: "your area"}"
                    else -> "No pin yet. Search above, or set it on the map."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 6.dp, end = 8.dp),
            )
            if (search != null && within != null) {
                PillButton(if (stop.pin == null) "Set pin" else "Check pin", { pinning = true })
            }
        }
        (errors["$errorPrefix.service_area_id"] ?: errors["$errorPrefix.latitude"])?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger, modifier = Modifier.padding(top = 6.dp))
        }
    }

    if (pinning && within != null) {
        PinPicker(
            title = title,
            pin = stop.pin,
            center = within.center,
            areas = remember(areas) { areas.map { it.outline } },
            onPick = { point ->
                val problem = stop.setPin(point, areas)
                pinning = false
                if (problem != null) {
                    say(problem)
                    onOutside(point)
                }
            },
            onDismiss = { pinning = false },
        )
    }
}

/** The errand categories as a sideways row of pills; rides have their own way in. */
@Composable
private fun CategoryPicker(selected: ErrandCategory, onSelect: (ErrandCategory) -> Unit) {
    val colors = PatulodTheme.colors
    LazyRow(
        contentPadding = PaddingValues(0.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(ErrandCategory.errands, key = { it.wire }) { category ->
            val chosen = category == selected
            val interaction = remember { MutableInteractionSource() }
            val container by animateColorAsState(if (chosen) colors.accent else colors.mist, PatulodMotion.change(), label = "category")
            val content by animateColorAsState(if (chosen) colors.onAccent else colors.ink, PatulodMotion.change(), label = "category text")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .pressScale(interaction)
                    .clip(RoundedCornerShape(14.dp))
                    .background(container)
                    .selectable(
                        selected = chosen,
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        role = Role.RadioButton,
                        onClick = { onSelect(category) },
                    )
                    .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            ) {
                IconDisc(category.icon, size = 32.dp, container = colors.surface)
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = PatulodTheme.colors.ink,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
    )
}

/** One end of the errand while it is being typed. Survives rotation and process death. */
internal class StopForm(
    label: String = "",
    address: String = "",
    locality: String = "",
    landmark: String = "",
    areaIndex: Int = 0,
    pin: GeoPoint? = null,
    session: String = UUID.randomUUID().toString(),
) {
    var label by mutableStateOf(label)
    var address by mutableStateOf(address)
    var locality by mutableStateOf(locality)
    var landmark by mutableStateOf(landmark)
    var areaIndex by mutableIntStateOf(areaIndex)

    /** From a picked place or set by hand; always inside the area at [areaIndex]. Null until then. */
    var pin by mutableStateOf(pin)
        private set

    /** The Mapbox search session for this stop; a new one starts after each pick. */
    var session: String = session
        private set

    val isComplete: Boolean get() = label.isNotBlank() && address.isNotBlank() && pin != null

    /** Everything is typed; only the pin is missing. */
    val needsOnlyPin: Boolean get() = label.isNotBlank() && address.isNotBlank() && pin == null

    /** Keeps what was typed as the place's name, with no street or pin yet. */
    fun useTyped(text: String) {
        session = UUID.randomUUID().toString()
        label = text.trim().take(80)
        address = ""
        locality = ""
        landmark = ""
        pin = null
    }

    /** "Pickup · 12 Kayang St, Baguio City", or a prompt for the street while it is missing. */
    fun detail(areas: List<ServiceAreaDto>, role: String): String {
        if (address.isBlank()) return "$role · add the street below"
        val area = areas.getOrNull(areaIndex)?.name
        return "$role · " + listOfNotNull(address.trim(), locality.trim().ifBlank { null }, area).joinToString(", ")
    }

    fun clearPin() {
        pin = null
    }

    /** Puts the pin on [point], and the stop in its area. Returns a message instead when it is in none. */
    fun setPin(point: GeoPoint, areas: List<ServiceAreaDto>): String? {
        val area = areas.areaAt(point) ?: return areas.notThereYet
        areaIndex = areas.indexOf(area)
        pin = point
        return null
    }

    /**
     * Fills this stop from a picked place: its area, pin, street and
     * barangay, and its name when picked from the name field (or when the name
     * is still empty and it is a store). Returns a message instead when the
     * place is outside every area Komyuter serves.
     */
    fun fill(place: FoundPlace, fromNameField: Boolean, areas: List<ServiceAreaDto>): String? {
        session = UUID.randomUUID().toString()
        setPin(place.point, areas)?.let { return it }
        if (fromNameField || (label.isBlank() && place.isPlace)) label = place.name.take(80)
        place.address?.let { address = it.take(160) }
        place.locality?.let { locality = it.take(60) }
        return null
    }

    /** Fills every field from a saved place, its pin included if it has one inside an area served now. */
    fun fillSaved(place: SavedPlace, areas: List<ServiceAreaDto>) {
        session = UUID.randomUUID().toString()
        label = place.label
        address = place.address
        locality = place.locality.orEmpty()
        landmark = place.landmark.orEmpty()
        areas.indexOfFirst { it.id == place.serviceAreaId }.takeIf { it >= 0 }?.let { areaIndex = it }
        pin = null
        place.point?.let { setPin(it, areas) }
    }

    fun toNewStop(areas: List<ServiceAreaDto>): NewStop = NewStop(
        label = label.trim(),
        address = address.trim(),
        landmark = landmark.trim().ifBlank { null },
        locality = locality.trim().ifBlank { null },
        serviceAreaId = areas[areaIndex.coerceIn(0, areas.lastIndex)].id,
        latitude = pin?.latitude,
        longitude = pin?.longitude,
    )

    /** "Home · 12 Kayang St, Sto. Tomas, Baguio City" */
    fun summary(areas: List<ServiceAreaDto>): String {
        val area = areas.getOrNull(areaIndex)?.name
        val where = listOfNotNull(address.trim(), locality.trim().ifBlank { null }, area).joinToString(", ")
        return "${label.trim()} · $where" + landmark.trim().ifBlank { null }?.let { " ($it)" }.orEmpty()
    }

    companion object {
        val Saver = listSaver<StopForm, Any>(
            save = {
                listOf(
                    it.label, it.address, it.locality, it.landmark, it.areaIndex, it.session,
                    it.pin?.latitude ?: Double.NaN, it.pin?.longitude ?: Double.NaN,
                )
            },
            restore = {
                val latitude = it[6] as Double
                val longitude = it[7] as Double
                StopForm(
                    label = it[0] as String,
                    address = it[1] as String,
                    locality = it[2] as String,
                    landmark = it[3] as String,
                    areaIndex = it[4] as Int,
                    pin = if (latitude.isNaN() || longitude.isNaN()) null else GeoPoint(latitude, longitude),
                    session = it[5] as String,
                )
            },
        )
    }
}

/** The words on the form, per category. */
private data class FormCopy(
    val title: String,
    val heading: String,
    val intro: String,
    val describeLabel: String,
    val describeHint: String,
    val pickupTitle: String,
    val pickupHint: String,
    val dropoffTitle: String,
    val dropoffHint: String,
    val incompleteHint: String,
)

private fun copyFor(category: ErrandCategory): FormCopy {
    val intro = "Riders nearby send their price, and you choose who does it. You pay your rider directly."
    return when (category) {
        ErrandCategory.Pabili -> FormCopy(
            "Pabili", "What should we buy?", intro,
            "Shopping list", "Rice 5 kg, eggs (1 tray), cooking oil 1 L",
            "Store", "Store name, like Puregold Magsaysay",
            "Bring it to", "Place name, like Home",
            "Add the list, store, drop-off and budget",
        )
        ErrandCategory.Parcel -> FormCopy(
            "Parcel", "What are we sending?", intro,
            "What's being sent", "Signed documents in a brown envelope",
            "Pick it up from", "Place name, like Office",
            "Deliver to", "Place name, like Home",
            "Add what, from where and to where",
        )
        ErrandCategory.FoodPickup -> FormCopy(
            "Food pickup", "What are we picking up?", intro,
            "The order", "Two family packs under the name Santos, already paid",
            "Restaurant", "Restaurant name",
            "Bring it to", "Place name, like Home",
            "Add the order, restaurant and drop-off",
        )
        ErrandCategory.Queueing -> FormCopy(
            "Queueing", "Where should we queue?", intro,
            "What to queue for", "Get a queue number at the BIR office and hold my place",
            "Queue at", "Place name, like City Hall",
            "Report back at", "Place name, like Home",
            "Add what, where, and where to report back",
        )
        ErrandCategory.Custom -> FormCopy(
            "Custom errand", "What needs doing?", intro,
            "Describe it", "What the rider should do, step by step",
            "Start at", "Place name",
            "Finish at", "Place name",
            "Add what, and where it starts and ends",
        )
        ErrandCategory.Ride -> FormCopy(
            "Patulod", "Where to?",
            "A motorcycle ride for one. Riders nearby quote a fare, and you choose who takes you.",
            "Note for your rider", "Landmark, or what you're carrying (optional)",
            "Pick me up at", "Place name, like Home",
            "Destination", "Place name, like SM City Baguio",
            "Add your pickup and destination",
        )
    }
}

/** Asks for the service areas again when the form opens without them (the first request failed). */
@Composable
fun EnsureAreas(areas: List<ServiceAreaDto>, load: () -> Unit) {
    LaunchedEffect(areas.isEmpty()) { if (areas.isEmpty()) load() }
}
