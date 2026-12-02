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
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space

@Composable
fun LegendDetailScreen(
    legendId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val type = LocalPaperType.current
    val legend = store.legends.firstOrNull { it.id == legendId }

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
            Text("LEGEND DETAIL", style = type.eyebrow, color = Paper.goldInk)
        }
        Spacer(Modifier.height(Space.lg))

        if (legend == null) {
            Text("Legend not found.", style = type.meta, color = Paper.mutedInk)
            return
        }

        Text(legend.name, style = type.h1, color = Paper.ink)
        Text(legend.sport, style = type.h2, color = Paper.goldInk)
        Spacer(Modifier.height(Space.xs))
        Text(legend.eraYears, style = type.monoCode, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.xs))
        Text(legend.headline, style = type.bodyText, color = Paper.ink)

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Story", index = "01")
        Spacer(Modifier.height(Space.sm))
        Text(legend.story, style = type.bodyText, color = Paper.ink)

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Key stats", index = "02")
        Spacer(Modifier.height(Space.sm))
        legend.keyStats.forEach { stat ->
            Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(9999.dp)).background(Paper.goldInk))
                Spacer(Modifier.width(Space.xs))
                Text(stat, style = type.bodyText, color = Paper.ink)
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Quote", index = "03")
        Spacer(Modifier.height(Space.sm))
        Text("\"${legend.quote}\"", style = type.bodyText, color = Paper.mutedInk)

        Spacer(Modifier.height(Space.lg))
    }
}