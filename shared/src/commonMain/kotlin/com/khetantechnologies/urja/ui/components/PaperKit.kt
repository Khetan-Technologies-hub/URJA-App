package com.khetantechnologies.urja.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.key.Key.Companion.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.ui.theme.CapFontScale
import com.khetantechnologies.urja.ui.theme.LargeText
import com.khetantechnologies.urja.ui.theme.LocalEraAccent
import com.khetantechnologies.urja.ui.theme.isLargeText
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.LocalReducedMotion
import com.khetantechnologies.urja.ui.theme.ReducedMotion
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.Motion
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.ui.theme.accentFor
import com.khetantechnologies.urja.ui.theme.eraBadge
import com.khetantechnologies.urja.ui.theme.eraChip
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.urja_logo_2027
import kotlin.math.roundToInt

/** Adaptive page margin: 16dp on phones, larger on tablets (from the responsive layout info). */
val PageMargin: androidx.compose.ui.unit.Dp
    @androidx.compose.runtime.Composable get() = LocalUrjaLayoutInfo.current.horizontalPadding
val SectionGap = Space.lg

// ---------------------------------------------------------------- chrome

@Composable
fun UrjaHeader(
    era: UrjaEra,
    /** The balance, or null while the server ledger is loading (shown as "…", never a false 0). */
    coins: Int?,
    unread: Boolean,
    onCoins: () -> Unit,
    onBell: () -> Unit,
) {
    val type = LocalPaperType.current
    Column(Modifier.fillMaxWidth().background(Paper.page)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 61.dp).padding(horizontal = PageMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The logo takes what's left and scales down if it must, so the coins pill and the
            // bell keep their width at large text.
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                Image(
                    painter = painterResource(Res.drawable.urja_logo_2027),
                    contentDescription = "URJA Logo",
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    // The row now grows with text, so the logo keeps the 61dp it always had.
                    modifier = Modifier.heightIn(max = 61.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            // The era chip reads the active era's accent so the header itself shifts traditional -> modern.
            val chipAccent = accentFor(era)
//            Box(
//                modifier = Modifier
//                    .height(24.dp)
//                    .clip(RoundedCornerShape(9999.dp))
//                    .background(Paper.card)
//                    .border(1.dp, chipAccent.ink, RoundedCornerShape(9999.dp))
//                    .padding(horizontal = 9.dp),
//                contentAlignment = Alignment.Center,
//            ) {
//                Text(
//                    text = eraChip(era),
//                    style = type.label,
//                    color = chipAccent.ink,
//                )
//            }
            CoinsPill(coins = coins, onClick = onCoins)
            Spacer(Modifier.width(8.dp))
            // The bell draws at 36dp; the touch target is reserved at 48dp around it.
            Box(Modifier.minimumInteractiveComponentSize().size(36.dp), contentAlignment = Alignment.Center) {
                // Clip before clickable so the press ripple stays a circle around the bell
                // instead of a square filling the header cell.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onBell)
                        .semantics { if (unread) stateDescription = "New notifications" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "Open notifications", modifier = Modifier.size(24.dp), tint = Paper.goldInk)
                }
                // A plain dot marks unread. No count, so no digits to clip and nothing to
                // cover on the bell; it sits on the glyph's top-right corner, outside the
                // clipped tap target.
                if (unread) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-6).dp, y = (5.5).dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Paper.live),
                    )
                }
            }
        }
        Hairline(color = Paper.goldInk)
    }
}

@Composable
private fun CoinsPill(coins: Int?, onClick: () -> Unit) {
    val type = LocalPaperType.current
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 26.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(Paper.card)
            .border(1.dp, Paper.goldInk, RoundedCornerShape(9999.dp))
            .clickable(role = Role.Button, onClickLabel = "Open rewards", onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            coins?.let(::formatPoints) ?: "…",
            style = type.monoValue.copy(fontSize = 13.sp),
            color = Paper.goldInk,
            modifier = Modifier.semantics { contentDescription = coins?.let(::coinsLabel) ?: "Loading points" },
        )
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Outlined.MonetizationOn, contentDescription = null, modifier = Modifier.size(15.dp), tint = Paper.goldInk)
    }
}

