package com.khetantechnologies.urja.ui.screens

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.khetantechnologies.urja.util.SpokenScore
import com.khetantechnologies.urja.ui.components.MatchesLoadState
import com.khetantechnologies.urja.ui.components.LiveFeedEffect
import com.khetantechnologies.urja.ui.components.LiveFeedOfflineNote
import com.khetantechnologies.urja.ui.components.MatchesPullToRefresh

import com.khetantechnologies.urja.ui.components.SpreadRow
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.Image
import com.khetantechnologies.urja.ui.theme.forText
import androidx.compose.foundation.background

import androidx.compose.foundation.border

import androidx.compose.foundation.clickable

import androidx.compose.foundation.layout.Arrangement

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.PaddingValues

import androidx.compose.foundation.layout.Row

import androidx.compose.foundation.layout.Spacer

import androidx.compose.foundation.layout.fillMaxHeight

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.lazy.LazyRow

import androidx.compose.foundation.lazy.items

import androidx.compose.foundation.horizontalScroll

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.verticalScroll

import androidx.compose.material3.Icon

import androidx.compose.material3.Text

import androidx.compose.runtime.Composable

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.runtime.getValue

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.remember

import androidx.compose.runtime.setValue

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.draw.clip

import androidx.compose.ui.graphics.Brush

import androidx.compose.ui.layout.ContentScale

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.unit.dp

import androidx.compose.ui.unit.sp

import com.khetantechnologies.urja.model.FestModal

import com.khetantechnologies.urja.model.FestTab

import com.khetantechnologies.urja.model.MatchStatus

import com.khetantechnologies.urja.model.UrjaEra

import com.khetantechnologies.urja.state.UrjaAppStore

import com.khetantechnologies.urja.util.currentTimeMillis

import com.khetantechnologies.urja.ui.components.EraBadge

import com.khetantechnologies.urja.ui.components.LivePill

import com.khetantechnologies.urja.ui.components.PageMargin

import com.khetantechnologies.urja.ui.components.ButtonPair
import com.khetantechnologies.urja.ui.components.PickOption

import com.khetantechnologies.urja.ui.components.Pill

import com.khetantechnologies.urja.ui.components.PrimaryButton

import com.khetantechnologies.urja.ui.components.Scoreboard

import com.khetantechnologies.urja.ui.components.SectionGap

import com.khetantechnologies.urja.ui.components.SectionTitle

import com.khetantechnologies.urja.ui.components.cornerBrackets

import com.khetantechnologies.urja.ui.content.FestShowcase

import com.khetantechnologies.urja.ui.content.crowdSplit

import com.khetantechnologies.urja.ui.content.eraMatchCount

import com.khetantechnologies.urja.ui.theme.LocalEra

import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.LocalReducedMotion

import com.khetantechnologies.urja.ui.theme.Paper

import com.khetantechnologies.urja.ui.theme.Radius

import com.khetantechnologies.urja.ui.theme.Space

import com.khetantechnologies.urja.ui.theme.EraStyle

import com.khetantechnologies.urja.ui.theme.accentFor

import com.khetantechnologies.urja.ui.theme.eraBadge

import com.khetantechnologies.urja.ui.theme.eraStyle

import com.khetantechnologies.urja.ui.theme.eraSummary

import com.khetantechnologies.urja.ui.theme.eraTitle

import org.jetbrains.compose.resources.painterResource

import urjaapp.shared.generated.resources.Res

import urjaapp.shared.generated.resources.hero_court

import urjaapp.shared.generated.resources.hero_torch
import urjaapp.shared.generated.resources.urja_logo_2027


/**

 * `1. Home — Arena Hub`: one matchday plate, the four-chapter rail, live scoreboards, key

 * moments and the locked prediction.

 *

 * The 2×2 era grid is gone: four chapters read better as a numbered rail, and it frees the

 * vertical space the grid took.

 */

@Composable

