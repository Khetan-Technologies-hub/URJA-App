package com.khetantechnologies.urja

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EraAmbientBackdrop
import com.khetantechnologies.urja.ui.components.FeedbackToastBanner
import com.khetantechnologies.urja.ui.components.FestConfettiBurst
import com.khetantechnologies.urja.ui.components.GlobalFestSearchOverlay
import com.khetantechnologies.urja.ui.components.UrjaCrestEmblem
import com.khetantechnologies.urja.ui.components.UrjaIcons
import com.khetantechnologies.urja.ui.components.eraTabIcon
import com.khetantechnologies.urja.ui.screens.AadiTabScreen
import com.khetantechnologies.urja.ui.screens.CinematicIntroScreen
import com.khetantechnologies.urja.ui.screens.LegendDetailScreen
import com.khetantechnologies.urja.ui.screens.LiveStreamScreen
import com.khetantechnologies.urja.ui.screens.MatchDetailScreen
import com.khetantechnologies.urja.ui.screens.PredictionScreen
import com.khetantechnologies.urja.ui.screens.ProfileScreen
import com.khetantechnologies.urja.ui.screens.SportDetailScreen
import com.khetantechnologies.urja.ui.screens.UdaanTabScreen
import com.khetantechnologies.urja.ui.screens.UrjaAuthCardMode
import com.khetantechnologies.urja.ui.screens.UrjaEmblemLoginCardStage
import com.khetantechnologies.urja.ui.screens.UrjaModalLoginCardOverlay
import com.khetantechnologies.urja.ui.screens.VenueCheckInScreen
import com.khetantechnologies.urja.ui.screens.VenueDetailScreen
import com.khetantechnologies.urja.ui.screens.VijayTabScreen
import com.khetantechnologies.urja.ui.screens.VirasatTabScreen
import com.khetantechnologies.urja.ui.theme.AdaptiveCenteredBox
import com.khetantechnologies.urja.ui.theme.LocalEraTokens
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.ProvideUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.UrjaTheme
import kotlinx.coroutines.delay

/**
 * URJA 2027 — Root Compose Multiplatform Entry Point (Android & iOS).
 *
 * Flow:
 * 1. Sporty Cinematic Opening Movie (60fps code-animated across AADI -> VIRASAT -> UDAAN -> VIJAY)
 * 2. Smooth pop-up into Chapter I: AADI Welcome / Sign Up / Sign In (or Guest exploration)
 * 3. Four-Chapter Hub where visual theme transforms smoothly from earthy AADI to futuristic VIJAY
 * 4. Full typed route back-stack for Sport, Legend, Match, Venue, Live Stream, Prediction, Check-In & Profile
 */
