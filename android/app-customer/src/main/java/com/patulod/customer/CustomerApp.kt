package com.patulod.customer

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.patulod.core.auth.AccountSheet
import com.patulod.core.auth.Session
import com.patulod.core.auth.SessionGate
import com.patulod.core.auth.SignInScreen
import com.patulod.core.model.sample.SampleData
import com.patulod.core.network.UserDto
import com.patulod.customer.ui.BookRideScreen
import com.patulod.customer.ui.HomeScreen
import com.patulod.customer.ui.OffersScreen
import com.patulod.customer.ui.OnboardingScreen
import com.patulod.customer.ui.TrackErrandScreen
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val RIDE = "ride/new"
    const val ERRAND = "errand/{id}"
    const val OFFERS = "errand/{id}/offers"

    fun errand(id: String) = "errand/$id"
    fun offers(id: String) = "errand/$id/offers"
}

/**
 * Signed out: the onboarding, then sign-in. A new account then adds its name
 * and number. Signed in with a complete profile: the app itself.
 */
@Composable
fun CustomerApp() {
    val session = rememberSession()
    SessionGate(
        session = session,
        profileIntro = "Riders see your first name. Your number goes only to the rider who takes your errand.",
        signedOut = { SignedOut(session) },
    ) { user ->
        SignedIn(session, user)
    }
}

@Composable
private fun SignedOut(session: Session) {
    var signingIn by rememberSaveable { mutableStateOf(false) }
    if (signingIn) {
        SignInScreen(
            session = session,
            title = "Sign in or sign up",
            intro = "Enter your email and we'll send you a code. There's no password to remember.",
            onBack = { signingIn = false },
        )
    } else {
        OnboardingScreen(onStart = { signingIn = true })
    }
}

@Composable
private fun SignedIn(
    session: Session,
    user: UserDto,
    viewModel: CustomerViewModel = viewModel { CustomerViewModel(ridesEnabled = BuildConfig.RIDES_ENABLED) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var accountOpen by rememberSaveable { mutableStateOf(false) }

    // One place for every short message: hand-off failures and features not built yet.
    val say: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = nav, startDestination = Routes.HOME) {
            composable(Routes.HOME) {
                HomeScreen(
                    state = state.copy(customerName = user.name ?: state.customerName),
                    onOpenMenu = { accountOpen = true },
                    onOpenErrand = { nav.navigate(Routes.errand(it)) },
                    onBookRide = { nav.navigate(Routes.RIDE) },
                    say = say,
                )
            }
            // Registered only when rides are on, so a release build has no route to the screen at all.
            if (BuildConfig.RIDES_ENABLED) {
                composable(Routes.RIDE) {
                    BookRideScreen(
                        pickups = SampleData.savedPlaces,
                        destinations = SampleData.destinations,
                        areas = SampleData.serviceAreas,
                        onBack = { nav.popBackStack() },
                        onRequest = { pickup, destination, notes, fare ->
                            viewModel.requestRide(pickup, destination, notes, fare)?.let { id ->
                                nav.navigate(Routes.errand(id)) {
                                    popUpTo(Routes.HOME)
                                }
                            }
                        },
                    )
                }
            }
            composable(Routes.ERRAND) { entry ->
                val errand = state.find(entry.arguments?.getString("id"))
                if (errand == null) {
                    LaunchedEffect(Unit) { nav.popBackStack() }
                } else {
                    TrackErrandScreen(
                        errand = errand,
                        now = state.now,
                        onBack = { nav.popBackStack() },
                        onCompareOffers = { nav.navigate(Routes.offers(errand.id)) },
                        onConfirmDone = { viewModel.confirmDone(errand.id) },
                        say = say,
                    )
                }
            }
            composable(Routes.OFFERS) { entry ->
                val errand = state.find(entry.arguments?.getString("id"))
                if (errand == null) {
                    LaunchedEffect(Unit) { nav.popBackStack() }
                } else {
                    OffersScreen(
                        errand = errand,
                        offers = state.offersFor(errand.id),
                        onBack = { nav.popBackStack() },
                        onAccept = { offer ->
                            viewModel.acceptOffer(errand.id, offer.id)
                            nav.popBackStack()
                            say("${offer.rider.firstName} is taking your ${if (errand.category.isRide) "ride" else "errand"}.")
                        },
                    )
                }
            }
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
