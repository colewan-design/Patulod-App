package com.patulod.core.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.network.UserDto

/**
 * Moves the account to another email address: the new address, then the code
 * emailed to it. The old one isn't asked for anything, so losing that mailbox
 * is no obstacle while the phone is still signed in. Closing the sheet to go
 * and read the email keeps its place. [onDone] gets the line to show.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeEmailSheet(session: Session, user: UserDto, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    val colors = PatulodTheme.colors
    // The address this replaces: the account having another one is how the sheet knows it's done.
    val old = rememberSaveable { user.email }
    val vm = viewModel(key = "change-email-$old") { EmailCodeViewModel(session::requestEmailChange, session::changeEmail) }
    LaunchedEffect(user.email) {
        if (user.email != old) onDone("You now sign in with ${user.email}.")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            val codeSent = vm.step == EmailCodeStep.Code
            Text(
                text = if (codeSent) "Check your new email" else "Change your email",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.ink,
            )
            Text(
                text = if (codeSent) {
                    "We sent a 6-digit code to ${vm.email}. It works once, for 10 minutes. Can't find it? Check spam."
                } else {
                    "We'll send a code to the new address. After that you sign in with it, in both Komyuter apps, and we let $old know."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
            )
            Spacer(Modifier.height(18.dp))
            if (codeSent) {
                CodeField(vm)
            } else {
                PatulodTextField(
                    value = vm.email,
                    onValueChange = vm::onEmail,
                    placeholder = "New email address",
                    keyboardType = KeyboardType.Email,
                    error = vm.emailError,
                    enabled = !vm.busy,
                )
            }
            Messages(error = vm.message, notice = vm.notice)
            Spacer(Modifier.height(18.dp))
            if (codeSent) {
                PrimaryButton(if (vm.busy) "Checking…" else "Change email", vm::verify, enabled = !vm.busy && vm.code.length == 6)
                ResendButton(vm)
                TextButton(onClick = vm::backToEmail, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Use a different address")
                }
            } else {
                PrimaryButton(if (vm.busy) "Sending…" else "Email me a code", vm::sendCode, enabled = !vm.busy && vm.email.isNotBlank())
            }
        }
    }
}