@Composable
@Preview
fun App() {
    val store = remember { UrjaAppStore() }

    // Repository reads are suspend, so the snapshot loads once behind the intro.
    LaunchedEffect(store) { store.loadInitialData() }

    // When SignIn/SignUp is opened over an active screen (e.g. Guest prompting auth),
    // keep the underlying screen live behind a smoked scrim and pop up the Login Card over it.
    val isModalAuthCard = (store.currentRoute == UrjaRoute.SignIn || store.currentRoute == UrjaRoute.SignUp) &&
        store.backStack.size > 1
    val baseRoute = if (isModalAuthCard) {
        store.backStack.dropLast(1).lastOrNull() ?: UrjaRoute.Hub
    } else {
        store.currentRoute
    }

    // Resolve which era theme should be active for the visible base route
    val displayEra = when (baseRoute) {
        UrjaRoute.Intro,
        UrjaRoute.Welcome,
        UrjaRoute.SignUp,
        UrjaRoute.SignIn,
        -> UrjaEra.AADI
        is UrjaRoute.MatchDetail,
        is UrjaRoute.VenueDetail,
        is UrjaRoute.LiveStream,
        -> UrjaEra.UDAAN
        is UrjaRoute.PredictMatch,
        is UrjaRoute.VenueCheckIn,
        -> UrjaEra.VIJAY
        is UrjaRoute.LegendDetail -> UrjaEra.VIRASAT
        is UrjaRoute.SportDetail -> {
            val id = baseRoute.sportId
            store.sportById(id)?.era ?: store.activeEra
        }
        UrjaRoute.Hub, UrjaRoute.Profile -> store.activeEra
    }

    // Android hardware/gesture back closes Search first, then pops the typed route stack cleanly (E0.5)
    SystemBackHandler(enabled = store.isGlobalSearchOpen || store.backStack.size > 1) {
        if (store.isGlobalSearchOpen) {
            store.closeGlobalSearch()
        } else {
            store.popBack()
        }
    }

    // Subtle simulated live match score updates while inside the fest hub (E0.6, E3.4)
    LaunchedEffect(store.currentRoute) {
        if (store.currentRoute == UrjaRoute.Hub || store.currentRoute is UrjaRoute.MatchDetail || store.currentRoute is UrjaRoute.LiveStream) {
            while (true) {
                delay(12_000L)
                store.tickLiveMatches()
            }
        }
    }

    // Auto-clear feedback banner after 4 seconds
    LaunchedEffect(store.feedbackMessage) {
        if (store.feedbackMessage != null) {
            delay(4_000L)
            store.dismissFeedback()
        }
    }

    UrjaTheme(era = displayEra) {
        ProvideUrjaLayoutInfo {
            val tokens = LocalEraTokens.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.background),
            ) {
            AnimatedContent(
                targetState = baseRoute,
                transitionSpec = {
                    fadeIn(tween(260)) togetherWith fadeOut(tween(200))
                },
                label = "urja_root_router",
            ) { route ->
                when (route) {
                    UrjaRoute.Intro -> CinematicIntroScreen(
                        store = store,
                        reducedMotion = store.reducedMotionEnabled,
                        showLoginCardAfterBoom = store.backStack.size <= 1 && !store.isSignedIn && !store.isGuestMode,
                        onIntroMarkedSeen = { store.markIntroSeen() },
                        onReplayFinished = {
                            if (store.backStack.size > 1) {
                                store.popBack()
                            } else {
                                store.finishIntro()
                            }
                        },
                    )

                    UrjaRoute.Welcome -> UrjaEmblemLoginCardStage(
                        store = store,
                        initialMode = UrjaAuthCardMode.SIGN_IN,
                        onReplayIntro = { store.replaceRoot(UrjaRoute.Intro) },
                    )

                    UrjaRoute.SignUp -> UrjaEmblemLoginCardStage(
                        store = store,
                        initialMode = UrjaAuthCardMode.SIGN_UP,
                        onReplayIntro = { store.replaceRoot(UrjaRoute.Intro) },
                    )

                    UrjaRoute.SignIn -> UrjaEmblemLoginCardStage(
                        store = store,
                        initialMode = UrjaAuthCardMode.SIGN_IN,
                        onReplayIntro = { store.replaceRoot(UrjaRoute.Intro) },
                    )

                    UrjaRoute.Hub -> UrjaHubScaffold(store = store)

                    is UrjaRoute.SportDetail -> AdaptiveCenteredBox(maxWidth = 860.dp, modifier = Modifier.fillMaxSize()) {
                        SportDetailScreen(
                            sportId = route.sportId,
                            store = store,
                            onBack = { store.popBack() },
                        )
                    }

                    is UrjaRoute.LegendDetail -> AdaptiveCenteredBox(maxWidth = 860.dp, modifier = Modifier.fillMaxSize()) {
                        LegendDetailScreen(
                            legendId = route.legendId,
                            store = store,
                            onBack = { store.popBack() },
                        )
                    }

                    is UrjaRoute.MatchDetail -> AdaptiveCenteredBox(maxWidth = 860.dp, modifier = Modifier.fillMaxSize()) {
                        MatchDetailScreen(
                            matchId = route.matchId,
                            store = store,
                            onBack = { store.popBack() },
                        )
                    }

                    is UrjaRoute.VenueDetail -> AdaptiveCenteredBox(maxWidth = 860.dp, modifier = Modifier.fillMaxSize()) {
                        VenueDetailScreen(
                            venueId = route.venueId,
                            store = store,
                            onBack = { store.popBack() },
                        )
                    }

                    is UrjaRoute.LiveStream -> AdaptiveCenteredBox(maxWidth = 860.dp, modifier = Modifier.fillMaxSize()) {
                        LiveStreamScreen(
                            matchId = route.matchId,
                            store = store,
                            onBack = { store.popBack() },
                        )
                    }

                    is UrjaRoute.PredictMatch -> AdaptiveCenteredBox(maxWidth = 760.dp, modifier = Modifier.fillMaxSize()) {
                        PredictionScreen(
                            matchId = route.matchId,
                            store = store,
                            onBack = { store.popBack() },
                        )
                    }

                    is UrjaRoute.VenueCheckIn -> AdaptiveCenteredBox(maxWidth = 760.dp, modifier = Modifier.fillMaxSize()) {
                        VenueCheckInScreen(
                            matchId = route.matchId,
                            store = store,
                            onBack = { store.popBack() },
                        )
                    }

                    UrjaRoute.Profile -> AdaptiveCenteredBox(maxWidth = 860.dp, modifier = Modifier.fillMaxSize()) {
                        ProfileScreen(
                            store = store,
                            onBack = { store.popBack() },
                        )
                    }
                }
            }

            // Floating Modal Login Card Overlay when SignIn/SignUp is invoked over an active screen
            AnimatedVisibility(
                visible = isModalAuthCard,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(170)),
            ) {
                UrjaModalLoginCardOverlay(
                    store = store,
                    initialMode = if (store.currentRoute == UrjaRoute.SignUp) {
                        UrjaAuthCardMode.SIGN_UP
                    } else {
                        UrjaAuthCardMode.SIGN_IN
                    },
                    onDismiss = { store.popBack() },
                )
            }

            // Global Celebration Confetti Burst (Amusement by Design)
            FestConfettiBurst(
                triggerTick = store.celebrationTick,
                era = displayEra,
                modifier = Modifier.fillMaxSize(),
            )

            // Instant Global Search Overlay (Effortless Navigation)
            AnimatedVisibility(
                visible = store.isGlobalSearchOpen,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180)),
            ) {
                GlobalFestSearchOverlay(store = store)
            }

            // Global non-intrusive feedback toast (bounded cleanly on tablets)
            AnimatedVisibility(
                visible = store.feedbackMessage != null,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .widthIn(max = 540.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                store.feedbackMessage?.let { msg ->
                    FeedbackToastBanner(
                        message = msg,
                        onDismiss = { store.dismissFeedback() },
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun UrjaHubScaffold(
    store: UrjaAppStore,
) {
    val tokens = LocalEraTokens.current
    val layout = LocalUrjaLayoutInfo.current
    val hasLiveNow = store.matches.any { it.status == MatchStatus.LIVE }

    if (layout.useNavigationRail) {
        // Tablet / Foldable / Landscape adaptive side NavigationRail
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.background),
        ) {
            NavigationRail(
                containerColor = tokens.backgroundAlt,
                contentColor = tokens.onBackground,
                modifier = Modifier
                    .fillMaxHeight()
                    .displayCutoutPadding()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                header = {
                    Spacer(Modifier.height(8.dp))
                    UrjaCrestEmblem(
                        modifier = Modifier.size(34.dp),
                        primaryColor = tokens.primary,
                        secondaryColor = tokens.secondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    IconButton(onClick = { store.openGlobalSearch() }) {
                        Icon(
                            imageVector = UrjaIcons.Search,
                            contentDescription = "Quick Search",
                            tint = tokens.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                },
            ) {
                UrjaEra.entries.forEach { era ->
                    val selected = store.activeEra == era
                    NavigationRailItem(
                        selected = selected,
                        onClick = { store.selectEra(era) },
                        icon = {
                            Box {
                                Icon(
                                    imageVector = eraTabIcon(era),
                                    contentDescription = "${era.title} — ${era.subtitle}",
                                    modifier = Modifier.size(22.dp),
                                )
                                if (era == UrjaEra.UDAAN && hasLiveNow) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(tokens.liveRed),
                                    )
                                }
                            }
                        },
                        label = {
                            Text(
                                text = era.navLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                        },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = tokens.onPrimary,
                            selectedTextColor = tokens.primary,
                            indicatorColor = tokens.primary,
                            unselectedIconColor = tokens.onSurfaceMuted,
                            unselectedTextColor = tokens.onSurfaceMuted,
                        ),
                    )
                }
            }

            VerticalDivider(thickness = 1.dp, color = tokens.border.copy(alpha = 0.65f))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                EraAmbientBackdrop(era = store.activeEra)
                AdaptiveCenteredBox(modifier = Modifier.fillMaxSize()) {
                    EraChapterContent(store = store)
                }
            }
        }
    } else {
        // Phone compact / standard bottom NavigationBar
        Scaffold(
            containerColor = tokens.background,
            bottomBar = {
                NavigationBar(
                    containerColor = tokens.backgroundAlt,
                    contentColor = tokens.onBackground,
                    tonalElevation = 0.dp,
                ) {
                    UrjaEra.entries.forEach { era ->
                        val selected = store.activeEra == era
                        NavigationBarItem(
                            selected = selected,
                            onClick = { store.selectEra(era) },
                            icon = {
                                Box {
                                    Icon(
                                        imageVector = eraTabIcon(era),
                                        contentDescription = "${era.title} — ${era.subtitle}",
                                        modifier = Modifier.size(21.dp),
                                    )
                                    if (era == UrjaEra.UDAAN && hasLiveNow) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(tokens.liveRed),
                                        )
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = era.navLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = tokens.onPrimary,
                                selectedTextColor = tokens.primary,
                                indicatorColor = tokens.primary,
                                unselectedIconColor = tokens.onSurfaceMuted,
                                unselectedTextColor = tokens.onSurfaceMuted,
                            ),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding()),
            ) {
                EraAmbientBackdrop(era = store.activeEra)
                EraChapterContent(store = store)
            }
        }
    }
}

@Composable
private fun EraChapterContent(store: UrjaAppStore) {
    AnimatedContent(
        targetState = store.activeEra,
        transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(180)) },
        label = "era_chapter_switch",
    ) { era ->
        when (era) {
            UrjaEra.AADI -> AadiTabScreen(store = store)
            UrjaEra.VIRASAT -> VirasatTabScreen(store = store)
            UrjaEra.UDAAN -> UdaanTabScreen(store = store)
            UrjaEra.VIJAY -> VijayTabScreen(store = store)
        }
    }
}
