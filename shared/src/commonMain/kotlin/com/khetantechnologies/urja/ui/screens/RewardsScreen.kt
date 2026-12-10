package com.khetantechnologies.urja.ui.screens

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import com.khetantechnologies.urja.ui.theme.isLargeText
import com.khetantechnologies.urja.ui.components.SpreadRow
import com.khetantechnologies.urja.ui.components.ButtonPair
import com.khetantechnologies.urja.ui.components.StackAtLargeText
import androidx.compose.foundation.layout.widthIn

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.GoodieItem
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.CHECK_IN_CLOSED_NOTE
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.CoinButton
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PaperCard
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.Scoreboard
import com.khetantechnologies.urja.ui.components.SecondaryButton
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.components.SlotMeter
import com.khetantechnologies.urja.ui.components.offlineNoteText
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.content.showsSampleShowcase
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.merch_cap
import urjaapp.shared.generated.resources.merch_jersey
import urjaapp.shared.generated.resources.merch_pins
import urjaapp.shared.generated.resources.merch_sipper

/**
 * `4. Rewards & Merch Shop`: the rank banner, ways to earn, and the coin store with its
 * insufficient-balance row.
 */
@Composable
fun RewardsScreen(store: UrjaAppStore, onModal: (FestModal) -> Unit, onPredictOpen: (String) -> Unit = {}, onVenueCheckInOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    val coins = store.pointsBalance
    val checkInMatch = store.checkInMatch
    val nextPredictableMatchId = store.nextPredictableMatch?.id
    val nextRank = store.nextRank
    val nextRankPoints = nextRank?.minPoints ?: coins.coerceAtLeast(1)
    val remaining = (nextRankPoints - coins).coerceAtLeast(0)
    // Until a Firebase athlete's ledger arrives there is no balance: no rank, gap or progress
    // is worked out from an empty ledger.
    val ready = store.pointsReady
    val progress = if (ready) (coins.toFloat() / nextRankPoints).coerceIn(0f, 1f) else 0f
    val grid = store.goodies.take(4)
    val wide = store.goodies.drop(4)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin),
    ) {
        Spacer(Modifier.height(Space.sm))

        Scoreboard {
            SpreadRow {
                Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = Paper.gold,
                )
                Spacer(Modifier.width(Space.sm))
                Column {
                    Text(if (ready) store.rankTierLabel else "YOUR POINTS", style = type.eyebrow, color = Paper.page)
                    Spacer(Modifier.height(2.dp))
                    Text(if (ready) formatPoints(coins) else "…", style = type.monoBig, color = Paper.page)
                }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("URJA COINS", style = type.eyebrow, color = Paper.muted)
                    Spacer(Modifier.height(2.dp))
                    if (ready) {
                        Text(
                            nextRank?.let { "$remaining TO ${it.name.uppercase()}" } ?: "TOP RANK",
                            style = type.monoCode,
                            color = Paper.page,
                        )
                    }
                }
            }
            Spacer(Modifier.height(Space.md))
            SlotMeter(fraction = progress)
            // The saved balance while offline: say how old it is, so it never looks current.
            if (store.pointsOffline) {
                Spacer(Modifier.height(6.dp))
                Text(offlineNoteText(store.pointsSavedAtMillis), style = type.meta, color = Paper.muted)
            }
            // Nothing saved and the server unreachable: say so instead of "…" forever.
            if (store.pointsLoadFailed) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Couldn't load your points. Check your connection and try again.",
                    style = type.meta,
                    color = Paper.muted,
                )
                Spacer(Modifier.height(Space.xs))
                SecondaryButton(text = "Retry", onClick = store::retryServerPoints, dark = true)
            }
            if (ready) {
                Spacer(Modifier.height(6.dp))
                SpreadRow {
                    Text(store.rankName, style = type.meta, color = Paper.page)
                    Text(
                        nextRank?.let { "${it.name} · ${formatPoints(it.minPoints)} 🪙" } ?: "Top rank",
                        style = type.meta,
                        color = Paper.muted,
                    )
                }
            }
            Spacer(Modifier.height(Space.md))
            val checkInButton: @Composable (Modifier) -> Unit = { m ->
                PrimaryButton(
                    text = "Check-In",
                    onClick = { checkInMatch?.let { onVenueCheckInOpen(it.id) } },
                    enabled = checkInMatch != null,
                    modifier = m,
                    icon = Icons.Outlined.PhotoCamera,
                    dark = true,
                )
            }
            // Check-in is by GPS only: there is no QR scanning, and "Scan QR" just opens the check-in
            // sheet, which leads to the same screen as Check-In. Only the demo athlete keeps the design's
            // pair of buttons.
            if (store.showsSampleShowcase) {
                ButtonPair(
                    first = { m ->
                        SecondaryButton(
                            text = "Scan QR",
                            onClick = { onModal(FestModal.OFFLINE_VERIFICATION) },
                            modifier = m,
                            icon = Icons.Outlined.QrCode2,
                            dark = true,
                        )
                    },
                    second = checkInButton,
                )
            } else {
                checkInButton(Modifier.fillMaxWidth())
            }
            if (checkInMatch == null) {
                Spacer(Modifier.height(6.dp))
                Text(CHECK_IN_CLOSED_NOTE, style = type.meta, color = Paper.muted)
            }
        }

        Spacer(Modifier.height(SectionGap))
        ButtonPair(
            first = { m ->
                PrimaryButton(
                    text = "Predict Winner",
                    onClick = { nextPredictableMatchId?.let(onPredictOpen) },
                    // No hard-coded demo match: with nothing upcoming there is nothing to predict (#93).
                    enabled = nextPredictableMatchId != null,
                    modifier = m,
                    dark = true,
                )
            },
            second = { m ->
                PrimaryButton(
                    text = "Check-In",
                    onClick = { checkInMatch?.let { onVenueCheckInOpen(it.id) } },
                    enabled = checkInMatch != null,
                    modifier = m,
                    dark = true,
                )
            },
        )
        if (checkInMatch == null) {
            Spacer(Modifier.height(6.dp))
            Text(CHECK_IN_CLOSED_NOTE, style = type.meta, color = Paper.mutedInk)
        }
        Spacer(Modifier.height(SectionGap))
        SectionTitle("Ways to Earn")
        Spacer(Modifier.height(Space.sm))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
            contentPadding = PaddingValues(end = PageMargin),
        ) {
            items(store.waysToEarn.map { FestShowcase.EarnRule(it.first, it.second) }) { rule ->
                Box(Modifier.width(168.dp)) {
                    PaperCard(padding = Space.sm) {
                        Text(rule.points, style = type.monoValue, color = Paper.goldInk)
                        Spacer(Modifier.height(4.dp))
                        Text(rule.label, style = type.meta, color = Paper.ink, minLines = 2)
                    }
                }
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Redeem with URJA Coins", hint = "${store.goodies.size} ITEMS")
        Spacer(Modifier.height(Space.md))

        // Two across on a phone; one at large text, so each card keeps room for its words.
        val rewardColumns = if (LocalDensity.current.isLargeText) {
            LocalUrjaLayoutInfo.current.catalogColumns
        } else {
            LocalUrjaLayoutInfo.current.catalogColumns.coerceAtLeast(2)
        }
        grid.chunked(rewardColumns).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { item ->
                    ProductCard(
                        item = item,
                        coins = coins,
                        modifier = Modifier.weight(1f),
                        onRedeem = { store.redeemGoodie(item.id) },
                    )
                }
                repeat(rewardColumns - pair.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(Space.sm))
        }

        wide.forEach { item ->
            WideRewardRow(item = item, coins = coins) { store.redeemGoodie(item.id) }
            Spacer(Modifier.height(Space.sm))
        }
        Spacer(Modifier.height(Space.md))
    }
}

