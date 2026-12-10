package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.BackButton
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.ButtonPair
import com.khetantechnologies.urja.ui.components.PickOption
import com.khetantechnologies.urja.ui.components.Scoreboard
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.content.crowdSplit

@Composable
fun PredictMatchScreen(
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
            Text("PREDICT MATCH", style = type.eyebrow, color = Paper.goldInk)
        }
        Spacer(Modifier.height(Space.lg))

        if (match == null) {
            Text("Match not found.", style = type.meta, color = Paper.mutedInk)
            return
        }

        // This screen has no pull-to-refresh, so a failed load of saved picks is retried on open (#100).
        LaunchedEffect(Unit) {
            if (store.predictionsLoadFailed) store.loadServerPredictions()
        }
        val saved = store.predictions[match.id]
        // Confirmed pick, or the one on its way to the server; a refusal falls back (#100).
        val pending = store.pendingPredictions[match.id]
        val pick = pending ?: saved?.pickedWinner
        // The crowd split is sample data: only the demo athlete sees it.
        val split = store.crowdSplit()

        Scoreboard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${match.teamA} vs ${match.teamB}", style = type.title, color = Paper.page)
            }
            Spacer(Modifier.height(Space.sm))
            Text("Predict Winner", style = type.h2, color = Paper.page)
            Spacer(Modifier.height(Space.sm))
            // Stacked at large text so a long team name never splits mid-word (phone test).
            ButtonPair(
                first = { m ->
                    PickOption(
                        label = split?.let { "${match.teamA} (${it.first}%)" } ?: match.teamA,
                        selected = pick == match.teamA,
                        modifier = m,
                    ) {
                        store.savePrediction(match.id, match.teamA, emptyMap())
                    }
                },
                second = { m ->
                    PickOption(
                        label = split?.let { "${match.teamB} (${it.second}%)" } ?: match.teamB,
                        selected = pick == match.teamB,
                        modifier = m,
                    ) {
                        store.savePrediction(match.id, match.teamB, emptyMap())
                    }
                },
            )
            Spacer(Modifier.height(Space.sm))
            Text(
                predictionStatusText(
                    pick,
                    pending,
                    saved?.savedAtLabel,
                    store.predictionErrors[match.id],
                    store.predictionsLoadFailed,
                ) ?: "Tap a side to lock your prediction",
                style = type.meta,
                color = Paper.muted,
            )
        }

        Spacer(Modifier.height(SectionGap))
        Text("Bonus questions award extra points. Available on match day.", style = type.meta, color = Paper.mutedInk)

        Spacer(Modifier.height(Space.lg))
    }
}

/**
 * The line under the pick buttons: saving, the server's refusal, the confirmed pick, or a warning
 * that the athlete's saved picks couldn't be loaded ([loadFailed]), so an empty card isn't read as
 * "no pick yet". `null` when nothing has been picked. Shared with the Home prediction card.
 */
internal fun predictionStatusText(
    pick: String?,
    pending: String?,
    savedAtLabel: String?,
    error: String?,
    loadFailed: Boolean = false,
): String? = when {
    pending != null -> "Saving $pending…"
    error != null && pick != null -> "Not saved: $error Your pick is still $pick."
    error != null -> "Not saved: $error"
    pick != null -> "Locked: $pick • ${savedAtLabel ?: "Saved"}"
    loadFailed -> PREDICTIONS_LOAD_ERROR
    else -> null
}

/** Shown on a pick card when the athlete's saved picks couldn't be loaded (#100). */
internal const val PREDICTIONS_LOAD_ERROR = "Couldn't load your saved pick. Pull down on Home to try again."
