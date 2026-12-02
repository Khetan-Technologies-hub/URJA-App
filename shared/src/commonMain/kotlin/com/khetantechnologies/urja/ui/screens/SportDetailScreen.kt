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
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EraBadge
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.ui.theme.accentFor
import com.khetantechnologies.urja.ui.theme.eraBadge
import com.khetantechnologies.urja.ui.theme.eraTitle

@Composable
fun SportDetailScreen(
    sportId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val type = LocalPaperType.current
    val allSports = store.aadiSports + store.virasatSports
    val sport = allSports.firstOrNull { it.id == sportId }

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
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(Radius.control)).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Paper.ink) }
            Spacer(Modifier.width(Space.sm))
            Text("SPORT DETAIL", style = type.eyebrow, color = Paper.goldInk)
        }
        Spacer(Modifier.height(Space.lg))

        if (sport == null) {
            Text("Sport not found.", style = type.meta, color = Paper.mutedInk)
            return
        }

        val accent = accentFor(sport.era)
        Pill(eraBadge(sport.era), accent.fill, accent.onFill)
        Spacer(Modifier.height(Space.xs))
        Text(sport.name, style = type.h1, color = Paper.ink)
        Text(sport.traditionalTitle, style = type.h2, color = accent.ink)
        Spacer(Modifier.height(Space.xs))
        Text("${sport.originRegion} • ${sport.period}", style = type.meta, color = Paper.mutedInk)

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Origin", index = "01")
        Spacer(Modifier.height(Space.sm))
        Text(sport.summary, style = type.bodyText, color = Paper.ink)
        Spacer(Modifier.height(Space.xs))
        Text(sport.historyStory, style = type.bodyText, color = Paper.ink)

        Spacer(Modifier.height(SectionGap))
        SectionTitle("How it is played", index = "02")
        Spacer(Modifier.height(Space.sm))
        Text(sport.howItIsPlayed, style = type.bodyText, color = Paper.ink)

        Spacer(Modifier.height(SectionGap))
        SectionTitle("URJA format & rules", index = "03")
        Spacer(Modifier.height(Space.sm))
        sport.urjaFormatAndRules.forEachIndexed { i, rule ->
            Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalAlignment = Alignment.Top) {
                Text("${i + 1}.", style = type.monoCode, color = accent.ink, modifier = Modifier.width(24.dp))
                Text(rule, style = type.bodyText, color = Paper.ink)
            }
            Hairline()
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Linked sport", index = "04")
        Spacer(Modifier.height(Space.sm))
        Text(sport.linkedSportName, style = type.title, color = Paper.ink)
        Spacer(Modifier.height(Space.lg))
    }
}