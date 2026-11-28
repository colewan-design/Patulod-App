package com.patulod.rider

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalContext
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
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus
import com.patulod.feature.messaging.ErrandChat
import com.patulod.feature.photos.ErrandPhotoLoader
import com.patulod.feature.photos.LocalErrandPhotoLoader
import com.patulod.core.network.UserDto
import com.patulod.core.realtime.Live
import com.patulod.core.realtime.PatulodPush
import com.patulod.rider.application.RiderApplicationFlow
import com.patulod.rider.ui.ActiveErrandScreen
import com.patulod.rider.ui.MyOffersScreen
import com.patulod.rider.ui.OfferSheet
import com.patulod.rider.ui.RecentErrandsScreen
import com.patulod.rider.ui.RiderHomeScreen
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val ACTIVE = "active"
    const val OFFERS = "offers"
    const val RECENT = "recent"
    const val CHAT = "chat/{id}"

    fun chat(errandId: String) = "chat/$errandId"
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
    live: Live = rememberLive(),
    viewModel: RiderViewModel = viewModel(key = "rider-${user.id}") {
        RiderViewModel(ridesEnabled = BuildConfig.RIDES_ENABLED, session = session, live = live, user = user)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var offerFor by rememberSaveable { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var stepping by remember { mutableStateOf(false) }
    var accountOpen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val photoLoader = remember(session) { ErrandPhotoLoader(session) }

    val say: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    LaunchedEffect(viewModel) { viewModel.messages.collect(say) }

    // Live over Reverb while on screen, feed included; pushes (once Firebase is set up) while it isn't.
    LifecycleResumeEffect(viewModel) {
        live.start(user.id, rider = true)
        viewModel.resume()
        onPauseOrDispose {
            viewModel.pause()
            live.stop()
        }
    }
    PushSetup(session, app = "rider", userId = user.id)

    CompositionLocalProvider(LocalErrandPhotoLoader provides photoLoader) {
        Box(Modifier.fillMaxSize()) {
            NavHost(navController = nav, startDestination = Routes.HOME) {
                composable(Routes.HOME) {
                    RiderHomeScreen(
                        state = state.copy(riderName = user.name ?: state.riderName),
                        onOpenMenu = { accountOpen = true },
                        onOpenActive = { nav.navigate(Routes.ACTIVE) },
                        onSetAvailable = viewModel::setAvailable,
                        onMakeOffer = { offerFor = it.id },
                        onOpenOffers = {
                            viewModel.loadMyOffers()
                            nav.navigate(Routes.OFFERS)
                        },
                        onFilter = viewModel::setFilter,
                        onOpenMessages = {
                            viewModel.loadRecent()
                            nav.navigate(Routes.RECENT)
                        },
                    )
                }
                composable(Routes.ACTIVE) {
                    val active = state.active
                    if (active == null) {
                        LaunchedEffect(Unit) { nav.popBackStack() }
                    } else {
                        ActiveErrandScreen(
                            errand = active,
                            onBack = {
                                viewModel.clearFinished()
                                nav.popBackStack()
                            },
                            onAdvance = {
                                val finishing = active.status.next == ErrandStatus.Completed
                                stepping = true
                                viewModel.advanceActive { moved ->
                                    stepping = false
                                    if (moved && finishing) {
                                        val noun = if (active.category.isRide) "Ride" else "Errand"
                                        active.agreedFee?.let { say("$noun done. The whole ${it.peso()} is yours.") }
                                    }
                                }
                            },
                            onCancel = { reason ->
                                viewModel.cancelActive(reason) { done -> if (done) say("Cancelled. The customer can post it again.") }
                            },
                            onMessage = { nav.navigate(Routes.chat(active.id)) },
                            onRate = { stars, comment, onDone ->
                                viewModel.reviewActive(stars, comment) { done ->
                                    onDone(done)
                                    if (done) say("Thanks for rating ${active.customerName ?: "the customer"}.")
                                }
                            },
                            say = say,
                            stepping = stepping,
                            now = state.now,
                            onAddProof = { uri -> viewModel.addProof(context, uri) },
                            uploadingProof = state.uploadingProof,
                        )
                    }
                }
                composable(Routes.RECENT) {
                    RecentErrandsScreen(
                        errands = state.recent,
                        loading = !state.recentLoaded,
                        onBack = { nav.popBackStack() },
                        onOpenChat = { nav.navigate(Routes.chat(it)) },
                    )
                }
                composable(Routes.CHAT) { entry ->
                    val errand = state.findCarried(entry.arguments?.getString("id"))
                    val customer = errand?.customerName
                    if (errand == null || customer == null) {
                        LaunchedEffect(Unit) { nav.popBackStack() }
                    } else {
                        // Open counts as read here at once; on leaving, re-read the counts the chat left on the server.
                        DisposableEffect(errand.id) {
                            viewModel.clearUnread(errand.id)
                            onDispose {
                                viewModel.clearUnread(errand.id)
                                viewModel.refreshNow()
                            }
                        }
                        ErrandChat(
                            session = session,
                            live = live,
                            errandId = errand.id,
                            otherName = customer.substringBefore(' '),
                            errandTitle = ErrandCopy.title(errand),
                            canMessage = errand.canMessage,
                            onBack = { nav.popBackStack() },
                        )
                    }
                }
                composable(Routes.OFFERS) {
                    MyOffersScreen(
                        offers = state.myOffers,
                        onBack = { nav.popBackStack() },
                        onWithdraw = { id -> viewModel.withdrawOffer(id) { done -> if (done) say("Offer withdrawn.") } },
                    )
                }
            }

            state.findOpen(offerFor)?.let { errand ->
                OfferSheet(
                    errand = errand,
                    existing = state.offers[errand.id]?.takeIf { it.isPending },
                    onDismiss = { offerFor = null },
                    onSend = { fee, minutes, note ->
                        sending = true
                        viewModel.sendOffer(errand.id, fee, minutes, note) { sent ->
                            sending = false
                            if (sent) {
                                offerFor = null
                                say(if (errand.category.isRide) "Offer sent. The passenger can accept it now." else "Offer sent. The customer can accept it now.")
                            }
                        }
                    },
                    onWithdraw = {
                        sending = true
                        viewModel.withdrawOffer(errand.id) { done ->
                            sending = false
                            if (done) {
                                offerFor = null
                                say("Offer withdrawn.")
                            }
                        }
                    },
                    sending = sending,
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

/**
 * Registers this phone for pushes, and asks for permission to show them, but
 * only in a build with Firebase set up: asking when nothing can arrive is noise.
 */
@Composable
private fun PushSetup(session: Session, app: String, userId: Long) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(userId) {
        PatulodPush.register(context, session, app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && PatulodPush.isAvailable(context) && PatulodPush.needsPermission(context)) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
