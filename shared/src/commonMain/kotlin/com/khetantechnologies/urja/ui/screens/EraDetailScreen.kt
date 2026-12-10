package com.khetantechnologies.urja.ui.screens

import com.khetantechnologies.urja.ui.components.SpreadRow
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.Role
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.state.CHECK_IN_CLOSED_NOTE
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.BackButton
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.ui.theme.EraStyle
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.accentFor
import com.khetantechnologies.urja.ui.theme.eraBadge
import com.khetantechnologies.urja.ui.theme.eraStyle

/**
 * Full-screen detail for one of the four eras: heritage sports, legends, milestones and future
 * champions, styled so the four chapters read traditional -> modern.
 */
@Composable
fun EraDetailScreen(
    era: UrjaEra,
    store: UrjaAppStore,
    onBack: () -> Unit,
    onSportOpen: (String) -> Unit = {},
    onLegendOpen: (String) -> Unit = {},
    onVenueOpen: (String) -> Unit = {},
    onPredictOpen: (String) -> Unit = {},
    onVenueCheckInOpen: (String) -> Unit = {},
) {
    val type = LocalPaperType.current
    val accent = accentFor(era)
    val style = eraStyle(era)
    val traditional = style <= EraStyle.Heritage


    Column(
        Modifier
            .fillMaxSize()
            .background(Paper.pageGradient)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin)
            .navigationBarsPadding(),
    ) {
        Spacer(Modifier.height(Space.sm))

        // Top bar with back affordance.
        SpreadRow {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton(onClick = onBack)
                Spacer(Modifier.width(Space.sm))
                Pill(eraBadge(era), accent.fill, accent.onFill)
            }
            Text("CHAPTER ${era.chapterNumber} OF 4", style = type.eyebrow, color = Paper.mutedInk)
        }

        Spacer(Modifier.height(Space.lg))

        // Hero block.
        if (traditional) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accent.ink),
            )
            Spacer(Modifier.height(Space.sm))
        }
        Text(
            era.chapterLabel,
            style = type.eyebrow,
            color = accent.ink,
            // "CHAPTER I" repeats "CHAPTER 1 OF 4" just above it, so readers skip it (TalkBack pass, #123).
            modifier = Modifier.semantics { hideFromAccessibility() },
        )
        Spacer(Modifier.height(2.dp))
        Text(
            era.title,
            style = type.h1.copy(fontSize = if (traditional) 32.sp else 28.sp),
            color = Paper.ink,
        )
        Spacer(Modifier.height(2.dp))
        Text(era.subtitle, style = type.h2, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.sm))
        Text(era.tagline, style = type.bodyText, color = Paper.ink)
        Spacer(Modifier.height(Space.lg))

        // Era-specific content.
        when (era) {
            UrjaEra.AADI -> AadiContent(store, accent, traditional, onSportOpen, onLegendOpen)
            UrjaEra.VIRASAT -> VirasatContent(store, accent, traditional, onSportOpen, onLegendOpen)
            UrjaEra.UDAAN -> UdaanContent(store, accent, traditional, onVenueOpen, onLegendOpen)
            UrjaEra.VIJAY -> VijayContent(store, accent, traditional, onPredictOpen, onVenueCheckInOpen, onLegendOpen)
        }

        Spacer(Modifier.height(Space.lg))

    }
}

@Composable
private fun AadiContent(store: UrjaAppStore, accent: com.khetantechnologies.urja.ui.theme.EraAccent, traditional: Boolean, onSportOpen: (String) -> Unit = {}, onLegendOpen: (String) -> Unit = {}) {
    // An empty section is hidden: until the organisers publish it there is nothing to show (#107).
    HeritageSection(store.aadiSports, "Where it all began", accent, traditional, onSportOpen)
    LegendsSection(store.legendsFor(UrjaEra.AADI), "Legends of the origin", "Voices from the past", accent, traditional, onLegendOpen)
}

@Composable
private fun VirasatContent(store: UrjaAppStore, accent: com.khetantechnologies.urja.ui.theme.EraAccent, traditional: Boolean, onSportOpen: (String) -> Unit = {}, onLegendOpen: (String) -> Unit = {}) {
    HeritageSection(store.virasatSports, "Traditions passed down", accent, traditional, onSportOpen)
    LegendsSection(store.legendsFor(UrjaEra.VIRASAT), "Legends of the legacy", "The golden era", accent, traditional, onLegendOpen)
}

