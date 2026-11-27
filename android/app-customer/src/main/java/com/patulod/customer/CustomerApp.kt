package com.patulod.customer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.patulod.core.model.ErrandCategory
import com.patulod.core.network.UserDto
import com.patulod.customer.ui.EnsureAreas
import com.patulod.customer.ui.HomeScreen
import com.patulod.customer.ui.MyErrandsScreen
import com.patulod.customer.ui.OffersScreen
import com.patulod.customer.ui.OnboardingScreen
import com.patulod.customer.ui.PostErrandScreen
import com.patulod.customer.ui.TrackErrandScreen
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val POST = "post/{category}"
    const val ERRANDS = "errands/{tab}"
    const val ERRAND = "errand/{id}"
    const val OFFERS = "errand/{id}/offers"

    fun post(category: ErrandCategory) = "post/${category.wire}"
    fun errands(history: Boolean) = "errands/${if (history) "history" else "going"}"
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
    viewModel: CustomerViewModel = viewModel(key = "customer-${user.id}") {
        CustomerViewModel(session, ridesEnabled = BuildConfig.RIDES_ENABLED, customerName = user.name.orEmpty())
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var accountOpen by rememberSaveable { mutableStateOf(false) }

    // One place for every short message: failures, confirmations, features not built yet.
    val say: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    LaunchedEffect(viewModel) { viewModel.messages.collect(say) }

    // Fresh while on screen, quiet in the background (no live channel until Phase 3).
    LifecycleResumeEffect(viewModel) {
        viewModel.resume()
        onPauseOrDispose { viewModel.pause() }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = nav, startDestination = Routes.HOME) {
            composable(Routes.HOME) {
                HomeScreen(
                    state = state.copy(customerName = user.name ?: state.customerName),
                    onOpenMenu = { accountOpen = true },
                    onOpenErrand = { nav.navigate(Routes.errand(it)) },
                    onBookRide = { nav.navigate(Routes.post(ErrandCategory.Ride)) },
                    onPost = { nav.navigate(Routes.post(it)) },
                    onOpenErrands = { history -> nav.navigate(Routes.errands(history)) },
                )
            }
            composable(Routes.POST) { entry ->
                val category = ErrandCategory.fromWire(entry.arguments?.getString("category"))
                    ?.takeIf { !it.isRide || state.ridesEnabled }
                if (category == null) {
                    LaunchedEffect(Unit) { nav.popBackStack() }
                } else {
                    EnsureAreas(state.areas, viewModel::ensureAreas)
                    PostErrandScreen(
                        initialCategory = category,
                        areas = state.areas,
                        onBack = { nav.popBackStack() },
                        onPost = viewModel::post,
                        onPosted = { id ->
                            nav.navigate(Routes.errand(id)) { popUpTo(Routes.HOME) }
                            say(if (category.isRide) "Ride requested. Riders nearby can offer now." else "Errand posted. Riders nearby can offer now.")
                        },
                        say = say,
                    )
                }
            }
            composable(Routes.ERRANDS) { entry ->
                MyErrandsScreen(
                    state = state,
                    startOnHistory = entry.arguments?.getString("tab") == "history",
                    onBack = { nav.popBackStack() },
                    onOpenErrand = { nav.navigate(Routes.errand(it)) },
                )
            }
            composable(Routes.ERRAND) { entry ->
                val errand = state.find(entry.arguments?.getString("id"))
                if (errand == null) {
                    if (!state.loading) LaunchedEffect(Unit) { nav.popBackStack() }
                } else {
                    TrackErrandScreen(
                        errand = errand,
                        now = state.now,
                        onBack = { nav.popBackStack() },
                        onCompareOffers = { nav.navigate(Routes.offers(errand.id)) },
                        onConfirmDone = { viewModel.confirmDone(errand.id) },
                        onCancel = { reason ->
                            viewModel.cancel(errand.id, reason) { done ->
                                if (done) say("${if (errand.category.isRide) "Ride" else "Errand"} cancelled.")
                            }
                        },
                        say = say,
                    )
                }
            }
            composable(Routes.OFFERS) { entry ->
                val errand = state.find(entry.arguments?.getString("id"))
                if (errand == null) {
                    if (!state.loading) LaunchedEffect(Unit) { nav.popBackStack() }
                } else {
                    DisposableEffect(errand.id) {
                        viewModel.watchOffers(errand.id)
                        onDispose { viewModel.watchOffers(null) }
                    }
                    OffersScreen(
                        errand = errand,
                        offers = state.offersFor(errand.id),
                        onBack = { nav.popBackStack() },
                        onAccept = { offer, onDone ->
                            viewModel.acceptOffer(errand.id, offer) { accepted ->
                                onDone(accepted)
                                if (accepted) {
                                    nav.popBackStack()
                                    say("${offer.rider.firstName} is taking your ${if (errand.category.isRide) "ride" else "errand"}.")
                                }
                            }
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
