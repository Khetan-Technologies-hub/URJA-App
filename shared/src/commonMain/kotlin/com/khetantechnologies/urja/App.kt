package com.khetantechnologies.urja

import kotlinx.coroutines.delay
import com.khetantechnologies.urja.ui.components.rememberAccessibilityFocusReturn
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.data.FirebaseUrjaRepository
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.isOverlay
import com.khetantechnologies.urja.model.isTabRoot
import com.khetantechnologies.urja.notifications.NotificationPermissionStatus
import com.khetantechnologies.urja.notifications.getNotificationPermissionStatus
import com.khetantechnologies.urja.navigation.DeepLinkInbox
import com.khetantechnologies.urja.notifications.requestNotificationPermission
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LoadingRing
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.UrjaHeader
import com.khetantechnologies.urja.ui.components.UrjaNavBar
import com.khetantechnologies.urja.ui.components.UrjaNavigationRail
import com.khetantechnologies.urja.ui.screens.AuthSheet
import com.khetantechnologies.urja.ui.screens.EraDetailScreen
import com.khetantechnologies.urja.ui.screens.FestModalSheet
import com.khetantechnologies.urja.ui.screens.FullScreenStream
import com.khetantechnologies.urja.ui.screens.HomeScreen
import com.khetantechnologies.urja.ui.screens.LegendDetailPopup
import com.khetantechnologies.urja.ui.screens.LiveScreen
import com.khetantechnologies.urja.ui.screens.LiveStreamScreen
import com.khetantechnologies.urja.ui.screens.MatchDetailScreen
import com.khetantechnologies.urja.ui.screens.PredictMatchScreen
import com.khetantechnologies.urja.ui.screens.ProfileScreen
import com.khetantechnologies.urja.ui.screens.ProfileSetupScreen
import com.khetantechnologies.urja.ui.screens.RewardsScreen
import com.khetantechnologies.urja.ui.screens.ScheduleScreen
import com.khetantechnologies.urja.ui.screens.SportDetailPopup
import com.khetantechnologies.urja.ui.screens.VenueCheckInScreen
import com.khetantechnologies.urja.ui.screens.VenueDetailPopup
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.LocalReducedMotion
import com.khetantechnologies.urja.ui.theme.ReducedMotion
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.Motion
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.ProvideUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.ui.theme.UrjaTheme
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.urja_logo_2027

/** Screen-layer key for the five bottom tabs; the tab itself comes from the stack's root. */
private const val TAB_SHELL = "main"

/**
 * URJA'27 — single paper skin and five tabs behind a mandatory Google sign-in gate.
 *
 * The app renders the sign-in screen until Firebase Authentication has a session, then the
 * first-run profile form until the athlete's details are saved, then the Arena Hub.
 *
 * Once signed in, what is on screen comes only from [UrjaAppStore.backStack]: the topmost
 * non-overlay route picks the screen, and an overlay route on top is drawn over it.
 */
