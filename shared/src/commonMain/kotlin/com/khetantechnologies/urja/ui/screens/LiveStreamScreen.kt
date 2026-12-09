package com.khetantechnologies.urja.ui.screens

import androidx.compose.ui.semantics.contentDescription
import com.khetantechnologies.urja.util.SpokenScore
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.ui.components.IconControl
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.BackButton
import com.khetantechnologies.urja.ui.components.LivePill
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space

@Composable
fun LiveStreamScreen(
    matchId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
    onFullScreen: () -> Unit,
) {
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BackButton(onClick = onBack)
            Spacer(Modifier.width(Space.sm))
            Text("LIVE STREAM", style = type.eyebrow, color = Paper.goldInk)
        }
        Spacer(Modifier.height(Space.lg))

        if (match == null) {
            Text("Match not found.", style = type.meta, color = Paper.mutedInk)
            return
        }

        StreamPlate(
            match = match,
            fullScreen = false,
            onToggleFullScreen = onFullScreen,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(Radius.plate)),
        )

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Match", index = "01")
        Spacer(Modifier.height(Space.sm))
        Text("${match.teamA} vs ${match.teamB}", style = type.h2, color = Paper.ink)
        Text(
            "${match.scoreA} - ${match.scoreB}",
            style = type.score,
            color = Paper.goldInk,
            // "164 for 4, 138 for 6" rather than "164 slash 4 dash 138 slash 6" (#128).
            modifier = Modifier.semantics {
                contentDescription = SpokenScore.pair(match.scoreA, match.scoreB)
                liveRegion = LiveRegionMode.Polite
            },
        )
        Spacer(Modifier.height(Space.xs))
        Text(match.clockOrDetail, style = type.monoCode, color = Paper.mutedInk)
        Text(match.venueName, style = type.meta, color = Paper.mutedInk)

        Spacer(Modifier.height(Space.lg))
    }
}

/**
 * The stream on its own, filling the screen in landscape (#121): no header, back row or match
 * details. `App` draws it above everything else and turns the device while it is shown.
 */
@Composable
fun FullScreenStream(
    matchId: String,
    store: UrjaAppStore,
    onExit: () -> Unit,
) {
    val match = store.matches.firstOrNull { it.id == matchId } ?: return
    StreamPlate(
        match = match,
        fullScreen = true,
        onToggleFullScreen = onExit,
        modifier = Modifier.fillMaxSize(),
    )
}

/**
 * The stream placeholder — sample content until the real player lands — with its full-screen
 * control in the corner, where video players usually keep it.
 */
@Composable
private fun StreamPlate(
    match: FestMatch,
    fullScreen: Boolean,
    onToggleFullScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = LocalPaperType.current
    Box(modifier.background(Paper.dark), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LivePill("LIVE • ${match.sport.uppercase()}")
            Spacer(Modifier.height(Space.sm))
            Text(match.streamChannel, style = type.h2, color = Paper.page)
            Spacer(Modifier.height(Space.xs))
            Text("${match.streamViewers} watching", style = type.monoCode, color = Paper.muted)
        }
        IconControl(
            icon = if (fullScreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
            label = if (fullScreen) "Exit full screen" else "Full screen",
            onClick = onToggleFullScreen,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                // In full screen, keep the control clear of the notch and the home indicator.
                .then(if (fullScreen) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                .padding(Space.xs),
            visualSize = 48.dp,
            iconSize = 28.dp,
            background = Paper.dark.copy(alpha = 0.85f),
            borderColor = Paper.gold,
            tint = Paper.page,
        )
    }
}
