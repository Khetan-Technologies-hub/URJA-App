package com.khetantechnologies.urja.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Window size classes following Material 3 Adaptive Breakpoints across
 * compact phones, standard phones, foldables / portrait tablets, and landscape tablets.
 */
enum class UrjaWindowSizeClass {
    COMPACT_PHONE,   // < 370.dp (iPhone SE, small Android phones)
    PHONE,           // 370.dp .. 599.dp (standard & large phones)
    MEDIUM_TABLET,   // 600.dp .. 839.dp (foldables unfolded, portrait tablets, landscape phones)
    EXPANDED_TABLET, // >= 840.dp (landscape tablets, large iPads, desktop windows)
}

@Immutable
data class UrjaLayoutInfo(
    val screenWidth: Dp,
    val screenHeight: Dp,
    val sizeClass: UrjaWindowSizeClass,
    val isLandscape: Boolean,
    val isTablet: Boolean,
    val useNavigationRail: Boolean,
    val useSplitAuthLayout: Boolean,
    val horizontalPadding: Dp,
    val contentMaxWidth: Dp,
    val formMaxWidth: Dp,
    val twoColOnTablet: Int,
    val catalogColumns: Int,
    val heroBannerHeight: Dp,
    val carouselCardWidth: Dp,
    val compactCarouselCardWidth: Dp,
)

fun computeUrjaLayoutInfo(maxWidth: Dp, maxHeight: Dp): UrjaLayoutInfo {
    val sizeClass = when {
        maxWidth < 370.dp -> UrjaWindowSizeClass.COMPACT_PHONE
        maxWidth < 600.dp -> UrjaWindowSizeClass.PHONE
        maxWidth < 840.dp -> UrjaWindowSizeClass.MEDIUM_TABLET
        else -> UrjaWindowSizeClass.EXPANDED_TABLET
    }
    val isLandscape = maxWidth > maxHeight
    val isTablet = maxWidth >= 600.dp
    // Side rail only on wide landscape screens; a tablet in portrait keeps the phone's bottom
    // bar (Product Owner, 7 Dec 2026, #66 / #120).
    val useNavigationRail = isTablet && isLandscape
    val useSplitAuthLayout = maxWidth >= 700.dp && maxHeight >= 460.dp

    val horizontalPadding = when (sizeClass) {
        UrjaWindowSizeClass.COMPACT_PHONE -> 12.dp
        UrjaWindowSizeClass.PHONE -> 16.dp
        UrjaWindowSizeClass.MEDIUM_TABLET -> 22.dp
        UrjaWindowSizeClass.EXPANDED_TABLET -> 28.dp
    }

    // On tablets the app, rail and bar included, fills the screen edge to edge rather than
    // sitting in a centred column with empty bands either side (#66 / #120).
    val contentMaxWidth = when (sizeClass) {
        UrjaWindowSizeClass.COMPACT_PHONE, UrjaWindowSizeClass.PHONE -> Dp.Unspecified
        UrjaWindowSizeClass.MEDIUM_TABLET, UrjaWindowSizeClass.EXPANDED_TABLET -> Dp.Infinity
    }

    val formMaxWidth = if (isTablet) 540.dp else Dp.Unspecified
    val twoColOnTablet = if (maxWidth >= 600.dp) 2 else 1
    val catalogColumns = when {
        maxWidth >= 960.dp -> 3
        maxWidth >= 600.dp -> 2
        else -> 1
    }

    // Clamp hero height in short landscape windows so users immediately see content below
    val rawHeroHeight = when (sizeClass) {
        UrjaWindowSizeClass.COMPACT_PHONE -> 202.dp
        UrjaWindowSizeClass.PHONE -> 222.dp
        UrjaWindowSizeClass.MEDIUM_TABLET -> 248.dp
        UrjaWindowSizeClass.EXPANDED_TABLET -> 268.dp
    }
    val maxHeroForViewport = (maxHeight * 0.42f).coerceAtLeast(168.dp)
    val heroBannerHeight = minOf(rawHeroHeight, maxHeroForViewport)

    val carouselCardWidth = (maxWidth * 0.78f).coerceIn(244.dp, 326.dp)
    val compactCarouselCardWidth = (maxWidth * 0.72f).coerceIn(228.dp, 292.dp)

    return UrjaLayoutInfo(
        screenWidth = maxWidth,
        screenHeight = maxHeight,
        sizeClass = sizeClass,
        isLandscape = isLandscape,
        isTablet = isTablet,
        useNavigationRail = useNavigationRail,
        useSplitAuthLayout = useSplitAuthLayout,
        horizontalPadding = horizontalPadding,
        contentMaxWidth = contentMaxWidth,
        formMaxWidth = formMaxWidth,
        twoColOnTablet = twoColOnTablet,
        catalogColumns = catalogColumns,
        heroBannerHeight = heroBannerHeight,
        carouselCardWidth = carouselCardWidth,
        compactCarouselCardWidth = compactCarouselCardWidth,
    )
}

val LocalUrjaLayoutInfo = staticCompositionLocalOf {
    computeUrjaLayoutInfo(412.dp, 915.dp)
}

@Composable
fun ProvideUrjaLayoutInfo(
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val info = computeUrjaLayoutInfo(maxWidth = maxWidth, maxHeight = maxHeight)
        CompositionLocalProvider(LocalUrjaLayoutInfo provides info) {
            content()
        }
    }
}

/**
 * Centers content up to [maxWidth] on tablets/large screens while keeping full width on phones.
 */
@Composable
fun AdaptiveCenteredBox(
    modifier: Modifier = Modifier,
    maxWidth: Dp = LocalUrjaLayoutInfo.current.contentMaxWidth,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = if (maxWidth != Dp.Unspecified) {
                Modifier.widthIn(max = maxWidth).fillMaxWidth()
            } else {
                Modifier.fillMaxWidth()
            },
            content = content,
        )
    }
}

/**
 * Renders a list as 1 column on phones and N balanced equal-width columns on tablets/landscape
 * inside any standard [LazyColumn].
 */
fun <T> LazyListScope.adaptiveGridItems(
    items: List<T>,
    columns: Int,
    horizontalSpacing: Dp = 12.dp,
    keyPrefix: String = "grid",
    itemContent: @Composable (T) -> Unit,
) {
    val safeColumns = columns.coerceAtLeast(1)
    if (safeColumns == 1) {
        itemsIndexed(items, key = { idx, _ -> "${keyPrefix}_single_$idx" }) { _, item ->
            itemContent(item)
        }
    } else {
        val rows = items.chunked(safeColumns)
        itemsIndexed(rows, key = { rowIdx, _ -> "${keyPrefix}_row_$rowIdx" }) { _, rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
                verticalAlignment = Alignment.Top,
            ) {
                rowItems.forEach { item ->
                    Box(modifier = Modifier.weight(1f)) {
                        itemContent(item)
                    }
                }
                val emptySlots = safeColumns - rowItems.size
                repeat(emptySlots) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