@Composable
fun UrjaNavBar(
    selected: FestTab,
    onSelect: (FestTab) -> Unit,
) {
    val large = LocalDensity.current.isLargeText
    // The tab whose name is held up full size after a long press (large text only).
    var heldTab by remember { mutableStateOf<FestTab?>(null) }
    // The parchment fills the gesture area too, so no page-coloured strip sits under the bar.
    Column(Modifier.fillMaxWidth().background(Paper.nav).navigationBarsPadding()) {
        Hairline(color = Paper.goldInk)
        Row(
            // At large text the outer gutters shrink so each label gets a few more dp.
            Modifier
                .fillMaxWidth()
                .heightIn(min = 57.dp)
                .padding(horizontal = if (large) 2.dp else 8.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.Top,
        ) {
            val tickMillis = ReducedMotion.duration(Motion.state, LocalReducedMotion.current)
            FestTab.entries.forEach { tab ->
                val active = tab == selected
                // The tick slides open from the centre instead of snapping between tabs; under
                // reduced motion it appears at full width at once.
                val tickWidth by animateDpAsState(
                    targetValue = if (active) 18.dp else 0.dp,
                    animationSpec = tween(tickMillis, easing = Motion.standard),
                    label = "nav-tick-width",
                )
                val tickAlpha by animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = tween(tickMillis, easing = Motion.standard),
                    label = "nav-tick-alpha",
                )
                val ink = if (active) Paper.goldInk else Paper.mutedInk
                Column(
                    // Full-height tap target; padding rather than a 40dp box so neither the
                    // 22dp icon nor the label gets clipped.
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 57.dp)
                        // Clip before clickable so the press ripple is a soft rounded capsule
                        // rather than a full square tab.
                        .padding(horizontal = if (large) 2.dp else 6.dp, vertical = 3.dp)
                        .clip(RoundedCornerShape(Radius.control))
                        // Touch only, and outside the semantics: screen readers already read the
                        // label, and an action they could trigger without a press would never
                        // see the release that hides it.
                        .holdToShowLargeLabel(enabled = large) { holding ->
                            if (holding) heldTab = tab else if (heldTab == tab) heldTab = null
                        }
                        // A tab with a selected state, so readers say "Live, tab, selected".
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) })
                        .padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = tabIcon(tab),
                            // The label below names the tab; naming the icon too reads it twice.
                            contentDescription = null,
                            // 21dp keeps each glyph at the 15–19dp the file draws it at.
                            modifier = Modifier.size(21.dp),
                            // gold on paper is 2.82:1 — the icon shares the label's ink.
                            tint = ink,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    NavLabel(tab.label, ink)
                    Spacer(Modifier.height(3.dp))
                    // A rounded gold capsule, not the hard-edged square bar.
                    Box(
                        Modifier
                            .width(tickWidth)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(Radius.pill))
                            .background(Paper.goldInk.copy(alpha = tickAlpha)),
                    )
                    if (heldTab == tab) LargeTabLabel(tab)
                }
            }
        }
    }
}

/**
 * Calls [onHold] with true once a touch has stayed down for the long-press timeout, and with
 * false when it lifts, is cancelled or the gesture is torn down. It only watches the pointer and
 * never consumes it, so the tab's own click still runs on release: like iOS's Large Content
 * Viewer, lifting the finger selects the tab.
 */
private fun Modifier.holdToShowLargeLabel(enabled: Boolean, onHold: (Boolean) -> Unit): Modifier =
    if (!enabled) {
        this
    } else {
        pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val liftedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    waitForUpOrCancellation()
                    true
                }
                if (liftedEarly == null) {
                    try {
                        onHold(true)
                        waitForUpOrCancellation()
                    } finally {
                        onHold(false)
                    }
                }
            }
        }
    }

/** Test tag on the held-up tab label, which has no other semantics. */
internal const val LARGE_TAB_LABEL_TAG = "large-tab-label"

/**
 * A nav label grows with the user's text size up to [LargeText.NAV_LABEL_MAX_SCALE], then
 * shrinks a step at a time if the word still doesn't fit its tab. It never ellipsizes at the
 * sizes we test; the ellipsis is only a last resort.
 */
@Composable
private fun NavLabel(text: String, color: Color) {
    val type = LocalPaperType.current
    CapFontScale(LargeText.NAV_LABEL_MAX_SCALE) {
        val large = LocalDensity.current.fontScale > 1f
        BasicText(
            text = text,
            // Tracking is the first thing to go when the label grows.
            style = type.eyebrow.copy(fontSize = 9.sp, letterSpacing = if (large) 0.2.sp else 0.8.sp),
            color = { color },
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 9.sp, stepSize = 0.25.sp),
        )
    }
}

/**
 * The tab's name held up full size above the bar while a long press lasts, as iOS's Large
 * Content Viewer does. It is visual only: screen readers already read the label.
 */
