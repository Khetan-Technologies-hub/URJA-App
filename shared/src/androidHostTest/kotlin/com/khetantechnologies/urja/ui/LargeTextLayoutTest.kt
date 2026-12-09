package com.khetantechnologies.urja.ui

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.khetantechnologies.urja.TabShell
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.CoinButton
import com.khetantechnologies.urja.ui.components.LARGE_TAB_LABEL_TAG
import com.khetantechnologies.urja.ui.components.FilterChips
import com.khetantechnologies.urja.ui.components.PaperSheet
import com.khetantechnologies.urja.ui.components.PickOption
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.SecondaryButton
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.components.UrjaHeader
import com.khetantechnologies.urja.ui.components.UrjaNavBar
import com.khetantechnologies.urja.ui.components.UrjaNavigationRail
import com.khetantechnologies.urja.ui.screens.AuthSheet
import com.khetantechnologies.urja.ui.screens.EraDetailScreen
import com.khetantechnologies.urja.ui.screens.FestModalSheet
import com.khetantechnologies.urja.ui.screens.FullScreenStream
import com.khetantechnologies.urja.ui.screens.HomeScreen
import com.khetantechnologies.urja.ui.screens.LegendDetailPopup
import com.khetantechnologies.urja.ui.screens.LegendDetailScreen
import com.khetantechnologies.urja.ui.screens.VenueDetailPopup
import com.khetantechnologies.urja.ui.screens.LiveScreen
import com.khetantechnologies.urja.ui.screens.LiveStreamScreen
import com.khetantechnologies.urja.ui.screens.MatchDetailScreen
import com.khetantechnologies.urja.ui.screens.PredictMatchScreen
import com.khetantechnologies.urja.ui.screens.ProfileScreen
import com.khetantechnologies.urja.ui.screens.ProfileSetupScreen
import com.khetantechnologies.urja.ui.screens.RewardsScreen
import com.khetantechnologies.urja.ui.screens.ScheduleScreen
import com.khetantechnologies.urja.ui.screens.SportDetailScreen
import com.khetantechnologies.urja.ui.screens.VenueCheckInScreen
import com.khetantechnologies.urja.ui.screens.VenueDetailScreen
import com.khetantechnologies.urja.ui.theme.CapFontScale
import com.khetantechnologies.urja.ui.theme.ProvideUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.UrjaTheme
import com.khetantechnologies.urja.ui.theme.forText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Ticket #84: every screen stays usable at 200% text size (Android's largest font size) on a
 * 360dp-wide phone, in landscape and on a tablet. A text is "clipped" when its laid-out text
 * doesn't fit the space it was given (cut off, or squeezed into a fixed-height box).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h1280dp")
class LargeTextLayoutTest {

    @get:Rule
    val compose = createComposeRule()

    private val store = UrjaAppStore().also {
        runBlocking {
            it.loadInitialData()
            it.signInWithDemoAccount()
        }
    }

    private val matchId get() = store.matches.first().id

    private companion object {
        /** Past Android's 400 ms default long-press timeout. */
        const val LONG_PRESS_MS = 800L
    }

    /**
     * Texts allowed to truncate with an ellipsis: team names and codes in a score row, where
     * the score must stay on one line. Readers still get the full name from the semantics.
     */
    private val allowedTruncations: Set<String> by lazy {
        store.matches.flatMap { listOf(it.teamA, it.teamB) }.toSet()
    }

