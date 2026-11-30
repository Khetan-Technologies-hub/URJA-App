package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.GoodieItem
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.DarkCard
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.ProgressPill
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.merch_cap
import urjaapp.shared.generated.resources.merch_jersey
import urjaapp.shared.generated.resources.merch_pins
import urjaapp.shared.generated.resources.merch_sipper

/**
 * `4. Rewards & Merch Shop` (390×1256): the Wolf rank banner, ways to earn, and the coin store
 * grid with its insufficient-balance row.
 */
@Composable
fun RewardsScreen(store: UrjaAppStore, onModal: (FestModal) -> Unit) {
    val type = LocalPaperType.current
    val coins = store.pointsBalance
    val remaining = (FestShowcase.NEXT_RANK_POINTS - coins).coerceAtLeast(0)
    val progress = coins.toFloat() / FestShowcase.NEXT_RANK_POINTS
    val grid = store.goodies.take(4)
    val wide = store.goodies.drop(4)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin),
    ) {
        Spacer(Modifier.height(16.dp))

        DarkCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.EmojiEvents, contentDescription = null, modifier = Modifier.size(26.dp), tint = Paper.gold)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(FestShowcase.RANK_TIER_LABEL, style = type.label, color = Paper.gold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${formatPoints(coins)} URJA\nCoins",
                        style = type.monoBig,
                        color = Paper.page,
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Paper.darkRaised)
                        .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text("$remaining to Alpha", style = type.monoCode, color = Paper.gold)
                }
            }
            Spacer(Modifier.height(12.dp))
            ProgressPill(fraction = progress)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(FestShowcase.RANK_NAME, style = type.meta, color = Paper.muted)
                Spacer(Modifier.weight(1f))
                Text(
                    "${FestShowcase.NEXT_RANK_NAME} (${formatPoints(FestShowcase.NEXT_RANK_POINTS)} 🪙)",
                    style = type.meta,
                    color = Paper.muted,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Paper.darkRaised)
                        .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                        .clickable { onModal(FestModal.OFFLINE_VERIFICATION) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(13.dp), tint = Paper.gold)
                    Spacer(Modifier.width(4.dp))
                    Text("Scan Ground QR", style = type.label, color = Paper.page)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Paper.gold)
                        .clickable { onModal(FestModal.OFFLINE_VERIFICATION) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(13.dp), tint = Paper.ink)
                    Spacer(Modifier.width(4.dp))
                    Text("Offline Check-In", style = type.label, color = Paper.ink)
                }
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Ways to Earn")
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 16.dp)) {
            items(FestShowcase.waysToEarn) { rule ->
                Column(
                    Modifier
                        .width(176.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Paper.card)
                        .border(1.dp, Paper.gold, RoundedCornerShape(12.dp))
                        .padding(13.dp),
                ) {
                    Text(rule.points, style = type.monoValue, color = Paper.goldInk)
                    Spacer(Modifier.height(4.dp))
                    Text(rule.label, style = type.label, color = Paper.ink)
                }
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Redeem with URJA Coins", hint = "${store.goodies.size} Items")
        Spacer(Modifier.height(12.dp))

        grid.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { item ->
                    ProductCard(
                        item = item,
                        coins = coins,
                        modifier = Modifier.weight(1f),
                        onRedeem = { store.redeemGoodie(item.id) },
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }

        wide.forEach { item ->
            WideRewardRow(item = item, coins = coins) { store.redeemGoodie(item.id) }
            Spacer(Modifier.height(12.dp))
        }
        Spacer(Modifier.height(12.dp))
    }
}

private fun productImage(id: String): DrawableResource? = when (id) {
    "g_jersey" -> Res.drawable.merch_jersey
    "g_sipper" -> Res.drawable.merch_sipper
    "g_pins" -> Res.drawable.merch_pins
    "g_hoodie" -> Res.drawable.merch_cap
    else -> null
}

@Composable
private fun ProductCard(item: GoodieItem, coins: Int, modifier: Modifier, onRedeem: () -> Unit) {
    val type = LocalPaperType.current
    val image = productImage(item.id)
    val affordable = coins >= item.pointsCost && item.stock > 0

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Paper.card)
            .border(1.dp, Paper.gold, RoundedCornerShape(16.dp))
            .padding(13.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(147.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Paper.page),
        ) {
            if (image != null) {
                Image(
                    painterResource(image),
                    contentDescription = item.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text(
                    "🎫",
                    style = type.display.copy(fontSize = 56.sp),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            Box(
                Modifier
                    .padding(8.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .background(Paper.white)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(item.tag, style = type.label, color = Paper.gold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            item.name,
            style = type.rowTitle.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = Paper.ink,
            minLines = 2,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${formatPoints(item.pointsCost)} 🪙", style = type.monoValue, color = Paper.goldInk)
            Spacer(Modifier.weight(1f))
            Text("${item.stock} left", style = type.meta, color = Paper.body)
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(RoundedCornerShape(9999.dp))
                .background(if (affordable) Paper.gold else Paper.disabled)
                .clickable(enabled = affordable, onClick = onRedeem),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (affordable) "Redeem" else "Need ${formatPoints(item.pointsCost - coins)} more 🪙",
                style = type.label,
                color = if (affordable) Paper.ink else Paper.body,
            )
        }
    }
}

@Composable
private fun WideRewardRow(item: GoodieItem, coins: Int, onRedeem: () -> Unit) {
    val type = LocalPaperType.current
    val image = productImage(item.id)
    val affordable = coins >= item.pointsCost && item.stock > 0

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Paper.card)
            .border(1.dp, Paper.gold, RoundedCornerShape(16.dp))
            .padding(13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Paper.page),
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) {
                Image(
                    painterResource(image),
                    contentDescription = item.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text("🎫", style = type.display.copy(fontSize = 48.sp))
            }
        }
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Paper.white)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(item.tag, style = type.label, color = Paper.gold)
                }
                Spacer(Modifier.weight(1f))
                Text("${item.stock} left", style = type.meta, color = Paper.body)
            }
            Spacer(Modifier.height(4.dp))
            Text(item.name, style = type.rowTitle, color = Paper.ink)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${formatPoints(item.pointsCost)} 🪙", style = type.monoValue, color = Paper.goldInk)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .height(24.dp)
                        .clip(RoundedCornerShape(9999.dp))
                        .background(if (affordable) Paper.gold else Paper.disabled)
                        .border(1.dp, if (affordable) Paper.gold else Paper.border, RoundedCornerShape(9999.dp))
                        .clickable(enabled = affordable, onClick = onRedeem)
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (affordable) "Redeem" else "Need ${formatPoints(item.pointsCost - coins)} more 🪙",
                        style = type.label,
                        color = if (affordable) Paper.ink else Paper.body,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