fun HomeScreen(

    store: UrjaAppStore,

    onTab: (FestTab) -> Unit,

    onModal: (FestModal) -> Unit,

        onEraOpen: (UrjaEra) -> Unit = { store.selectEra(it) },
    onMatchOpen: (String) -> Unit = {},
) {

    val type = LocalPaperType.current

    val activeEra = LocalEra.current

    val liveMatches = store.matches.filter { it.status == MatchStatus.LIVE }

    val predictionMatch = store.nextPredictableMatch

    val hero = eraHero(activeEra)

    val accent = accentFor(activeEra)

    LiveFeedEffect(store)

    MatchesPullToRefresh(store) {
    Column(

        Modifier

            .fillMaxSize()

            .verticalScroll(rememberScrollState())

            .padding(horizontal = PageMargin),

    ) {

        Spacer(Modifier.height(Space.md))



        // Fest hero — sets the once-a-year sports-fest mood at the top of the hub.

        FestHeroBanner(accent = accent)

        Spacer(Modifier.height(Space.sm))

        FestCountdown(accent = accent)

        Spacer(Modifier.height(Space.sm))

        // With no fixtures (loading, failed, none published) there is nothing to scroll (#93).

        if (store.matches.isNotEmpty()) LiveTicker(matches = store.matches, accent = accent)

        // Fixtures still loading, or failed with Retry (#93). An empty list just hides the match cards.

        MatchesLoadState(store, emptyText = null)

        Spacer(Modifier.height(Space.md))



        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {

            Text("Arena Hub", style = type.h1, color = Paper.ink)

            Spacer(Modifier.weight(1f))

            Text(FestShowcase.edition, style = type.eyebrow, color = Paper.goldInk)

        }

        Spacer(Modifier.height(Space.xs))



        MatchdayCard(

            hero = hero,

            onPrimary = {

                if (hero.live) onTab(FestTab.LIVE) else onModal(FestModal.TICKET_STUB)

            },

        )



        Spacer(Modifier.height(SectionGap))

        SectionTitle("Evolution of Sports", hint = "4 Eras of India", index = "01")

        Spacer(Modifier.height(Space.sm))

        LazyRow(

            horizontalArrangement = Arrangement.spacedBy(Space.xs),

            contentPadding = PaddingValues(end = PageMargin),

        ) {

            items(UrjaEra.entries) { era ->

                ChapterRailItem(

                    era = era,

                    active = era == activeEra,

                    matchCount = eraMatchCount(store.matches, era, FestShowcase::eraForDay),

                    onClick = { store.selectEra(era); onEraOpen(era) },

                )

            }

        }

        Spacer(Modifier.height(Space.xs))

        ChapterProgress(active = activeEra)



        Spacer(Modifier.height(SectionGap))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

            Box(Modifier.size(8.dp).clip(CircleShape).background(Paper.live))

            Spacer(Modifier.width(Space.xs))

            Text("Live Now", style = type.h2, color = Paper.ink, modifier = Modifier.semantics { heading() })

            Spacer(Modifier.weight(1f))

            Row(

                modifier = Modifier.minimumInteractiveComponentSize().clickable(role = Role.Button) { onTab(FestTab.LIVE) },

                verticalAlignment = Alignment.CenterVertically,

            ) {

                // The arrow glyph would be read aloud; name the action instead.

                Text(
                    "All ${liveMatches.size} Live →",
                    style = type.button,
                    color = Paper.goldInk,
                    modifier = Modifier.semantics { contentDescription = "All ${liveMatches.size} live matches" },
                )

            }

        }

        Spacer(Modifier.height(Space.sm))

        LiveFeedOfflineNote(store)

        LazyRow(

            horizontalArrangement = Arrangement.spacedBy(Space.sm),

            contentPadding = PaddingValues(end = PageMargin),

        ) {

            items(liveMatches) { match ->

                Box(Modifier.width(248.dp)) {

                                            Scoreboard(
                        padding = Space.sm,
                        onClick = { onMatchOpen(match.id) },
                    ) {

                        SpreadRow {
                            LivePill("LIVE • ${match.sport.uppercase()}")

                            Text(

                                match.clockOrDetail.take(9).uppercase(),

                                style = type.monoCode,

                                color = Paper.muted,

                            )

                        }

                        Spacer(Modifier.height(Space.xs))

                        TickerTeam(match.teamA, match.scoreA, leading = true)

                        Spacer(Modifier.height(6.dp))

                        TickerTeam(match.teamB, match.scoreB, leading = false)

                    }

                }

            }

        }



        Spacer(Modifier.height(SectionGap))

        SectionTitle("Key Moments", index = "02")

        Spacer(Modifier.height(Space.xs))

        LazyRow(

            horizontalArrangement = Arrangement.spacedBy(Space.sm),

            contentPadding = PaddingValues(end = PageMargin),

        ) {

            items(FestShowcase.keyMoments) { moment ->

                Column(

                    horizontalAlignment = Alignment.CenterHorizontally,

                    modifier = Modifier.width(64.dp),

                ) {

                    Box(

                        modifier = Modifier

                            .size(60.dp)

                            .clip(RoundedCornerShape(Radius.plate))

                            .background(Paper.card)

                            .border(1.dp, Paper.goldInk, RoundedCornerShape(Radius.plate)),

                        contentAlignment = Alignment.Center,

                    ) {

                        Icon(

                            moment.icon,

                            contentDescription = null,

                            modifier = Modifier.size(22.dp),

                            tint = Paper.goldInk,

                        )

                    }

                    Spacer(Modifier.height(6.dp))

                    Text(

                        moment.label,

                        style = type.eyebrow,

                        color = Paper.ink,

                        textAlign = TextAlign.Center,

                        maxLines = 2,

                        overflow = TextOverflow.Ellipsis,

                    )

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

        Spacer(Modifier.height(Space.lg))

    }
    }

}



/** Era-scoped hero so the hub visibly shifts when you enter a chapter. */

private fun eraHero(era: UrjaEra): FestShowcase.HeroCard = when (era) {

    UrjaEra.AADI -> FestShowcase.HeroCard(

        era = UrjaEra.AADI,

        title = "Opening Ceremony:\nThe Torch of Aadi",

        venue = "Main Athletics Track",

        kickoff = "Feb 18, 06:00 PM",

        primary = "Claim Free Ticket",

        trailing = "+150 🪙 Check-In",

        live = false,

    )

    UrjaEra.VIRASAT -> FestShowcase.HeroCard(

        era = UrjaEra.VIRASAT,

        title = "Kabaddi Nationals:\nLegacy on the Mat",

        venue = "Main Cricket Oval",

        kickoff = "Feb 19, 05:00 PM",

        primary = "Claim Free Ticket",

        trailing = "+200 🪙 Check-In",

        live = false,

    )

    UrjaEra.UDAAN -> FestShowcase.HeroCard(

        era = UrjaEra.UDAAN,

        title = "Live Tonight:\nUDAAN Kickoff",

        venue = "Indoor Complex",

        kickoff = "Feb 20, 07:00 PM",

        primary = "Watch Live",

        trailing = "+100 🪙 Check-In",

        live = true,

    )

    UrjaEra.VIJAY -> FestShowcase.HeroCard(

        era = UrjaEra.VIJAY,

        title = "Finals:\nVijay Showdown",

        venue = "Main Stadium",

        kickoff = "Feb 22, 06:30 PM",

        primary = "Predict & Win",

        trailing = "+300 🪙 Check-In",

        live = false,

    )

}



/** Bold fest banner: sets the once-a-year sports-fest mood. */

@Composable

private fun FestHeroBanner(accent: com.khetantechnologies.urja.ui.theme.EraAccent) {

    val type = LocalPaperType.current

    val shape = RoundedCornerShape(Radius.plate)

    Box(

        Modifier

            .fillMaxWidth()

            .clip(shape)

            .background(Brush.verticalGradient(listOf(Paper.dark, Paper.ink)))

            .border(1.dp, Paper.scoreboardRule, shape)

            .padding(Space.card),

    ) {

        Column {

            Image(painterResource(Res.drawable.urja_logo_2027), contentDescription = "URJA'27")

//            Text("URJA'27", style = type.display.copy(fontSize = 34.sp, letterSpacing = 2.sp), color = Paper.page)

            Text("THE EVOLUTION OF INDIAN SPORTS", style = type.eyebrow, color = Paper.page, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)

            Spacer(Modifier.height(Space.xs))

            Text("FEB 18 – 22  •  11TH EDITION  •  TIET PATIALA", style = type.monoCode, color = Paper.muted)

            Spacer(Modifier.height(Space.sm))

//            Text("~ Ignite the Spirit ~", style = type.bodyText, color = accent.fill)

        }

    }

}



/** Live countdown to the once-a-year fest. */

@Composable

private fun FestCountdown(accent: com.khetantechnologies.urja.ui.theme.EraAccent) {

    val type = LocalPaperType.current

    // Fest window: Feb 18 (18:00 IST) -> Feb 22 (23:59 IST), 2027. Rolls to the next

    // edition once the current one wraps, so the countdown is always meaningful.

    val baseStart = 1802953800000L

    val baseEnd = 1803320999000L

    val yearMs = 365L * 24 * 60 * 60 * 1000 + 6 * 60 * 60 * 1000 // ~365.25 days

    var now by remember { mutableStateOf(currentTimeMillis()) }

    val festStart = if (now > baseEnd) baseStart + yearMs else baseStart

    val festEnd = if (now > baseEnd) baseEnd + yearMs else baseEnd

    LaunchedEffect(Unit) {

        while (true) {

            now = currentTimeMillis()

            kotlinx.coroutines.delay(1000)

        }

    }

    val shape = RoundedCornerShape(Radius.control)

    val remaining = when {

        now < festStart -> festStart - now

        now <= festEnd -> 0L // live

        else -> -1L // ended

    }

    val live = now in festStart..festEnd

    val ended = now > festEnd

    Box(

        Modifier

            .fillMaxWidth()

            .clip(shape)

            .background(if (live) Paper.liveTint else Paper.card)

            .border(1.dp, if (live) Paper.live else Paper.goldInk, shape)

            .padding(horizontal = Space.sm, vertical = Space.xs),

    ) {

        SpreadRow {
            if (live) {

                Box(Modifier.size(8.dp).clip(RoundedCornerShape(9999.dp)).background(Paper.live))

                Spacer(Modifier.width(Space.xs))

                Text("FEST IS LIVE", style = type.monoCode, color = Paper.live)

            } else if (ended) {

                Text("FEST WRAPPED — SEE YOU NEXT YEAR", style = type.monoCode, color = Paper.mutedInk)

            } else {

                val days = remaining / (1000L * 60 * 60 * 24)

                val hours = (remaining / (1000L * 60 * 60)) % 24

                val mins = (remaining / (1000L * 60)) % 60

                val secs = (remaining / 1000L) % 60

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                Text("FEST STARTS IN", style = type.eyebrow, color = Paper.mutedInk)

                val label = days.toString().padStart(2, '0') + "D " +

                    hours.toString().padStart(2, '0') + "H " +

                    mins.toString().padStart(2, '0') + "M " +

                    secs.toString().padStart(2, '0') + "S"

                Text(
                    label,
                    style = type.monoValue,
                    color = accent.ink,
                )
                }
            }
            Text("FEB 18–22", style = type.eyebrow, color = Paper.goldInk)

        }

    }

}



/** Scrolling live-score ticker for fest energy. */

@Composable

private fun LiveTicker(matches: List<com.khetantechnologies.urja.model.FestMatch>, accent: com.khetantechnologies.urja.ui.theme.EraAccent) {

    val type = LocalPaperType.current

    val scrollState = rememberScrollState()

    val reducedMotion = LocalReducedMotion.current

    // The strip scrolls itself in a loop; under reduced motion it stays still and can be
    // scrolled by hand.
    LaunchedEffect(matches, reducedMotion) {

        if (reducedMotion) return@LaunchedEffect

        while (true) {

            scrollState.animateScrollTo(scrollState.maxValue, animationSpec = androidx.compose.animation.core.tween(12000))

            scrollState.scrollTo(0)

        }

    }

    val shape = RoundedCornerShape(Radius.control)

    Box(

        Modifier

            .fillMaxWidth()

            .clip(shape)

            .background(Paper.card)

            .border(1.dp, Paper.goldInk, shape)

            .padding(vertical = Space.xs),

    ) {

        Row(

            Modifier.horizontalScroll(scrollState),

            horizontalArrangement = Arrangement.spacedBy(Space.lg),

            verticalAlignment = Alignment.CenterVertically,

        ) {

            Spacer(Modifier.width(Space.sm))

            matches.take(8).forEach { m ->

                Row(verticalAlignment = Alignment.CenterVertically) {

                    if (m.status == com.khetantechnologies.urja.model.MatchStatus.LIVE) {

                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(9999.dp)).background(Paper.live))

                        Spacer(Modifier.width(4.dp))

                    }

                    Text(
                        "${m.teamA} ${m.scoreA}-${m.scoreB} ${m.teamB}",
                        style = type.monoCode,
                        color = Paper.ink,
                        // Each team before its own score: "TIET Patiala 164 for 4, PEC Chandigarh 138 for 6" (#128).
                        modifier = Modifier.semantics { contentDescription = SpokenScore.match(m.teamA, m.scoreA, m.teamB, m.scoreB) },
                    )

                    Spacer(Modifier.width(Space.xs))

                    Text(if (m.status == com.khetantechnologies.urja.model.MatchStatus.LIVE) "LIVE" else m.status.name, style = type.eyebrow, color = if (m.status == com.khetantechnologies.urja.model.MatchStatus.LIVE) Paper.live else Paper.mutedInk)

                }

            }

            Spacer(Modifier.width(Space.sm))

        }

    }

}



