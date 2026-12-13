package com.patulod.customer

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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.patulod.core.auth.Session
import com.patulod.core.auth.SessionGate
import com.patulod.core.auth.SignInScreen
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandSide
import com.patulod.core.network.UserDto
import com.patulod.core.realtime.Live
import com.patulod.core.realtime.PatulodPush
import com.patulod.feature.messaging.ErrandChat
import com.patulod.feature.photos.LocalErrandPhotoLoader
import com.patulod.customer.ui.EnsureAreas
import com.patulod.customer.ui.HomeScreen
import com.patulod.customer.ui.MyErrandsScreen
import com.patulod.customer.ui.OffersScreen
import com.patulod.customer.ui.OnboardingScreen
import com.patulod.customer.ui.PostErrandScreen
import com.patulod.core.designsystem.profile.RiderProfileScreen
import com.patulod.customer.ui.SavedPlacesScreen
import com.patulod.feature.account.AccountMenuScreen
import com.patulod.feature.account.BlockedPeopleScreen
import com.patulod.feature.account.MenuEntry
import com.patulod.feature.account.NoticesScreen
import com.patulod.feature.account.ProfileScreen
import com.patulod.feature.account.ReportSheet
import com.patulod.feature.account.ReportTarget
import com.patulod.feature.account.SafetyScreen
import com.patulod.feature.photos.UserAvatar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import com.patulod.customer.ui.TrackErrandScreen
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val POST = "post/{category}"
    const val ERRANDS = "errands/{tab}"
    const val ERRAND = "errand/{id}"
    const val OFFERS = "errand/{id}/offers"
    const val CHAT = "errand/{id}/chat"
    const val RIDER = "rider/{id}"
    const val MENU = "menu"
    const val PROFILE = "profile"
    const val PLACES = "places"
    const val NOTICES = "notices"
    const val SAFETY = "safety"
    const val BLOCKED = "blocked"

    fun post(category: ErrandCategory) = "post/${category.wire}"
    fun chat(id: String) = "errand/$id/chat"
    fun errands(history: Boolean) = "errands/${if (history) "history" else "going"}"
    fun errand(id: String) = "errand/$id"
    fun offers(id: String) = "errand/$id/offers"
    fun rider(id: String) = "rider/$id"
}

