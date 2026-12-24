package com.patulod.rider.application

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.patulod.core.auth.AccountSheet
import com.patulod.core.auth.DeleteAccountDialog
import com.patulod.core.auth.Session
import com.patulod.core.designsystem.ChipTone
import com.patulod.core.designsystem.ChoiceChips
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.LogoPill
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.SectionHeader
import com.patulod.core.designsystem.StatusChip
import com.patulod.core.model.Support
import com.patulod.core.network.RiderApplicationDto
import com.patulod.core.network.RiderStatus
import com.patulod.core.network.UserDto
import androidx.hilt.navigation.compose.hiltViewModel
import com.patulod.feature.account.TipCard
import com.patulod.feature.photos.Photo
import com.patulod.feature.photos.Photos
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Everything a signed-in account sees before it is an approved rider: the
 * application form, then where the application stands. Approval swaps this
 * for the rider home, the next time the account is read.
 */
@Composable
internal fun RiderApplicationFlow(session: Session, user: UserDto) {
    val context = LocalContext.current
    val vm: RiderApplicationViewModel = hiltViewModel()
    val scope = rememberCoroutineScope()
    var accountOpen by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val status = user.rider?.status
    var reapplying by rememberSaveable(status) { mutableStateOf(false) }
    val openAccount = { accountOpen = true }

    if (status == null || reapplying) {
        ApplicationForm(vm, onBack = if (reapplying) ({ reapplying = false }) else null, onOpenAccount = openAccount)
    } else {
        StatusScreen(
            status = status,
            reviewNote = user.rider?.reviewNote,
            application = vm.application,
            checking = vm.checking,
            onCheckAgain = vm::checkAgain,
            onApplyAgain = { reapplying = true },
            onOpenAccount = openAccount,
        )
    }

    if (accountOpen) {
        AccountSheet(
            user = user,
            onSignOut = {
                accountOpen = false
                scope.launch { session.signOut() }
            },
            onDeleteAccount = {
                accountOpen = false
                deleting = true
            },
            onDismiss = { accountOpen = false },
        )
    }
    if (deleting) DeleteAccountDialog(session, onDismiss = { deleting = false })
}

@Composable
private fun StatusScreen(
    status: RiderStatus,
    reviewNote: String?,
    application: RiderApplicationDto?,
    checking: Boolean,
    onCheckAgain: () -> Unit,
    onApplyAgain: () -> Unit,
    onOpenAccount: () -> Unit,
) {
    val colors = PatulodTheme.colors
    val copy = when (status) {
        RiderStatus.Pending -> StatusCopy(
            chip = "Waiting for review", tone = ChipTone.Active,
            title = "We're checking your application",
            body = "An administrator compares your selfie with your license and checks your OR/CR. " +
                "Rider tools open here once you're approved. You can close the app while you wait.",
        )
        RiderStatus.Rejected -> StatusCopy(
            chip = "Not approved", tone = ChipTone.Alert,
            title = "Your application needs another try",
            body = "Fix what's below and apply again. You'll take the photos again.",
        )
        RiderStatus.Suspended -> StatusCopy(
            chip = "Suspended", tone = ChipTone.Alert,
            title = "Your rider access is paused",
            body = "You can still use Komyuter as a customer. If you think this is a mistake, write to ${Support.EMAIL} within 14 days.",
        )
        RiderStatus.Approved -> StatusCopy(
            chip = "Approved", tone = ChipTone.Done,
            title = "You're approved",
            body = "Check again to open your rider tools.",
        )
    }

    Column(Modifier.fillMaxSize().background(colors.frame)) {
        FrameTopBar(start = { CircleIconButton(PatulodIcons.Menu, "Account", onOpenAccount) }) { LogoPill(suffix = "Rider", inverted = true) }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.page)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            StatusChip(copy.chip, copy.tone)
            Spacer(Modifier.height(14.dp))
            Text(copy.title, style = MaterialTheme.typography.headlineLarge, color = colors.ink, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(10.dp))
            Text(copy.body, style = MaterialTheme.typography.bodyLarge, color = colors.inkSecondary)

            if (reviewNote != null && status != RiderStatus.Pending) {
                Spacer(Modifier.height(20.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.dangerSoft)
                        .padding(18.dp),
                ) {
                    Text(
                        if (status == RiderStatus.Rejected) "What to fix" else "Reason",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.danger,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(reviewNote, style = MaterialTheme.typography.bodyLarge, color = colors.ink)
                }
            }

            application?.let { sent ->
                Spacer(Modifier.height(24.dp))
                SectionHeader("What you sent")
                Spacer(Modifier.height(10.dp))
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        sent.vehicleModel?.let { model ->
                            InfoRow("Motorcycle", listOfNotNull(model, sent.vehicleYear, sent.vehicleColor).joinToString(" · "))
                        }
                        InfoRow("Plate", sent.plateNumber)
                        InfoRow("License", sent.licenseNumber)
                        InfoRow("License expires", formatDate(LocalDate.parse(sent.licenseExpiresOn)))
                        InfoRow("Sent", formatDate(OffsetDateTime.parse(sent.submittedAt).atZoneSameInstant(Manila).toLocalDate()))
                    }
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(colors.page)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            if (status == RiderStatus.Rejected) {
                PrimaryButton("Apply again", onApplyAgain)
            }
            TextButton(onClick = onCheckAgain, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
                Text(if (checking) "Checking…" else "Check again")
            }
        }
    }
}