@Composable
private fun LargeTabLabel(tab: FestTab) {
    val type = LocalPaperType.current
    val margin = with(LocalDensity.current) { 12.dp.roundToPx() }
    Popup(popupPositionProvider = remember(margin) { AboveAnchor(margin) }) {
        // The tag sits on a wrapper so the label itself can stay hidden from screen readers.
        Box(Modifier.testTag(LARGE_TAB_LABEL_TAG)) {
        Column(
            modifier = Modifier
                .clearAndSetSemantics {}
                .clip(RoundedCornerShape(Radius.plate))
                .background(Paper.ink)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(tabIcon(tab), contentDescription = null, modifier = Modifier.size(40.dp), tint = Paper.page)
            Spacer(Modifier.height(6.dp))
            Text(tab.label, style = type.h2, color = Paper.page, textAlign = TextAlign.Center)
        }
        }
    }
}

/** Centres a popup above its anchor, kept inside the window. */
private class AboveAnchor(private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2)
            .coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
        val y = (anchorBounds.top - popupContentSize.height - margin).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

@Composable
fun UrjaNavigationRail(
    selected: FestTab,
    onSelect: (FestTab) -> Unit,
) {
    NavigationRail(
        containerColor = Paper.nav,
        contentColor = Paper.goldInk,
        header = {
            // Decoration: the header beside the rail already names the logo (Scanner, audit #66).
            Image(
                painter = painterResource(Res.drawable.urja_logo_2027),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
            )
        },
    ) {
        // The five tabs spread evenly down the rail's full height instead of bunching under
        // the logo (Product Owner, #66 / #120).
        FestTab.entries.forEach { tab ->
            val active = tab == selected
            Spacer(Modifier.weight(1f))
            NavigationRailItem(
                selected = active,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = null,
                        modifier = Modifier.size(21.dp),
                    )
                },
                label = { NavLabel(tab.label, if (active) Paper.goldInk else Paper.mutedInk) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = Paper.goldInk,
                    selectedTextColor = Paper.goldInk,
                    unselectedIconColor = Paper.mutedInk,
                    unselectedTextColor = Paper.mutedInk,
                    indicatorColor = Paper.card,
                ),
            )
        }
        Spacer(Modifier.weight(1f))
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
    index: String? = null,
) {
    val type = LocalPaperType.current
    // Title and hint share a line while they fit. When they don't (a long title at 360dp, or
    // large text), the hint drops below rather than squeezing the title.
    SpreadRow(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (index != null) {
                // A visual section number: readers go straight to the heading (TalkBack pass, #123).
                Text(index.uppercase(), style = type.eyebrow, color = Paper.goldInk, modifier = Modifier.semantics { hideFromAccessibility() })
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text,
                style = type.h2,
                color = Paper.ink,
                modifier = Modifier.semantics { heading() },
            )
        }
        if (hint != null) {
            Row(
                modifier = if (onHint != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(9999.dp))
                        .clickable(role = Role.Button, onClick = onHint)
                } else {
                    Modifier
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(hint, style = type.label, color = Paper.goldInk)
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = Paper.goldInk)
            }
        }
    }
}

/**
 * Two buttons side by side, sharing the width. At large text (#84) they stack, full width, so
 * neither label is broken mid-word. Each slot receives the modifier to apply to its button.
 */
@Composable
fun ButtonPair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalDensity.current.isLargeText) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    }
}

/**
 * A picture (or other fixed-size [leading] item) beside its [details] at normal text, and above
 * them at large text (#84), so the details get the full width. [details] receives the modifier
 * to apply to its root: a weight in a row, the full width in a column.
 */
@Composable
fun StackAtLargeText(
    leading: @Composable () -> Unit,
    details: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = Space.sm,
) {
    if (LocalDensity.current.isLargeText) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
            leading()
            details(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(spacing)) {
            leading()
            details(Modifier.weight(1f))
        }
    }
}

/**
 * A leading and a trailing item spread to the two edges of one line, like a `Row` with a
 * weighted spacer between them. When the two don't fit side by side (large text, #84), the
 * trailing item drops to the next line instead of being squeezed to nothing.
 */
@Composable
fun SpreadRow(
    modifier: Modifier = Modifier,
    content: @Composable FlowRowScope.() -> Unit,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Space.xxs),
        itemVerticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun ScreenTitle(title: String, subtitle: String, trailing: @Composable (() -> Unit)? = null) {
    val type = LocalPaperType.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, style = type.h1, color = Paper.ink, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = type.meta, color = Paper.mutedInk)
        }
        trailing?.invoke()
    }
}