/**
 * Signed out: the onboarding the first time (DataStore remembers it was seen),
 * then sign-in. A new account then adds its name and number. Signed in with a
 * complete profile: the app itself.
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
    val preferences = rememberPreferences()
    val seen by preferences.onboardingSeen.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var signingIn by rememberSaveable { mutableStateOf(false) }
    when {
        // Still reading the flag: a blank page for a moment, not a flash of the wrong screen.
        seen == null -> Box(Modifier.fillMaxSize())
        signingIn || seen == true -> SignInScreen(
            session = session,
            title = "Sign in or sign up",
            intro = "Enter your email and we'll send you a code. There's no password to remember.",
            onBack = if (seen == true) null else ({ signingIn = false }),
        )
        else -> OnboardingScreen(
            onStart = {
                signingIn = true
                scope.launch { preferences.markOnboardingSeen() }
            },
        )
    }
}

@Composable
private fun SignedIn(
    session: Session,
    user: UserDto,
    live: Live = rememberLive(),
    viewModel: CustomerViewModel = hiltViewModel(key = "customer-${user.id}"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val photoLoader = rememberPhotoLoader()
    var reporting by rememberSaveable(stateSaver = ReportTarget.Saver) { mutableStateOf(null) }

    // One place for every short message: failures, confirmations, features not built yet.
    val say: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    LaunchedEffect(viewModel) { viewModel.messages.collect(say) }

    // Live over Reverb while on screen; pushes (once Firebase is set up) while it isn't.
    LifecycleResumeEffect(viewModel) {
        live.start(user.id, rider = false)
        viewModel.resume()
        onPauseOrDispose {
            viewModel.pause()
            live.stop()
        }
    }
    PushSetup(session, app = "customer", userId = user.id)

    CompositionLocalProvider(LocalErrandPhotoLoader provides photoLoader) {
        Box(Modifier.fillMaxSize()) {
            NavHost(navController = nav, startDestination = Routes.HOME) {
                composable(Routes.HOME) {
                    HomeScreen(
                        state = state.copy(customerName = user.name ?: state.customerName),
                        onOpenMenu = { nav.navigate(Routes.MENU) },
                        onOpenNotices = { nav.navigate(Routes.NOTICES) },
                        onOpenErrand = { nav.navigate(Routes.errand(it)) },
                        onBookRide = { nav.navigate(Routes.post(ErrandCategory.Ride)) },
                        onPost = {
                            viewModel.clearDraftPhotos()
                            nav.navigate(Routes.post(it))
                        },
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
                            onBack = {
                                viewModel.clearDraftPhotos()
                                nav.popBackStack()
                            },
                            onPost = viewModel::post,
                            onPosted = { id ->
                                nav.navigate(Routes.errand(id)) { popUpTo(Routes.HOME) }
                                say(if (category.isRide) "Ride requested. Riders nearby can offer now." else "Errand posted. Riders nearby can offer now.")
                            },
                            say = say,
                            photos = state.draftPhotos,
                            preparingPhoto = state.preparingPhoto,
                            onAddPhoto = { uri -> viewModel.addDraftPhoto(context, uri) },
                            onRemovePhoto = viewModel::removeDraftPhoto,
                            savedPlaces = state.savedPlaces,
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
                            onMessage = { nav.navigate(Routes.chat(errand.id)) },
                            onRate = { stars, comment, onDone ->
                                viewModel.review(errand.id, stars, comment) { done ->
                                    onDone(done)
                                    if (done) say("Thanks for rating ${errand.rider?.firstName ?: "your rider"}.")
                                }
                            },
                            say = say,
                            onAddPhoto = { uri -> viewModel.addReferencePhoto(context, errand.id, uri) },
                            onRemovePhoto = { photoId -> viewModel.removePhoto(errand.id, photoId) { done -> if (done) say("Photo removed.") } },
                            uploadingPhoto = state.uploadingTo == errand.id,
                            onReport = { reporting = aboutRider(errand) },
                        )
                    }
                }
                composable(Routes.CHAT) { entry ->
                    val errand = state.find(entry.arguments?.getString("id"))
                    val rider = errand?.rider
                    if (errand == null || rider == null) {
                        if (!state.loading) LaunchedEffect(Unit) { nav.popBackStack() }
                    } else {
                        // Open counts as read here at once; on leaving, re-read the count the chat left on the server.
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
                            otherName = rider.firstName,
                            errandTitle = ErrandCopy.title(errand),
                            canMessage = errand.canMessage,
                            onBack = { nav.popBackStack() },
                            onReport = { reporting = aboutRider(errand) },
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
                            onOpenRider = { nav.navigate(Routes.rider(it)) },
                        )
                    }
                }
                composable(Routes.RIDER) { entry ->
                    val riderId = entry.arguments?.getString("id")
                    if (riderId == null) {
                        LaunchedEffect(Unit) { nav.popBackStack() }
                    } else {
                        LaunchedEffect(riderId) { viewModel.loadRiderProfile(riderId) }
                        val profile = state.riderProfiles[riderId]
                        // The offer this profile was opened from says who a report is about.
                        val offer = state.offers.values.flatten().firstOrNull { it.rider.id == riderId }
                        RiderProfileScreen(
                            profile = profile,
                            onBack = { nav.popBackStack() },
                            avatar = { size -> profile?.let { UserAvatar(it.rider.name, it.rider.avatarUrl, size = size) } },
                            onReport = offer?.let {
                                { reporting = ReportTarget(it.errandId, ErrandSide.Customer, it.rider.firstName, matched = false, offerId = it.id) }
                            },
                        )
                    }
                }
                composable(Routes.MENU) {
                    AccountMenuScreen(
                        user = user,
                        subtitle = user.email,
                        entries = listOf(
                            MenuEntry(Icons.Outlined.Person, "Profile", "Photo, name, number, how to reach you") { nav.navigate(Routes.PROFILE) },
                            MenuEntry(Icons.Outlined.Bookmarks, "Saved places", savedPlacesLabel(state.savedPlaces.size)) { nav.navigate(Routes.PLACES) },
                            MenuEntry(Icons.AutoMirrored.Outlined.ReceiptLong, "My errands", "Going and history") { nav.navigate(Routes.errands(history = false)) },
                            MenuEntry(
                                icon = Icons.Outlined.Notifications,
                                label = "Notifications",
                                detail = if (state.unreadNotices > 0) "${state.unreadNotices} new" else "News about your errands",
                                badge = state.unreadNotices > 0,
                            ) { nav.navigate(Routes.NOTICES) },
                            MenuEntry(Icons.Outlined.HealthAndSafety, "Safety", "Emergency number, tips, what isn't allowed") { nav.navigate(Routes.SAFETY) },
                            MenuEntry(Icons.Outlined.Block, "Blocked people", "Who you won't be matched with") { nav.navigate(Routes.BLOCKED) },
                        ),
                        onBack = { nav.popBackStack() },
                        onSignOut = { scope.launch { session.signOut() } },
                    )
                }
                composable(Routes.SAFETY) {
                    SafetyScreen(side = ErrandSide.Customer, onBack = { nav.popBackStack() }, say = say)
                }
                composable(Routes.BLOCKED) {
                    BlockedPeopleScreen(session = session, onBack = { nav.popBackStack() }, say = say, onChanged = viewModel::refreshNow)
                }
                composable(Routes.PROFILE) {
                    ProfileScreen(
                        session = session,
                        user = user,
                        audience = "The rider you choose sees it, and riders whose offers you're looking at.",
                        onBack = { nav.popBackStack() },
                        say = say,
                    )
                }
                composable(Routes.PLACES) {
                    EnsureAreas(state.areas, viewModel::ensureAreas)
                    LaunchedEffect(Unit) { viewModel.loadSavedPlaces() }
                    SavedPlacesScreen(
                        places = state.savedPlaces,
                        areas = state.areas,
                        onBack = { nav.popBackStack() },
                        onAdd = viewModel::addSavedPlace,
                        onDelete = viewModel::deleteSavedPlace,
                    )
                }
                composable(Routes.NOTICES) {
                    NoticesScreen(
                        session = session,
                        app = "customer",
                        onBack = { nav.popBackStack() },
                        onSeen = viewModel::clearUnreadNotices,
                        onOpenErrand = { id -> if (state.find(id) != null) nav.navigate(Routes.errand(id)) else say("That errand is no longer in your list.") },
                    )
                }
            }

            reporting?.let { target ->
                ReportSheet(
                    session = session,
                    target = target,
                    onDismiss = { reporting = null },
                    onDone = { message, blocked ->
                        reporting = null
                        say(message)
                        if (blocked) {
                            // Their offer is gone, so the profile it opened goes too.
                            if (target.offerId != null) nav.popBackStack(Routes.OFFERS, inclusive = false)
                            viewModel.refreshNow()
                        }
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

/** A report about the rider carrying, or who carried, this errand. */
private fun aboutRider(errand: Errand): ReportTarget =
    ReportTarget(errand.id, ErrandSide.Customer, errand.rider?.firstName, matched = true, ended = errand.status.isTerminal)

private fun savedPlacesLabel(count: Int): String = when (count) {
    0 -> "Home, work: fill a stop in one tap"
    1 -> "1 place"
    else -> "$count places"
}
