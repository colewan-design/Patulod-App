package com.patulod.core.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.patulod.core.model.Support
import com.patulod.core.designsystem.Avatar
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodMark
import com.patulod.core.designsystem.PatulodMotion
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.StatusBarIcons
import com.patulod.core.network.UserDto
import kotlinx.coroutines.launch

/**
 * Picks the screen for where the person stands: a check of the saved
 * sign-in, [signedOut], the profile step for a new account, or the app's
 * [content] for a complete one.
 */
@Composable
fun SessionGate(
    session: Session,
    profileIntro: String,
    signedOut: @Composable () -> Unit,
    content: @Composable (UserDto) -> Unit,
) {
    val state by session.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // Once per launch: a saved sign-in, whether shown from memory or still unchecked, is checked with the server.
    LaunchedEffect(session) {
        if (session.state.value !is SessionState.SignedOut) session.refresh()
    }

    // Signing in or out fades the next screen up over the last; a refreshed account keeps its screen.
    AnimatedContent(
        targetState = state,
        contentKey = { it.screenKey() },
        transitionSpec = { PatulodMotion.screenFade() },
        label = "session",
    ) { current ->
        when (current) {
            SessionState.Checking -> LaunchScreen()
            is SessionState.Unreachable -> UnreachableScreen(current.message, onRetry = { scope.launch { session.refresh() } })
            SessionState.SignedOut -> signedOut()
            is SessionState.SignedIn ->
                if (current.user.profileComplete) content(current.user) else ProfileScreen(session, current.user, profileIntro)
        }
    }
}

/** Which screen a session state shows: states with the same key share one screen. */
private fun SessionState.screenKey(): String = when (this) {
    SessionState.Checking -> "checking"
    is SessionState.Unreachable -> "unreachable"
    SessionState.SignedOut -> "signed out"
    is SessionState.SignedIn -> if (user.profileComplete) "app ${user.id}" else "profile ${user.id}"
}

/** Step one and two of every sign-in: email, then the code we email to it. */
@Composable
fun SignInScreen(
    session: Session,
    title: String,
    intro: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val vm = viewModel { EmailCodeViewModel(session::requestCode, session::verify) }

    // The code step slides in over the email step; "change email" slides it back off.
    AnimatedContent(
        targetState = vm.step,
        transitionSpec = {
            if (targetState.ordinal > initialState.ordinal) PatulodMotion.screenForward() else PatulodMotion.screenBack()
        },
        label = "sign-in step",
    ) { step ->
        when (step) {
            EmailCodeStep.Email -> AuthPage(
                title = title,
                intro = intro,
                modifier = modifier,
                onBack = onBack,
                footer = {
                    PrimaryButton(if (vm.busy) "Sending…" else "Email me a code", vm::sendCode, enabled = !vm.busy && vm.email.isNotBlank())
                },
            ) {
                FieldLabel("Email")
                PatulodTextField(
                    value = vm.email,
                    onValueChange = vm::onEmail,
                    placeholder = "you@example.com",
                    keyboardType = KeyboardType.Email,
                    error = vm.emailError,
                    enabled = !vm.busy,
                )
                Messages(error = vm.message, notice = null)
            }

            EmailCodeStep.Code -> AuthPage(
                title = "Check your email",
                intro = "We sent a 6-digit code to ${vm.email}. It works once, for 10 minutes.",
                modifier = modifier,
                onBack = vm::backToEmail,
                footer = {
                    PrimaryButton(if (vm.busy) "Checking…" else "Continue", vm::verify, enabled = !vm.busy && vm.code.length == 6)
                    ResendButton(vm)
                },
            ) {
                FieldLabel("Code")
                CodeField(vm)
                Messages(error = vm.message, notice = vm.notice)
                Text(
                    text = "Can't find it? Check spam, or go back to fix the address.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PatulodTheme.colors.inkSecondary,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
internal fun CodeField(vm: EmailCodeViewModel) {
    PatulodTextField(
        value = vm.code,
        onValueChange = vm::onCode,
        placeholder = "123456",
        keyboardType = KeyboardType.NumberPassword,
        error = vm.codeError,
        textStyle = MaterialTheme.typography.headlineMedium,
    )
}

@Composable
internal fun ResendButton(vm: EmailCodeViewModel) {
    TextButton(
        onClick = vm::resend,
        enabled = vm.resendIn == 0 && !vm.busy,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        Text(if (vm.resendIn > 0) "Send a new code in ${vm.resendIn}s" else "Send a new code")
    }
}

/** The step after a first sign-in: who you are, a number to reach you on, and consent. */
@Composable
fun ProfileScreen(session: Session, user: UserDto, intro: String, modifier: Modifier = Modifier) {
    val vm = viewModel { ProfileViewModel(session, user) }
    val colors = PatulodTheme.colors

    AuthPage(
        title = "A little about you",
        intro = intro,
        modifier = modifier,
        footer = {
            PrimaryButton(if (vm.busy) "Saving…" else "Continue", vm::save, enabled = !vm.busy && vm.ready)
            TextButton(onClick = vm::startOver, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("Not ${user.email}? Sign out")
            }
        },
    ) {
        FieldLabel("Your name")
        PatulodTextField(vm.name, vm::onName, "Ana Santos", error = vm.nameError, enabled = !vm.busy)
        Spacer(Modifier.height(16.dp))
        FieldLabel("Mobile number")
        PatulodTextField(vm.mobile, vm::onMobile, "0917 123 4567", keyboardType = KeyboardType.Phone, error = vm.mobileError, enabled = !vm.busy)
        Spacer(Modifier.height(16.dp))
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = vm.consent, role = Role.Checkbox, onValueChange = vm::onConsent)
                .padding(vertical = 4.dp),
        ) {
            Checkbox(
                checked = vm.consent,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(checkedColor = colors.action, checkmarkColor = colors.onAction),
            )
            Text(
                text = buildAnnotatedString {
                    val underlined = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.SemiBold))
                    append("I agree to Komyuter's ")
                    withLink(LinkAnnotation.Url(Support.TERMS_URL, underlined)) { append("Terms") }
                    append(" and ")
                    withLink(LinkAnnotation.Url(Support.PRIVACY_URL, underlined)) { append("Privacy Notice") }
                    append(", and to my email, name and number being used to run my errands.")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
                modifier = Modifier.padding(start = 12.dp, top = 2.dp),
            )
        }
        vm.consentError?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger) }
        Messages(error = vm.message, notice = null)
    }
}

