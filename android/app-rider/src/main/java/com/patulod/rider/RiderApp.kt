package com.patulod.rider

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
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
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.patulod.core.designsystem.BottomBar
import com.patulod.core.designsystem.BottomBarItem
import com.patulod.core.designsystem.PatulodGlyphs
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodMotion
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PushedScreen
import com.patulod.core.designsystem.profile.RiderProfileScreen
import com.patulod.core.motorcycle3d.rememberMotorcycleShowcase
import com.patulod.feature.account.AccountMenuScreen
import com.patulod.feature.account.BlockedPeopleScreen
import com.patulod.feature.account.MenuEntry
import com.patulod.feature.account.NoticesScreen
import com.patulod.feature.account.ProfileScreen
import com.patulod.feature.account.ReportSheet
import com.patulod.feature.account.ReportTarget
import com.patulod.feature.account.SafetyScreen
import com.patulod.feature.photos.UserAvatar
import com.patulod.rider.ui.ServiceSettingsScreen
import com.patulod.core.auth.Session
import com.patulod.core.auth.SessionGate
import com.patulod.core.auth.SignInScreen
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandSide
import com.patulod.core.model.ErrandStatus
import com.patulod.feature.messaging.ErrandChat
import com.patulod.feature.photos.LocalErrandPhotoLoader
import com.patulod.core.network.UserDto
import com.patulod.core.realtime.Live
import com.patulod.core.realtime.PatulodPush
import com.patulod.core.realtime.PushTap
import com.patulod.rider.application.LicenseCard
import com.patulod.rider.application.LicenseRenewalScreen
import com.patulod.rider.application.RiderApplicationFlow
import com.patulod.rider.application.notice
import com.patulod.rider.ui.ActiveErrandScreen
import com.patulod.rider.ui.MessagesScreen
import com.patulod.rider.ui.MyOffersScreen
import com.patulod.rider.ui.OfferSheet
import com.patulod.rider.ui.RecentErrandsScreen
import com.patulod.rider.ui.RiderHomeScreen
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val ACTIVE = "active"
    const val OFFERS = "offers"
    const val MESSAGES = "messages"
    const val RECENT = "recent"
    const val MENU = "menu"
    const val PROFILE = "profile"
    const val RECORD = "record"
    const val SETTINGS = "settings"
    const val NOTICES = "notices"
    const val SAFETY = "safety"
    const val LICENSE = "license"
    const val BLOCKED = "blocked"
    const val CHAT = "chat/{id}"

    fun chat(errandId: String) = "chat/$errandId"
}

/**
 * Signed out: sign-in. Signed in: the rider home if an administrator has
 * approved this account, otherwise the application and where it stands.
 * The account is re-read whenever the app comes back to the screen, so an
 * approval (or a suspension) shows without signing in again.
 *
 * [tapped] is a notification the rider tapped: the rider home opens its
 * errand, then calls [onTapOpened]. Signed out or not approved, it is dropped.
 */
@Composable
fun RiderApp(tapped: PushTap?, onTapOpened: () -> Unit) {
    val session = rememberSession()
    SessionGate(
        session = session,
        profileIntro = "Customers see your first name. Your number goes only to the customer whose errand you take.",
        signedOut = {
            LaunchedEffect(tapped) { if (tapped != null) onTapOpened() }
            SignInScreen(
                session = session,
                title = "Ride with Komyuter",
                intro = "Sign in with your email to apply as a rider, or to go online once you're approved. We'll send you a code.",
            )
        },
    ) { user ->
        val scope = rememberCoroutineScope()
        LifecycleResumeEffect(Unit) {
            scope.launch { session.refresh() }
            onPauseOrDispose { }
        }
        // Approval swaps the application for the rider's home with a fade, not a cut.
        AnimatedContent(targetState = user.isRider, transitionSpec = { PatulodMotion.screenFade() }, label = "approved") { isRider ->
            if (isRider) {
                RiderHome(session, user, tapped, onTapOpened)
            } else {
                LaunchedEffect(tapped) { if (tapped != null) onTapOpened() }
                RiderApplicationFlow(session, user)
            }
        }
    }
}

