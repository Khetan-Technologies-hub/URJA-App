package com.khetantechnologies.urja.ui.screens

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.widthIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.VenueInfo
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LabelValue
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.LocalReducedMotion
import com.khetantechnologies.urja.ui.theme.Motion
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.legend_photo
import urjaapp.shared.generated.resources.sport_photo
import urjaapp.shared.generated.resources.venue_photo

@Composable
fun SportDetailPopup(sport: HeritageSport, onClose: () -> Unit) {
    val type = LocalPaperType.current
    DetailSheet(onClose = onClose) {
        ImageHeader(painterResource(Res.drawable.sport_photo), sport.name)
        Spacer(Modifier.height(Space.sm))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(sport.name, style = type.h1, color = Paper.ink, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.weight(1f))
            Pill(sport.traditionalTitle, Paper.gold, Paper.ink)
        }
        Text("${sport.originRegion} • ${sport.period}", style = type.meta, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.sm))
        Text(sport.summary, style = type.bodyText, color = Paper.ink)
        Spacer(Modifier.height(Space.sm))
        Text("How it's played", style = type.eyebrow, color = Paper.goldInk)
        Spacer(Modifier.height(2.dp))
        Text(sport.howItIsPlayed, style = type.bodyText, color = Paper.ink)
        Spacer(Modifier.height(Space.sm))
        Text("URJA format & rules", style = type.eyebrow, color = Paper.goldInk)
        Spacer(Modifier.height(2.dp))
        sport.urjaFormatAndRules.forEachIndexed { i, rule ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                Text("${i + 1}.", style = type.monoCode, color = Paper.goldInk, modifier = Modifier.width(20.dp))
                Text(rule, style = type.meta, color = Paper.mutedInk)
            }
        }
    }
}

@Composable
fun LegendDetailPopup(legend: LegendProfile, onClose: () -> Unit) {
    val type = LocalPaperType.current
    DetailSheet(onClose = onClose) {
        val fallback = painterResource(Res.drawable.legend_photo)
        val imageUrl = legend.imageUrl
        if (imageUrl != null) {
            // The organisers' portrait (#107), read out with their accessibility text.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(Radius.plate))
                    .background(Paper.card),
            ) {
                coil3.compose.AsyncImage(
                    model = imageUrl,
                    contentDescription = legend.imageDescription.ifBlank { "Photo of ${legend.name}" },
                    placeholder = fallback,
                    error = fallback,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            ImageHeader(fallback, legend.name, legend.imageDescription)
        }
        Spacer(Modifier.height(Space.sm))
        Text(legend.name, style = type.h1, color = Paper.ink, modifier = Modifier.semantics { heading() })
        Text(legend.sport, style = type.h2, color = Paper.goldInk)
        Text(legend.eraYears, style = type.monoCode, color = Paper.mutedInk)
        Spacer(Modifier.height(2.dp))
        Text(legend.headline, style = type.bodyText, color = Paper.ink)
        Spacer(Modifier.height(Space.sm))
        Text("Story", style = type.eyebrow, color = Paper.goldInk)
        Spacer(Modifier.height(2.dp))
        Text(legend.story, style = type.bodyText, color = Paper.ink)
        Spacer(Modifier.height(Space.sm))
        Text("Key stats", style = type.eyebrow, color = Paper.goldInk)
        Spacer(Modifier.height(2.dp))
        legend.keyStats.forEach { stat ->
            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(9999.dp)).background(Paper.goldInk))
                Spacer(Modifier.width(Space.xs))
                Text(stat, style = type.meta, color = Paper.ink)
            }
        }
        if (legend.quote.isNotBlank()) {
            Spacer(Modifier.height(Space.sm))
            Text("\"${legend.quote}\"", style = type.bodyText, color = Paper.mutedInk)
        }
    }
}

