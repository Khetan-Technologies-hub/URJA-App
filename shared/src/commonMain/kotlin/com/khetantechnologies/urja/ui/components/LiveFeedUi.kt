package com.khetantechnologies.urja.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleStartEffect
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.util.MatchTiming
import com.khetantechnologies.urja.util.localUtcOffsetMinutes
import kotlinx.coroutines.delay

/**
 * Keeps the live-score feed (#94) running while the calling screen is visible and the app is in
 * the foreground: it starts on ON_START and stops on ON_STOP or when the screen leaves.
 * Call it from every screen that shows scores (Home, Live, Schedule, Match Detail).
 */
@Composable
fun LiveFeedEffect(store: UrjaAppStore) {
    LifecycleStartEffect(store) {
        store.startLiveFeed()
        onStopOrDispose { store.stopLiveFeed() }
    }
}

/**
 * Firestore briefly answers from its cache while it connects, so the offline note waits this
 * long before showing; a real drop lasts far longer.
 */
private const val OFFLINE_NOTE_DELAY_MILLIS = 3_000L

/** The offline note's text: when the feed last changed, or that scores may be out of date. */
fun offlineNoteText(lastUpdateMillis: Long?, utcOffsetMinutes: (Long) -> Int = ::localUtcOffsetMinutes): String =
    if (lastUpdateMillis == null) {
        "Offline · scores may be out of date"
    } else {
        "Offline · last updated ${MatchTiming.clockText(lastUpdateMillis, utcOffsetMinutes(lastUpdateMillis))}"
    }

/**
 * "Offline · last updated 06:42 PM" while the live feed can't reach the server (#94), so a
 * stale score never looks current. Draws nothing for the demo athlete or while connected.
 *
 * On a screen that also draws [MatchesLoadState], pass [besideSavedFixturesNote] true: while the
 * saved fixtures are on screen their note already says how old they are, so this one stands down
 * and the athlete sees one offline note, not two.
 */
@Composable
fun LiveFeedOfflineNote(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
    besideSavedFixturesNote: Boolean = false,
) {
    val savedNoteShows = besideSavedFixturesNote && store.fixturesSavedAtMillis != null
    val offline = store.isServerSession && store.liveFeedFromCache && !savedNoteShows
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(offline) {
        if (offline) {
            delay(OFFLINE_NOTE_DELAY_MILLIS)
            show = true
        } else {
            show = false
        }
    }
    if (!show) return
    Text(
        offlineNoteText(store.lastFeedUpdateMillis),
        style = LocalPaperType.current.meta,
        color = Paper.mutedInk,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Space.xs)
            .testTag("live-feed-offline")
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * Pull-to-refresh for the score screens (#94): re-fetches a server session's fixtures. The demo
 * athlete's matches are local, so for them this just draws [content].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesPullToRefresh(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!store.isServerSession) {
        Box(modifier.fillMaxSize(), content = content)
        return
    }
    PullToRefreshBox(
        isRefreshing = store.isRefreshing,
        onRefresh = { store.refreshMatches(userInitiated = true) },
        modifier = modifier.fillMaxSize(),
        content = content,
    )
}
