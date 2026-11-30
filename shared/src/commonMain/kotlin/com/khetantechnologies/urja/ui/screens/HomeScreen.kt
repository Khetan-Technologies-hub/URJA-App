package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EraBadge
import com.khetantechnologies.urja.ui.components.LivePill
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.ProgressPill
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.components.cornerBrackets
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.LocalEra
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.accentFor
import com.khetantechnologies.urja.ui.theme.eraSummary
import com.khetantechnologies.urja.ui.theme.eraTitle
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.hero_court
import urjaapp.shared.generated.resources.hero_torch

/**
 * `1. Home — Arena Hub` (390×1328): featured hero rail, the 2×2 evolution grid, live tickers,
 * key moments and the locked prediction card.
 */
@Composable
fun HomeScreen(
    store: UrjaAppStore,
    onTab: (FestTab) -> Unit,
    onModal: (FestModal) -> Unit,
) {
    val type = LocalPaperType.current
    val activeEra = LocalEra.current
    val liveMatches = store.matches.filter { it.status == MatchStatus.LIVE }
    val predictionMatch = store.matches.firstOrNull { it.id == "m_foot_up" }
        ?: store.matches.firstOrNull { it.status == MatchStatus.UPCOMING }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin),
    ) {
        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("Arena Hub", style = type.h1, color = Paper.ink)
            Spacer(Modifier.weight(1f))
            Text(FestShowcase.edition, style = type.label, color = Paper.goldInk)
        }
        Spacer(Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 16.dp),
        ) {
            items(FestShowcase.heroes) { hero ->
                HeroCard(
                    hero = hero,
                    onPrimary = {
                        when {
                            hero.live -> onTab(FestTab.LIVE)
                            else -> onModal(FestModal.TICKET_STUB)
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Evolution of Sports", hint = "4 Eras of India")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EraTile(UrjaEra.AADI, activeEra == UrjaEra.AADI, Modifier.weight(1f)) { store.selectEra(UrjaEra.AADI) }
            EraTile(UrjaEra.VIRASAT, activeEra == UrjaEra.VIRASAT, Modifier.weight(1f)) { store.selectEra(UrjaEra.VIRASAT) }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EraTile(UrjaEra.UDAAN, activeEra == UrjaEra.UDAAN, Modifier.weight(1f)) { store.selectEra(UrjaEra.UDAAN) }
            EraTile(UrjaEra.VIJAY, activeEra == UrjaEra.VIJAY, Modifier.weight(1f)) { store.selectEra(UrjaEra.VIJAY) }
        }

        Spacer(Modifier.height(SectionGap))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Paper.live))
            Spacer(Modifier.width(6.dp))
            Text("Live Now", style = type.h2, color = Paper.ink)
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.clickable { onTab(FestTab.LIVE) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("All ${liveMatches.size} Live →", style = type.button, color = Paper.goldInk)
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 16.dp),
        ) {
            items(liveMatches) { match ->
                Column(
                    Modifier
                        .width(256.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Paper.dark)
                        .border(1.dp, Paper.gold, RoundedCornerShape(12.dp))
                        .clickable { onTab(FestTab.LIVE) }
                        .padding(13.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LivePill("LIVE • ${match.sport.uppercase()}")
                        Spacer(Modifier.weight(1f))
                        Text(match.clockOrDetail.take(9).uppercase(), style = type.monoCode, color = Paper.muted)
                    }
                    Spacer(Modifier.height(8.dp))
                    TickerTeam(match.teamA, match.scoreA, leading = true)
                    Spacer(Modifier.height(8.dp))
                    TickerTeam(match.teamB, match.scoreB, leading = false)
                }
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Key Moments")
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 16.dp)) {
            items(FestShowcase.keyMoments) { moment ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Paper.card)
                            .border(2.dp, Paper.gold, CircleShape)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(Paper.dark),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(moment.icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = Paper.gold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(moment.label, style = type.label, color = Paper.ink, textAlign = TextAlign.Center)
                }
            }
        }

        Spacer(Modifier.height(SectionGap))
        if (predictionMatch != null) {
            PredictionCard(
                store = store,
                matchId = predictionMatch.id,
                home = predictionMatch.teamA,
                away = predictionMatch.teamB,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HeroCard(hero: FestShowcase.HeroCard, onPrimary: () -> Unit) {
    val type = LocalPaperType.current
    val painter = painterResource(if (hero.live) Res.drawable.hero_court else Res.drawable.hero_torch)
    Column(
        Modifier
            .width(332.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Paper.dark)
            .border(1.dp, Paper.gold, RoundedCornerShape(16.dp)),
    ) {
        Box(Modifier.fillMaxWidth().height(176.dp)) {
            Image(painter, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Paper.dark.copy(alpha = 0.60f), Paper.dark.copy(alpha = 0f)),
                    ),
                ),
            )
            Box(Modifier.fillMaxSize().cornerBrackets(inset = 10.dp, arm = 8.dp, color = Paper.gold))
            Box(Modifier.padding(12.dp)) { EraBadge(hero.era) }
        }
        Column(Modifier.padding(16.dp)) {
            Text(
                hero.title,
                style = type.h2.copy(lineHeight = 24.sp),
                color = Paper.page,
            )
            Spacer(Modifier.height(4.dp))
            Text(hero.meta, style = type.meta, color = Paper.muted)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Paper.gold)
                        .clickable(onClick = onPrimary)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hero.live) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Paper.live))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(hero.primary, style = type.button, color = Paper.ink)
                }
                Spacer(Modifier.weight(1f))
                Text(hero.trailing, style = type.monoCode, color = Paper.gold)
            }
        }
    }
}

