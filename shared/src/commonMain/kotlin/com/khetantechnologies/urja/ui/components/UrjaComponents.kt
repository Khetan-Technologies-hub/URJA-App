package com.khetantechnologies.urja.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.ui.theme.AdaptiveCenteredBox
import com.khetantechnologies.urja.ui.theme.LocalEraTokens
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.tokensForEra
import org.jetbrains.compose.resources.painterResource

/**
 * E0.4 — Shared component library that adapts automatically to the active UrjaTheme(era).
 */

@Composable
fun UrjaCrestEmblem(
    modifier: Modifier = Modifier,
    primaryColor: Color = LocalEraTokens.current.primary,
    secondaryColor: Color = LocalEraTokens.current.secondary,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.44f

        drawCircle(
            brush = Brush.sweepGradient(listOf(primaryColor, secondaryColor, primaryColor)),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = w * 0.048f),
        )
        drawCircle(
            color = primaryColor.copy(alpha = 0.25f),
            radius = r * 0.78f,
            center = Offset(cx, cy),
            style = Stroke(width = w * 0.018f),
        )
        val flame = Path().apply {
            moveTo(cx, cy - r * 0.62f)
            quadraticTo(cx + r * 0.28f, cy - r * 0.20f, cx + r * 0.14f, cy - r * 0.02f)
            lineTo(cx - r * 0.14f, cy - r * 0.02f)
            quadraticTo(cx - r * 0.28f, cy - r * 0.20f, cx, cy - r * 0.62f)
            close()
        }
        drawPath(flame, Brush.verticalGradient(listOf(primaryColor, secondaryColor)))

        val handle = Path().apply {
            moveTo(cx - r * 0.14f, cy + r * 0.05f)
            lineTo(cx + r * 0.14f, cy + r * 0.05f)
            lineTo(cx + r * 0.06f, cy + r * 0.56f)
            lineTo(cx - r * 0.06f, cy + r * 0.56f)
            close()
        }
        drawPath(handle, color = primaryColor)

        drawLine(
            brush = Brush.linearGradient(listOf(secondaryColor, primaryColor)),
            start = Offset(cx - r * 0.48f, cy + r * 0.48f),
            end = Offset(cx + r * 0.48f, cy - r * 0.46f),
            strokeWidth = w * 0.055f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun EraCard(
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val shape = RoundedCornerShape(tokens.cardRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "card_spring",
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interactionSource, indication = null) { onClick() }
                } else {
                    Modifier
                },
            ),
        color = tokens.surface.copy(alpha = 0.94f),
        shape = shape,
        border = BorderStroke(
            width = if (highlightBorder) 1.6.dp else 1.dp,
            color = if (highlightBorder) tokens.primary.copy(alpha = 0.85f) else tokens.border.copy(alpha = 0.72f),
        ),
    ) {
        content()
    }
}

