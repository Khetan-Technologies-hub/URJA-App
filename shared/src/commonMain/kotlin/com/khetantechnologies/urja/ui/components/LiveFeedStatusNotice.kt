package com.khetantechnologies.urja.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.state.LiveFeedConnectionState
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.util.currentTimeMillis
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.live_feed_connecting
import urjaapp.shared.generated.resources.live_feed_no_update
import urjaapp.shared.generated.resources.live_feed_stale
import urjaapp.shared.generated.resources.live_feed_updated_minutes_ago
import urjaapp.shared.generated.resources.live_feed_updated_seconds_ago
import urjaapp.shared.generated.resources.live_demo_scores_sample
import urjaapp.shared.generated.resources.live_match_load_error
import urjaapp.shared.generated.resources.live_match_loading
import urjaapp.shared.generated.resources.live_match_retry

@Composable
fun DemoScoreSampleNotice(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    if (!store.isDemoSession) return

    val type = LocalPaperType.current
    PaperCard(
        modifier = modifier,
        background = Paper.card,
        borderColor = Paper.border,
    ) {
        Text(
            stringResource(Res.string.live_demo_scores_sample),
            style = type.meta,
            color = Paper.mutedInk,
        )
    }
}

@Composable
fun LiveFeedStatusNotice(
    store: UrjaAppStore,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loading = store.isMatchDataLoading && store.matches.isEmpty()
    val loadFailed = store.matchDataLoadFailed
    val connection = store.liveFeedConnectionState
    if (!loading && !loadFailed &&
        connection != LiveFeedConnectionState.CONNECTING &&
        connection != LiveFeedConnectionState.STALE
    ) {
        return
    }

    val type = LocalPaperType.current
    val updatedAt = store.lastLiveFeedUpdateAtMillis
    var now by remember { mutableLongStateOf(currentTimeMillis()) }
    LaunchedEffect(connection, updatedAt) {
        now = currentTimeMillis()
        if (connection == LiveFeedConnectionState.STALE && updatedAt != null) {
            while (true) {
                delay(15_000)
                now = currentTimeMillis()
            }
        }
    }

    PaperCard(
        modifier = modifier,
        background = Paper.card,
        borderColor = if (connection == LiveFeedConnectionState.STALE || loadFailed) {
            Paper.goldInk
        } else {
            Paper.border
        },
    ) {
        Column(Modifier.fillMaxWidth()) {
            val message = when {
                loading -> stringResource(Res.string.live_match_loading)
                loadFailed -> stringResource(Res.string.live_match_load_error)
                connection == LiveFeedConnectionState.CONNECTING ->
                    stringResource(Res.string.live_feed_connecting)
                else -> stringResource(Res.string.live_feed_stale)
            }
            Text(message, style = type.bodyText, color = Paper.ink)

            if (connection == LiveFeedConnectionState.STALE) {
                Spacer(Modifier.height(6.dp))
                val ageSeconds = updatedAt?.let { ((now - it).coerceAtLeast(0) / 1_000).toInt() }
                val updateText = when {
                    ageSeconds == null -> stringResource(Res.string.live_feed_no_update)
                    ageSeconds < 60 -> stringResource(
                        Res.string.live_feed_updated_seconds_ago,
                        ageSeconds,
                    )
                    else -> stringResource(
                        Res.string.live_feed_updated_minutes_ago,
                        ageSeconds / 60,
                    )
                }
                Text(updateText, style = type.meta, color = Paper.mutedInk)
            }

            if (loadFailed || connection == LiveFeedConnectionState.STALE) {
                Spacer(Modifier.height(10.dp))
                SecondaryButton(
                    text = stringResource(Res.string.live_match_retry),
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                )
            }
        }
    }
}
