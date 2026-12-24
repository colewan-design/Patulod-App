package com.patulod.rider.application

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.network.LicenseDto
import com.patulod.core.network.LicenseState
import com.patulod.feature.photos.Photos
import java.time.LocalDate

/** What an approved rider should know about their license now, or null while it's fine. */
internal data class LicenseNotice(val title: String, val body: String, val action: String?)

internal fun LicenseDto.notice(): LicenseNotice? {
    val date = formatDate(LocalDate.parse(expiresOn))
    val expired = state == LicenseState.Expired
    return when {
        renewalSent -> LicenseNotice(
            "We're checking your renewed license",
            if (expired) "You can take new errands again once it's approved." else "You can keep taking errands until $date.",
            action = null,
        )
        renewalNote != null -> LicenseNotice(
            "Send your renewed license again",
            "$renewalNote${if (expired) " You can't take new errands until it's approved." else ""}",
            "Send it again",
        )
        expired -> LicenseNotice(
            "Your license expired on $date",
            "You can't take new errands until we've checked your renewed license. An errand you're on, you can finish.",
            "Send renewed license",
        )
        state == LicenseState.Expiring -> LicenseNotice(
            "Your license expires on $date",
            "Send us the renewed one before then, so you can keep taking errands.",
            "Send renewed license",
        )
        else -> null
    }
}

/** The notice as a card on the rider's home. */
@Composable
internal fun LicenseCard(license: LicenseDto, onRenew: () -> Unit, modifier: Modifier = Modifier) {
    val notice = license.notice() ?: return
    val colors = PatulodTheme.colors
    val urgent = notice.action != null && license.state == LicenseState.Expired
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (urgent) colors.dangerSoft else colors.mist)
            .padding(18.dp),
    ) {
        Text(notice.title, style = MaterialTheme.typography.titleSmall, color = if (urgent) colors.danger else colors.ink)
        Spacer(Modifier.height(4.dp))
        Text(notice.body, style = MaterialTheme.typography.bodyMedium, color = colors.ink)
        notice.action?.let {
            Spacer(Modifier.height(12.dp))
            PillButton(it, onRenew)
        }
    }
}

@Composable
internal fun LicenseRenewalScreen(vm: LicenseRenewalViewModel, onBack: () -> Unit, onSent: () -> Unit) {
    val colors = PatulodTheme.colors
    val context = LocalContext.current
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    // Survives the camera app taking over the screen.
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        pendingUri?.takeIf { saved }?.let { vm.usePhoto(Uri.parse(it)) }
        pendingUri = null
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(vm::usePhoto) }

    Column(Modifier.fillMaxSize().background(colors.frame)) {
        FrameTopBar(start = { CircleIconButton(PatulodIcons.Back, "Back", onBack) }) { FrameTitle("Renewed license") }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.page)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Text(
                "An administrator checks it, then your license here is up to date. Your old license photo is deleted.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkSecondary,
            )
            Spacer(Modifier.height(20.dp))
            Label("New expiry date")
            DateField(vm.expiry, error = vm.errors["license_expires_on"], onClick = { if (!vm.submitting) pickingDate = true })
            Spacer(Modifier.height(16.dp))
            PhotoCard(
                slot = PhotoSlot.License,
                photo = vm.photo,
                preparing = vm.preparing,
                error = vm.errors[PhotoSlot.License.field],
                enabled = !vm.submitting && !vm.preparing,
                onCamera = {
                    val uri = Photos.newCameraUri(context, PhotoSlot.License.field)
                    pendingUri = uri.toString()
                    try {
                        camera.launch(uri)
                    } catch (_: ActivityNotFoundException) {
                        vm.say("There's no camera app on this phone.")
                    }
                },
                onGallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
            vm.message?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger, modifier = Modifier.padding(top = 12.dp))
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(colors.page)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            PrimaryButton(if (vm.submitting) "Sending…" else "Send license", { vm.submit(onSent) }, enabled = vm.ready)
        }
    }

    if (pickingDate) {
        ExpiryPicker(initial = vm.expiry, onPick = { vm.onExpiry(it); pickingDate = false }, onDismiss = { pickingDate = false })
    }
}