@Composable
fun EraJourneyRail(
    activeEra: UrjaEra,
    onSelectEra: (UrjaEra) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.surface)
            .border(1.dp, tokens.border.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        UrjaEra.entries.forEach { era ->
            val selected = era == activeEra
            val eraColors = tokensForEra(era)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) {
                            Brush.horizontalGradient(listOf(eraColors.primary, eraColors.secondary))
                        } else {
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        },
                    )
                    .clickable { onSelectEra(era) }
                    .padding(vertical = 7.dp, horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "0${era.chapterNumber}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (selected) eraColors.onPrimary else tokens.onSurfaceMuted,
                    )
                    Text(
                        text = era.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = if (selected) eraColors.onPrimary else tokens.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun EraHeroBanner(
    era: UrjaEra,
    pointsBalance: Int,
    isGuest: Boolean,
    onPointsClick: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val layout = LocalUrjaLayoutInfo.current
    val animatedPoints by animateIntAsState(
        targetValue = pointsBalance,
        animationSpec = tween(durationMillis = 650),
        label = "points_roll",
    )
    val infinite = rememberInfiniteTransition(label = "hero_breathe")
    val zoom by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Reverse),
        label = "hero_zoom",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(layout.heroBannerHeight)
            .clip(RoundedCornerShape(tokens.cardRadius))
            .border(
                1.6.dp,
                Brush.linearGradient(listOf(tokens.primary, tokens.secondary.copy(alpha = 0.75f), tokens.border)),
                RoundedCornerShape(tokens.cardRadius),
            ),
    ) {
        // Full-bleed cinematic era artwork with gentle Ken Burns breathing zoom
        Image(
            painter = painterResource(eraArtworkResource(era)),
            contentDescription = "${era.title} — ${era.subtitle}",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .scale(zoom),
        )

        // Rich atmospheric gradient scrim so artwork shines while typography pops
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xAA09090F),
                            tokens.eraAnchorColor.copy(alpha = 0.34f),
                            Color(0xEB090910),
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .matchParentSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color(0xCC0D0E14),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.85f)),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Text(
                        text = "${eraDevanagari(era)}  •  ${era.subtitle.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = tokens.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                Spacer(Modifier.weight(0.01f))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = tokens.primary,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.clickable { onPointsClick() },
                    ) {
                        Text(
                            text = if (isGuest) "Guest" else "${formatPoints(animatedPoints)} pts",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold),
                            color = tokens.onPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }

                    Surface(
                        color = Color(0xCC0D0E14),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .size(34.dp)
                            .clickable { onProfileClick() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = UrjaIcons.ProfileUser,
                                contentDescription = "Open Profile",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Column {
                Text(
                    text = "${era.title} — ${era.subtitle}",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = Color.White,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = era.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFEAE6DF),
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.onBackground,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.onSurfaceMuted,
                )
            }
        }
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onActionClick() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun PillTag(
    text: String,
    color: Color = LocalEraTokens.current.primary,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

/**
 * E0.4 — Status badge for UPCOMING, pulsing LIVE, and FINAL matches.
 */
@Composable
fun MatchStatusBadge(
    status: MatchStatus,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    when (status) {
        MatchStatus.LIVE -> {
            val infinite = rememberInfiniteTransition(label = "live_badge")
            val dotAlpha by infinite.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(680, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot_alpha",
            )
            Surface(
                modifier = modifier,
                color = tokens.liveRed.copy(alpha = 0.18f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, tokens.liveRed.copy(alpha = 0.8f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(tokens.liveRed.copy(alpha = dotAlpha)),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.liveRed,
                    )
                }
            }
        }
        MatchStatus.UPCOMING -> PillTag(text = "UPCOMING", color = tokens.primary, modifier = modifier)
        MatchStatus.COMPLETED -> PillTag(text = "FINAL", color = tokens.success, modifier = modifier)
    }
}

/**
 * E0.4 — Broadcast Score Bug showing both teams, scores, stage, venue and clock.
 */
@Composable
fun ScoreBugCard(
    match: FestMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val tokens = LocalEraTokens.current
    val winnerIsA = match.officialWinner == match.teamA
    val winnerIsB = match.officialWinner == match.teamB

    EraCard(
        modifier = modifier,
        highlightBorder = match.status == MatchStatus.LIVE,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = UrjaIcons.sportPictogram(match.sport),
                        contentDescription = match.sport,
                        tint = tokens.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${match.sport.uppercase()}  •  ${match.stage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.onSurfaceMuted,
                    )
                }
                MatchStatusBadge(status = match.status)
            }

            Spacer(Modifier.height(12.dp))

            // Team A row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(
                        text = match.teamA,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (winnerIsA) FontWeight.ExtraBold else FontWeight.SemiBold,
                        ),
                        color = if (winnerIsA) tokens.primary else tokens.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (winnerIsA) {
                        Spacer(Modifier.width(6.dp))
                        PillTag(text = "WIN", color = tokens.success)
                    }
                }
                Text(
                    text = match.scoreA,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (winnerIsA || match.status == MatchStatus.LIVE) tokens.primary else tokens.onBackground,
                )
            }

            Spacer(Modifier.height(6.dp))

            // Team B row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(
                        text = match.teamB,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (winnerIsB) FontWeight.ExtraBold else FontWeight.SemiBold,
                        ),
                        color = if (winnerIsB) tokens.primary else tokens.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (winnerIsB) {
                        Spacer(Modifier.width(6.dp))
                        PillTag(text = "WIN", color = tokens.success)
                    }
                }
                Text(
                    text = match.scoreB,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (winnerIsB || match.status == MatchStatus.LIVE) tokens.secondary else tokens.onBackground,
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = tokens.border.copy(alpha = 0.5f))
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = match.clockOrDetail,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                        color = if (match.status == MatchStatus.LIVE) tokens.primary else tokens.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${match.venueName}  •  ${match.dayLabel}  •  ${match.startTimeLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                        color = tokens.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (trailingAction != null) {
                    Spacer(Modifier.width(8.dp))
                    trailingAction()
                }
            }
        }
    }
}

@Composable
fun FilterChipsBar(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Surface(
                color = if (isSelected) tokens.primary else tokens.surfaceElevated,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (isSelected) tokens.primary else tokens.border),
                modifier = Modifier.clickable { onSelect(option) },
            ) {
                Text(
                    text = option,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = if (isSelected) tokens.onPrimary else tokens.onBackground,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
fun NextEraJourneyCard(
    nextEra: UrjaEra,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nextTokens = tokensForEra(nextEra)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(nextTokens.cardRadius))
            .background(
                Brush.horizontalGradient(listOf(nextTokens.surfaceElevated, nextTokens.surface)),
            )
            .border(1.2.dp, nextTokens.primary.copy(alpha = 0.72f), RoundedCornerShape(nextTokens.cardRadius))
            .clickable { onClick() }
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NEXT CHAPTER IN THE EVOLUTION  →",
                    style = MaterialTheme.typography.labelSmall,
                    color = nextTokens.primary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${nextEra.chapterLabel}: ${nextEra.title} — ${nextEra.subtitle}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = nextTokens.onBackground,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = nextTokens.onSurfaceMuted,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(nextTokens.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "→",
                    color = nextTokens.onPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    EraCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.onSurfaceMuted,
            )
        }
    }
}

@Composable
fun DetailTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val layout = LocalUrjaLayoutInfo.current
    AdaptiveCenteredBox(modifier = modifier.displayCutoutPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = tokens.surfaceElevated,
                shape = CircleShape,
                border = BorderStroke(1.dp, tokens.border),
                modifier = Modifier
                    .size(38.dp)
                    .clickable { onBack() },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = UrjaIcons.BackArrow,
                        contentDescription = "Navigate back",
                        tint = tokens.onBackground,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun FeedbackToastBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onDismiss() },
        color = tokens.primary,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.onPrimary,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "✕",
                style = MaterialTheme.typography.labelLarge,
                color = tokens.onPrimary,
            )
        }
    }
}

fun eraTabIcon(era: UrjaEra): ImageVector = when (era) {
    UrjaEra.AADI -> UrjaIcons.AadiBow
    UrjaEra.VIRASAT -> UrjaIcons.VirasatCrown
    UrjaEra.UDAAN -> UrjaIcons.UdaanBolt
    UrjaEra.VIJAY -> UrjaIcons.VijayTrophy
}
