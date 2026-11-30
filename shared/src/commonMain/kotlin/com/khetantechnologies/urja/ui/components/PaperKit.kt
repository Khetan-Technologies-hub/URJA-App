package com.khetantechnologies.urja.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key.Companion.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.ui.theme.LocalEraAccent
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.accentFor
import com.khetantechnologies.urja.ui.theme.eraBadge
import com.khetantechnologies.urja.ui.theme.eraChip
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.urja_logo_2027

/** 16dp page margin and 20dp section rhythm, straight from the artboards. */
val PageMargin = 16.dp
val SectionGap = 20.dp

// ---------------------------------------------------------------- chrome

@Composable
fun UrjaHeader(
    era: UrjaEra,
    coins: Int,
    unread: Boolean,
    onCoins: () -> Unit,
    onBell: () -> Unit,
) {
    val type = LocalPaperType.current
    Column(Modifier.fillMaxWidth().background(Paper.page)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(61.dp).padding(horizontal = PageMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painter = painterResource(Res.drawable.urja_logo_2027), contentDescription = "URJA Logo")
            Spacer(Modifier.width(8.dp))
            // The era chip is parchment inside the header, not an accent plate.
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .background(Paper.card)
                    .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = eraChip(era),
                    style = type.label,
                    color = Paper.goldInk,
                )
            }
            Spacer(Modifier.weight(1f))
            CoinsPill(coins = coins, onClick = onCoins)
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(onClick = onBell),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", modifier = Modifier.size(24.dp), tint = Paper.gold)
                if (unread) {
                    Box(
                        modifier = Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = (3).dp)
                            .size(16.dp).clip(CircleShape).background(Paper.live),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "3",
                            style = type.monoCode.copy(fontSize = 11.sp),
                            color = Paper.white,
                        )
                    }
                }
            }
        }
        Hairline(color = Paper.gold)
    }
}

@Composable
private fun CoinsPill(coins: Int, onClick: () -> Unit) {
    val type = LocalPaperType.current
    Row(
        modifier = Modifier
            .height(26.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(Paper.card)
            .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(formatPoints(coins), style = type.monoCode, color = Paper.gold)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Outlined.MonetizationOn, contentDescription = null, modifier = Modifier.size(15.dp), tint = Paper.gold)
    }
}

@Composable
fun UrjaNavBar(
    selected: FestTab,
    onSelect: (FestTab) -> Unit,
) {
    val type = LocalPaperType.current
    // The parchment fills the gesture area too, so no page-coloured strip sits under the bar.
    Column(Modifier.fillMaxWidth().background(Paper.nav).navigationBarsPadding()) {
        Hairline(color = Paper.gold)
        Row(
            Modifier.fillMaxWidth().height(57.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            FestTab.entries.forEach { tab ->
                val active = tab == selected
                Column(
                    // Full-height tap target; padding rather than a 40dp box so neither the
                    // 22dp icon nor the label gets clipped.
                    modifier = Modifier
                        .weight(1f)
                        .height(57.dp)
                        .clickable { onSelect(tab) }
                        .padding(top = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = tabIcon(tab),
                            contentDescription = tab.label,
                            // 21dp keeps each glyph at the 15–19dp the file draws it at.
                            modifier = Modifier.size(21.dp),
                            tint = if (active) Paper.gold else Paper.body,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tab.label,
                        style = type.label,
                        color = if (active) Paper.goldInk else Paper.body,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

fun tabIcon(tab: FestTab): ImageVector = when (tab) {
    FestTab.HOME -> Icons.Outlined.Home
    FestTab.SCHEDULE -> Icons.Outlined.CalendarToday
    FestTab.LIVE -> Icons.Outlined.Sensors
    FestTab.REWARDS -> Icons.Outlined.CardGiftcard
    FestTab.PROFILE -> Icons.Outlined.Person
}

// ---------------------------------------------------------------- headings

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    onHint: (() -> Unit)? = null,
) {
    val type = LocalPaperType.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = type.h2, color = Paper.ink)
        if (hint != null) {
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.clip(RoundedCornerShape(9999.dp)).clickable(enabled = onHint != null) { onHint?.invoke() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(hint, style = type.label, color = Paper.goldInk)
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = Paper.goldInk)
            }
        }
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String, trailing: @Composable (() -> Unit)? = null) {
    val type = LocalPaperType.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, style = type.h1, color = Paper.ink)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = type.meta, color = Paper.body)
        }
        trailing?.invoke()
    }
}

// ---------------------------------------------------------------- primitives

@Composable
fun Hairline(color: Color = Paper.border, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun Perforation(color: Color = Paper.gold, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
        )
    }
}

@Composable
fun EraBadge(era: UrjaEra, modifier: Modifier = Modifier, label: String = eraBadge(era)) {
    val type = LocalPaperType.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9999.dp))
            .background(accentFor(era).fill)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(label, style = type.label.copy(fontSize = 10.sp, letterSpacing = 0.5.sp), color = Paper.white)
    }
}

@Composable
fun Pill(
    text: String,
    background: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    leading: @Composable (() -> Unit)? = null,
) {
    val type = LocalPaperType.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9999.dp))
            .background(background)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, RoundedCornerShape(9999.dp)) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        if (leading != null) Spacer(Modifier.width(5.dp))
        Text(text, style = type.label.copy(fontSize = 10.sp), color = contentColor)
    }
}