@Composable
private fun TickerTeam(team: String, score: String, leading: Boolean) {
    val type = LocalPaperType.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(team, style = type.rowTitle, color = if (leading) Paper.page else Paper.muted)
        Spacer(Modifier.weight(1f))
        Text(score, style = type.monoValue, color = if (leading) Paper.gold else Paper.muted)
    }
}

@Composable
private fun EraTile(era: UrjaEra, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val type = LocalPaperType.current
    val accent = accentFor(era)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Paper.activeTint else Paper.card)
            .border(if (active) 2.dp else 1.dp, Paper.gold, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(if (active) 12.dp else 13.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            EraBadge(era, label = if (active) "ERA ${era.chapterNumber} • NOW" else "ERA ${era.chapterNumber}")
            Spacer(Modifier.weight(1f))
            Icon(eraIcon(era), contentDescription = null, modifier = Modifier.size(16.dp), tint = accent.fill)
        }
        Spacer(Modifier.height(4.dp))
        Text(eraTitle(era), style = type.h2, color = Paper.ink)
        Spacer(Modifier.height(4.dp))
        Text(
            eraSummary(era),
            style = type.meta,
            color = if (active) Paper.bodyDeep else Paper.body,
        )
    }
}

private fun eraIcon(era: UrjaEra) = when (era) {
    UrjaEra.AADI -> Icons.Outlined.LocalFireDepartment
    UrjaEra.VIRASAT -> Icons.Outlined.EmojiEvents
    UrjaEra.UDAAN -> Icons.Outlined.NorthEast
    UrjaEra.VIJAY -> Icons.Outlined.Shield
}

@Composable
private fun PredictionCard(store: UrjaAppStore, matchId: String, home: String, away: String) {
    val type = LocalPaperType.current
    val saved = store.predictions[matchId]
    var pick by remember(matchId) { mutableStateOf(saved?.pickedWinner) }
    val homePick = FestShowcase.HOME_PICK_PERCENT
    val awayPick = FestShowcase.AWAY_PICK_PERCENT

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Paper.dark)
            .border(1.dp, Paper.gold, RoundedCornerShape(16.dp))
            .padding(17.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("MATCH PREDICTION • SEMIS", style = type.label, color = Paper.gold)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(9999.dp))
                    .background(Paper.darkRaised)
                    .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
            ) {
                Text("+100 🪙", style = type.monoCode, color = Paper.gold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Predict Winner: $home vs $away",
            style = type.title,
            color = Paper.page,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PickButton(
                label = "$home ($homePick%)",
                selected = pick == home,
                modifier = Modifier.weight(1f),
            ) {
                pick = home
                store.savePrediction(matchId, home, emptyMap())
            }
            PickButton(
                label = "${away.substringBefore(" ")} ($awayPick%)",
                selected = pick == away,
                modifier = Modifier.weight(1f),
            ) {
                pick = away
                store.savePrediction(matchId, away, emptyMap())
            }
        }
        Spacer(Modifier.height(12.dp))
        ProgressPill(fraction = homePick / 100f)
        Spacer(Modifier.height(12.dp))
        Text(
            if (pick == null) "Tap a side to lock your prediction before the match starts"
            else "Locked: $pick • ${saved?.savedAtLabel ?: "Saved"}",
            style = type.meta,
            color = Paper.muted,
        )
    }
}

@Composable
private fun PickButton(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val type = LocalPaperType.current
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(if (selected) Paper.gold else Paper.darkRaised)
            .border(1.dp, if (selected) Paper.gold else Paper.border, RoundedCornerShape(9999.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = type.button, color = if (selected) Paper.ink else Paper.page)
    }
}
