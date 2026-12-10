package com.khetantechnologies.urja.ui.screens

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.khetantechnologies.urja.util.SpokenScore
import androidx.compose.ui.platform.testTag
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import com.khetantechnologies.urja.ui.components.MatchesLoadState
import com.khetantechnologies.urja.ui.components.LiveFeedEffect
import com.khetantechnologies.urja.ui.components.LiveFeedOfflineNote
import com.khetantechnologies.urja.ui.components.MatchesPullToRefresh
import com.khetantechnologies.urja.ui.components.ButtonPair

import com.khetantechnologies.urja.ui.components.SpreadRow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Image
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.CenteredEmpty
import com.khetantechnologies.urja.ui.components.FilterChips
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LivePill
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PaperCard
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.Scoreboard
import com.khetantechnologies.urja.ui.components.SecondaryButton
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.components.SlotMeter
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.content.showsSampleShowcase
import com.khetantechnologies.urja.ui.content.viewersLabel
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.stream_cricket

/**
 * `3. Live Hub`: a 16:9 stream plate, the crowd-hype bar, the sport switcher, one scoreboard
 * card shape for every sport, and the settled-prediction strip.
 */
@Composable
fun LiveScreen(store: UrjaAppStore, onModal: (FestModal) -> Unit, onMatchOpen: (String) -> Unit = {}, onLiveStreamOpen: (String) -> Unit = {}, onVenueCheckInOpen: (String) -> Unit = {}) {
    val liveMatches = store.matches.filter { it.status == MatchStatus.LIVE }
    val featured = liveMatches.firstOrNull { it.isStreamed } ?: liveMatches.firstOrNull()
    var sport by rememberSaveable { mutableStateOf("All Live") }
    val switches = listOf("All Live", "Cricket", "Football", "Basketball", "Volleyball")
    val counts = switches.associateWith { option ->
        if (option == "All Live") {
            liveMatches.size
        } else {
            liveMatches.count { it.sport.equals(option, ignoreCase = true) }
        }
    }
    val shown = liveMatches.filter {
        sport == "All Live" || it.sport.equals(sport, ignoreCase = true)
    }

    LiveFeedEffect(store)
    MatchesPullToRefresh(store) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (featured != null) {
            StreamPlate(featured, onCheer = { store.cheerLiveTeamA() }, showHype = store.showsSampleShowcase)
        }

        Column(Modifier.padding(horizontal = PageMargin)) {
            Spacer(Modifier.height(Space.md))
            FilterChips(
                options = switches,
                selected = sport,
                onSelect = { sport = it },
                counts = counts,
            )

            Spacer(Modifier.height(SectionGap))
            LiveFeedOfflineNote(store, besideSavedFixturesNote = true)
            // Loading, or the error with Retry (#93). With no fixtures at all, the feed's own empty
            // text below says there's nothing live.
            if (MatchesLoadState(store, emptyText = null)) {
                // Drawn by MatchesLoadState.
            } else if (shown.isEmpty()) {
                CenteredEmpty("No $sport feed right now — check the schedule.")
            }
            shown.forEach { match ->
                ScoreboardCard(match, store, onMatchOpen, onLiveStreamOpen, onVenueCheckInOpen)
                Spacer(Modifier.height(Space.sm))
            }

            Spacer(Modifier.height(SectionGap - Space.sm))
            SectionTitle("Match Predictions", index = "03")
            Spacer(Modifier.height(Space.xs))
            PredictionStrip(store)
            Spacer(Modifier.height(Space.lg))
        }
    }
    }
}