private data class StatusCopy(val chip: String, val tone: ChipTone, val title: String, val body: String)

@Composable
private fun ApplicationForm(vm: RiderApplicationViewModel, onBack: (() -> Unit)?, onOpenAccount: () -> Unit) {
    val colors = PatulodTheme.colors
    val context = LocalContext.current
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    // Survive the camera app taking over the screen (and, rarely, this process being restarted).
    var pendingSlot by rememberSaveable { mutableStateOf<PhotoSlot?>(null) }
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val slot = pendingSlot
        val uri = pendingUri
        if (saved && slot != null && uri != null) vm.usePhoto(slot, Uri.parse(uri))
        pendingSlot = null
        pendingUri = null
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val slot = pendingSlot
        if (uri != null && slot != null) vm.usePhoto(slot, uri)
        pendingSlot = null
    }
    val takePhoto: (PhotoSlot) -> Unit = { slot ->
        val uri = Photos.newCameraUri(context, slot.field)
        pendingSlot = slot
        pendingUri = uri.toString()
        try {
            camera.launch(uri)
        } catch (_: ActivityNotFoundException) {
            vm.say("There's no camera app on this phone.")
        }
    }
    val choosePhoto: (PhotoSlot) -> Unit = { slot ->
        pendingSlot = slot
        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    if (onBack != null) BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().background(colors.frame)) {
        FrameTopBar(
            start = {
                if (onBack != null) {
                    CircleIconButton(PatulodIcons.Back, "Back", onBack)
                } else {
                    CircleIconButton(PatulodIcons.Menu, "Account", onOpenAccount)
                }
            },
        ) { FrameTitle("Apply to ride") }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.page)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Text(
                "Komyuter checks every rider before their first errand.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkSecondary,
            )

            TipCard(
                "What you need",
                listOf(
                    "To be 18 or older",
                    "A motorcycle or scooter, with its current OR/CR",
                    "A valid professional driver's license that covers motorcycles",
                    "The owner's signed authorization, if it isn't registered to you",
                ),
                Modifier.padding(top = 16.dp),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .toggleable(value = vm.isAdult, enabled = !vm.submitting, role = Role.Checkbox, onValueChange = vm::onAdult)
                    .padding(vertical = 10.dp),
            ) {
                Checkbox(
                    checked = vm.isAdult,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(checkedColor = colors.action, checkmarkColor = colors.onAction),
                )
                Text("I'm 18 or older", style = MaterialTheme.typography.bodyLarge, color = colors.ink, modifier = Modifier.padding(start = 12.dp))
            }
            vm.errors["is_adult"]?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger) }

            Spacer(Modifier.height(24.dp))
            SectionHeader("Your motorcycle")
            Spacer(Modifier.height(4.dp))
            Text(
                "Customers see these on your offers, so they know which bike to look for.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Label("Make and model")
            PatulodTextField(vm.model, vm::onModel, "Honda Click 125i", error = vm.errors["vehicle_model"], enabled = !vm.submitting)
            Spacer(Modifier.height(12.dp))
            Label("Model year")
            PatulodTextField(vm.year, vm::onYear, "2024", numeric = true, error = vm.errors["vehicle_year"], enabled = !vm.submitting)
            Spacer(Modifier.height(12.dp))
            Label("Colour")
            PatulodTextField(vm.color, vm::onColor, "Red", error = vm.errors["vehicle_color"], enabled = !vm.submitting)
            Spacer(Modifier.height(12.dp))
            Label("Plate number")
            PatulodTextField(vm.plate, vm::onPlate, "ABC 1234", error = vm.errors["plate_number"], enabled = !vm.submitting)

            Spacer(Modifier.height(12.dp))
            Label("Is it registered to you?")
            ChoiceChips(
                options = listOf("Yes, it's mine", "No, someone else's"),
                selected = when (vm.ownsMotorcycle) {
                    true -> 0
                    false -> 1
                    null -> -1
                },
                onSelect = { if (!vm.submitting) vm.onOwnsMotorcycle(it == 0) },
            )
            vm.errors["owns_motorcycle"]?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger) }

            Spacer(Modifier.height(24.dp))
            SectionHeader("Your license")
            Spacer(Modifier.height(10.dp))
            Label("License number")
            PatulodTextField(vm.licenseNumber, vm::onLicenseNumber, "N01-23-456789", error = vm.errors["license_number"], enabled = !vm.submitting)
            Spacer(Modifier.height(12.dp))
            Label("Expires on")
            DateField(vm.expiry, error = vm.errors["license_expires_on"], onClick = { if (!vm.submitting) pickingDate = true })

            Spacer(Modifier.height(24.dp))
            SectionHeader("Photos")
            Spacer(Modifier.height(4.dp))
            Text(
                "Only Komyuter's administrators see these, to check who you are.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )
            Spacer(Modifier.height(12.dp))
            vm.slots.forEach { slot ->
                PhotoCard(
                    slot = slot,
                    photo = vm.photos[slot],
                    preparing = vm.preparing == slot,
                    error = vm.errors[slot.field],
                    enabled = !vm.submitting && vm.preparing == null,
                    onCamera = { takePhoto(slot) },
                    onGallery = if (slot.cameraOnly) null else ({ choosePhoto(slot) }),
                )
                Spacer(Modifier.height(12.dp))
            }

            vm.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger) }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .background(colors.page)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            PrimaryButton(if (vm.submitting) "Sending…" else "Send application", vm::submit, enabled = vm.ready)
        }
    }

    if (pickingDate) {
        ExpiryPicker(initial = vm.expiry, onPick = { vm.onExpiry(it); pickingDate = false }, onDismiss = { pickingDate = false })
    }
}