@Composable
fun App() {
    // Read reduce-motion before the first frame, so the boot plate never starts animating.
    val store = remember {
        UrjaAppStore(authRepo = FirebaseUrjaRepository()).also {
            it.setReducedMotion(isSystemReduceMotionEnabled())
        }
    }
    var ready by remember { mutableStateOf(false) }

    // The setting can change while the app is in the background; pick it up on return.
    // Fixtures may have changed too (#94): re-fetch them quietly. Before sign-in, and for the
    // demo athlete, the refresh does nothing.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        store.setReducedMotion(isSystemReduceMotionEnabled())
        store.refreshMatches()
    }
    val reducedMotion = store.reducedMotionEnabled
    // Keeps each tab's remembered state (scroll position) while a detail screen covers it.
    val tabStates = rememberSaveableStateHolder()

    // urja:// links and notification taps from the platform hosts, cold start or running.
    // While signed out the store holds the route and opens it once sign-in completes.
    LaunchedEffect(store) {
        DeepLinkInbox.links.collect(store::openDeepLink)
    }

    LaunchedEffect(store) {
        if (getNotificationPermissionStatus() != NotificationPermissionStatus.GRANTED) {
            requestNotificationPermission()
        }

        store.loadInitialData()
        // Resume an existing Firebase session; without one the sign-in gate below is shown.
        // Signing in opens any link held by the store.
        if (!store.isSignedIn) {
            store.restoreSession()
        }
        ready = true
    }

    val inApp = ready && store.isSignedIn && !store.needsProfileSetup
    val baseRoute = store.backStack.lastOrNull { !it.isOverlay } ?: UrjaRoute.Hub
    val overlayRoute = store.currentRoute.takeIf { inApp && it.isOverlay }

    val screenKey: Any = when {
        !ready -> "boot"
        !store.isSignedIn -> "auth"
        store.needsProfileSetup -> "profile"
        baseRoute.isFullScreen -> baseRoute
        else -> TAB_SHELL
    }

    // The live stream's full-screen view (#121). It belongs to the stream screen, so leaving that
    // screen (or signing out) ends it.
    var streamFullScreen by rememberSaveable { mutableStateOf(false) }
    val fullScreenMatchId = (baseRoute as? UrjaRoute.LiveStream)?.matchId
        ?.takeIf { inApp && streamFullScreen && overlayRoute == null }
    LaunchedEffect(inApp, baseRoute) {
        if (!inApp || baseRoute !is UrjaRoute.LiveStream) streamFullScreen = false
    }
    FullScreenStreamEffect(active = fullScreenMatchId != null)

    /** Closes [route] only while it is on top, so a second tap during its exit can't pop twice. */
    fun close(route: UrjaRoute) {
        if (store.currentRoute == route) store.popBack()
    }

    /** Swaps [route] for [next] only while [route] is on top. */
    fun swap(route: UrjaRoute, next: UrjaRoute) {
        if (store.currentRoute == route) store.replaceTop(next)
    }

    // Screen-reader focus goes back to the control that opened a sheet or popup (#83). The
    // capture runs during composition, before the screen under the overlay leaves the tree.
    val overlayOpen = overlayRoute != null
    val focusReturn = rememberAccessibilityFocusReturn()
    remember(overlayOpen) { if (overlayOpen) focusReturn.capture() }
    LaunchedEffect(overlayOpen) {
        if (!overlayOpen) {
            // Wait out the exit animation and the delegate's tree refresh first.
            delay(Motion.exit + 300L)
            focusReturn.restore()
        }
    }

    SystemBackHandler(enabled = inApp && store.canGoBack) {
        store.handleBack()
    }
    // Declared after the handler above, so in full screen Back exits to portrait first.
    SystemBackHandler(enabled = fullScreenMatchId != null) {
        streamFullScreen = false
    }

    UrjaTheme(era = store.activeEra, reducedMotion = reducedMotion) {
        // Day → era from the published fest config (#107), for screens without the store.
        androidx.compose.runtime.CompositionLocalProvider(
            com.khetantechnologies.urja.ui.content.LocalEraForDay provides store::eraForDay,
        ) {
        ProvideUrjaLayoutInfo {
            val layout = LocalUrjaLayoutInfo.current
            val contentMaxWidth = if (layout.contentMaxWidth == Dp.Unspecified) 430.dp else layout.contentMaxWidth
            val focusManager = LocalFocusManager.current
            Box(
                // Taps no child handled (empty space) clear text focus so the iOS keyboard can close.
                Modifier.fillMaxSize().background(Paper.page)
                    .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    Modifier
                        .widthIn(max = contentMaxWidth)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        // While a sheet or popup is open, the screen under it is hidden from
                        // TalkBack/VoiceOver so focus stays inside the overlay until it closes.
                        .then(
                            if (overlayRoute != null || fullScreenMatchId != null) {
                                Modifier.clearAndSetSemantics {}
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    AnimatedContent(
                        targetState = screenKey,
                        transitionSpec = {
                            if (reducedMotion) return@AnimatedContent ReducedMotion.crossFade()
                            (fadeIn(tween(Motion.state, easing = Motion.standard)) +
                                slideInHorizontally(tween(Motion.state, easing = Motion.standard)) { it / 8 }) togetherWith
                                (fadeOut(tween(Motion.exit, easing = Motion.leaving)) +
                                    slideOutHorizontally(tween(Motion.exit, easing = Motion.leaving)) { -it / 8 })
                        },
                        label = "screen",
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) { key ->
                        // During an exit, `key` is the route that is leaving, so it keeps drawing.
                        when (key) {
                            "boot" -> BootPlate()
                            "auth" -> AuthSheet(store = store)
                            "profile" -> ProfileSetupScreen(store = store)
                            UrjaRoute.ProfileEdit -> ProfileSetupScreen(
                                store = store,
                                required = false,
                                onClose = { close(UrjaRoute.ProfileEdit) },
                            )
                            is UrjaRoute.MatchDetail -> MatchDetailScreen(
                                matchId = key.matchId,
                                store = store,
                                onBack = { close(key) },
                                onPredict = { close(key) },
                            )
                            is UrjaRoute.LiveStream -> LiveStreamScreen(
                                matchId = key.matchId,
                                store = store,
                                onBack = { close(key) },
                                onFullScreen = { streamFullScreen = true },
                            )
                            is UrjaRoute.PredictMatch -> PredictMatchScreen(
                                matchId = key.matchId,
                                store = store,
                                onBack = { close(key) },
                            )
                            is UrjaRoute.VenueCheckIn -> VenueCheckInScreen(
                                matchId = key.matchId,
                                store = store,
                                onBack = { close(key) },
                            )
                            is UrjaRoute.EraDetail -> EraDetailScreen(
                                era = key.era,
                                store = store,
                                onBack = { close(key) },
                                onSportOpen = { store.navigate(UrjaRoute.SportDetail(it)) },
                                onLegendOpen = { store.navigate(UrjaRoute.LegendDetail(it)) },
                                onVenueOpen = { store.navigate(UrjaRoute.VenueDetail(it)) },
                                onPredictOpen = { swap(key, UrjaRoute.PredictMatch(it)) },
                                onVenueCheckInOpen = { swap(key, UrjaRoute.VenueCheckIn(it)) },
                            )
                            else -> TabShell(store, tabStates)
                        }
                    }
                }

                // Popups and sheets on top of the current screen.
                AnimatedContent(
                    targetState = overlayRoute,
                    transitionSpec = {
                        if (reducedMotion) ReducedMotion.crossFade() else overlayTransition()
                    },
                    contentAlignment = Alignment.TopCenter,
                    label = "overlay",
                    modifier = Modifier.fillMaxSize(),
                ) { route ->
                    when (route) {
                        is UrjaRoute.Sheet -> FestModalSheet(route.modal, store, onClose = { close(route) })
                        is UrjaRoute.SportDetail -> {
                            val sport = (store.aadiSports + store.virasatSports).firstOrNull { it.id == route.sportId }
                            if (sport != null) SportDetailPopup(sport = sport, onClose = { close(route) })
                        }
                        is UrjaRoute.LegendDetail -> {
                            val legend = store.legends.firstOrNull { it.id == route.legendId }
                            if (legend != null) LegendDetailPopup(legend = legend, onClose = { close(route) })
                        }
                        is UrjaRoute.VenueDetail -> {
                            val venue = store.venues.firstOrNull { it.id == route.venueId }
                            if (venue != null) {
                                VenueDetailPopup(
                                    venue = venue,
                                    onClose = { close(route) },
                                    todaysMatches = com.khetantechnologies.urja.data.matchesAtVenueToday(
                                        store.matches,
                                        venue.id,
                                        com.khetantechnologies.urja.util.currentTimeMillis(),
                                    ),
                                )
                            }
                        }
                        else -> Unit
                    }
                }

                // The full-screen stream covers everything, edge to edge, system bars included.
                if (fullScreenMatchId != null) {
                    FullScreenStream(
                        matchId = fullScreenMatchId,
                        store = store,
                        onExit = { streamFullScreen = false },
                    )
                }
            }
        }
        }
    }
}