@Composable
private fun HeritageSection(
    sports: List<HeritageSport>,
    subtitle: String,
    accent: com.khetantechnologies.urja.ui.theme.EraAccent,
    traditional: Boolean,
    onSportOpen: (String) -> Unit,
) {
    if (sports.isEmpty()) return
    SectionHeader("Heritage sports", subtitle, accent)
    sports.forEach { sport ->
        HeritageSportCard(sport, accent, traditional, onClick = { onSportOpen(sport.id) })
        Spacer(Modifier.height(Space.sm))
    }
    Spacer(Modifier.height(Space.md))
}

@Composable
private fun LegendsSection(
    legends: List<LegendProfile>,
    title: String,
    subtitle: String,
    accent: com.khetantechnologies.urja.ui.theme.EraAccent,
    traditional: Boolean,
    onLegendOpen: (String) -> Unit,
) {
    if (legends.isEmpty()) return
    SectionHeader(title, subtitle, accent)
    legends.forEach { legend -> LegendCard(legend, accent, traditional, onClick = { onLegendOpen(legend.id) }) }
    Spacer(Modifier.height(Space.md))
}

@Composable
private fun UdaanContent(store: UrjaAppStore, accent: com.khetantechnologies.urja.ui.theme.EraAccent, traditional: Boolean, onVenueOpen: (String) -> Unit = {}, onLegendOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    if (store.udaanMilestones.isNotEmpty()) {
        SectionHeader("Transformation", "From fields to world arenas", accent)
        store.udaanMilestones.forEach { m ->
            MilestoneCard(m, accent)
            Spacer(Modifier.height(Space.sm))
        }
        Spacer(Modifier.height(Space.md))
    }
    LegendsSection(store.legendsFor(UrjaEra.UDAAN), "Legends of the transformation", "Who changed the game", accent, traditional, onLegendOpen)
    SectionHeader("Venues", "Where it happens", accent)
    store.venues.take(4).forEach { v ->
        VenueRow(v, accent, onClick = { onVenueOpen(v.id) })
        Spacer(Modifier.height(Space.xs))
    }
}

@Composable
private fun VijayContent(store: UrjaAppStore, accent: com.khetantechnologies.urja.ui.theme.EraAccent, traditional: Boolean, onPredictOpen: (String) -> Unit = {}, onVenueCheckInOpen: (String) -> Unit = {}, onLegendOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    val checkInMatch = store.checkInMatch
    val nextPredictableMatchId = store.nextPredictableMatch?.id
    if (store.futureChampions.isNotEmpty()) {
        SectionHeader("Future champions", "Next-gen athletes", accent)
        store.futureChampions.forEach { c ->
            ChampionCard(c, accent)
            Spacer(Modifier.height(Space.sm))
        }
        Spacer(Modifier.height(Space.md))
    }
    LegendsSection(store.legendsFor(UrjaEra.VIJAY), "Legends of the future", "Champions in the making", accent, traditional, onLegendOpen)
    SectionHeader("Rewards economy", "Points, goodies, leaderboard", accent)
    Text(
        "Earn points via check-ins, predictions and QR checkpoints. Redeem them for goodies at the pickup desk.",
        style = type.bodyText,
        color = Paper.ink,
    )
    Spacer(Modifier.height(Space.sm))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        PrimaryButton(
            text = "Predict & Win",
            onClick = { nextPredictableMatchId?.let(onPredictOpen) },
        // No hard-coded demo match: with nothing upcoming there is nothing to predict (#93).
        enabled = nextPredictableMatchId != null,
            modifier = Modifier.weight(1f),
            dark = true,
        )
        PrimaryButton(
            text = "Check-In",
            onClick = { checkInMatch?.let { onVenueCheckInOpen(it.id) } },
            modifier = Modifier.weight(1f),
            enabled = checkInMatch != null,
            dark = true,
        )
    }
    if (checkInMatch == null) {
        Spacer(Modifier.height(6.dp))
        Text(CHECK_IN_CLOSED_NOTE, style = type.meta, color = Paper.mutedInk)
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String, accent: com.khetantechnologies.urja.ui.theme.EraAccent) {
    val type = LocalPaperType.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(20.dp).background(accent.ink))
        Spacer(Modifier.width(Space.xs))
        Column {
            Text(title.uppercase(), style = type.h2, color = Paper.ink)
            Text(subtitle, style = type.meta, color = Paper.mutedInk)
        }
    }
    Spacer(Modifier.height(Space.sm))
}