/**

 * The one plate that carries the day: era pin, live state, kickoff in tabular mono, and a single

 * primary action. Replaces the horizontal hero rail.

 */

@Composable

private fun MatchdayCard(hero: FestShowcase.HeroCard, onPrimary: () -> Unit) {

    val type = LocalPaperType.current

    val painter = painterResource(if (hero.live) Res.drawable.hero_court else Res.drawable.hero_torch)

    val shape = RoundedCornerShape(Radius.plate)

    Column(

        Modifier

            .fillMaxWidth()

            .clip(shape)

            .background(Paper.dark)

            .border(1.dp, Paper.scoreboardRule, shape),

    ) {

        Box(Modifier.fillMaxWidth().height(196.dp)) {

            Image(painter, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)

            Box(

                Modifier.fillMaxSize().background(

                    Brush.verticalGradient(

                        listOf(Paper.dark.copy(alpha = 0.55f), Paper.dark.copy(alpha = 0f)),

                    ),

                ),

            )

            Box(Modifier.fillMaxSize().cornerBrackets(inset = 10.dp, arm = 8.dp, color = Paper.gold))

            Row(

                modifier = Modifier.fillMaxWidth().padding(Space.sm),

                verticalAlignment = Alignment.CenterVertically,

            ) {

                EraBadge(hero.era)

                Spacer(Modifier.weight(1f))

                if (hero.live) LivePill()

            }

        }

        Column(Modifier.padding(Space.card)) {

            Text("MATCHDAY • ${hero.venue.uppercase()}", style = type.eyebrow, color = Paper.page)

            Spacer(Modifier.height(6.dp))

            Text(hero.title, style = type.h2, color = Paper.page)

            Spacer(Modifier.height(6.dp))

            Text(hero.kickoff.uppercase(), style = type.monoValue.copy(fontSize = 12.sp), color = Paper.muted)

            Spacer(Modifier.height(Space.sm))

            SpreadRow {
                PrimaryButton(hero.primary, onPrimary, dark = true)
                Text(hero.trailing, style = type.monoCode, color = Paper.page)

            }

        }

    }

}