@Composable
internal fun PhotoCard(
    slot: PhotoSlot,
    photo: Photo?,
    preparing: Boolean,
    error: String?,
    enabled: Boolean,
    onCamera: () -> Unit,
    onGallery: (() -> Unit)?,
) {
    val colors = PatulodTheme.colors
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.mist),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    preparing -> CircularProgressIndicator(Modifier.size(24.dp), color = colors.ink, strokeWidth = 2.dp)
                    photo != null -> Image(photo.thumbnail, contentDescription = "${slot.label} photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else -> Icon(
                        when (slot) {
                            PhotoSlot.License -> PatulodIcons.License
                            PhotoSlot.Orcr -> PatulodIcons.OrCr
                            PhotoSlot.Selfie -> PatulodIcons.Selfie
                            PhotoSlot.OwnerAuthorization -> PatulodIcons.OrCr
                        },
                        contentDescription = null,
                        tint = colors.inkTertiary,
                    )
                }
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(slot.label, style = MaterialTheme.typography.titleSmall, color = colors.ink)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (photo != null) "Ready to send" else slot.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (photo != null) colors.ink else colors.inkSecondary,
                )
            }
        }
        Row(
            Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton(if (photo == null) "Take photo" else "Retake", onCamera, enabled = enabled)
            if (onGallery != null) PillButton("From gallery", onGallery, enabled = enabled)
        }
        error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.danger, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp))
        }
    }
}

/** Looks like a text field; opens a calendar. */
@Composable
internal fun DateField(value: LocalDate?, error: String?, onClick: () -> Unit) {
    val colors = PatulodTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, if (error != null) colors.danger else colors.line),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = "Choose the expiry date", onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                value?.let(::formatDate) ?: "Choose a date",
                style = MaterialTheme.typography.bodyLarge,
                color = if (value != null) colors.ink else colors.inkTertiary,
                modifier = Modifier.weight(1f),
            )
            Icon(PatulodIcons.Calendar, contentDescription = null, tint = colors.ink)
        }
    }
    error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger, modifier = Modifier.padding(start = 16.dp, top = 4.dp)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExpiryPicker(initial: LocalDate?, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val today = LocalDate.now(Manila)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        yearRange = today.year..today.year + 15,
        selectableDates = object : SelectableDates {
            // A license that has expired can't be used to apply.
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } },
                enabled = state.selectedDateMillis != null,
            ) { Text("Done") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = state, title = { Text("License expiry", modifier = Modifier.padding(start = 24.dp, top = 16.dp)) })
    }
}

@Composable
internal fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = PatulodTheme.colors.ink, modifier = Modifier.padding(bottom = 8.dp))
}

private val Manila: ZoneId = ZoneId.of("Asia/Manila")

internal fun formatDate(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