@Composable
private fun HeritageSportCard(sport: HeritageSport, accent: com.khetantechnologies.urja.ui.theme.EraAccent, traditional: Boolean, onClick: () -> Unit = {}) {
    val type = LocalPaperType.current
    val shape = RoundedCornerShape(Radius.plate)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Paper.card)
            .border(if (traditional) 1.5.dp else 1.dp, if (traditional) accent.ink else Paper.goldInk, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Space.md),
    ) {
        if (traditional) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(accent.ink.copy(alpha = 0.6f)))
            Spacer(Modifier.height(Space.xs))
        }
        Text(sport.name, style = type.title, color = Paper.ink)
        Text(sport.traditionalTitle, style = type.meta, color = accent.ink)
        Spacer(Modifier.height(2.dp))
        Text("${sport.originRegion} • ${sport.period}", style = type.meta, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.xs))
        Text(sport.summary, style = type.bodyText, color = Paper.ink)
        Spacer(Modifier.height(Space.xs))
        Text("How it's played: ${sport.howItIsPlayed}", style = type.meta, color = Paper.mutedInk)
    }
}

@Composable
private fun LegendCard(legend: LegendProfile, accent: com.khetantechnologies.urja.ui.theme.EraAccent, traditional: Boolean, onClick: () -> Unit = {}) {
    val type = LocalPaperType.current
    val shape = RoundedCornerShape(Radius.plate)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Paper.card)
            .border(1.dp, if (traditional) accent.ink else Paper.goldInk, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Space.md),
    ) {
        SpreadRow {
            Text(legend.name, style = type.title, color = Paper.ink)
            Text(legend.eraYears, style = type.monoCode, color = accent.ink)
        }
        Text(legend.sport, style = type.meta, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.xs))
        Text(legend.headline, style = type.bodyText, color = Paper.ink)
        if (legend.quote.isNotBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text("\"${legend.quote}\"", style = type.meta, color = Paper.mutedInk)
        }
    }
}

@Composable
private fun MilestoneCard(m: com.khetantechnologies.urja.model.TransformationMilestone, accent: com.khetantechnologies.urja.ui.theme.EraAccent) {
    val type = LocalPaperType.current
    val shape = RoundedCornerShape(Radius.plate)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Paper.card)
            .border(1.dp, Paper.goldInk, shape)
            .padding(Space.md),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Text(m.year, style = type.monoValue, color = accent.ink)
        Column(Modifier.weight(1f)) {
            Text(m.title, style = type.title, color = Paper.ink)
            Text(m.detail, style = type.meta, color = Paper.mutedInk)
        }
    }
}

@Composable
private fun VenueRow(v: com.khetantechnologies.urja.model.VenueInfo, accent: com.khetantechnologies.urja.ui.theme.EraAccent, onClick: () -> Unit = {}) {
    val type = LocalPaperType.current
    // Name and zone share a line while they fit; at large text the zone drops below.
    SpreadRow(
        Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(Radius.control))
            .background(Paper.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Space.sm),
    ) {
        Text(v.name, style = type.title, color = Paper.ink)
        Text(v.campusZone, style = type.meta, color = Paper.mutedInk)
    }
}

@Composable
private fun ChampionCard(c: com.khetantechnologies.urja.model.FutureChampion, accent: com.khetantechnologies.urja.ui.theme.EraAccent) {
    val type = LocalPaperType.current
    val shape = RoundedCornerShape(Radius.plate)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Paper.card)
            .border(1.dp, Paper.goldInk, shape)
            .padding(Space.md),
    ) {
        SpreadRow {
            Text(c.name, style = type.title, color = Paper.ink)
            Pill(c.badge, accent.fill, accent.onFill)
        }
        Text(c.discipline, style = type.meta, color = Paper.mutedInk)
        Spacer(Modifier.height(2.dp))
        Text(c.achievement, style = type.bodyText, color = Paper.ink)
    }
}