@Composable
fun VenueDetailPopup(venue: VenueInfo, onClose: () -> Unit, todaysMatches: List<com.khetantechnologies.urja.model.FestMatch> = emptyList()) {
    val type = LocalPaperType.current
    DetailSheet(onClose = onClose) {
        ImageHeader(painterResource(Res.drawable.venue_photo), venue.name)
        Spacer(Modifier.height(Space.sm))
        Text(venue.name, style = type.h1, color = Paper.ink, modifier = Modifier.semantics { heading() })
        Text(venue.campusZone, style = type.h2, color = Paper.goldInk)
        Text(venue.coordinatesLabel, style = type.monoCode, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.sm))
        Hairline()
        Spacer(Modifier.height(Space.sm))
        LabelValue("Capacity", venue.capacity.toString())
        Spacer(Modifier.height(Space.xs))
        LabelValue("Sports hosted", venue.sportsHosted.joinToString(", "))
        Spacer(Modifier.height(Space.sm))
        VenueLocation(venue)
        Spacer(Modifier.height(Space.sm))
        Text("TODAY HERE", style = type.eyebrow, color = Paper.mutedInk)
        VenueToday(todaysMatches)
    }
}

@Composable
private fun ImageHeader(painter: androidx.compose.ui.graphics.painter.Painter, title: String, description: String = "") {
    Box(
        Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(Radius.plate))
            .background(Paper.card),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = painter,
            // Not just the title, which the heading below already reads (audit #66).
            contentDescription = description.ifBlank { "Photo of $title" },
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun DetailSheet(onClose: () -> Unit, content: @Composable () -> Unit) {
    val type = LocalPaperType.current
    val scope = rememberCoroutineScope()
    // Live offset during drag (mutable so it recomposes immediately).
    val dragOffset = remember { mutableStateOf(0f) }
    // Scroll state for the content area.
    val scrollState = rememberScrollState()
    // Read inside the drag callbacks, which are set up once.
    val reducedMotion by rememberUpdatedState(LocalReducedMotion.current)

    /** A drag too short to close puts the sheet back: animated, or at once under reduced motion. */
    fun settleBack() {
        if (reducedMotion) {
            dragOffset.value = 0f
            return
        }
        scope.launch {
            val anim = Animatable(dragOffset.value)
            anim.animateTo(0f) { dragOffset.value = value }
        }
    }

    // Nested scroll connection: when content is scrolled to top and user drags down,
    // intercept the scroll and move the sheet instead.
    val nestedScrollConnection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (scrollState.value == 0 && available.y > 0) {
                    // Content at top, dragging down -> move sheet
                    val consumed = kotlin.math.min(available.y, Float.MAX_VALUE)
                    dragOffset.value += consumed
                    return androidx.compose.ui.geometry.Offset(0f, consumed)
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }

            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                // If sheet is offset and user drags up, move sheet up
                if (dragOffset.value > 0 && available.y < 0) {
                    val consumedAmount = kotlin.math.min(-available.y, dragOffset.value)
                    dragOffset.value -= consumedAmount
                    return androidx.compose.ui.geometry.Offset(0f, -consumedAmount)
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x66130F0A))
                // Tap-outside-to-close is for touch; readers close via the sheet's dismiss action.
                .clearAndSetSemantics {}
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, dragOffset.value.toInt()) }
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .heightIn(max = 760.dp)
                .clip(RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
                .background(Paper.pageGradient)
                .border(1.dp, Paper.goldInk, RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
                // Announced as it opens; TalkBack's actions menu and VoiceOver's escape scrub close it.
                .semantics {
                    paneTitle = "Details"
                    dismiss(label = "Close") { onClose(); true }
                }
                .nestedScroll(nestedScrollConnection)
                .navigationBarsPadding(),
        ) {
            // Draggable handle area (always draggable)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { _ ->
                                // no-op
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val next = kotlin.math.max(dragOffset.value + dragAmount, 0f)
                                dragOffset.value = next
                            },
                            onDragEnd = {
                                if (dragOffset.value > 120f) {
                                    onClose()
                                } else {
                                    settleBack()
                                }
                            },
                            onDragCancel = { settleBack() },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Paper.border),
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = PageMargin)
                    .padding(bottom = Space.xl),
            ) {
                content()
            }
        }
    }
}

// Convenience: animated wrapper so callers can drop it in.
@Composable
fun AnimatedDetailSheet(visible: Boolean, onClose: () -> Unit, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(Motion.enter, easing = Motion.standard)) + slideInVertically(
            animationSpec = tween(Motion.enter, easing = Motion.standard),
            initialOffsetY = { it },
        ),
        exit = fadeOut(tween(Motion.exit, easing = Motion.leaving)) + slideOutVertically(
            animationSpec = tween(Motion.exit, easing = Motion.leaving),
            targetOffsetY = { it },
        ),
        label = "detail-sheet",
    ) {
        Box(Modifier.fillMaxSize()) {
            content()
        }
    }
}
