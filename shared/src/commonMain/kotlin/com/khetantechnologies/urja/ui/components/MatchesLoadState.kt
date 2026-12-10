package com.khetantechnologies.urja.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.state.MatchesLoad
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.util.MatchTiming
import com.khetantechnologies.urja.util.currentTimeMillis
import com.khetantechnologies.urja.util.localUtcOffsetMinutes
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.delay

/** Shown when the server has no fixtures published (#93). */
const val NO_FIXTURES_TEXT = "No fixtures published yet. Check back soon."

/**
 * The loading, error and empty states of the session's match list (#93). Draws one of them and
 * returns true, or draws nothing and returns false when the matches are ready to show.
 *
 * [emptyText] null means the caller handles an empty list itself (or has nothing to hide).
 */
@Composable
fun MatchesLoadState(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
    emptyText: String? = NO_FIXTURES_TEXT,
): Boolean {
    when (val load = store.matchesLoad) {
        MatchesLoad.Loading -> {
            Column(
                modifier.fillMaxWidth().padding(vertical = 32.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LoadingRing(size = 28.dp, strokeWidth = 3.dp, color = Paper.goldInk)
                Spacer(Modifier.height(Space.sm))
                Text("Loading fixtures…", style = LocalPaperType.current.meta, color = Paper.mutedInk)
            }
            return true
        }
        is MatchesLoad.Error -> {
            Column(
                modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    load.message,
                    style = LocalPaperType.current.meta,
                    color = Paper.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Spacer(Modifier.height(Space.sm))
                SecondaryButton(text = "Retry", onClick = store::retryMatches)
            }
            return true
        }
        MatchesLoad.Ready, MatchesLoad.Idle -> {
            if (emptyText != null && store.matches.isEmpty() && store.matchesLoad == MatchesLoad.Ready) {
                CenteredEmpty(emptyText, modifier)
                return true
            }
            // Saved fixtures on screen (instant launch, or offline): say how old they are.
            // The live feed's own offline note stands down while this one shows (one note, not two).
            store.fixturesSavedAtMillis?.let { savedAt ->
                val now = rememberNowMillis(periodMillis = 60_000L)
                Text(
                    savedFixturesNoteText(savedAt, offline = store.fixturesOffline, nowMillis = now),
                    style = LocalPaperType.current.meta,
                    color = Paper.mutedInk,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Space.xs)
                        .testTag("saved-fixtures-note")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            return false
        }
    }
}

/**
 * "Offline · last updated 10:42 AM" when the server can't be reached, or "Saved fixtures from
 * 10:42 AM · updating…" while it's being asked. A copy saved on an earlier day carries its date
 * ("Offline · last updated 14 Jan, 10:42 AM"), so an old copy never reads as today's.
 */
fun savedFixturesNoteText(
    savedAtMillis: Long,
    offline: Boolean,
    nowMillis: Long,
    utcOffsetMinutes: (Long) -> Int = ::localUtcOffsetMinutes,
): String {
    val saved = MatchTiming.whenText(savedAtMillis, nowMillis, utcOffsetMinutes)
    return if (offline) "Offline · last updated $saved" else "Saved fixtures from $saved · updating…"
}

/**
 * The current time, refreshed every [periodMillis] while on screen, for countdowns that tick
 * (#93). Minute precision is enough for "Starts in 2h 15m".
 */
@Composable
fun rememberNowMillis(periodMillis: Long = 30_000L): Long {
    val now by produceState(initialValue = currentTimeMillis()) {
        while (true) {
            delay(periodMillis)
            value = currentTimeMillis()
        }
    }
    return now
}