private fun productImage(id: String): DrawableResource? = when (id) {
    "g_jersey" -> Res.drawable.merch_jersey
    "g_sipper" -> Res.drawable.merch_sipper
    "g_pins" -> Res.drawable.merch_pins
    "g_hoodie" -> Res.drawable.merch_cap
    else -> null
}

/** Price and stock live in fixed slots so two cards in a row always align. */
@Composable
private fun ProductCard(item: GoodieItem, coins: Int, modifier: Modifier, onRedeem: () -> Unit) {
    val type = LocalPaperType.current
    val image = productImage(item.id)
    val affordable = coins >= item.pointsCost && item.stock > 0

    // One traversal group per card: Compose's default reading order (top to bottom, then left to
    // right) can read two cards side by side line by line, putting a price next to the other
    // card's name (TalkBack pass, #123).
    Box(modifier.semantics { isTraversalGroup = true }) {
        PaperCard(padding = Space.sm) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Paper.pageGradient),
            ) {
                if (image != null) {
                    Image(
                        painterResource(image),
                        // Not just the name, which the title below already reads (audit #66).
                        contentDescription = "Photo of ${item.name}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    // Stand-in for a missing photo: decoration, hidden from readers (audit #66).
                    Text("🎫", style = type.monoBig, modifier = Modifier.align(Alignment.Center).clearAndSetSemantics {})
                }
                Pill(item.tag.uppercase(), Paper.white, Paper.goldInk, Modifier.padding(6.dp))
            }
            Spacer(Modifier.height(Space.sm))
            Text(
                item.name,
                style = type.title,
                color = Paper.ink,
                // The name is what you're redeeming, so it wraps in full.
                minLines = 2,
            )
            Spacer(Modifier.height(6.dp))
            SpreadRow {
                Text("${formatPoints(item.pointsCost)} 🪙", style = type.monoValue, color = Paper.goldInk)
                Text("${item.stock} LEFT", style = type.eyebrow, color = Paper.mutedInk)
            }
            Spacer(Modifier.height(Space.sm))
            CoinButton(
                text = if (affordable) "Redeem" else "Need ${formatPoints(item.pointsCost - coins)} more",
                onClick = onRedeem,
                modifier = Modifier.fillMaxWidth(),
                enabled = affordable,
            )
        }
    }
}

