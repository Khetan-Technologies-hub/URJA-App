package com.khetantechnologies.urja.ui.screens

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import com.khetantechnologies.urja.util.SpokenScore
import androidx.compose.ui.platform.LocalDensity
import com.khetantechnologies.urja.ui.theme.isLargeText
import com.khetantechnologies.urja.ui.components.SpreadRow
import com.khetantechnologies.urja.ui.components.MatchesLoadState
import com.khetantechnologies.urja.ui.components.LiveFeedEffect
import com.khetantechnologies.urja.ui.components.LiveFeedOfflineNote
import com.khetantechnologies.urja.ui.components.rememberNowMillis
import com.khetantechnologies.urja.util.MatchTiming
import com.khetantechnologies.urja.util.currentTimeMillis
import com.khetantechnologies.urja.util.localUtcOffsetMinutes

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.BackButton
import com.khetantechnologies.urja.ui.components.EraBadge
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LivePill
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

@Composable
fun MatchDetailScreen(
    matchId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
    onPredict: (String) -> Unit = {},
) {
    val type = LocalPaperType.current
    val match = store.matches.firstOrNull { it.id == matchId }
    LiveFeedEffect(store)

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
            BackButton(onClick = onBack)
            Spacer(Modifier.width(Space.sm))
            Text("MATCH DETAIL", style = type.eyebrow, color = Paper.goldInk)
        }

        Spacer(Modifier.height(Space.md))

        if (match == null) {
            // A notification tap can open this before the session's fixtures arrive (#93):
            // show loading or the error with Retry, and "not found" only once they're loaded.
            if (!MatchesLoadState(store, emptyText = null)) {
                Text("Match not found.", style = type.meta, color = Paper.mutedInk)
            }
            return
        }

        val era = FestShowcase.eraForDay(match.dayNumber)
        val accent = accentFor(era)

        LiveFeedOfflineNote(store)

        // Hero plate: teams + score.
        Scoreboard {
            // Status pill and era badge keep their natural width; the clock text takes what is left
            // and wraps there, so it can never squeeze the badge (#89).
            val status = @Composable {
                if (match.status == MatchStatus.LIVE) LivePill() else Pill(match.status.label.uppercase(), Paper.card, Paper.ink)
            }
            if (LocalDensity.current.isLargeText) {
                // At large text the clock gets its own full-width line under the pill and badge.
                SpreadRow {
                    status()
                    EraBadge(era)
                }
                Spacer(Modifier.height(Space.xs))
                Text(match.clockOrDetail.uppercase(), style = type.monoCode, color = Paper.muted)
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    status()
                    Text(
                        match.clockOrDetail.uppercase(),
                        style = type.monoCode,
                        color = Paper.muted,
                        modifier = Modifier.weight(1f).padding(horizontal = Space.xs),
                    )
                    EraBadge(era)
                }
            }
            Spacer(Modifier.height(Space.md))
            // One column per team (code, score, full name) so codes and scores never share a row
            // and break mid-word on narrow phones (#89).
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TeamScoreColumn(match.teamAShort, match.scoreA, match.teamA, Modifier.weight(1f))
                Text("vs", style = type.h2, color = Paper.muted, modifier = Modifier.padding(horizontal = Space.xs))
                TeamScoreColumn(match.teamBShort, match.scoreB, match.teamB, Modifier.weight(1f))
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
            // From the server's kickoffAt when it has one, else the stored labels (#93).
            DetailRow("Starts", MatchTiming.countdownText(match, rememberNowMillis()))
            Hairline()
            MatchTiming.lockedAtText(
                match,
                localUtcOffsetMinutes(match.kickoffAtMillis ?: currentTimeMillis()),
            )?.let { locked ->
                DetailRow("Predictions", locked)
                Hairline()
            }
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
private fun TeamScoreColumn(code: String, score: String, name: String, modifier: Modifier = Modifier) {
    val type = LocalPaperType.current
    // Readers hear each side once, name before score: "TIET Patiala, 164 for 4" (#128). The
    // column's own description is all they get: the texts inside are hidden, and the column
    // doesn't merge them (a merge would still carry "TIET" and "164/4"). The texts keep their
    // own semantics, so the 200% layout checks still measure them. Score changes are announced.
    val hidden = Modifier.semantics { hideFromAccessibility() }
    Column(
        modifier.semantics {
            contentDescription = "$name, ${SpokenScore.of(score)}"
            liveRegion = LiveRegionMode.Polite
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Code and score grow with the text size, then step down to fit the column rather than
        // cut a digit off.
        BasicText(
            code,
            style = type.monoBig,
            color = { Paper.muted },
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = type.monoBig.fontSize),
            modifier = hidden,
        )
        BasicText(
            score,
            style = type.score,
            color = { Paper.page },
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = type.score.fontSize),
            modifier = hidden,
        )
        Spacer(Modifier.height(4.dp))
        // One line per word at most: a word too wide for the column makes an extra line, so the
        // name steps down in size rather than breaking mid-word ("Chandiga / rh", audit #66).
        BasicText(
            name,
            style = type.title.copy(textAlign = TextAlign.Center),
            color = { Paper.page },
            maxLines = name.split(' ').size,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = type.title.fontSize),
            modifier = hidden,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val type = LocalPaperType.current
    if (LocalDensity.current.isLargeText) {
        // At large text the label sits above its value, so the value gets the full width.
        Column(Modifier.fillMaxWidth().padding(vertical = Space.xs)) {
            Text(label.uppercase(), style = type.eyebrow, color = Paper.mutedInk)
            Text(value, style = type.bodyText, color = Paper.ink)
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label.uppercase(), style = type.eyebrow, color = Paper.mutedInk, modifier = Modifier.width(96.dp))
        Text(value, style = type.bodyText, color = Paper.ink)
    }
}