package com.patulod.rider

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.patulod.core.auth.AccountSheet
import com.patulod.core.auth.Session
import com.patulod.core.auth.SessionGate
import com.patulod.core.auth.SignInScreen
import com.patulod.core.model.ErrandStatus
import com.patulod.core.network.UserDto
import com.patulod.rider.application.RiderApplicationFlow
import com.patulod.rider.ui.ActiveErrandScreen
import com.patulod.rider.ui.OfferSheet
import com.patulod.rider.ui.RiderHomeScreen
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val ACTIVE = "active"
}

/**
 * Signed out: sign-in. Signed in: the rider home if an administrator has
 * approved this account, otherwise the application and where it stands.
 * The account is re-read whenever the app comes back to the screen, so an
 * approval (or a suspension) shows without signing in again.
 */
@Composable
fun RiderApp() {
    val session = rememberSession()
    SessionGate(
        session = session,
        profileIntro = "Customers see your first name. Your number goes only to the customer whose errand you take.",
        signedOut = {
            SignInScreen(
                session = session,
                title = "Ride with Patulod",
                intro = "Sign in with your email to apply as a rider, or to go online once you're approved. We'll send you a code.",
            )
        },
    ) { user ->
        val scope = rememberCoroutineScope()
        LifecycleResumeEffect(Unit) {
            scope.launch { session.refresh() }
            onPauseOrDispose { }
        }
        if (user.isRider) RiderHome(session, user) else RiderApplicationFlow(session, user)
    }
}

@Composable
private fun RiderHome(
    session: Session,
    user: UserDto,
    viewModel: RiderViewModel = viewModel(key = "rider-${user.id}") {
        RiderViewModel(ridesEnabled = BuildConfig.RIDES_ENABLED, session = session, user = user)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var offerFor by rememberSaveable { mutableStateOf<String?>(null) }
    var accountOpen by rememberSaveable { mutableStateOf(false) }

    val say: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    LaunchedEffect(viewModel) { viewModel.messages.collect(say) }

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = nav, startDestination = Routes.HOME) {
            composable(Routes.HOME) {
                RiderHomeScreen(
                    state = state.copy(riderName = user.name ?: state.riderName),
                    onOpenMenu = { accountOpen = true },
                    onOpenActive = { nav.navigate(Routes.ACTIVE) },
                    onSetAvailable = viewModel::setAvailable,
                    onMakeOffer = { offerFor = it.id },
                    say = say,
                )
            }
            composable(Routes.ACTIVE) {
                val active = state.active
                if (active == null) {
                    LaunchedEffect(Unit) { nav.popBackStack() }
                } else {
                    ActiveErrandScreen(
                        errand = active,
                        onBack = { nav.popBackStack() },
                        onAdvance = {
                            val finishing = active.status.next == ErrandStatus.Completed
                            viewModel.advanceActive()
                            if (finishing) {
                                val noun = if (active.category.isRide) "Ride" else "Errand"
                                active.agreedFee?.let { say("$noun done. The whole ${it.peso()} is yours.") }
                            }
                        },
                        say = say,
                    )
                }
            }
        }

        state.findOpen(offerFor)?.let { errand ->
            OfferSheet(
                errand = errand,
                existing = state.offers[errand.id],
                onDismiss = { offerFor = null },
                onSend = { fee, minutes, note ->
                    viewModel.sendOffer(errand.id, fee, minutes, note)
                    offerFor = null
                    say(if (errand.category.isRide) "Offer sent. The passenger can accept it now." else "Offer sent. The customer can accept it now.")
                },
            )
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp),
        )
    }

    if (accountOpen) {
        AccountSheet(
            user = user,
            onSignOut = {
                accountOpen = false
                scope.launch { session.signOut() }
            },
            onDismiss = { accountOpen = false },
        )
    }
}