@Composable
private fun WideRewardRow(item: GoodieItem, coins: Int, onRedeem: () -> Unit) {
    val type = LocalPaperType.current
    val image = productImage(item.id)
    val affordable = coins >= item.pointsCost && item.stock > 0

    PaperCard(modifier = Modifier.semantics { isTraversalGroup = true }, padding = Space.sm) {
        // Picture beside the details at normal text; above them at large text.
        StackAtLargeText(
            leading = {
            Box(
                Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Paper.pageGradient),
                contentAlignment = Alignment.Center,
            ) {
                if (image != null) {
                    Image(
                        painterResource(image),
                        // Not just the name, which the title below already reads (audit #66).
                        contentDescription = "Photo of ${item.name}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Text("🎫", style = type.monoBig, modifier = Modifier.clearAndSetSemantics {})
                }
            }
            },
            details = { m ->
            Column(m) {
                SpreadRow {
                    Pill(item.tag.uppercase(), Paper.page, Paper.goldInk, borderColor = Paper.goldInk)
                    Text("${item.stock} LEFT", style = type.eyebrow, color = Paper.mutedInk)
                }
                Spacer(Modifier.height(6.dp))
                Text(item.name, style = type.title, color = Paper.ink)
                Spacer(Modifier.height(Space.sm))
                SpreadRow {
                    Text("${formatPoints(item.pointsCost)} 🪙", style = type.monoValue, color = Paper.goldInk)
                    CoinButton(
                        text = if (affordable) "Redeem" else "Need ${formatPoints(item.pointsCost - coins)}",
                        onClick = onRedeem,
                        // 112dp at normal text; at large text it grows with its label.
                        modifier = Modifier.widthIn(min = 112.dp),
                        enabled = affordable,
                    )
                }
            }
            },
        )
    }
}
