package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.PastEdition
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EmptyStateCard
import com.khetantechnologies.urja.ui.components.EraCard
import com.khetantechnologies.urja.ui.components.EraHeroBanner
import com.khetantechnologies.urja.ui.components.EraJourneyRail
import com.khetantechnologies.urja.ui.components.FestQuickJumpBar
import com.khetantechnologies.urja.ui.components.KineticEraMarquee
import com.khetantechnologies.urja.ui.components.NextEraJourneyCard
import com.khetantechnologies.urja.ui.components.PillTag
import com.khetantechnologies.urja.ui.components.SectionHeader
import com.khetantechnologies.urja.ui.components.UrjaIcons
import com.khetantechnologies.urja.ui.theme.LocalEraTokens

/**
 * Chapter II: VIRASAT — The Legacy
 * Traditional Sports (E2.1), Legends Wall with 8 legends (E2.2), and URJA Past Editions (E2.3).
 */
@Composable
fun VirasatTabScreen(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val traditionalSports = remember { store.catalogRepo.getVirasatTraditionalSports() }
    val legends = remember { store.catalogRepo.getLegends() }
    val editions = remember { store.catalogRepo.getPastEditions() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            FestQuickJumpBar(store = store)
        }

        item {
            EraJourneyRail(activeEra = store.activeEra, onSelectEra = store::selectEra)
        }

        item {
            EraHeroBanner(
                era = UrjaEra.VIRASAT,
                pointsBalance = store.pointsBalance,
                isGuest = !store.isSignedIn,
                onPointsClick = { store.jumpToPoints() },
                onProfileClick = { store.navigate(UrjaRoute.Profile) },
            )
        }

        item {
            KineticEraMarquee(era = UrjaEra.VIRASAT)
        }

        // Section 1: Traditional Sports (Kabaddi, Kho-Kho, Mallakhamb, Kushti, Hockey Golden Era)
        item {
            SectionHeader(
                title = "Traditional Sports Heritage",
                subtitle = "Tap any sport for full history, how it's played, URJA rules & fixtures",
            )
        }

        items(traditionalSports, key = { it.id }) { sport ->
            VirasatSportCard(
                sport = sport,
                onClick = { store.navigate(UrjaRoute.SportDetail(sport.id)) },
            )
        }

        // Section 2: Legends Wall (8 Legends — E2.2)
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Legends Wall (${legends.size})",
                subtitle = "Scroll and tap any legend for their full story & career stats",
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 6.dp),
            ) {
                items(legends, key = { it.id }) { legend ->
                    LegendWallCard(
                        legend = legend,
                        onClick = { store.navigate(UrjaRoute.LegendDetail(legend.id)) },
                    )
                }
            }
        }

        // Section 3: URJA Past Editions (E2.3)
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "URJA Past Editions",
                subtitle = "Champions, taglines & unforgettable campus highlights (sample archive)",
            )
        }

        if (editions.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Past Editions Archive Coming Soon",
                    message = "Historical URJA champions and galleries will appear here once verified by the fest committee.",
                )
            }
        } else {
            items(editions, key = { it.year }) { edition ->
                PastEditionCard(edition = edition)
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            NextEraJourneyCard(
                nextEra = UrjaEra.UDAAN,
                description = "Switch to Stadium Broadcast Mode — Schedule, Live Scores, Venues & Live Streams",
                onClick = { store.selectEra(UrjaEra.UDAAN) },
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun VirasatSportCard(
    sport: HeritageSport,
    onClick: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    EraCard(onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        color = tokens.eraAnchorColor.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.55f)),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = UrjaIcons.sportPictogram(sport.name),
                            contentDescription = sport.name,
                            tint = tokens.primary,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Column {
                        Text(
                            text = sport.originRegion.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.primary,
                        )
                        Text(
                            text = sport.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.onBackground,
                        )
                    }
                }
                PillTag(text = "DETAILS →", color = tokens.primary)
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = sport.traditionalTitle,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.secondary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = sport.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.onSurfaceMuted,
            )
        }
    }
}

@Composable
private fun LegendWallCard(
    legend: LegendProfile,
    onClick: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    Surface(
        modifier = Modifier
            .width(268.dp)
            .clickable { onClick() },
        color = tokens.surface,
        shape = RoundedCornerShape(tokens.cardRadius),
        border = BorderStroke(1.2.dp, tokens.primary.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(tokens.surfaceElevated, tokens.surface)))
                .padding(15.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(tokens.primary, tokens.secondary))),
                    contentAlignment = Alignment.Center,
                ) {
                    val initials = legend.name
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .map { it.first().uppercaseChar() }
                        .joinToString("")
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = tokens.onPrimary,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = legend.eraYears.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary,
                    )
                    Text(
                        text = legend.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.onBackground,
                    )
                    Text(
                        text = "${legend.sport}  •  ${legend.headline}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = tokens.onSurfaceMuted,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                color = tokens.primary.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = legend.keyStats.firstOrNull().orEmpty(),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = tokens.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "\"${legend.quote}\"",
                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                color = tokens.onBackground.copy(alpha = 0.9f),
                maxLines = 2,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Read full profile →",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.secondary,
            )
        }
    }
}

@Composable
private fun PastEditionCard(edition: PastEdition) {
    val tokens = LocalEraTokens.current
    EraCard(highlightBorder = edition.year == 2026) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = tokens.primary,
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "URJA",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = tokens.onPrimary,
                    )
                    Text(
                        text = "${edition.year}",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.onPrimary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = edition.tagline,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.onBackground,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Champions: ${edition.championCollege}  (Runners-up: ${edition.runnerUpCollege})",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.primary,
                )
                Text(
                    text = "${edition.collegesCount} Colleges  •  ${formatPoints(edition.athletesCount)} Athletes",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.onSurfaceMuted,
                )
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = tokens.border.copy(alpha = 0.45f))
                Spacer(Modifier.height(6.dp))
                edition.highlights.forEach { hl ->
                    Text(
                        text = "•  $hl",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                        color = tokens.onBackground.copy(alpha = 0.9f),
                        modifier = Modifier.padding(vertical = 1.dp),
                    )
                }
            }
        }
    }
}