/** The signed-in account, and the way out. Opened from the menu button on either home screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(user: UserDto, onSignOut: () -> Unit, onDeleteAccount: () -> Unit, onDismiss: () -> Unit) {
    val colors = PatulodTheme.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(user.name ?: user.email, size = 56.dp)
                Column(Modifier.padding(start = 16.dp)) {
                    Text(user.name.orEmpty(), style = MaterialTheme.typography.titleLarge, color = colors.ink)
                    Text(user.email, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                }
            }
            Spacer(Modifier.height(20.dp))
            InfoRow("Mobile", formatMobile(user.mobile))
            Spacer(Modifier.height(24.dp))
            PrimaryButton("Sign out", onSignOut)
            TextButton(onClick = onDeleteAccount, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("Delete account", style = MaterialTheme.typography.bodyLarge, color = colors.danger)
            }
        }
    }
}

@Composable
private fun LaunchScreen() {
    val colors = PatulodTheme.colors
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.page),
        contentAlignment = Alignment.Center,
    ) {
        PatulodMark(height = 72.dp, tint = colors.ink, contentDescription = "Komyuter")
    }
}

@Composable
private fun UnreachableScreen(message: String, onRetry: () -> Unit) {
    AuthPage(
        title = "Can't reach Komyuter",
        intro = message,
        footer = { PrimaryButton("Try again", onRetry) },
    ) {}
}

/** The frame every sign-in step shares: mark (or back), headline, intro, fields, and the action at the bottom. */
@Composable
private fun AuthPage(
    title: String,
    intro: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    footer: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = PatulodTheme.colors
    StatusBarIcons(darkIcons = !colors.isDark)
    if (onBack != null) BackHandler(onBack = onBack)

    Column(
        modifier
            .fillMaxSize()
            .background(colors.page)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
    ) {
        Box(Modifier.padding(top = 12.dp).size(48.dp), contentAlignment = Alignment.CenterStart) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(PatulodIcons.Back, "Back", tint = colors.ink) }
            } else {
                PatulodMark(height = 40.dp, tint = colors.ink, contentDescription = "Komyuter")
            }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 20.dp),
        ) {
            Text(title, style = MaterialTheme.typography.displaySmall, color = colors.ink, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(10.dp))
            Text(intro, style = MaterialTheme.typography.bodyLarge, color = colors.inkSecondary)
            Spacer(Modifier.height(28.dp))
            content()
        }
        Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(0.dp), content = footer)
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = PatulodTheme.colors.ink,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
internal fun Messages(error: String?, notice: String?) {
    val colors = PatulodTheme.colors
    error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger, modifier = Modifier.padding(top = 12.dp)) }
    notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.ink, modifier = Modifier.padding(top = 12.dp)) }
}
