package com.khetantechnologies.urja

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.data.FirebaseUrjaRepository
import com.khetantechnologies.urja.notifications.NotificationPermissionStatus
import com.khetantechnologies.urja.notifications.getNotificationPermissionStatus
import com.khetantechnologies.urja.notifications.getPendingNotificationRoute
import com.khetantechnologies.urja.notifications.requestNotificationPermission
import com.khetantechnologies.urja.notifications.scheduleSampleInboxNotifications
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.UrjaHeader
import com.khetantechnologies.urja.ui.components.UrjaNavBar
import com.khetantechnologies.urja.ui.components.UrjaNavigationRail
import com.khetantechnologies.urja.ui.theme.ProvideUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.screens.FestModalSheet
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.ui.screens.AuthSheet
import com.khetantechnologies.urja.ui.screens.EraDetailScreen
import com.khetantechnologies.urja.ui.screens.LegendDetailPopup
import com.khetantechnologies.urja.ui.screens.SportDetailPopup
import com.khetantechnologies.urja.ui.screens.VenueDetailPopup
import com.khetantechnologies.urja.ui.screens.LiveStreamScreen
import com.khetantechnologies.urja.ui.screens.PredictMatchScreen
import com.khetantechnologies.urja.ui.screens.SportDetailPopup
import com.khetantechnologies.urja.ui.screens.VenueCheckInScreen
import com.khetantechnologies.urja.ui.screens.VenueDetailPopup
import com.khetantechnologies.urja.ui.screens.MatchDetailScreen
import com.khetantechnologies.urja.ui.screens.HomeScreen
import com.khetantechnologies.urja.ui.screens.LiveScreen
import com.khetantechnologies.urja.ui.screens.ProfileScreen
import com.khetantechnologies.urja.ui.screens.ProfileSetupScreen
import com.khetantechnologies.urja.ui.screens.RewardsScreen
import com.khetantechnologies.urja.ui.screens.ScheduleScreen
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Motion
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.ui.theme.UrjaTheme
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.urja_logo_2027

/**
 * URJA'27 — single paper skin and five tabs behind a mandatory Google sign-in gate.
 *
 * The app renders the sign-in screen until Firebase Authentication has a session, then the
 * first-run profile form until the athlete's details are saved, then the Arena Hub.
 */