// ---------------------------------------------------------------- primitives

/**
 * Press is a 1dp sink, animated over [Motion.press]. An instant jump reads as a repaint; 90ms
 * reads as the surface taking the tap. Under reduced motion nothing moves: the pressed tint each
 * control already draws is the feedback.
 */
@Composable
private fun pressSink(active: Boolean): Dp {
    val reduced = LocalReducedMotion.current
    return animateDpAsState(
        targetValue = if (active && !reduced) 1.dp else 0.dp,
        animationSpec = tween(ReducedMotion.duration(Motion.press, reduced)),
        label = "press-sink",
    ).value
}

/**
 * The loading indicator. It spins normally; under reduced motion it is a still three-quarter
 * ring, so nothing rotates.
 */
@Composable
fun LoadingRing(size: Dp, strokeWidth: Dp, color: Color) {
    if (LocalReducedMotion.current) {
        CircularProgressIndicator(
            progress = { 0.75f },
            modifier = Modifier.size(size),
            strokeWidth = strokeWidth,
            color = color,
            trackColor = Color.Transparent,
        )
    } else {
        CircularProgressIndicator(
            modifier = Modifier.size(size),
            strokeWidth = strokeWidth,
            color = color,
        )
    }
}

@Composable
fun Hairline(color: Color = Paper.border, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun Perforation(color: Color = Paper.goldInk, modifier: Modifier = Modifier) {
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

/**
 * Era chip: 22dp tall at normal text size (grows with large text), 4dp corners, eyebrow label. The label colour comes from the
 * accent's [com.khetantechnologies.urja.ui.theme.EraAccent.onFill] so a lighter fill (VIJAY)
 * can never end up with unreadable white text.
 */
@Composable
fun EraBadge(
    era: UrjaEra,
    modifier: Modifier = Modifier,
    label: String = eraBadge(era),
    current: Boolean = false,
) {
    val type = LocalPaperType.current
    val accent = accentFor(era)
    Box(
        modifier = modifier
            .heightIn(min = 22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(accent.fill)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (current) "$label • NOW" else label,
            style = type.eyebrow.copy(fontSize = 10.sp),
            color = accent.onFill,
            // The era is the point of the badge, so at large text it wraps rather than truncates.
            textAlign = TextAlign.Center,
        )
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
        Text(text, style = type.eyebrow, color = contentColor)
    }
}

@Composable
fun LivePill(label: String = "LIVE") {
    val type = LocalPaperType.current
    // Only the dot pulses — a breathing card reads as a bug, not as a live feed. Under reduced
    // motion the dot stays solid; the red LIVE pill already says it's live.
    val dotAlpha = if (LocalReducedMotion.current) {
        1f
    } else {
        val pulse = rememberInfiniteTransition(label = "live-pulse")
        pulse.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = Motion.standard),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "live-dot",
        ).value
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Paper.live)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(Paper.white.copy(alpha = dotAlpha)))
        Spacer(Modifier.width(4.dp))
        Text(label, style = type.eyebrow.copy(fontSize = 9.sp), color = Paper.white)
    }
}

@Composable
fun CoinChip(coins: Int, onClick: (() -> Unit)? = null) {
    val type = LocalPaperType.current
    Row(
        modifier = Modifier
            .then(if (onClick != null) Modifier.minimumInteractiveComponentSize() else Modifier)
            .clip(RoundedCornerShape(Radius.control))
            .background(Paper.white)
            .border(1.dp, Paper.goldInk, RoundedCornerShape(Radius.control))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 28.dp)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.MonetizationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = Paper.goldInk)
        Spacer(Modifier.width(5.dp))
        Text(
            formatPoints(coins),
            style = type.monoValue.copy(fontSize = 13.sp),
            color = Paper.ink,
            modifier = Modifier.semantics { contentDescription = coinsLabel(coins) },
        )
    }
}

/**
 * The one card. 12dp plate corners, a 1dp rule, and three states:
 * - [selected]: a 2dp ink border instead of a gold hairline
 * - [live]: a 3dp live bar down the left edge
 * - [onClick]: press collapses the card by 1dp and lays a [Paper.press] wash over it
 */
