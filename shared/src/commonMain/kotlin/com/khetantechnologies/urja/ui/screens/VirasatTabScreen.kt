package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.urja_logo_2025
import urjaapp.shared.generated.resources.urja_logo_2026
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
import com.khetantechnologies.urja.ui.components.FlippableLegendCard
import com.khetantechnologies.urja.ui.components.KineticEraMarquee
import com.khetantechnologies.urja.ui.components.NextEraJourneyCard
import com.khetantechnologies.urja.ui.components.PillTag
import com.khetantechnologies.urja.ui.components.SectionHeader
import com.khetantechnologies.urja.ui.components.UrjaIcons
import com.khetantechnologies.urja.ui.components.VirasatQuizChallengeCard
import com.khetantechnologies.urja.ui.theme.LocalEraTokens
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.adaptiveGridItems

/**
 * Chapter II: VIRASAT — The Legacy
 * Traditional Sports (E2.1), Legends Wall with 8 legends (E2.2), and URJA Past Editions (E2.3).
 */
@Composable
fun VirasatTabScreen(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val layout = LocalUrjaLayoutInfo.current
    val traditionalSports = remember { store.catalogRepo.getVirasatTraditionalSports() }
    val legends = remember { store.catalogRepo.getLegends() }
    val editions = remember { store.catalogRepo.getPastEditions() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 12.dp),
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

        adaptiveGridItems(
            items = traditionalSports,
            columns = layout.twoColOnTablet,
            keyPrefix = "virasat_sports",
        ) { sport ->
            VirasatSportCard(
                sport = sport,
                onClick = { store.navigate(UrjaRoute.SportDetail(sport.id)) },
            )
        }

        // Section 2: Legends Wall (8 Legends — 3D Flippable Collector Cards!)
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Legends Wall (${legends.size})",
                subtitle = "Tap any card to 3D-flip career honours & open full biography",
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 6.dp),
            ) {
                items(legends, key = { it.id }) { legend ->
                    FlippableLegendCard(
                        legend = legend,
                        onOpenFullProfile = { store.navigate(UrjaRoute.LegendDetail(legend.id)) },
                    )
                }
            }
        }

        // Playable VIRASAT Rapid-Fire Heritage Quiz (+30 pts per question!)
        item {
            VirasatQuizChallengeCard(store = store)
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
            adaptiveGridItems(
                items = editions,
                columns = layout.twoColOnTablet,
                keyPrefix = "virasat_editions",
            ) { edition ->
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
private fun PastEditionCard(edition: PastEdition) {
    val tokens = LocalEraTokens.current
    val archiveLogo = when (edition.year) {
        2026 -> Res.drawable.urja_logo_2026
        2025 -> Res.drawable.urja_logo_2025
        else -> null
    }
    EraCard(highlightBorder = edition.year == 2026) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (archiveLogo != null) {
                Surface(
                    color = if (edition.year == 2026) Color(0xFFF3EAD8) else Color(0xFFF6F2EA),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Image(
                        painter = painterResource(archiveLogo),
                        contentDescription = "Official URJA ${edition.year} Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (edition.year == 2026) 118.dp else 86.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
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
}