    private fun show(
        width: Dp = 360.dp,
        height: Dp = 780.dp,
        fontScale: Float = 2f,
        content: @Composable () -> Unit,
    ) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            // Reduced motion stills the pulses and spinners, so the test clock can go idle.
            UrjaTheme(era = UrjaEra.AADI, reducedMotion = true) {
                Box(Modifier.size(width, height)) {
                    ProvideUrjaLayoutInfo { content() }
                }
            }
        }
    }

    private fun clippedTexts(): List<String> {
        val texts = compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        return texts.mapNotNull { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.firstOrNull() ?: return@mapNotNull null
            val text = layout.layoutInput.text.text
            val widest = (0 until layout.lineCount).maxOfOrNull { layout.getLineRight(it) - layout.getLineLeft(it) } ?: 0f
            val detail = "'$text' box=${layout.size} line=${widest.toInt()}x${layout.getLineBottom(layout.lineCount - 1).toInt()}"
            detail.takeIf { layout.isClipped() && text !in allowedTruncations }
        }
    }

    /**
     * Cut off or squeezed: a line is wider than the text's box, the lines are taller than it,
     * lines were dropped for an ellipsis, or a word was split across two lines because its box
     * was squeezed narrower than the word. Paragraph width alone isn't used: centred or
     * unbounded text reports the full constraint width even when every line fits.
     */
    private fun TextLayoutResult.isClipped(): Boolean {
        val slack = 1f
        val widest = (0 until lineCount).maxOfOrNull { getLineRight(it) - getLineLeft(it) } ?: 0f
        val tallest = if (lineCount == 0) 0f else getLineBottom(lineCount - 1)
        val text = layoutInput.text.text
        val splitWord = (0 until lineCount - 1).any { line ->
            val end = getLineEnd(line)
            end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
        }
        return splitWord ||
            multiParagraph.didExceedMaxLines ||
            widest > size.width + slack ||
            tallest > size.height + slack
    }

    private fun assertNothingClipped(screen: String) {
        compose.waitForIdle()
        val clipped = clippedTexts()
        assertTrue("$screen clips text at 200%: $clipped", clipped.isEmpty())
    }

    // ------------------------------------------------------------ chrome and controls

    @Test
    fun navBarLabelsFitAt200PercentOn360dp() {
        show { UrjaNavBar(selected = FestTab.SCHEDULE, onSelect = {}) }

        assertNothingClipped("Bottom nav")
        FestTab.entries.forEach { compose.onNodeWithText(it.label).assertExists() }
        compose.onNodeWithText("Schedule")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsSelected()
    }

    @Test
    fun holdingATabShowsItsNameLargeUntilRelease() {
        var selected = FestTab.HOME
        show(fontScale = 2f) { UrjaNavBar(selected = FestTab.HOME, onSelect = { selected = it }) }

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Rewards").performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(LONG_PRESS_MS)
        compose.onNodeWithTag(LARGE_TAB_LABEL_TAG).assertExists()

        compose.onNodeWithText("Rewards").performTouchInput { up() }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(LARGE_TAB_LABEL_TAG).assertDoesNotExist()
        // Lifting the finger selects the tab, as on iOS.
        assertEquals(FestTab.REWARDS, selected)
    }

    @Test
    fun aShortTapNeverShowsTheLargeLabel() {
        show(fontScale = 2f) { UrjaNavBar(selected = FestTab.HOME, onSelect = {}) }

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Rewards").performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Rewards").performTouchInput { up() }
        compose.mainClock.advanceTimeBy(LONG_PRESS_MS)
        compose.onNodeWithTag(LARGE_TAB_LABEL_TAG).assertDoesNotExist()
    }

    @Test
    fun theLargeLabelIsNeverAScreenReaderAction() {
        // Readers already hear the label. An action they could run without a press would show
        // the popup with no release to hide it (review of #119).
        val longPress = SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)
        show(fontScale = 2f) { UrjaNavBar(selected = FestTab.HOME, onSelect = {}) }

        FestTab.entries.forEach { compose.onNodeWithText(it.label).assert(!longPress) }
    }

    @Test
    fun holdingATabAtNormalTextShowsNothing() {
        show(fontScale = 1f) { UrjaNavBar(selected = FestTab.HOME, onSelect = {}) }

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Rewards").performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(LONG_PRESS_MS)
        compose.onNodeWithTag(LARGE_TAB_LABEL_TAG).assertDoesNotExist()
        compose.onNodeWithText("Rewards").performTouchInput { up() }
    }

    @Test
    fun navRailLabelsFitAt200Percent() {
        show(width = 800.dp, height = 1280.dp) {
            UrjaNavigationRail(selected = FestTab.LIVE, onSelect = {})
        }
        assertNothingClipped("Navigation rail")
    }

    @Test
    fun headerAndSheetTitleFitAt200Percent() {
        show {
            Column {
                UrjaHeader(era = UrjaEra.VIJAY, coins = 12_450, unread = true, onCoins = {}, onBell = {})
                PaperSheet(onDismiss = {}, title = "Offline verification") {}
            }
        }
        assertNothingClipped("Header and sheet")
    }

    @Test
    fun buttonsGrowAndWrapAt200Percent() {
        show {
            Column {
                PrimaryButton(text = "Simulate Final Result & Auto-Grade", onClick = {}, modifier = Modifier.width(320.dp))
                SecondaryButton(text = "Watch the live stream", onClick = {}, modifier = Modifier.width(320.dp))
                CoinButton(text = "Claim 150 coins at the venue", onClick = {}, modifier = Modifier.width(320.dp))
                PickOption(label = "Punjab Warriors", selected = true, modifier = Modifier.width(150.dp), onClick = {})
                FilterChips(options = listOf("All", "Cricket", "Kabaddi"), selected = "All", onSelect = {})
            }
        }
        assertNothingClipped("Buttons and chips")

        val button = compose.onNodeWithText("Simulate Final Result & Auto-Grade").getUnclippedBoundsInRoot()
        assertTrue("The primary button should grow past 44dp", button.height > 44.dp)
    }

    @Test
    fun forTextScalesWithTheTextSizeAndRespectsItsLimit() {
        var normal = 0.dp
        var large = 0.dp
        var capped = 0.dp
        var cappedScale = 0f
        show(fontScale = 2f) {
            large = 100.dp.forText()
            capped = 100.dp.forText(maxScale = 1.5f)
            CapFontScale(1.5f) { cappedScale = LocalDensity.current.fontScale }
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
                normal = 100.dp.forText()
            }
        }
        compose.waitForIdle()
        assertEquals(100.dp, normal)
        assertEquals(200.dp, large)
        assertEquals(150.dp, capped)
        assertEquals(1.5f, cappedScale)
    }

    // ------------------------------------------------------------ tab screens

    @Test
    fun homeAt200Percent() {
        show { HomeScreen(store = store, onTab = {}, onModal = {}) }
        assertNothingClipped("Home")
    }

    @Test
    fun scheduleAt200Percent() {
        show { ScheduleScreen(store = store, onModal = {}) }
        assertNothingClipped("Schedule")
    }

    // ------------------------------------------------------------ Accessibility Scanner (audit #66)

    /** Image descriptions that only repeat a text already on screen, which Scanner flags as duplicates. */
    private fun imagesRepeatingText(): List<String> {
        val nodes = compose.onAllNodes(SemanticsMatcher("any") { true }).fetchSemanticsNodes()
        val texts = nodes.flatMap { n -> n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().map { t -> t.text } }.toSet()
        return nodes.flatMap { n -> n.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty() }
            .filter { it in texts }
    }

    /** Buttons a reader can't tell apart: the same name on more than one clickable item. */
    private fun repeatedButtonNames(): List<String> {
        val buttons = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes()
        val names = buttons.map { n ->
            n.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.joinToString()
                ?: n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().joinToString { t -> t.text }
        }
        return names.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.toList()
    }

    /**
     * WCAG 2.5.3 (label in name): a button whose spoken name differs from its visible text must
     * start with that text, so voice-control users can say what they see. Review of PR #122 found
     * "Check in, …" on a button showing "Check-In".
     */
    private fun namesNotStartingWithLabel(): List<String> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes().mapNotNull { n ->
            val name = n.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.joinToString()
                ?: return@mapNotNull null
            val label = n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().joinToString { t -> t.text }
            "'$name' shows '$label'".takeIf { label.isNotBlank() && !name.lowercase().startsWith(label.lowercase()) }
        }

    @Test
    fun liveCardButtonsNameTheirMatch() {
        show(fontScale = 1f, height = 4000.dp) { LiveScreen(store = store, onModal = {}) }
        assertTrue("Live repeats button names: ${repeatedButtonNames()}", repeatedButtonNames().isEmpty())
        assertTrue("Spoken names don't start with the visible label: ${namesNotStartingWithLabel()}", namesNotStartingWithLabel().isEmpty())
    }

    @Test
    fun scheduleTicketButtonsNameTheirMatch() {
        show(fontScale = 1f, height = 4000.dp) { ScheduleScreen(store = store, onModal = {}) }
        assertTrue("Schedule repeats button names: ${repeatedButtonNames()}", repeatedButtonNames().isEmpty())
        assertTrue("Spoken names don't start with the visible label: ${namesNotStartingWithLabel()}", namesNotStartingWithLabel().isEmpty())
    }

    /** On a landscape tablet the Live hero is capped, so the match cards show without scrolling (#66 / #120). */
    @Test
    fun liveHeroIsCappedOnALandscapeTablet() {
        show(fontScale = 1f, width = 1280.dp, height = 800.dp) { LiveScreen(store = store, onModal = {}) }
        val hero = compose.onNodeWithTag("live-hero").getUnclippedBoundsInRoot()
        val tall = hero.bottom - hero.top
        assertTrue("Hero is $tall tall on an 800 dp screen: expected at most half", tall <= 400.dp)
    }

    @Test
    fun liveHeroKeepsItsShapeOnAPhone() {
        show(fontScale = 1f) { LiveScreen(store = store, onModal = {}) }
        val hero = compose.onNodeWithTag("live-hero").getUnclippedBoundsInRoot()
        val ratio = (hero.right - hero.left).value / (hero.bottom - hero.top).value
        assertTrue("Phone hero ratio $ratio: expected 16:9", ratio in 1.76f..1.79f)
    }

    /** #120: the real tab shell puts a bottom bar under a portrait tablet's content. */
    @Test
    fun tabletPortraitShellHasABottomBar() {
        show(fontScale = 1f, width = 800.dp, height = 1280.dp) { TabShell(store, rememberSaveableStateHolder()) }
        val home = compose.onNodeWithText("Home").getUnclippedBoundsInRoot()
        val profile = compose.onNodeWithText("Profile").getUnclippedBoundsInRoot()
        assertTrue("Home tab at ${home.top}: expected in the bottom bar", home.top > 1180.dp)
        assertTrue("Tabs should share one row: Home ${home.top}, Profile ${profile.top}", home.top == profile.top)
    }

    /** #120: the real tab shell puts a full-height rail at the left edge of a landscape tablet. */
    @Test
    fun tabletLandscapeShellHasASideRail() {
        show(fontScale = 1f, width = 1280.dp, height = 800.dp) { TabShell(store, rememberSaveableStateHolder()) }
        val home = compose.onNodeWithText("Home").getUnclippedBoundsInRoot()
        val profile = compose.onNodeWithText("Profile").getUnclippedBoundsInRoot()
        assertTrue("Home tab at x=${home.left}: expected in a rail at the left edge", home.right < 100.dp)
        assertTrue("Tabs should share one column: Home ${home.left}, Profile ${profile.left}", home.left == profile.left)
        assertTrue("Profile tab at ${profile.bottom}: expected near the bottom of the rail", profile.bottom > 640.dp)
    }

    /** Product Owner (#66 / #120): the rail's tabs spread over its full height, not bunched at the top. */
    @Test
    fun railTabsSpreadOverItsFullHeight() {
        show(fontScale = 1f, width = 1280.dp, height = 800.dp) {
            UrjaNavigationRail(selected = FestTab.HOME, onSelect = {})
        }
        val home = compose.onNodeWithText("Home").getUnclippedBoundsInRoot()
        val profile = compose.onNodeWithText("Profile").getUnclippedBoundsInRoot()
        assertTrue("Home label at ${home.top}: expected a gap under the logo", home.top > 100.dp)
        assertTrue("Profile label at ${profile.bottom}: expected in the bottom fifth", profile.bottom > 640.dp)
    }

    @Test
    fun railBesideHeaderNamesTheLogoOnce() {
        show(fontScale = 1f, width = 800.dp) {
            Row {
                UrjaNavigationRail(selected = FestTab.HOME, onSelect = {})
                UrjaHeader(era = UrjaEra.AADI, coins = 100, unread = false, onCoins = {}, onBell = {})
            }
        }
        val logos = compose.onAllNodes(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("URJA Logo")),
        ).fetchSemanticsNodes().size
        assertTrue("The logo is named $logos times", logos == 1)
    }

    @Test
    fun legendPhotoIsNotNamedLikeItsHeading() {
        show(fontScale = 1f) { LegendDetailPopup(store.legends.first(), onClose = {}) }
        assertTrue("Images repeat on-screen text: ${imagesRepeatingText()}", imagesRepeatingText().isEmpty())
    }

    @Test
    fun venuePhotoIsNotNamedLikeItsHeading() {
        show(fontScale = 1f) { VenueDetailPopup(store.venues.first(), onClose = {}) }
        assertTrue("Images repeat on-screen text: ${imagesRepeatingText()}", imagesRepeatingText().isEmpty())
    }

    @Test
    fun rewardPhotosAreNotNamedLikeTheirTitles() {
        show(fontScale = 1f) { RewardsScreen(store = store, onModal = {}) }
        assertTrue("Images repeat on-screen text: ${imagesRepeatingText()}", imagesRepeatingText().isEmpty())
    }

    @Test
    fun passportStampsReadAsOneItemEach() {
        show(fontScale = 1f) { ProfileScreen(store = store, onModal = {}) }
        val lone = SemanticsMatcher(
            description = "a lone stamp state",
            matcher = { node ->
                val words = node.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().map { t -> t.text } +
                    node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty()
                words.isNotEmpty() && words.all { it in setOf("Verified", "Locked", "VERIFIED OFFLINE", "LOCKED") }
            },
        )
        val count = compose.onAllNodes(lone).fetchSemanticsNodes().size
        assertTrue("Passport has $count reader items that only say a stamp's state", count == 0)
    }

    /**
     * TalkBack pass (#123): texts a screen reader reaches. Decorative copies of other text are
     * hidden with hideFromAccessibility(), which keeps them in the layout checks above.
     */
    private fun readerTexts(): List<String> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .filterNot { n -> SemanticsProperties.HideFromAccessibility in n.config }
            .flatMap { n -> n.config[SemanticsProperties.Text].map { t -> t.text } }

    /** Initials badges ("TI", "AG") repeated the name read right after them. */
    private fun initialsReadAloud() = readerTexts().filter { it.matches(Regex("[A-Z]{1,2}")) }

    @Test
    fun liveScoreLinesDontReadTeamInitials() {
        show(fontScale = 1f, height = 4000.dp) { LiveScreen(store = store, onModal = {}) }
        assertTrue("Live reads initials: ${initialsReadAloud()}", initialsReadAloud().isEmpty())
    }

    @Test
    fun profileAvatarDoesntReadInitials() {
        show(fontScale = 1f) { ProfileScreen(store = store, onModal = {}) }
        assertTrue("Profile reads initials: ${initialsReadAloud()}", initialsReadAloud().isEmpty())
    }

    /** Section numbers ("01") were read as items of their own before each heading. */
    @Test
    fun sectionNumbersAreNotRead() {
        show(fontScale = 1f) { SectionTitle("Evolution of Sports", index = "01", hint = "4 Eras of India") }
        assertEquals(listOf("Evolution of Sports", "4 Eras of India"), readerTexts())
    }

    /** "CHAPTER I" repeated "CHAPTER 1 OF 4" just above it. */
    @Test
    fun eraChapterIsReadOnce() {
        show(fontScale = 1f) { EraDetailScreen(era = UrjaEra.AADI, store = store, onBack = {}) }
        val chapters = readerTexts().filter { it.startsWith("CHAPTER") }
        assertEquals("Chapter lines read: $chapters", listOf("CHAPTER 1 OF 4"), chapters)
    }

    /** Each alert switch reads its title and description; the texts beside it were read again. */
    @Test
    fun notificationSwitchesAreReadOnce() {
        show(fontScale = 1f, height = 4000.dp) {
            AnimatedVisibility(visible = true) { FestModalSheet(FestModal.NOTIFICATIONS, store, onClose = {}) }
        }
        val repeated = readerTexts().filter { it in setOf("Match starting", "Kickoff and start-time reminders") }
        assertTrue("Notification titles read beside their switch: $repeated", repeated.isEmpty())
    }

    /**
     * TalkBack pass (#123): two reward cards side by side were read line by line across both cards,
     * so a price was heard next to the other card's name. Each card is its own traversal group.
     */
    @Test
    fun rewardCardsAreReadOneCardAtATime() {
        show(fontScale = 1f, height = 4000.dp) { RewardsScreen(store = store, onModal = {}) }
        fun texts(n: SemanticsNode): List<String> =
            n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().map { it.text } + n.children.flatMap(::texts)
        val stock = compose.onAllNodes(SemanticsMatcher("stock line") { n ->
            n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().any { it.text.endsWith(" LEFT") }
        }, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("No reward cards rendered", stock.isNotEmpty())
        val shared = stock.mapNotNull { n ->
            var group = n.parent
            while (group != null && group.config.getOrElse(SemanticsProperties.IsTraversalGroup) { false } != true) group = group.parent
            val inGroup = group?.let { g -> texts(g).count { it.endsWith(" LEFT") } } ?: Int.MAX_VALUE
            texts(n).first().takeIf { inGroup != 1 }
        }
        assertTrue("Stock lines not in a card of their own: $shared", shared.isEmpty())
    }

    /** Accessibility Scanner (audit #66): a lone "IST" on every slot was flagged as a duplicate description. */
    @Test
    fun scheduleReadsEachTimeAsOneItem() {
        show(fontScale = 1f) { ScheduleScreen(store = store, onModal = {}) }
        val loneIst = SemanticsMatcher(
            description = "reads only 'IST'",
            matcher = { node -> node.config.getOrElseNullable(SemanticsProperties.Text) { null }?.map { text -> text.text } == listOf("IST") },
        )
        val count = compose.onAllNodes(loneIst).fetchSemanticsNodes().size
        assertTrue("Schedule has $count reader items that only say 'IST'", count == 0)
    }

    @Test
    fun liveAt200Percent() {
        show { LiveScreen(store = store, onModal = {}) }
        assertNothingClipped("Live")
    }

    @Test
    fun rewardsAt200Percent() {
        show { RewardsScreen(store = store, onModal = {}) }
        assertNothingClipped("Rewards")
    }

    @Test
    fun profileAt200Percent() {
        show { ProfileScreen(store = store, onModal = {}) }
        assertNothingClipped("Profile")
    }

    @Test
    fun signInSheetAt200Percent() {
        val signedOut = UrjaAppStore().also { runBlocking { it.loadInitialData() } }
        show { AuthSheet(store = signedOut) }
        assertNothingClipped("Sign-in sheet")
    }

    @Test
    fun profileSetupAt200Percent() {
        show { ProfileSetupScreen(store = store, required = false) }
        assertNothingClipped("Profile setup")
    }

    /** #128: Match detail reads each side once, name before score, and the score as it's said. */
    @Test
    fun matchDetailReadsEachTeamOnceNameBeforeScore() {
        show(fontScale = 1f) { MatchDetailScreen(matchId = "m_cric_live", store = store, onBack = {}) }
        compose.onNode(hasContentDescription("TIET Patiala, 164 for 4")).assertExists()
        compose.onNode(hasContentDescription("PEC Chandigarh, 138 for 6")).assertExists()
        val spoken = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
            .fetchSemanticsNodes()
            .flatMap { it.config[SemanticsProperties.ContentDescription] }
        assertTrue("A score is still read with a slash: $spoken", spoken.none { it.contains("164/4") || it.contains("138/6") })
        // No node readers can reach still carries the written score or the short code.
        val readable = SemanticsMatcher.keyNotDefined(SemanticsProperties.HideFromAccessibility)
        val leaked = compose.onAllNodes(readable and (hasText("164/4", substring = true) or hasText("TIET")))
            .fetchSemanticsNodes()
            .map { it.config.getOrElse(SemanticsProperties.Text) { emptyList() } }
        assertTrue("Readers still get the written score or short code: $leaked", leaked.isEmpty())
        // The hidden texts still lay out, so the 200% clipping and split-word checks measure them.
        compose.onAllNodes(
            hasText("164/4") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true,
        ).onFirst().assertExists()
    }

    /** #128: the Live cards read "164 for 4", never "164 slash 4". */
    @Test
    fun liveScoresReadAsRunsForWickets() {
        show(fontScale = 1f, height = 4000.dp) { LiveScreen(store = store, onModal = {}) }
        compose.onAllNodes(hasText("164 for 4"), useUnmergedTree = true).onFirst().assertExists()
        compose.onAllNodes(hasText("138 for 6"), useUnmergedTree = true).onFirst().assertExists()
        assertEquals(0, compose.onAllNodes(hasText("164/4", substring = true)).fetchSemanticsNodes().size)
    }

    /**
     * #127: each Profile setup field is one edit box that carries its visible label as well as its
     * value or hint. The label isn't a separate item, so it isn't read twice. (TalkBack speaks the
     * value first, then "Edit box", then the label.)
     */
    @Test
    fun profileSetupFieldsReadTheirLabelAndValue() {
        show(fontScale = 1f) { ProfileSetupScreen(store = store, required = false) }
        val labels = listOf("ROLL NUMBER", "BRANCH", "COLLEGE", "PHONE NUMBER")
        val fields = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText)).fetchSemanticsNodes()
        labels.forEach { label ->
            val field = fields.singleOrNull { node ->
                node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.firstOrNull()?.text == label
            }
            assertTrue("No edit box is named '$label': ${fields.map { it.config }}", field != null)
            // The label is part of the edit box, never a node of its own.
            assertEquals(1, compose.onAllNodesWithText(label).fetchSemanticsNodes().size)
        }
        val roll = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText) and hasText("ROLL NUMBER"))
        roll.performTextReplacement("100000001")
        val node = roll.fetchSemanticsNode()
        assertEquals("100000001", node.config[SemanticsProperties.EditableText].text)
        assertEquals("ROLL NUMBER", node.config[SemanticsProperties.Text].first().text)
    }

    // ------------------------------------------------------------ detail screens

    @Test
    fun matchDetailAt200Percent() {
        show { MatchDetailScreen(matchId = matchId, store = store, onBack = {}) }
        assertNothingClipped("Match detail")
    }

    /**
     * Team names are exempt from the clipping check (they may ellipsize in one-line score rows),
     * but match detail wraps them under the score, so a word must never break mid-word there.
     * Audit #66 found "PEC Chandigarh" splitting as "Chandiga / rh" on a Galaxy A15 at 200%.
     */
    /** Offline verification, notifications and the ticket stub: audit #66 found the stub's pill and pass code split. */
    @Test
    fun festSheetsAt200Percent() {
        var modal by mutableStateOf(FestModal.entries.first())
        show { AnimatedVisibility(visible = true) { FestModalSheet(modal, store, onClose = {}) } }
        FestModal.entries.forEach {
            modal = it
            assertNothingClipped("$it sheet")
        }
    }

    @Test
    fun matchDetailNeverSplitsATeamNameWordAt200Percent() {
        var shown by mutableStateOf(store.matches.first().id)
        show { MatchDetailScreen(matchId = shown, store = store, onBack = {}) }
        val split = store.matches.flatMap { match ->
            shown = match.id
            compose.waitForIdle()
            splitTexts().filter { it in setOf(match.teamA, match.teamB) }
        }
        assertTrue("Match detail splits a team name mid-word at 200%: $split", split.isEmpty())
    }

    /** Texts with a word broken across two lines, team names included. */
    private fun splitTexts(): List<String> =
        compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true,
        ).fetchSemanticsNodes().mapNotNull { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.firstOrNull() ?: return@mapNotNull null
            val text = layout.layoutInput.text.text
            text.takeIf {
                (0 until layout.lineCount - 1).any { line ->
                    val end = layout.getLineEnd(line)
                    end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
                }
            }
        }

    @Test
    fun predictMatchAt200Percent() {
        show { PredictMatchScreen(matchId = matchId, store = store, onBack = {}) }
        assertNothingClipped("Predict match")
    }

    @Test
    fun venueCheckInAt200Percent() {
        show { VenueCheckInScreen(matchId = matchId, store = store, onBack = {}) }
        assertNothingClipped("Venue check-in")
    }

    @Test
    fun liveStreamAt200Percent() {
        show { LiveStreamScreen(matchId = matchId, store = store, onBack = {}, onFullScreen = {}) }
        assertNothingClipped("Live stream")
    }

    /** #121: the full-screen stream on a phone turned sideways, with its labelled 48 dp control. */
    @Test
    fun fullScreenStreamInPhoneLandscapeAt200Percent() {
        var exited = false
        show(width = 780.dp, height = 360.dp) {
            FullScreenStream(matchId = matchId, store = store, onExit = { exited = true })
        }
        assertNothingClipped("Full-screen stream")

        val exit = compose.onNodeWithContentDescription("Exit full screen")
        val bounds = exit.getUnclippedBoundsInRoot()
        assertTrue("Exit full screen is under 48 dp", bounds.width >= 48.dp && bounds.height >= 48.dp)
        exit.performClick()
        assertTrue(exited)
    }

    @Test
    fun liveStreamHasAFullScreenButton() {
        var opened = false
        show(fontScale = 1f) {
            LiveStreamScreen(matchId = matchId, store = store, onBack = {}, onFullScreen = { opened = true })
        }
        val button = compose.onNodeWithContentDescription("Full screen")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        val bounds = button.getUnclippedBoundsInRoot()
        assertTrue("Full screen is under 48 dp", bounds.width >= 48.dp && bounds.height >= 48.dp)
        button.performClick()
        assertTrue(opened)
    }

    @Test
    fun eraDetailsAt200Percent() {
        var era by mutableStateOf(UrjaEra.AADI)
        show { EraDetailScreen(era = era, store = store, onBack = {}) }
        UrjaEra.entries.forEach {
            era = it
            assertNothingClipped("Era detail ${it.name}")
        }
    }

    @Test
    fun sportDetailAt200Percent() {
        show { SportDetailScreen(sportId = store.aadiSports.first().id, store = store, onBack = {}) }
        assertNothingClipped("Sport detail")
    }

    @Test
    fun legendDetailAt200Percent() {
        show { LegendDetailScreen(legendId = store.legends.first().id, store = store, onBack = {}) }
        assertNothingClipped("Legend detail")
    }

    @Test
    fun venueDetailAt200Percent() {
        show { VenueDetailScreen(venueId = store.venues.first().id, store = store, onBack = {}) }
        assertNothingClipped("Venue detail")
    }

    // ------------------------------------------------------------ other window sizes

    @Test
    fun landscapePhoneAt200Percent() {
        var tab by mutableStateOf(FestTab.HOME)
        show(width = 780.dp, height = 360.dp) { tabScreen(tab) }
        FestTab.entries.forEach {
            tab = it
            assertNothingClipped("Landscape ${it.label}")
        }
    }

    @Test
    fun portraitTabletAt200Percent() {
        var tab by mutableStateOf(FestTab.HOME)
        show(width = 800.dp, height = 1280.dp) { tabScreen(tab) }
        FestTab.entries.forEach {
            tab = it
            assertNothingClipped("Tablet ${it.label}")
        }
    }

    @Test
    fun normalTextClipsNothingEither() {
        var tab by mutableStateOf(FestTab.HOME)
        show(fontScale = 1f) { tabScreen(tab) }
        FestTab.entries.forEach {
            tab = it
            compose.waitForIdle()
            assertFalse("${it.label} clips at 100%: ${clippedTexts()}", clippedTexts().isNotEmpty())
        }
    }

    @Composable
    private fun tabScreen(tab: FestTab) = when (tab) {
        FestTab.HOME -> HomeScreen(store = store, onTab = {}, onModal = {})
        FestTab.SCHEDULE -> ScheduleScreen(store = store, onModal = {})
        FestTab.LIVE -> LiveScreen(store = store, onModal = {})
        FestTab.REWARDS -> RewardsScreen(store = store, onModal = {})
        FestTab.PROFILE -> ProfileScreen(store = store, onModal = {})
    }
}