/** Routes drawn as a whole screen in place of the tabs. */
private val UrjaRoute.isFullScreen: Boolean
    get() = !isTabRoot && !isOverlay && this != UrjaRoute.Intro && this != UrjaRoute.Welcome

/**
 * Sheets keep their original motion: the container fades and the plate slides up on its own.
 * Sport, legend and venue popups fade and slide up together.
 */
private fun AnimatedContentTransitionScope<UrjaRoute?>.overlayTransition(): ContentTransform {
    val enter: EnterTransition = when (targetState) {
        null -> EnterTransition.None
        is UrjaRoute.Sheet -> fadeIn(tween(Motion.enter, easing = Motion.standard))
        else -> fadeIn(tween(Motion.enter, easing = Motion.standard)) + slideInVertically(
            animationSpec = tween(Motion.enter, easing = Motion.standard),
            initialOffsetY = { it },
        )
    }
    val exit: ExitTransition = when (initialState) {
        null -> ExitTransition.None
        is UrjaRoute.Sheet -> fadeOut(tween(Motion.exit, easing = Motion.leaving))
        else -> fadeOut(tween(Motion.exit, easing = Motion.leaving)) + slideOutVertically(
            animationSpec = tween(Motion.exit, easing = Motion.leaving),
            targetOffsetY = { it },
        )
    }
    return (enter togetherWith exit).using(null)
}

