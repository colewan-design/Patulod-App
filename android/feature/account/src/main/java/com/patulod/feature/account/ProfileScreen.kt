package com.patulod.feature.account

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.patulod.core.auth.ChangeEmailSheet
import com.patulod.core.auth.DeleteAccountDialog
import com.patulod.core.auth.Session
import com.patulod.core.auth.formatMobile
import com.patulod.core.designsystem.ChoiceChips
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.model.ContactPreference
import com.patulod.core.network.ApiException
import com.patulod.core.network.UserDto
import com.patulod.core.network.apiCall
import com.patulod.feature.photos.PhotoSourceDialog
import com.patulod.feature.photos.UserAvatar
import com.patulod.feature.photos.preparePhoto
import com.patulod.feature.photos.rememberPhotoTaker
import com.patulod.feature.photos.uploadAvatar
import kotlinx.coroutines.launch

/** Editing the profile: what is being typed, and what is being sent. */
class ProfileEditViewModel(private val session: Session, user: UserDto) : ViewModel() {
    var name by mutableStateOf(user.name.orEmpty())
    var mobile by mutableStateOf(formatMobile(user.mobile))
    var preference by mutableStateOf(ContactPreference.fromWire(user.contactPreference))
    var errors by mutableStateOf(emptyMap<String, String>())
        private set
    var saving by mutableStateOf(false)
        private set
    var photoBusy by mutableStateOf(false)
        private set

    fun save(onDone: (String) -> Unit) {
        saving = true
        viewModelScope.launch {
            try {
                session.updateProfile(name, mobile, preference.wire)
                errors = emptyMap()
                onDone("Profile saved.")
            } catch (e: ApiException) {
                errors = e.fieldErrors
                onDone(e.message)
            } finally {
                saving = false
            }
        }
    }

    fun usePhoto(context: Context, uri: Uri, say: (String) -> Unit) {
        photoBusy = true
        viewModelScope.launch {
            try {
                session.updated(session.uploadAvatar(preparePhoto(context.applicationContext, uri)))
                say("Photo updated.")
            } catch (e: ApiException) {
                say(e.message)
            } catch (_: Exception) {
                say("Couldn't read that photo. Try another one.")
            } finally {
                photoBusy = false
            }
        }
    }

    fun removePhoto(say: (String) -> Unit) {
        photoBusy = true
        viewModelScope.launch {
            try {
                session.updated(apiCall { session.api.deleteAvatar() })
                say("Photo removed.")
            } catch (e: ApiException) {
                say(e.message)
            } finally {
                photoBusy = false
            }
        }
    }
}

/**
 * The profile (plan §5.1, "Edit name, avatar, contact preferences"): a photo
 * the other side of an errand sees, the name and number, and whether they'd
 * rather be messaged than called. [audience] says who sees it.
 */
@Composable
fun ProfileScreen(session: Session, user: UserDto, audience: String, onBack: () -> Unit, say: (String) -> Unit) {
    val colors = PatulodTheme.colors
    val context = LocalContext.current
    val vm: ProfileEditViewModel = viewModel(key = "profile-${user.id}") { ProfileEditViewModel(session, user) }
    var choosingPhoto by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var changingEmail by rememberSaveable { mutableStateOf(false) }
    val photos = rememberPhotoTaker(
        name = "avatar",
        onPicked = { uri -> vm.usePhoto(context, uri, say) },
        onNoCamera = { say("There's no camera app on this phone.") },
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(PatulodIcons.Back, "Back", onBack) },
        ) { FrameTitle("Profile") }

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
                    .padding(horizontal = 20.dp, vertical = 22.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = "Change photo", enabled = !vm.photoBusy) { choosingPhoto = true },
                    ) {
                        UserAvatar(user.name ?: user.email, user.avatarUrl, size = 84.dp)
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.ink),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (vm.photoBusy) {
                                CircularProgressIndicator(Modifier.size(16.dp), color = colors.page, strokeWidth = 2.dp)
                            } else {
                                Icon(PatulodIcons.Camera, contentDescription = null, tint = colors.page, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(if (user.avatarUrl == null) "Add a photo" else "Your photo", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                        Text(audience, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                        if (user.avatarUrl != null) {
                            TextButton(onClick = { vm.removePhoto(say) }, enabled = !vm.photoBusy) {
                                Text("Remove photo", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                            }
                        }
                    }
                }

                Label("Name")
                PatulodTextField(vm.name, { vm.name = it.take(100) }, "Your name", error = vm.errors["name"], enabled = !vm.saving)
                Label("Mobile number")
                PatulodTextField(vm.mobile, { vm.mobile = it.take(20) }, "0917 123 4567", numeric = true, error = vm.errors["mobile"], enabled = !vm.saving)
                Label("How to reach you about an errand")
                ChoiceChips(
                    options = ContactPreference.entries.map { it.label },
                    selected = vm.preference.ordinal,
                    onSelect = { vm.preference = ContactPreference.entries[it] },
                )
                Text(
                    text = if (vm.preference == ContactPreference.MessageOnly) {
                        "The other person never sees your number, so they can't call you, even if they can't find you. Watch for messages while an errand is on."
                    } else {
                        "The customer or rider on your errand sees your number from the moment a rider is chosen until 24 hours after it ends."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.height(18.dp))
                InfoRow("Email", user.email)
                Text(
                    text = "You sign in with this address. It isn't shown to anyone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkTertiary,
                )
                TextButton(onClick = { changingEmail = true }, enabled = !vm.saving) {
                    Text("Change email", style = MaterialTheme.typography.bodyLarge, color = colors.ink)
                }
                TextButton(onClick = { deleting = true }, enabled = !vm.saving, modifier = Modifier.padding(top = 18.dp)) {
                    Text("Delete account", style = MaterialTheme.typography.bodyLarge, color = colors.danger)
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                PrimaryButton(
                    text = if (vm.saving) "Saving…" else "Save",
                    enabled = !vm.saving && vm.name.isNotBlank() && vm.mobile.isNotBlank(),
                    onClick = { vm.save(say) },
                )
            }
        }
    }

    if (changingEmail) {
        ChangeEmailSheet(
            session = session,
            user = user,
            onDismiss = { changingEmail = false },
            onDone = {
                changingEmail = false
                say(it)
            },
        )
    }
    if (deleting) DeleteAccountDialog(session, onDismiss = { deleting = false })
    if (choosingPhoto) {
        PhotoSourceDialog(
            title = "Profile photo",
            onCamera = {
                choosingPhoto = false
                photos.take()
            },
            onGallery = {
                choosingPhoto = false
                photos.choose()
            },
            onDismiss = { choosingPhoto = false },
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = PatulodTheme.colors.ink,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
    )
}
