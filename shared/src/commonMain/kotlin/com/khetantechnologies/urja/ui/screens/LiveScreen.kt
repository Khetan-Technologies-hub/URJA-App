package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.khetantechnologies.urja.ui.components.AnimatedScoreText
import com.khetantechnologies.urja.ui.components.DemoScoreSampleNotice
import com.khetantechnologies.urja.ui.components.FilterChips
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LivePill
import com.khetantechnologies.urja.ui.components.LiveFeedStatusNotice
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
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import org.jetbrains.compose.resources.painterResource
import kotlinx.coroutines.launch
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.stream_cricket

/**
 * `3. Live Hub`: a 16:9 stream plate, the crowd-hype bar, the sport switcher, one scoreboard
 * card shape for every sport, and the settled-prediction strip.
 */
@Composable
fun LiveScreen(store: UrjaAppStore, onModal: (FestModal) -> Unit, onMatchOpen: (String) -> Unit = {}, onLiveStreamOpen: (String) -> Unit = {}) {
    var feedRetryCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(store, feedRetryCount) {
        store.collectLiveMatchFeed()
    }
    val scope = rememberCoroutineScope()
    val liveMatches = store.matches.filter { it.status == MatchStatus.LIVE }
    val featured = liveMatches.firstOrNull { it.isStreamed } ?: liveMatches.firstOrNull()
    var sport by remember { mutableStateOf("All Live") }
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (featured != null) {
            StreamPlate(
                featured,
                reduceMotion = store.reducedMotionEnabled,
                onCheer = { store.cheerLiveTeamA() },
            )
        }

        Column(Modifier.padding(horizontal = PageMargin)) {
            Spacer(Modifier.height(Space.md))
            DemoScoreSampleNotice(store)
            Spacer(Modifier.height(Space.xs))
            LiveFeedStatusNotice(
                store = store,
                onRetry = {
                    scope.launch {
                        if (store.matchDataLoadFailed) store.refreshMatches()
                        feedRetryCount++
                    }
                },
            )
            Spacer(Modifier.height(Space.md))
            FilterChips(
                options = switches,
                selected = sport,
                onSelect = { sport = it },
                counts = counts,
            )

            Spacer(Modifier.height(SectionGap))
            if (shown.isEmpty()) {
                if (!store.isMatchDataLoading && !store.matchDataLoadFailed) {
                    CenteredEmpty("No $sport feed right now — check the schedule.")
                }
            }
            shown.forEach { match ->
                ScoreboardCard(match, store, onModal, onMatchOpen, onLiveStreamOpen)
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

/** A real 16:9 plate, not a fixed 275dp box, so the picture never letterboxes. */
@Composable
private fun StreamPlate(match: FestMatch, reduceMotion: Boolean, onCheer: () -> Unit) {
    val type = LocalPaperType.current
    Column(Modifier.fillMaxWidth().background(Paper.dark)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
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
                        0.55f to Color.Transparent,
                        1f to Paper.dark.copy(alpha = 0.92f),
                    ),
                ),
            )
            Row(
                Modifier.fillMaxWidth().padding(Space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LivePill(
                    "LIVE • ${FestShowcase.STREAM_VIEWERS} WATCHING",
                    reduceMotion = reduceMotion,
                )
                Spacer(Modifier.weight(1f))
                Pill("CAM 1: PITCH", Paper.dark.copy(alpha = 0.85f), Paper.page)
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(Radius.control))
                        .background(Paper.dark.copy(alpha = 0.85f))
                        .border(1.dp, Paper.gold, RoundedCornerShape(Radius.control))
                        .clickable { },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.NorthEast,
                        contentDescription = "Fullscreen",
                        modifier = Modifier.size(14.dp),
                        tint = Paper.page,
                    )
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
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(Paper.darkRaised)
                .padding(horizontal = PageMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("LIVE CROWD HYPE", style = type.eyebrow, color = Paper.page)
                    Spacer(Modifier.weight(1f))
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
                    .clip(RoundedCornerShape(Radius.control))
                    .background(Paper.gold)
                    .clickable(onClick = onCheer)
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
private fun ScoreboardCard(match: FestMatch, store: UrjaAppStore, onModal: (FestModal) -> Unit, onMatchOpen: (String) -> Unit = {}, onLiveStreamOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    val prediction = store.predictions[match.id]
    Scoreboard(live = true, onClick = { onMatchOpen(match.id) }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LivePill(
                "LIVE • ${match.sport.uppercase()} ${match.stage.uppercase()}",
                reduceMotion = store.reducedMotionEnabled,
            )
            Spacer(Modifier.weight(1f))
            Text(
                match.clockOrDetail.substringBefore(" • ").uppercase(),
                style = type.monoValue.copy(fontSize = 13.sp),
                color = Paper.page,
            )
        }
        Spacer(Modifier.height(Space.sm))
        ScoreLine(
            match.teamAShort,
            match.teamA,
            match.scoreA,
            leading = true,
            reduceMotion = store.reducedMotionEnabled,
        )
        Spacer(Modifier.height(10.dp))
        ScoreLine(
            match.teamBShort,
            match.teamB,
            match.scoreB,
            leading = false,
            reduceMotion = store.reducedMotionEnabled,
        )
        Spacer(Modifier.height(Space.sm))
        Hairline(color = Paper.scoreboardRule)
        Spacer(Modifier.height(10.dp))
        Text(match.clockOrDetail, style = type.monoCode, color = Paper.muted)
        if (prediction != null) {
            Spacer(Modifier.height(10.dp))
            Pill("PICKED ${prediction.pickedWinner.uppercase()}", Paper.success, Paper.white)
        }
        Spacer(Modifier.height(Space.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            SecondaryButton(
                "Watch Stream",
                onClick = { onLiveStreamOpen(match.id) },
                modifier = Modifier.weight(1f),
                dark = true,
            )
            PrimaryButton(
                "Check-In",
                onClick = { onModal(FestModal.OFFLINE_VERIFICATION) },
                modifier = Modifier.weight(1f),
                dark = true,
            )
        }
    }
}

/** Short code, name, and the score at 34sp tabular — the figure is the point. */
@Composable
private fun ScoreLine(short: String, name: String, score: String, leading: Boolean, reduceMotion: Boolean) {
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
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            name,
            style = type.title,
            color = if (leading) Paper.page else Paper.muted,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        AnimatedScoreText(
            text = score,
            style = if (leading) type.score else type.monoValue.copy(fontSize = 22.sp),
            color = if (leading) Paper.page else Paper.muted,
            reduceMotion = reduceMotion,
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                match?.let { "${it.sport.uppercase()} • ${it.startTimeLabel.uppercase()}" } ?: "PREDICTIONS",
                style = type.eyebrow,
                color = Paper.goldInk,
            )
            Spacer(Modifier.weight(1f))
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