@Composable
fun LivePill(label: String = "LIVE") {
    val type = LocalPaperType.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Paper.live)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(Paper.white))
        Spacer(Modifier.width(4.dp))
        Text(label, style = type.label.copy(fontSize = 9.sp, letterSpacing = 0.8.sp), color = Paper.white)
    }
}

@Composable
fun CoinChip(coins: Int, onClick: (() -> Unit)? = null) {
    val type = LocalPaperType.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9999.dp))
            .background(Paper.white)
            .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .height(28.dp)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.MonetizationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = Paper.goldInk)
        Spacer(Modifier.width(5.dp))
        Text(formatPoints(coins), style = type.monoValue.copy(fontSize = 13.sp), color = Paper.ink)
    }
}

@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    background: Color = Paper.card,
    padding: Dp = 16.dp,
    borderColor: Color? = Paper.gold,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, RoundedCornerShape(16.dp)) else Modifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun DarkCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) = PaperCard(modifier, background = Paper.dark, padding = padding, borderColor = Paper.gold, content = content)

@Composable
fun GoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val type = LocalPaperType.current
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(if (enabled) Paper.gold else Paper.disabled)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = Paper.ink)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = type.button, color = if (enabled) Paper.ink else Paper.muted)
    }
}

@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val type = LocalPaperType.current
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(9999.dp))
            .border(1.dp, if (enabled) Paper.gold else Paper.border, RoundedCornerShape(9999.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = Paper.goldInk)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = type.button, color = if (enabled) Paper.ink else Paper.muted)
    }
}

@Composable
fun ProgressPill(
    fraction: Float,
    modifier: Modifier = Modifier,
    track: Color = Paper.darkRaised,
    fill: Color = Paper.gold,
    height: Dp = 8.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(9999.dp))
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height)
                .clip(RoundedCornerShape(9999.dp))
                .background(fill),
        )
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = Paper.goldInk,
    size: Dp = 32.dp,
    background: Color = Color.Transparent,
    bordered: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .then(if (bordered) Modifier.border(1.dp, Paper.gold, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(size * 0.48f), tint = tint)
    }
}

/** Circular era crest — a Cinzel initial on the era accent, used in cards, stamps and badges. */
@Composable
fun EraCrest(era: UrjaEra, size: Dp = 40.dp) {
    val type = LocalPaperType.current
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(accentFor(era).fill),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = era.title.first().toString(),
            style = type.display.copy(fontSize = (size.value * 0.42f).sp),
            color = Paper.white,
        )
    }
}

@Composable
fun FilterChips(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = LocalPaperType.current
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .background(if (active) Paper.dark else Color.Transparent)
                    .border(1.dp, if (active) Paper.dark else Paper.border, RoundedCornerShape(9999.dp))
                    .clickable { onSelect(option) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(option, style = type.label, color = if (active) Paper.page else Paper.body)
            }
        }
    }
}

/** Four 8pt gold corner brackets, as drawn on every hero and camera plate. */
fun Modifier.cornerBrackets(
    color: Color = Paper.gold,
    arm: Dp = 8.dp,
    inset: Dp = 8.dp,
): Modifier = drawWithContent {
    drawContent()
    val a = arm.toPx()
    val i = inset.toPx()
    val stroke = 1.dp.toPx()
    fun corner(x: Float, y: Float, dx: Float, dy: Float) {
        drawLine(color, Offset(x, y), Offset(x + dx * a, y), stroke)
        drawLine(color, Offset(x, y), Offset(x, y + dy * a), stroke)
    }
    corner(i, i, 1f, 1f)
    corner(this.size.width - i, i, -1f, 1f)
    corner(i, this.size.height - i, 1f, -1f)
    corner(this.size.width - i, this.size.height - i, -1f, -1f)
}

@Composable
fun MetaRow(icon: ImageVector, text: String, modifier: Modifier = Modifier, color: Color = Paper.body) {
    val type = LocalPaperType.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp), tint = color)
        Spacer(Modifier.width(5.dp))
        Text(text, style = type.meta, color = color)
    }
}

@Composable
fun LabelValue(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Paper.ink) {
    val type = LocalPaperType.current
    Column(modifier) {
        Text(label, style = type.label.copy(fontSize = 10.sp), color = Paper.muted)
        Spacer(Modifier.height(3.dp))
        Text(value, style = type.monoCode, color = valueColor)
    }
}

/** Full-height overlay used by the three modal frames. */
@Composable
fun PaperSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val type = LocalPaperType.current
    Box(Modifier.fillMaxSize().background(Paper.page)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(57.dp).padding(horizontal = PageMargin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).border(1.dp, Paper.gold, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", modifier = Modifier.size(16.dp), tint = Paper.ink)
                }
                Spacer(Modifier.weight(1f))
                Text("URJA'27", style = type.h2.copy(fontSize = 14.sp), color = Paper.ink)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(32.dp))
            }
            Hairline(color = Paper.gold)
            content()
        }
    }
}

@Composable
fun CenteredEmpty(text: String, modifier: Modifier = Modifier) {
    val type = LocalPaperType.current
    Box(modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = type.meta, color = Paper.muted, textAlign = TextAlign.Center)
    }
}