@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    background: Color = Paper.card,
    padding: Dp = Space.card,
    borderColor: Color? = Paper.goldInk,
    selected: Boolean = false,
    live: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(Radius.plate)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset(y = pressSink(pressed))
            .clip(shape)
            .background(background)
            .drawBehind {
                if (live) drawRect(color = Paper.live, size = Size(3.dp.toPx(), size.height))
            }
            .then(
                if (onClick != null) {
                    // clickable merges the card's texts into one stop; the role says it acts.
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .background(if (pressed) Paper.press else Color.Transparent)
            .then(
                if (borderColor != null) {
                    Modifier.border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) Paper.ink else borderColor,
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            )
            .padding(padding),
        content = content,
    )
}

/** The dark scoreboard plate — the visual signature, capped at three per screen. */
@Composable
fun Scoreboard(
    modifier: Modifier = Modifier,
    padding: Dp = Space.card,
    onClick: (() -> Unit)? = null,
    live: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) = PaperCard(
    modifier = modifier,
    background = Paper.dark,
    padding = padding,
    borderColor = Paper.scoreboardRule,
    onClick = onClick,
    live = live,
    content = content,
)

/**
 * Primary action: ink fill, paper label, 8dp corners. States: default, pressed (1dp sink),
 * disabled (grey fill + [Paper.disabledText]) and loading (spinner, width held by the label slot).
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    /**
     * On a [Scoreboard] the ink fill is invisible (1.1:1), so dark surfaces get the gold fill
     * with ink text instead.
     */
    dark: Boolean = false,
) {
    val type = LocalPaperType.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val active = enabled && !loading
    val fill = when {
        !active -> Paper.disabled
        dark -> Paper.gold
        else -> Paper.ink
    }
    val label = when {
        !active -> Paper.disabledText
        dark -> Paper.ink
        else -> Paper.page
    }
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 44.dp)
            .offset(y = pressSink(pressed && active))
            .clip(RoundedCornerShape(Radius.control))
            .background(fill)
            .background(if (pressed && active) Paper.press else Color.Transparent)
            .clickable(
                enabled = active,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            // While loading the label is swapped for a spinner, so the name is kept here.
            .semantics {
                if (loading) {
                    contentDescription = text
                    stateDescription = "Loading"
                }
            }
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            LoadingRing(size = 16.dp, strokeWidth = 2.dp, color = label)
            if (LocalReducedMotion.current) {
                // A still ring alone could read as stuck; the ellipsis says work is under way.
                Spacer(Modifier.width(6.dp))
                Text("…", style = type.button, color = label)
            }
        } else {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = label,
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(text, style = type.button, color = label, textAlign = TextAlign.Center)
        }
    }
}

/** Gold is reserved for the one coin-earning action on a screen. */
@Composable
fun CoinButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val type = LocalPaperType.current
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(if (enabled) Paper.gold else Paper.disabled)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = Paper.ink)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = type.button, color = if (enabled) Paper.ink else Paper.disabledText, textAlign = TextAlign.Center)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    /** On a [Scoreboard] the rule and label switch to the dark-surface alternatives. */
    dark: Boolean = false,
) {
    val type = LocalPaperType.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val content = when {
        !enabled -> Paper.disabledText
        dark -> Paper.page
        else -> Paper.ink
    }
    val stroke = when {
        !enabled -> Paper.border
        dark -> Paper.muted
        else -> Paper.ruleStrong
    }
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 44.dp)
            .offset(y = pressSink(pressed && enabled))
            .clip(RoundedCornerShape(Radius.control))
            .border(1.dp, stroke, RoundedCornerShape(Radius.control))
            .background(if (pressed && enabled) Paper.press else Color.Transparent)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = content,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = type.button, color = content, textAlign = TextAlign.Center)
    }
}

/**
 * Slot meter: ten ticks instead of a progress bar, so a capacity reads as spots taken rather
 * than as a generic loading state. Same call shape as the old ProgressPill.
 */
@Composable
fun SlotMeter(
    fraction: Float,
    modifier: Modifier = Modifier,
    track: Color = Paper.darkRaised,
    fill: Color = Paper.gold,
    height: Dp = 8.dp,
    ticks: Int = 10,
) {
    val filled = (fraction.coerceIn(0f, 1f) * ticks).roundToInt()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(ticks) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(height)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (index < filled) fill else track),
            )
        }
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
            .then(if (bordered) Modifier.border(1.dp, Paper.goldInk, CircleShape) else Modifier),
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
    counts: Map<String, Int>? = null,
) {
    val type = LocalPaperType.current
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            val active = option == selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val count = counts?.get(option)
            Box(
                modifier = Modifier
                    // Draws at 32dp; 48dp is reserved for the touch target.
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 32.dp)
                    .clip(RoundedCornerShape(Radius.control))
                    .background(if (active) Paper.ink else Color.Transparent)
                    .background(if (pressed) Paper.press else Color.Transparent)
                    .border(
                        1.dp,
                        if (active) Paper.ink else Paper.ruleStrong,
                        RoundedCornerShape(Radius.control),
                    )
                    // One filter at a time, so each chip is a radio button with a selected state.
                    .selectable(
                        selected = active,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(option, style = type.label, color = if (active) Paper.page else Paper.ink)
                    if (count != null) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            count.toString(),
                            style = type.monoCode,
                            color = if (active) Paper.page else Paper.ink,
                        )
                    }
                }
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