/** One chapter of the journey: ordinal, era name, what it holds. */

@Composable

private fun ChapterRailItem(era: UrjaEra, active: Boolean, matchCount: Int, onClick: () -> Unit) {

    val type = LocalPaperType.current

    val accent = accentFor(era)

    val style = eraStyle(era)

    val modern = style >= EraStyle.Transitional

    // Traditional chapters read as ornate (serif ordinal, accent border, top rule); modern ones

    // as clean (sans ordinal, hairline, flat) — so the rail visibly progresses traditional -> modern.

    val shape = RoundedCornerShape(Radius.plate)

    val borderWidth = when (style) {

        EraStyle.Traditional -> if (active) 2.dp else 1.5.dp

        EraStyle.Heritage -> if (active) 1.5.dp else 1.dp

        else -> if (active) 1.5.dp else 1.dp

    }

    val borderColor = when (style) {

        EraStyle.Traditional, EraStyle.Heritage -> if (active) Paper.ink else accent.ink

        else -> if (active) Paper.ink else Paper.goldInk

    }

    val ordinalStyle = if (modern) type.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold)

    else type.score.copy(fontSize = 20.sp)

    Column(

        Modifier

            // Sized with the text: the card lays out with weights, so it keeps a fixed size.
            .width(152.dp.forText(maxScale = 1.5f))
            .height(124.dp.forText())

            .clip(shape)

            .background(Paper.card)

            .border(borderWidth, borderColor, shape)

            .clickable(role = Role.Button, onClick = onClick)

            .padding(Space.sm),

    ) {

        if (!modern) {

            // Ornamental top rule for the traditional chapters.

            Box(

                Modifier

                    .fillMaxWidth()

                    .height(2.dp)

                    .background(accent.ink.copy(alpha = if (active) 1f else 0.55f)),

            )

            Spacer(Modifier.height(Space.xs))

        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

            Text(

                "0${era.chapterNumber}",

                style = ordinalStyle,

                color = accent.ink,

            )

            Spacer(Modifier.weight(1f))

        }

        Spacer(Modifier.weight(1f))

        Text(eraTitle(era), style = type.title, color = Paper.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)

        Spacer(Modifier.height(2.dp))

        Text(eraSummary(era, matchCount), style = type.meta, color = Paper.mutedInk, maxLines = 2, overflow = TextOverflow.Ellipsis)

    }

}