@Composable
private fun RiderHome(
    session: Session,
    user: UserDto,
    tapped: PushTap?,
    onTapOpened: () -> Unit,
    live: Live = rememberLive(),
    viewModel: RiderViewModel = hiltViewModel(key = "rider-${user.id}"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var offerFor by rememberSaveable { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var stepping by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val photoLoader = rememberPhotoLoader()
    var reporting by rememberSaveable(stateSaver = ReportTarget.Saver) { mutableStateOf(null) }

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

    // The four tabs, as in the customer app: each switch keeps one copy of each tab, with Home always at the bottom.
    val goTab: (String) -> Unit = { route ->
        if (route == Routes.HOME) {
            nav.popBackStack(Routes.HOME, inclusive = false)
        } else {
            nav.navigate(route) {
                popUpTo(Routes.HOME)
                launchSingleTop = true
            }
        }
    }

    // A tapped notification opens its errand: the active screen while the rider carries it, and also once it
    // has ended (how it ended, the customer to rate), with a message's chat over that. An offer that wasn't
    // chosen, or closed, shows under Offers.
    LaunchedEffect(tapped) {
        val tap = tapped ?: return@LaunchedEffect
        val errand = viewModel.findForTap(tap.errandId)
        val top = nav.currentBackStackEntry
        val route = top?.destination?.route
        val active = viewModel.state.value.active
        val carrying = active != null && active.id == errand?.id && !active.status.isTerminal
        when {
            errand == null -> goTab(Routes.OFFERS)
            tap.chat && errand.customerName != null -> if (!(route == Routes.CHAT && top?.arguments?.getString("id") == errand.id)) {
                if (carrying && route != Routes.ACTIVE) nav.navigate(Routes.ACTIVE)
                nav.navigate(Routes.chat(errand.id))
            }
            carrying || viewModel.holdEnded(errand) -> if (route != Routes.ACTIVE) nav.navigate(Routes.ACTIVE)
            // Carrying another errand by now: the ended one is in the list.
            route != Routes.RECENT -> nav.navigate(Routes.RECENT)
        }
        onTapOpened()
    }

    val tabs = listOf(
        BottomBarItem(PatulodGlyphs.Home, "Home"),
        BottomBarItem(PatulodIcons.Offers, "Offers"),
        BottomBarItem(PatulodIcons.Messages, "Messages", badge = state.hasUnread),
        BottomBarItem(PatulodIcons.Profile, "Account"),
    )
    val tabRoutes = listOf(Routes.HOME, Routes.OFFERS, Routes.MESSAGES, Routes.MENU)
    val current by nav.currentBackStackEntryAsState()
    val onTab = current?.destination?.route in tabRoutes

    /** A tab's screen with the tab bar under it. Tabs swap in place rather than sliding. */
    fun NavGraphBuilder.tab(route: String, index: Int, content: @Composable (NavBackStackEntry) -> Unit) {
        composable(route) { entry ->
            Column(
                Modifier
                    .fillMaxSize()
                    .background(PatulodTheme.colors.page),
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .consumeWindowInsets(WindowInsets.navigationBars),
                ) { content(entry) }
                BottomBar(items = tabs, selected = index, onSelect = { goTab(tabRoutes[it]) })
            }
        }
    }

    CompositionLocalProvider(LocalErrandPhotoLoader provides photoLoader) {
        Box(Modifier.fillMaxSize()) {
            NavHost(
                navController = nav,
                startDestination = Routes.HOME,
                // Each screen slides itself in (PushedScreen); the one it covers just stays put.
                enterTransition = { EnterTransition.None },
                exitTransition = { PatulodMotion.screenCovered },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { PatulodMotion.screenPopExit },
            ) {
                tab(Routes.HOME, 0) {
                    RiderHomeScreen(
                        state = state.copy(riderName = user.name ?: state.riderName),
                        onOpenNotices = { nav.navigate(Routes.NOTICES) },
                        onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                        onOpenActive = { nav.navigate(Routes.ACTIVE) },
                        onSetAvailable = viewModel::setAvailable,
                        onMakeOffer = { offerFor = it.id },
                        onFilter = viewModel::setFilter,
                        license = user.rider?.license?.takeIf { it.notice() != null }?.let { license ->
                            {
                                LicenseCard(
                                    license,
                                    onRenew = { nav.navigate(Routes.LICENSE) },
                                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                                )
                            }
                        },
                    )
                }
                tab(Routes.OFFERS, 1) {
                    LaunchedEffect(Unit) { viewModel.loadMyOffers() }
                    MyOffersScreen(
                        offers = state.myOffers,
                        loading = !state.myOffersLoaded,
                        now = state.now,
                        activeId = state.active?.takeIf { !it.status.isTerminal }?.id,
                        onBack = null,
                        onWithdraw = { id -> viewModel.withdrawOffer(id) { done -> if (done) say("Offer withdrawn.") } },
                        onOpenActive = { nav.navigate(Routes.ACTIVE) },
                        onFindErrands = { goTab(Routes.HOME) },
                    )
                }
                tab(Routes.MESSAGES, 2) {
                    LaunchedEffect(Unit) { viewModel.loadRecent() }
                    MessagesScreen(
                        errands = state.carried,
                        loading = !state.recentLoaded,
                        now = state.now,
                        onOpenChat = { nav.navigate(Routes.chat(it)) },
                    )
                }
                screen(Routes.ACTIVE) {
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
                            onReport = { reporting = aboutCustomer(active) },
                        )
                    }
                }
                tab(Routes.MENU, 3) {
                    AccountMenuScreen(
                        user = user,
                        subtitle = "Rider · ${user.email}",
                        entries = listOf(
                            MenuEntry(PatulodIcons.RiderProfile, "Your rider profile", "Stars, reviews and what you earned") {
                                viewModel.loadOwnProfile()
                                nav.navigate(Routes.RECORD)
                            },
                            MenuEntry(PatulodIcons.Profile, "Profile", "Photo, name, number, how to reach you") { nav.navigate(Routes.PROFILE) },
                            MenuEntry(PatulodIcons.MyErrands, "Your errands", "Every errand you were chosen for, and what it paid") {
                                viewModel.loadRecent()
                                nav.navigate(Routes.RECENT)
                            },
                            MenuEntry(PatulodIcons.ServiceSettings, "Service settings", state.areaName ?: "Every area") { nav.navigate(Routes.SETTINGS) },
                            MenuEntry(
                                icon = PatulodIcons.Notifications,
                                label = "Notifications",
                                detail = if (state.unreadNotices > 0) "${state.unreadNotices} new" else "Offers chosen, passed over or closed",
                                badge = state.unreadNotices > 0,
                            ) { nav.navigate(Routes.NOTICES) },
                            MenuEntry(PatulodIcons.Safety, "Safety", "Emergency number, tips, contact us") { nav.navigate(Routes.SAFETY) },
                            MenuEntry(PatulodIcons.Blocked, "Blocked people", "Who you won't be matched with") { nav.navigate(Routes.BLOCKED) },
                        ),
                        onBack = null,
                        onSignOut = { scope.launch { session.signOut() } },
                    )
                }
                screen(Routes.SAFETY) {
                    SafetyScreen(side = ErrandSide.Rider, onBack = { nav.popBackStack() }, say = say)
                }
                screen(Routes.BLOCKED) {
                    BlockedPeopleScreen(session = session, onBack = { nav.popBackStack() }, say = say, onChanged = viewModel::refreshNow)
                }
                screen(Routes.PROFILE) {
                    ProfileScreen(
                        session = session,
                        user = user,
                        audience = "Customers see it on your offers and while you carry their errand.",
                        onBack = { nav.popBackStack() },
                        say = say,
                    )
                }
                screen(Routes.RECORD) {
                    val profile = state.ownProfile
                    RiderProfileScreen(
                        profile = profile,
                        onBack = { nav.popBackStack() },
                        avatar = { size -> profile?.let { UserAvatar(it.rider.name, it.rider.avatarUrl, size = size) } },
                        title = "Your rider profile",
                        motorcycle = rememberMotorcycleShowcase(profile?.rider?.motorcycle, profile?.rider?.year, profile?.rider?.color),
                        footer = "This is what customers see when they open your profile from an offer, without the earnings. " +
                            "Reviews come from customers you did errands for; their names are left out.",
                    )
                }
                screen(Routes.SETTINGS) {
                    LaunchedEffect(Unit) {
                        viewModel.loadAreas()
                        viewModel.loadVehicle()
                    }
                    ServiceSettingsScreen(
                        areas = state.areas,
                        selected = state.area,
                        vehicle = state.vehicle,
                        onSaveVehicle = { model, year, color, onDone ->
                            viewModel.saveVehicle(model, year, color) { saved ->
                                onDone(saved)
                                if (saved) say("Saved. Customers see your $model on your offers.")
                            }
                        },
                        license = user.rider?.license,
                        onRenewLicense = { nav.navigate(Routes.LICENSE) },
                        onSelect = { slug ->
                            viewModel.setArea(slug)
                            nav.popBackStack()
                            say(state.areas.firstOrNull { it.slug == slug }?.let { "The feed now shows errands in ${it.name}." } ?: "The feed now shows every area.")
                        },
                        onBack = { nav.popBackStack() },
                    )
                }
                screen(Routes.LICENSE) {
                    LicenseRenewalScreen(
                        vm = hiltViewModel(),
                        onBack = { nav.popBackStack() },
                        onSent = {
                            nav.popBackStack()
                            say("Sent. We'll tell you once it's checked.")
                        },
                    )
                }
                screen(Routes.NOTICES) {
                    NoticesScreen(
                        session = session,
                        app = "rider",
                        onBack = { nav.popBackStack() },
                        onSeen = viewModel::clearUnreadNotices,
                        onOpenErrand = { id ->
                            if (state.active?.id == id) {
                                nav.navigate(Routes.ACTIVE)
                            } else {
                                viewModel.loadRecent()
                                nav.navigate(Routes.RECENT)
                            }
                        },
                    )
                }
                screen(Routes.RECENT) {
                    RecentErrandsScreen(
                        errands = state.carried,
                        loading = !state.recentLoaded,
                        onBack = { nav.popBackStack() },
                        onOpenChat = { nav.navigate(Routes.chat(it)) },
                    )
                }
                screen(Routes.CHAT) { entry ->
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
                            onReport = { reporting = aboutCustomer(errand) },
                        )
                    }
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
                    onReport = {
                        offerFor = null
                        // The rider doesn't know whose errand it is, only that something is wrong with it.
                        reporting = ReportTarget(errand.id, ErrandSide.Rider, name = null, matched = false)
                    },
                )
            }

            reporting?.let { target ->
                ReportSheet(
                    session = session,
                    target = target,
                    onDismiss = { reporting = null },
                    onDone = { message, blocked ->
                        reporting = null
                        say(message)
                        if (blocked) viewModel.refreshNow()
                    },
                )
            }

            SnackbarHost(
                hostState = snackbar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .padding(bottom = if (onTab) 76.dp else 0.dp),
            )
        }
    }

}

/**
 * Registers this phone for pushes, and asks once for permission to show them
 * (see [PatulodPush.shouldAsk]).
 */
@Composable
private fun PushSetup(session: Session, app: String, userId: Long) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(userId) {
        PatulodPush.register(context, session, app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null && PatulodPush.shouldAsk(activity)) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** A report about the customer whose errand this rider carries, or carried. */
private fun aboutCustomer(errand: Errand): ReportTarget =
    ReportTarget(errand.id, ErrandSide.Rider, errand.customerName?.substringBefore(' '), matched = true, ended = errand.status.isTerminal)

/** A destination that slides in from the right when it opens (see [PushedScreen]). */
private fun NavGraphBuilder.screen(route: String, content: @Composable (NavBackStackEntry) -> Unit) {
    composable(route) { entry -> PushedScreen { content(entry) } }
}