/** A real 16:9 plate, not a fixed 275dp box, so the picture never letterboxes. */
@Composable
private fun StreamPlate(match: FestMatch, onCheer: () -> Unit, showHype: Boolean = true) {
    val type = LocalPaperType.current
    Column(Modifier.fillMaxWidth().background(Paper.dark)) {
        // Taller at large text so the pills on top and the caption below don't meet; the
        // picture crops to fill, so it still never letterboxes.
        val tallness = LocalDensity.current.fontScale.coerceIn(1f, 2f)
        // On a landscape tablet a full-width 16:9 plate would fill the screen before the match
        // cards, so it gets a height cap instead: 45% of the screen, more at large text so the
        // pills and caption still fit (#66 / #120).
        val layout = LocalUrjaLayoutInfo.current
        val plateSize = if (layout.isTablet && layout.isLandscape) {
            Modifier.height((layout.screenHeight * (0.45f * tallness)).coerceAtMost(layout.screenHeight * 0.8f))
        } else {
            Modifier.aspectRatio(16f / 9f / tallness)
        }
        Box(Modifier.fillMaxWidth().then(plateSize).testTag("live-hero")) {
            Image(
                painterResource(Res.drawable.stream_cricket),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Paper.dark.copy(alpha = 0.55f),
                        0.45f to Color.Transparent,
                    ),
                ),
            )
            // Scrim under the caption: the pitch is bright and the teams have to stay legible.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        // Dark from the caption's top down: the stands behind the venue name are
                        // bright, and Scanner flagged its contrast (audit #66).
                        0.35f to Color.Transparent,
                        0.6f to Paper.dark.copy(alpha = 0.8f),
                        1f to Paper.dark.copy(alpha = 0.92f),
                    ),
                ),
            )
            SpreadRow(Modifier.padding(Space.sm)) {
                // The match's own viewer count, or just LIVE: never an invented number.
                LivePill(viewersLabel(match)?.let { "LIVE • $it WATCHING" } ?: "LIVE")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("CAM 1: PITCH", Paper.dark.copy(alpha = 0.85f), Paper.page)
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(Radius.control))
                            .background(Paper.dark.copy(alpha = 0.85f))
                            .border(1.dp, Paper.gold, RoundedCornerShape(Radius.control)),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Fullscreen isn't built yet: the glyph is decoration, not a control, so
                        // readers skip it rather than announce a button that does nothing.
                        Icon(
                            Icons.Outlined.NorthEast,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Paper.page,
                        )
                    }
                }
            }
            Column(
                Modifier.align(Alignment.BottomStart).padding(horizontal = Space.md, vertical = Space.md),
            ) {
                Text(match.venueName.uppercase(), style = type.eyebrow, color = Paper.page)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${match.teamA} vs ${match.teamB}",
                    style = type.h2,
                    color = Paper.page,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // The crowd hype meter and cheer are sample content: demo athlete only.
        if (showHype) Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(Paper.darkRaised)
                .padding(horizontal = PageMargin, vertical = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SpreadRow {
                    Text("LIVE CROWD HYPE", style = type.eyebrow, color = Paper.page)
                    Text("${FestShowcase.HYPE_PERCENT}%", style = type.monoCode, color = Paper.page)
                }
                Spacer(Modifier.height(6.dp))
                SlotMeter(
                    fraction = FestShowcase.HYPE_PERCENT / 100f,
                    track = Paper.dark,
                    height = 8.dp,
                )
            }
            Spacer(Modifier.width(Space.sm))
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(Radius.control))
                    .background(Paper.gold)
                    .clickable(role = Role.Button, onClick = onCheer)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.LocalFireDepartment,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = Paper.ink,
                )
                Spacer(Modifier.width(5.dp))
                Text("Wolf Cheer", style = type.eyebrow, color = Paper.ink)
            }
        }
    }
}

/**
 * One card for every sport: cricket's innings and football's goals are both two score lines, so
 * the old split between CricketCard and FootballCard was a styling accident.
 */