/** Four segments under the rail: where the reader is in the journey. */

@Composable

private fun ChapterProgress(active: UrjaEra) {

    Row(

        Modifier.fillMaxWidth(),

        horizontalArrangement = Arrangement.spacedBy(4.dp),

    ) {

        UrjaEra.entries.forEach { era ->

            Box(

                Modifier

                    .weight(1f)

                    .height(2.dp)

                    .background(if (era == active) Paper.ink else Paper.border),

            )

        }

    }

}



@Composable

private fun TickerTeam(team: String, score: String, leading: Boolean) {

    val type = LocalPaperType.current

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {

        Text(

            team,

            style = type.rowTitle,

            color = if (leading) Paper.page else Paper.muted,
            // A team name in a score row may truncate; readers still get the full name.
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(Space.xs))

        Text(

            score,

            // Read "164 for 4", not "164 slash 4" (#128); the visible score is unchanged. The
            // spoken text replaces the score's text rather than adding a content description, so
            // the card this sits in still reads its team names and status too.
            modifier = Modifier.clearAndSetSemantics {
                text = AnnotatedString(SpokenScore.of(score))
                liveRegion = LiveRegionMode.Polite
            },

            style = if (leading) type.monoBig.copy(fontSize = 18.sp) else type.monoValue,

            color = if (leading) Paper.page else Paper.muted,

        )

    }

}



