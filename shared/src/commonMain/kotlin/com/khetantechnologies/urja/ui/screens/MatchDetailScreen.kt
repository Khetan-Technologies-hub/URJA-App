package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EraBadge
import com.khetantechnologies.urja.ui.components.AnimatedScoreText
import com.khetantechnologies.urja.ui.components.DemoScoreSampleNotice
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LivePill
import com.khetantechnologies.urja.ui.components.LiveFeedStatusNotice
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PaperCard
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.Scoreboard
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.ui.theme.accentFor
import com.khetantechnologies.urja.ui.theme.eraBadge
import kotlinx.coroutines.launch

@Composable
fun MatchDetailScreen(
    matchId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
    onPredict: (String) -> Unit = {},
) {
    var feedRetryCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(store, feedRetryCount) {
        store.collectLiveMatchFeed()
    }
    val scope = rememberCoroutineScope()
    val type = LocalPaperType.current
    val match = store.matches.firstOrNull { it.id == matchId }

    Column(
        Modifier
            .fillMaxSize()
            .background(Paper.pageGradient)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin)
            .navigationBarsPadding(),
    ) {
        Spacer(Modifier.height(Space.sm))

        // Top bar.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Paper.ink)
            }
            Spacer(Modifier.width(Space.sm))
            Text("MATCH DETAIL", style = type.eyebrow, color = Paper.goldInk)
        }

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
        Spacer(Modifier.height(Space.sm))

        if (match == null) {
            if (!store.isMatchDataLoading && !store.matchDataLoadFailed) {
                Text("Match not found.", style = type.meta, color = Paper.mutedInk)
            }
            return
        }

        val era = FestShowcase.eraForDay(match.dayNumber)
        val accent = accentFor(era)

        // Hero plate: teams + score.
        Scoreboard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (match.status == MatchStatus.LIVE) {
                    LivePill(reduceMotion = store.reducedMotionEnabled)
                } else {
                    Pill(match.status.label.uppercase(), Paper.card, Paper.ink)
                }
                Spacer(Modifier.weight(1f))
                Text(match.clockOrDetail.uppercase(), style = type.monoCode, color = Paper.muted)
                Spacer(Modifier.width(Space.xs))
                EraBadge(era)
            }
            Spacer(Modifier.height(Space.md))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(match.teamAShort, style = type.score, color = Paper.page)
                    Spacer(Modifier.height(4.dp))
                    Text(match.teamA, style = type.title, color = Paper.page, textAlign = TextAlign.Center, maxLines = 2)
                }
                AnimatedScoreText(
                    text = match.scoreA,
                    style = type.score,
                    color = Paper.page,
                    reduceMotion = store.reducedMotionEnabled,
                )
                Text(" - ", style = type.h2, color = Paper.muted)
                AnimatedScoreText(
                    text = match.scoreB,
                    style = type.score,
                    color = Paper.page,
                    reduceMotion = store.reducedMotionEnabled,
                )
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(match.teamBShort, style = type.score, color = Paper.page)
                    Spacer(Modifier.height(4.dp))
                    Text(match.teamB, style = type.title, color = Paper.page, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
        }

        Spacer(Modifier.height(SectionGap))

        // Details.
        SectionTitle("Match Info", index = "01")
        Spacer(Modifier.height(Space.sm))
        PaperCard {
            DetailRow("Sport", match.sport)
            Hairline()
            DetailRow("Stage", match.stage)
            Hairline()
            DetailRow("Day", match.dayLabel)
            Hairline()
            DetailRow("Kickoff", match.startTimeLabel)
            Hairline()
            DetailRow("Venue", match.venueName)
            Hairline()
            DetailRow("Status", match.status.label)
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Era", index = "02")
        Spacer(Modifier.height(Space.sm))
        PaperCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EraBadge(era)
                Spacer(Modifier.width(Space.sm))
                Column(Modifier.weight(1f)) {
                    Text(era.title, style = type.h2, color = Paper.ink)
                    Text(era.subtitle, style = type.meta, color = Paper.mutedInk)
                }
            }
        }

        Spacer(Modifier.height(SectionGap))
        PrimaryButton(
            text = "Predict Winner",
            onClick = { onPredict(match.id) },
            modifier = Modifier.fillMaxWidth(),
            dark = true,
        )
        Spacer(Modifier.height(Space.lg))
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val type = LocalPaperType.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label.uppercase(), style = type.eyebrow, color = Paper.mutedInk, modifier = Modifier.width(96.dp))
        Text(value, style = type.bodyText, color = Paper.ink)
    }
}