/**
 * One side of a pick: 8dp corners, ink fill when chosen. Reads on a [Scoreboard] surface.
 */
@Composable
fun PickOption(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val type = LocalPaperType.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(Radius.control)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 36.dp)
            .offset(y = pressSink(pressed))
            .clip(shape)
            .background(if (selected) Paper.ink else Paper.darkRaised)
            .background(if (pressed) Paper.press else Color.Transparent)
            .border(1.dp, if (selected) Paper.ink else Paper.scoreboardRule, shape)
            // One side of a pick: a radio button that says whether it is chosen.
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // A team name is the content of a pick, so it wraps rather than truncates.
        Text(
            label,
            style = type.button.copy(fontSize = 12.sp),
            color = Paper.page,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun MetaRow(icon: ImageVector, text: String, modifier: Modifier = Modifier, color: Color = Paper.mutedInk) {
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
        Text(label.uppercase(), style = type.eyebrow, color = Paper.mutedInk)
        Spacer(Modifier.height(3.dp))
        Text(value, style = type.monoValue, color = valueColor)
    }
}

/** Full-height overlay used by the three modal frames. */
@Composable
fun PaperSheet(
    onDismiss: () -> Unit,
    title: String = "URJA'27",
    content: @Composable ColumnScope.() -> Unit,
) {
    val type = LocalPaperType.current
    // paneTitle makes readers announce the sheet as it opens.
    Box(Modifier.fillMaxSize().background(Paper.pageGradient).semantics { paneTitle = title }) {
        Column(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(width = 32.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Paper.border),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 57.dp).padding(horizontal = PageMargin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CloseButton(onClick = onDismiss)
                Text(
                    title,
                    style = type.h2.copy(fontSize = 14.sp),
                    color = Paper.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Spacer(Modifier.size(48.dp))
            }
            Hairline(color = Paper.goldInk)
            content()
        }
    }
}

/** How a coin balance is read aloud: "1,250 coins" rather than a bare number. */
fun coinsLabel(coins: Int): String = "${formatPoints(coins)} coins"

/**
 * An icon-only control. It draws at [visualSize] but always reserves a 48 x 48dp touch target,
 * and it is announced as a button named [label] ("Back", "Close", "Open notifications").
 */
@Composable
fun IconControl(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(Radius.control),
    background: Color = Color.Transparent,
    borderColor: Color? = Paper.border,
    tint: Color = Paper.ink,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(visualSize)
            .clip(shape)
            .background(background)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(iconSize), tint = tint)
    }
}

/** The back control used at the top of every detail screen. */
@Composable
fun BackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Color.Transparent,
    borderColor: Color? = null,
    tint: Color = Paper.ink,
) = IconControl(
    icon = Icons.AutoMirrored.Outlined.ArrowBack,
    label = "Back",
    onClick = onClick,
    modifier = modifier,
    iconSize = 24.dp,
    background = background,
    borderColor = borderColor,
    tint = tint,
)

/** The round close control on sheets and popups. */
@Composable
fun CloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 32.dp,
    background: Color = Color.Transparent,
    borderColor: Color? = Paper.goldInk,
    tint: Color = Paper.ink,
) = IconControl(
    icon = Icons.Outlined.Close,
    label = "Close",
    onClick = onClick,
    modifier = modifier,
    visualSize = visualSize,
    iconSize = 16.dp,
    shape = CircleShape,
    background = background,
    borderColor = borderColor,
    tint = tint,
)

@Composable
fun CenteredEmpty(text: String, modifier: Modifier = Modifier) {
    val type = LocalPaperType.current
    Column(
        modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("—", style = type.score, color = Paper.mutedInk)
        Spacer(Modifier.height(8.dp))
        Text(text, style = type.meta, color = Paper.mutedInk, textAlign = TextAlign.Center)
    }
}