@Composable

private fun PredictionCard(store: UrjaAppStore, matchId: String, home: String, away: String) {

    val type = LocalPaperType.current

    val saved = store.predictions[matchId]

    // The pick shown is the one the server (or, for the demo athlete, the device) confirmed, or
    // the one on its way; a refused pick falls back to the last confirmed one (#100).
    val pending = store.pendingPredictions[matchId]

    val pick = pending ?: saved?.pickedWinner

    // The crowd split is sample data: only the demo athlete sees it.

    val split = store.crowdSplit()



    Scoreboard {

        SpreadRow {
            Text("MATCH PREDICTION • SEMIS", style = type.eyebrow, color = Paper.page)

            Text("+100", style = type.monoValue, color = Paper.page)

        }

        Spacer(Modifier.height(Space.sm))

        Text("Predict Winner: $home vs $away", style = type.title, color = Paper.page)

        Spacer(Modifier.height(Space.sm))

        // Stacked at large text so a long team name never splits mid-word (phone test).

        ButtonPair(

            first = { m ->

                PickOption(

                    label = split?.let { "$home (${it.first}%)" } ?: home,

                    selected = pick == home,

                    modifier = m,

                ) {

                    store.savePrediction(matchId, home, emptyMap())

                }

            },

            second = { m ->

                PickOption(

                    label = split?.let { "$away (${it.second}%)" } ?: away,

                    selected = pick == away,

                    modifier = m,

                ) {

                    store.savePrediction(matchId, away, emptyMap())

                }

            },

        )

        if (split != null) {

            Spacer(Modifier.height(Space.sm))

            SplitBar(homeFraction = split.first / 100f)

            Spacer(Modifier.height(6.dp))

            // Each side gets half the row and wraps, so a long name can't push the other off.

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {

                Text("${split.first}% $home", style = type.monoCode, color = Paper.muted, modifier = Modifier.weight(1f))

                Text(

                    "${split.second}% $away",

                    style = type.monoCode,

                    color = Paper.muted,

                    textAlign = TextAlign.End,

                    modifier = Modifier.weight(1f),

                )

            }

        }

        Spacer(Modifier.height(Space.sm))

        Text(

            predictionStatusText(
                pick,
                pending,
                saved?.savedAtLabel,
                store.predictionErrors[matchId],
                store.predictionsLoadFailed,
            ) ?: "Tap a side to lock your prediction before the match starts",

            style = type.meta,

            color = Paper.muted,

        )

    }

}



/** Two-sided crowd split: the pick doesn't need slot ticks, it needs a majority. */

@Composable

private fun SplitBar(homeFraction: Float) {

    val shape = RoundedCornerShape(1.dp)

    Row(

        Modifier

            .fillMaxWidth()

            .height(6.dp)

            .clip(shape),

    ) {

        Box(

            Modifier

                .weight(homeFraction.coerceIn(0.02f, 0.98f))

                .fillMaxHeight()

                .background(Paper.gold),

        )

        Spacer(Modifier.width(2.dp))

        Box(

            Modifier

                .weight((1f - homeFraction).coerceIn(0.02f, 0.98f))

                .fillMaxHeight()

                .background(Paper.darkRaised),

        )

    }

}