/** Header, the selected tab's content and the bottom bar (or side rail on wide screens). Internal for tests. */
@Composable
internal fun TabShell(store: UrjaAppStore, tabStates: SaveableStateHolder) {
    val layout = LocalUrjaLayoutInfo.current
    val header = @Composable {
        UrjaHeader(
            era = store.activeEra,
            coins = store.pointsBalance.takeIf { store.pointsReady },
            unread = true,
            onCoins = { store.selectTab(FestTab.REWARDS) },
            onBell = { store.navigate(UrjaRoute.Sheet(FestModal.NOTIFICATIONS)) },
        )
    }
    if (layout.useNavigationRail) {
        Row(Modifier.fillMaxSize()) {
            UrjaNavigationRail(selected = store.selectedTab, onSelect = store::selectTab)
            Column(Modifier.weight(1f).fillMaxSize()) {
                header()
                TabContent(store, tabStates, Modifier.weight(1f))
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            header()
            TabContent(store, tabStates, Modifier.weight(1f))
            UrjaNavBar(selected = store.selectedTab, onSelect = store::selectTab)
        }
    }
}

@Composable
private fun TabContent(store: UrjaAppStore, tabStates: SaveableStateHolder, modifier: Modifier) {
    val openSheet: (FestModal) -> Unit = { store.navigate(UrjaRoute.Sheet(it)) }
    val openMatch: (String) -> Unit = { store.navigate(UrjaRoute.MatchDetail(it)) }
    val reducedMotion = LocalReducedMotion.current
    AnimatedContent(
        targetState = store.selectedTab,
        transitionSpec = {
            if (reducedMotion) return@AnimatedContent ReducedMotion.crossFade()
            val forward = targetState.ordinal > initialState.ordinal
            val direction = if (forward) 1 else -1
            (
                slideInHorizontally(
                    animationSpec = tween(Motion.state, easing = Motion.standard),
                ) { width -> direction * width / 12 } +
                    fadeIn(tween(Motion.state))
                ) togetherWith (
                slideOutHorizontally(
                    animationSpec = tween(Motion.exit, easing = Motion.leaving),
                ) { width -> -direction * width / 12 } +
                    fadeOut(tween(Motion.exit))
                )
        },
        label = "fest-tab",
        modifier = modifier,
    ) { current ->
        tabStates.SaveableStateProvider(current.name) {
            when (current) {
                FestTab.HOME -> HomeScreen(
                    store,
                    onTab = store::selectTab,
                    onModal = openSheet,
                    onEraOpen = { store.navigate(UrjaRoute.EraDetail(it)) },
                    onMatchOpen = openMatch,
                    onPredictOpen = { store.navigate(UrjaRoute.PredictMatch(it)) },
                )
                FestTab.SCHEDULE -> ScheduleScreen(
                    store,
                    onModal = openSheet,
                    onMatchOpen = openMatch,
                    onVenueOpen = { store.navigate(UrjaRoute.VenueDetail(it)) },
                )
                FestTab.LIVE -> LiveScreen(
                    store,
                    onModal = openSheet,
                    onMatchOpen = openMatch,
                    onLiveStreamOpen = { store.navigate(UrjaRoute.LiveStream(it)) },
                    onVenueCheckInOpen = { store.navigate(UrjaRoute.VenueCheckIn(it)) },
                )
                FestTab.REWARDS -> RewardsScreen(
                    store,
                    onModal = openSheet,
                    onPredictOpen = { store.navigate(UrjaRoute.PredictMatch(it)) },
                    onVenueCheckInOpen = { store.navigate(UrjaRoute.VenueCheckIn(it)) },
                )
                FestTab.PROFILE -> ProfileScreen(
                    store,
                    onModal = openSheet,
                    onEditProfile = { store.navigate(UrjaRoute.ProfileEdit) },
                )
            }
        }
    }
}

@Composable
private fun BootPlate() {
    val type = LocalPaperType.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Paper.pageGradient)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = PageMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(Res.drawable.urja_logo_2027),
                contentDescription = "URJA'27",
            )
            Spacer(Modifier.height(Space.xs))
            Text(
                "THE EVOLUTION OF INDIAN SPORTS",
                style = type.label,
                color = Paper.goldInk,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Space.sm))
            Hairline(color = Paper.goldInk)
            Spacer(Modifier.height(Space.lg))
            LoadingRing(size = 24.dp, strokeWidth = 2.dp, color = Paper.goldInk)
            Spacer(Modifier.height(Space.xs))
            Text("Loading the arena…", style = type.meta, color = Paper.mutedInk)
        }
        // No edition text here: it comes from the published fest config (#107), not yet loaded.
    }
}
