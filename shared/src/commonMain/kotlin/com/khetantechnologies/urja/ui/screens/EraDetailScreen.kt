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
import com.khetantechnologies.urja.state.UrjaAppStore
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
import com.khetantechnologies.urja.ui.theme.eraTitle

/**
 * Full-screen detail for one of the four eras: heritage sports, legends, milestones and future
 * champions, styled so the four chapters read traditional -> modern.
 */
@Composable
fun EraDetailScreen(
    era: UrjaEra,
    store: UrjaAppStore,
    onBack: () -> Unit,
    onEnterEra: () -> Unit,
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
            .background(Paper.page)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin)
            .navigationBarsPadding(),
    ) {
        Spacer(Modifier.height(Space.sm))

        // Top bar with back affordance.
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
            Pill(eraBadge(era), accent.fill, accent.onFill)
            Spacer(Modifier.weight(1f))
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
            UrjaEra.UDAAN -> UdaanContent(store, accent, onVenueOpen)
            UrjaEra.VIJAY -> VijayContent(store, accent, onPredictOpen, onVenueCheckInOpen)
        }

        Spacer(Modifier.height(Space.lg))

        // CTA.
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.control))
                .background(if (traditional) accent.ink else Paper.ink)
                .clickable(onClick = onEnterEra)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Enter ${eraTitle(era)} era",
                style = type.button,
                color = Paper.page,
            )
        }
        Spacer(Modifier.height(Space.xl))
    }
}

@Composable
private fun AadiContent(store: UrjaAppStore, accent: com.khetantechnologies.urja.ui.theme.EraAccent, traditional: Boolean, onSportOpen: (String) -> Unit = {}, onLegendOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    SectionHeader("Heritage sports", "Where it all began", accent)
    store.aadiSports.forEach { sport ->
        HeritageSportCard(sport, accent, traditional, onClick = { onSportOpen(sport.id) })
        Spacer(Modifier.height(Space.sm))
    }
    if (store.aadiSports.isEmpty()) {
        EmptyNote("Heritage sports loading…")
    }
    Spacer(Modifier.height(Space.md))
    SectionHeader("Legends of the origin", "Voices from the past", accent)
    store.legends.filter { it.eraYears.contains("19") || it.sport.contains("Traditional", ignoreCase = true) }
        .take(3)
        .forEach { legend -> LegendCard(legend, accent, traditional, onClick = { onLegendOpen(legend.id) }) }
}

@Composable
private fun VirasatContent(store: UrjaAppStore, accent: com.khetantechnologies.urja.ui.theme.EraAccent, traditional: Boolean, onSportOpen: (String) -> Unit = {}, onLegendOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    SectionHeader("Heritage sports", "Traditions passed down", accent)
    store.virasatSports.forEach { sport ->
        HeritageSportCard(sport, accent, traditional, onClick = { onSportOpen(sport.id) })
        Spacer(Modifier.height(Space.sm))
    }
    if (store.virasatSports.isEmpty()) {
        EmptyNote("Heritage sports loading…")
    }
    Spacer(Modifier.height(Space.md))
    SectionHeader("Legends of the legacy", "The golden era", accent)
    store.legends.take(4).forEach { legend -> LegendCard(legend, accent, traditional, onClick = { onLegendOpen(legend.id) }) }
}

@Composable
private fun UdaanContent(store: UrjaAppStore, accent: com.khetantechnologies.urja.ui.theme.EraAccent, onVenueOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    SectionHeader("Transformation", "From fields to world arenas", accent)
    store.udaanMilestones.forEach { m ->
        MilestoneCard(m, accent)
        Spacer(Modifier.height(Space.sm))
    }
    if (store.udaanMilestones.isEmpty()) {
        EmptyNote("Milestones loading…")
    }
    Spacer(Modifier.height(Space.md))
    SectionHeader("Venues", "Where it happens", accent)
    store.venues.take(4).forEach { v ->
        VenueRow(v, accent, onClick = { onVenueOpen(v.id) })
        Spacer(Modifier.height(Space.xs))
    }
}

@Composable
private fun VijayContent(store: UrjaAppStore, accent: com.khetantechnologies.urja.ui.theme.EraAccent, onPredictOpen: (String) -> Unit = {}, onVenueCheckInOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    SectionHeader("Future champions", "Next-gen athletes", accent)
    store.futureChampions.forEach { c ->
        ChampionCard(c, accent)
        Spacer(Modifier.height(Space.sm))
    }
    if (store.futureChampions.isEmpty()) {
        EmptyNote("Champions loading…")
    }
    Spacer(Modifier.height(Space.md))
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
            onClick = { onPredictOpen(store.matches.firstOrNull { it.status == com.khetantechnologies.urja.model.MatchStatus.UPCOMING }?.id ?: "m_bball_up") },
            modifier = Modifier.weight(1f),
            dark = true,
        )
        PrimaryButton(
            text = "Check-In",
            onClick = { onVenueCheckInOpen(store.matches.firstOrNull { it.status == com.khetantechnologies.urja.model.MatchStatus.UPCOMING }?.id ?: "m_cric_live") },
            modifier = Modifier.weight(1f),
            dark = true,
        )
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
            .clickable(onClick = onClick)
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
        Text("How it's played: ${sport.howItIsPlayed}", style = type.meta, color = Paper.mutedInk, maxLines = 3)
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
            .clickable(onClick = onClick)
            .padding(Space.md),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(legend.name, style = type.title, color = Paper.ink)
            Spacer(Modifier.weight(1f))
            Text(legend.eraYears, style = type.monoCode, color = accent.ink)
        }
        Text(legend.sport, style = type.meta, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.xs))
        Text(legend.headline, style = type.bodyText, color = Paper.ink)
        Spacer(Modifier.height(Space.xs))
        Text("\"${legend.quote}\"", style = type.meta, color = Paper.mutedInk)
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
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.control))
            .background(Paper.card)
            .clickable(onClick = onClick)
            .padding(Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(v.name, style = type.title, color = Paper.ink, modifier = Modifier.weight(1f))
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(c.name, style = type.title, color = Paper.ink)
            Spacer(Modifier.weight(1f))
            Pill(c.badge, accent.fill, accent.onFill)
        }
        Text(c.discipline, style = type.meta, color = Paper.mutedInk)
        Spacer(Modifier.height(2.dp))
        Text(c.achievement, style = type.bodyText, color = Paper.ink)
    }
}

@Composable
private fun EmptyNote(text: String) {
    val type = LocalPaperType.current
    Text(text, style = type.meta, color = Paper.mutedInk)
}