@Composable
private fun ScoreboardCard(match: FestMatch, store: UrjaAppStore, onMatchOpen: (String) -> Unit = {}, onLiveStreamOpen: (String) -> Unit = {}, onVenueCheckInOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    val prediction = store.predictions[match.id]
    Scoreboard(live = true, onClick = { onMatchOpen(match.id) }) {
        SpreadRow {
            LivePill("LIVE • ${match.sport.uppercase()} ${match.stage.uppercase()}")
            Text(
                match.clockOrDetail.substringBefore(" • ").uppercase(),
                style = type.monoValue.copy(fontSize = 13.sp),
                color = Paper.page,
            )
        }
        Spacer(Modifier.height(Space.sm))
        ScoreLine(match.teamAShort, match.teamA, match.scoreA, leading = true)
        Spacer(Modifier.height(10.dp))
        ScoreLine(match.teamBShort, match.teamB, match.scoreB, leading = false)
        Spacer(Modifier.height(Space.sm))
        Hairline(color = Paper.scoreboardRule)
        Spacer(Modifier.height(10.dp))
        Text(match.clockOrDetail, style = type.monoCode, color = Paper.muted)
        if (prediction != null) {
            Spacer(Modifier.height(10.dp))
            Pill("PICKED ${prediction.pickedWinner.uppercase()}", Paper.success, Paper.white)
        }
        Spacer(Modifier.height(Space.sm))
        ButtonPair(
            first = { m ->
                // Each card repeats these buttons, so readers also hear which match (Scanner, audit #66).
                SecondaryButton("Watch Stream", onClick = { onLiveStreamOpen(match.id) }, modifier = m.semantics { contentDescription = "Watch stream, ${match.teamA} vs ${match.teamB}" }, dark = true)
            },
            second = { m ->
                // This card's own match: the check-in sheet only knows the earliest live match, so with
                // two matches live it offered the other one.
                PrimaryButton("Check-In", onClick = { onVenueCheckInOpen(match.id) }, modifier = m.semantics { contentDescription = "Check-In, ${match.teamA} vs ${match.teamB}" }, dark = true)
            },
        )
    }
}

/** Short code, name, and the score at 34sp tabular — the figure is the point. */
@Composable
private fun ScoreLine(short: String, name: String, score: String, leading: Boolean) {
    val type = LocalPaperType.current
    val shape = RoundedCornerShape(6.dp)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(shape)
                .background(if (leading) Paper.gold else Paper.darkRaised)
                .border(1.dp, if (leading) Paper.gold else Paper.scoreboardRule, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                short.take(2).uppercase(),
                style = type.eyebrow,
                color = if (leading) Paper.ink else Paper.muted,
                // The initials repeat the name beside them, so readers skip them (TalkBack pass, #123).
                modifier = Modifier.semantics { hideFromAccessibility() },
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            name,
            style = type.title,
            color = if (leading) Paper.page else Paper.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            score,
            // Score changes are announced when the reader is idle, without moving focus, and read
            // "164 for 4" rather than "164 slash 4" (#128).
            // The spoken text replaces the score's text (not a content description), so the card
            // still reads its team names too.
            modifier = Modifier.clearAndSetSemantics {
                text = AnnotatedString(SpokenScore.of(score))
                liveRegion = LiveRegionMode.Polite
            },
            style = if (leading) type.score else type.monoValue.copy(fontSize = 22.sp),
            color = if (leading) Paper.page else Paper.muted,
        )
    }
}

@Composable
private fun PredictionStrip(store: UrjaAppStore) {
    val type = LocalPaperType.current
    val entry = store.predictions.entries.firstOrNull()
    val match = entry?.let { store.matches.firstOrNull { m -> m.id == it.key } }
    val points = entry?.value?.pointsAwarded ?: 0

    PaperCard {
        SpreadRow {
            Text(
                match?.let { "${it.sport.uppercase()} • ${it.startTimeLabel.uppercase()}" } ?: "PREDICTIONS",
                style = type.eyebrow,
                color = Paper.goldInk,
            )
            Pill(
                text = if (points > 0) "WON +$points" else "AWAITING RESULT",
                background = if (points > 0) Paper.success else Paper.card,
                contentColor = if (points > 0) Paper.white else Paper.mutedInk,
                borderColor = if (points > 0) null else Paper.border,
            )
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            match?.let { "${it.teamA} vs ${it.teamB}" } ?: "No predictions yet",
            style = type.title,
            color = Paper.ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            entry?.value?.let { "Your pick: ${it.pickedWinner} • ${it.savedAtLabel}" }
                ?: "Predict a winner on Arena Hub to start earning coins.",
            style = type.meta,
            color = Paper.mutedInk,
        )
    }
}
