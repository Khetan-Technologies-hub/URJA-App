package com.khetantechnologies.urja.ui.screens

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

        Box(
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(Radius.plate))
                .background(Paper.dark),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LivePill("LIVE • ${match.sport.uppercase()}")
                Spacer(Modifier.height(Space.sm))
                Text(match.streamChannel, style = type.h2, color = Paper.page)
                Spacer(Modifier.height(Space.xs))
                Text("${match.streamViewers} watching", style = type.monoCode, color = Paper.muted)
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Match", index = "01")
        Spacer(Modifier.height(Space.sm))
        Text("${match.teamA} vs ${match.teamB}", style = type.h2, color = Paper.ink)
        Text("${match.scoreA} - ${match.scoreB}", style = type.score, color = Paper.goldInk, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Spacer(Modifier.height(Space.xs))
        Text(match.clockOrDetail, style = type.monoCode, color = Paper.mutedInk)
        Text(match.venueName, style = type.meta, color = Paper.mutedInk)

        Spacer(Modifier.height(Space.lg))
    }
}