@Composable
fun App() {
    val store = remember { UrjaAppStore(authRepo = FirebaseUrjaRepository()) }
    var ready by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(FestTab.HOME) }
    var modal by remember { mutableStateOf<FestModal?>(null) }
    var eraDetail by remember { mutableStateOf<UrjaEra?>(null) }
    var mountedEra by remember { mutableStateOf<UrjaEra?>(null) }
    if (eraDetail != null) mountedEra = eraDetail
    var matchDetail by remember { mutableStateOf<String?>(null) }
    var mountedMatchDetail by remember { mutableStateOf<String?>(null) }
    if (matchDetail != null) mountedMatchDetail = matchDetail
    var liveStream by remember { mutableStateOf<String?>(null) }
    var mountedLiveStream by remember { mutableStateOf<String?>(null) }
    if (liveStream != null) mountedLiveStream = liveStream
    var predictMatch by remember { mutableStateOf<String?>(null) }
    var mountedPredictMatch by remember { mutableStateOf<String?>(null) }
    if (predictMatch != null) mountedPredictMatch = predictMatch
    var venueCheckIn by remember { mutableStateOf<String?>(null) }
    var mountedVenueCheckIn by remember { mutableStateOf<String?>(null) }
    if (venueCheckIn != null) mountedVenueCheckIn = venueCheckIn
    var sportDetail by remember { mutableStateOf<String?>(null) }
    var legendDetail by remember { mutableStateOf<String?>(null) }
    var venueDetail by remember { mutableStateOf<String?>(null) }
    var profileEdit by remember { mutableStateOf(false) }
    var pendingNotificationRoute by remember { mutableStateOf<UrjaRoute.MatchDetail?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        getPendingNotificationRoute()?.let { route ->
            matchDetail = route.matchId
            if (ready && store.isSignedIn) {
                store.navigate(route)
            } else {
                pendingNotificationRoute = route
            }
        }
    }

    fun closeMatchDetail() {
        if (store.currentRoute is UrjaRoute.MatchDetail) store.popBack()
        matchDetail = null
    }

    val screenKey = when {
        !ready -> "boot"
        !store.isSignedIn -> "auth"
        store.needsProfileSetup -> "profile"
        profileEdit -> "profile-edit"
        matchDetail != null -> "match"
        liveStream != null -> "live"
        predictMatch != null -> "predict"
        venueCheckIn != null -> "checkin"
        eraDetail != null -> "era"
        else -> "main"
    }

    LaunchedEffect(store) {
        val permissionStatus = if (getNotificationPermissionStatus() == NotificationPermissionStatus.GRANTED) {
            NotificationPermissionStatus.GRANTED
        } else {
            requestNotificationPermission()
        }
        if (permissionStatus == NotificationPermissionStatus.GRANTED) {
            scheduleSampleInboxNotifications(store.notificationPrefs)
        }
        val notificationRoute = pendingNotificationRoute ?: getPendingNotificationRoute()
        pendingNotificationRoute = null
        notificationRoute?.let { route ->
            matchDetail = route.matchId
            if (store.isSignedIn) {
                store.navigate(route)
            } else {
                pendingNotificationRoute = route
            }
        }

        store.loadInitialData()
        // Resume an existing Firebase session; without one the sign-in gate below is shown.
        if (!store.isSignedIn) {
            store.restoreSession()
        }
        ready = true
    }

    LaunchedEffect(ready, store.isSignedIn, pendingNotificationRoute) {
        val route = pendingNotificationRoute
        if (ready && store.isSignedIn && route != null) {
            store.navigate(route)
            pendingNotificationRoute = null
        }
    }

    SystemBackHandler(enabled = modal != null || tab != FestTab.HOME || sportDetail != null || legendDetail != null || venueDetail != null || profileEdit || mountedMatchDetail != null || mountedEra != null || mountedLiveStream != null || mountedPredictMatch != null || mountedVenueCheckIn != null) {
        if (modal != null) modal = null else if (profileEdit) profileEdit = false else if (sportDetail != null) sportDetail = null else if (legendDetail != null) legendDetail = null else if (venueDetail != null) venueDetail = null else if (matchDetail != null) closeMatchDetail() else if (liveStream != null) liveStream = null else if (predictMatch != null) predictMatch = null else if (venueCheckIn != null) venueCheckIn = null else if (eraDetail != null) eraDetail = null else tab = FestTab.HOME
    }

    UrjaTheme(era = store.activeEra) {
        ProvideUrjaLayoutInfo {
            val layout = LocalUrjaLayoutInfo.current
            val contentMaxWidth = if (layout.contentMaxWidth == Dp.Unspecified) 430.dp else layout.contentMaxWidth
            Box(
                Modifier.fillMaxSize().background(Paper.page),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    Modifier
                        .widthIn(max = contentMaxWidth)
                        .fillMaxHeight()
                        .statusBarsPadding(),
                ) {
                AnimatedContent(
                    targetState = screenKey,
                    transitionSpec = {
                        (fadeIn(tween(Motion.state, easing = Motion.standard)) +
                            slideInHorizontally(tween(Motion.state, easing = Motion.standard)) { it / 8 }) togetherWith
                            (fadeOut(tween(Motion.exit, easing = Motion.leaving)) +
                                slideOutHorizontally(tween(Motion.exit, easing = Motion.leaving)) { -it / 8 })
                    },
                    label = "screen",
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { key ->
                    when (key) {
                        "boot" -> BootPlate()
                        "auth" -> AuthSheet(store = store)
                        "profile" -> ProfileSetupScreen(store = store)
                        "profile-edit" -> ProfileSetupScreen(store = store, required = false, onClose = { profileEdit = false })
                        "match" -> {
                            val id = mountedMatchDetail ?: matchDetail
                            if (id != null) MatchDetailScreen(
                                matchId = id,
                                store = store,
                                onBack = { closeMatchDetail() },
                                onPredict = { closeMatchDetail() },
                            )
                        }
                        "live" -> {
                            val id = mountedLiveStream ?: liveStream
                            if (id != null) LiveStreamScreen(
                                matchId = id,
                                store = store,
                                onBack = { liveStream = null },
                            )
                        }
                        "predict" -> {
                            val id = mountedPredictMatch ?: predictMatch
                            if (id != null) PredictMatchScreen(
                                matchId = id,
                                store = store,
                                onBack = { predictMatch = null },
                            )
                        }
                        "checkin" -> {
                            val id = mountedVenueCheckIn ?: venueCheckIn
                            if (id != null) VenueCheckInScreen(
                                matchId = id,
                                store = store,
                                onBack = { venueCheckIn = null },
                            )
                        }
                        "era" -> {
                            val era = mountedEra ?: eraDetail
                            if (era != null) EraDetailScreen(
                                era = era,
                                store = store,
                                onBack = { eraDetail = null },
                                onSportOpen = { sportDetail = it },
                                onLegendOpen = { legendDetail = it },
                                onVenueOpen = { venueDetail = it },
                                onPredictOpen = { predictMatch = it; eraDetail = null },
                                onVenueCheckInOpen = { venueCheckIn = it; eraDetail = null },
                            )
                        }
                        else -> {
                            val layout = LocalUrjaLayoutInfo.current
                            if (layout.useNavigationRail) {
                                Row(Modifier.fillMaxSize()) {
                                    UrjaNavigationRail(selected = tab, onSelect = { tab = it })
                                    Column(Modifier.weight(1f).fillMaxSize()) {
                                        UrjaHeader(
                                            era = store.activeEra,
                                            coins = store.pointsBalance,
                                            unread = true,
                                            onCoins = { tab = FestTab.REWARDS },
                                            onBell = { modal = FestModal.NOTIFICATIONS },
                                        )
                                        AnimatedContent(
                                            targetState = tab,
                                            transitionSpec = {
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
                                            modifier = Modifier.weight(1f),
                                        ) { current ->
                                            when (current) {
                                                FestTab.HOME -> HomeScreen(store, onTab = { tab = it }, onModal = { modal = it }, onEraOpen = { eraDetail = it }, onMatchOpen = { matchDetail = it })
                                                FestTab.SCHEDULE -> ScheduleScreen(store, onModal = { modal = it }, onMatchOpen = { matchDetail = it }, onVenueOpen = { venueDetail = it })
                                                FestTab.LIVE -> LiveScreen(store, onModal = { modal = it }, onMatchOpen = { matchDetail = it }, onLiveStreamOpen = { liveStream = it })
                                                FestTab.REWARDS -> RewardsScreen(store, onModal = { modal = it }, onPredictOpen = { predictMatch = it }, onVenueCheckInOpen = { venueCheckIn = it })
                                                FestTab.PROFILE -> ProfileScreen(store, onModal = { modal = it }, onEditProfile = { profileEdit = true })
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(Modifier.fillMaxSize()) {
                                    UrjaHeader(
                                        era = store.activeEra,
                                        coins = store.pointsBalance,
                                        unread = true,
                                        onCoins = { tab = FestTab.REWARDS },
                                        onBell = { modal = FestModal.NOTIFICATIONS },
                                    )
                                    AnimatedContent(
                                        targetState = tab,
                                        transitionSpec = {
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
                                        modifier = Modifier.weight(1f),
                                    ) { current ->
                                        when (current) {
                                            FestTab.HOME -> HomeScreen(store, onTab = { tab = it }, onModal = { modal = it }, onEraOpen = { eraDetail = it }, onMatchOpen = { matchDetail = it })
                                            FestTab.SCHEDULE -> ScheduleScreen(store, onModal = { modal = it }, onMatchOpen = { matchDetail = it }, onVenueOpen = { venueDetail = it })
                                            FestTab.LIVE -> LiveScreen(store, onModal = { modal = it }, onMatchOpen = { matchDetail = it }, onLiveStreamOpen = { liveStream = it })
                                            FestTab.REWARDS -> RewardsScreen(store, onModal = { modal = it }, onPredictOpen = { predictMatch = it }, onVenueCheckInOpen = { venueCheckIn = it })
                                            FestTab.PROFILE -> ProfileScreen(store, onModal = { modal = it }, onEditProfile = { profileEdit = true })
                                        }
                                    }
                                    UrjaNavBar(selected = tab, onSelect = { tab = it })
                                }
                            }
                        }
                    }
                }
            }
            // Hold the sheet that is leaving so it can finish its exit, but never compose a
            // sheet that was never opened.
            var mounted by remember { mutableStateOf<FestModal?>(null) }
            SideEffect { if (modal != null) mounted = modal }
            AnimatedVisibility(
                visible = modal != null,
                // The container only fades; the plate inside slides up on its own transition.
                enter = fadeIn(tween(Motion.enter, easing = Motion.standard)),
                exit = fadeOut(tween(Motion.exit, easing = Motion.leaving)),
                label = "fest-sheet",
            ) {
                mounted?.let { sheet ->
                    FestModalSheet(sheet, store, onClose = { modal = null })
                }
            }

            // Sport detail popup.
            AnimatedVisibility(
                visible = sportDetail != null,
                enter = fadeIn(tween(Motion.enter, easing = Motion.standard)) + slideInVertically(
                    animationSpec = tween(Motion.enter, easing = Motion.standard),
                    initialOffsetY = { it },
                ),
                exit = fadeOut(tween(Motion.exit, easing = Motion.leaving)) + slideOutVertically(
                    animationSpec = tween(Motion.exit, easing = Motion.leaving),
                    targetOffsetY = { it },
                ),
                label = "sport-popup",
            ) {
                val sport = (store.aadiSports + store.virasatSports).firstOrNull { it.id == sportDetail }
                if (sport != null) SportDetailPopup(sport = sport, onClose = { sportDetail = null })
            }
            // Legend detail popup.
            AnimatedVisibility(
                visible = legendDetail != null,
                enter = fadeIn(tween(Motion.enter, easing = Motion.standard)) + slideInVertically(
                    animationSpec = tween(Motion.enter, easing = Motion.standard),
                    initialOffsetY = { it },
                ),
                exit = fadeOut(tween(Motion.exit, easing = Motion.leaving)) + slideOutVertically(
                    animationSpec = tween(Motion.exit, easing = Motion.leaving),
                    targetOffsetY = { it },
                ),
                label = "legend-popup",
            ) {
                val legend = store.legends.firstOrNull { it.id == legendDetail }
                if (legend != null) LegendDetailPopup(legend = legend, onClose = { legendDetail = null })
            }
            // Venue detail popup.
            AnimatedVisibility(
                visible = venueDetail != null,
                enter = fadeIn(tween(Motion.enter, easing = Motion.standard)) + slideInVertically(
                    animationSpec = tween(Motion.enter, easing = Motion.standard),
                    initialOffsetY = { it },
                ),
                exit = fadeOut(tween(Motion.exit, easing = Motion.leaving)) + slideOutVertically(
                    animationSpec = tween(Motion.exit, easing = Motion.leaving),
                    targetOffsetY = { it },
                ),
                label = "venue-popup",
            ) {
                val venue = store.venues.firstOrNull { it.id == venueDetail }
                if (venue != null) VenueDetailPopup(venue = venue, onClose = { venueDetail = null })
            }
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
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp,
                color = Paper.gold,
            )
            Spacer(Modifier.height(Space.xs))
            Text("Loading the arena…", style = type.meta, color = Paper.mutedInk)
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = Space.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "11TH EDITION • TIET PATIALA",
                style = type.eyebrow,
                color = Paper.mutedInk,
            )
        }
    }
}
