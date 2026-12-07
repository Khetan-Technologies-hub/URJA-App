package com.khetantechnologies.urja.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.ui.theme.UrjaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Ticket #83: the shared controls in PaperKit tell TalkBack/VoiceOver what they are (role) and
 * what they do (name), and reserve a 48 x 48dp touch target.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaperKitSemanticsTest {

    @get:Rule
    val compose = createComposeRule()

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)
    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        UrjaTheme(era = UrjaEra.AADI) { content() }
    }

    @Test
    fun primaryButtonIsANamedButton() {
        var clicks = 0
        show { PrimaryButton(text = "Join team", onClick = { clicks++ }) }

        compose.onNodeWithText("Join team")
            .assert(hasRole(Role.Button))
            .assertHasClickAction()
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun loadingPrimaryButtonKeepsItsNameAndSaysLoading() {
        show { PrimaryButton(text = "Sign in", onClick = {}, loading = true) }

        compose.onNodeWithContentDescription("Sign in")
            .assert(hasRole(Role.Button))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Loading"))
            .assertIsNotEnabled()
    }

    @Test
    fun secondaryAndCoinButtonsAreNamedButtons() {
        show {
            androidx.compose.foundation.layout.Column {
                SecondaryButton(text = "Watch stream", onClick = {})
                CoinButton(text = "Claim 150 coins", onClick = {})
                PrimaryButton(text = "Locked", onClick = {}, enabled = false)
            }
        }

        compose.onNodeWithText("Watch stream").assert(hasRole(Role.Button)).assertHasClickAction()
            .assertTouchHeightIsEqualTo(48.dp)
        compose.onNodeWithText("Claim 150 coins").assert(hasRole(Role.Button)).assertHasClickAction()
            .assertTouchHeightIsEqualTo(48.dp)
        compose.onNodeWithText("Locked").assert(hasRole(Role.Button)).assertIsNotEnabled()
    }

    @Test
    fun backAndCloseAreNamedButtonsWith48dpTargets() {
        show {
            androidx.compose.foundation.layout.Row {
                BackButton(onClick = {})
                CloseButton(onClick = {})
            }
        }

        listOf("Back", "Close").forEach { label ->
            compose.onNodeWithContentDescription(label)
                .assert(hasRole(Role.Button))
                .assertHasClickAction()
                .assertTouchWidthIsEqualTo(48.dp)
                .assertTouchHeightIsEqualTo(48.dp)
        }
    }

    @Test
    fun paperSheetAnnouncesItselfAndCanBeClosed() {
        var closed = false
        show { PaperSheet(onDismiss = { closed = true }, title = "Ticket") {} }

        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Ticket")).assertExists()
        compose.onNodeWithText("Ticket").assert(isHeading)
        compose.onNodeWithContentDescription("Close").assert(hasRole(Role.Button)).performClick()
        assertEquals(true, closed)
    }

    @Test
    fun navBarItemsAreTabsWithASelectedState() {
        show { UrjaNavBar(selected = FestTab.LIVE, onSelect = {}) }

        compose.onNodeWithText("Live").assert(hasRole(Role.Tab)).assertIsSelected()
        compose.onNodeWithText("Home").assert(hasRole(Role.Tab)).assertIsNotSelected()
    }

    @Test
    fun filtersAndPicksAreRadioButtons() {
        show {
            androidx.compose.foundation.layout.Column {
                FilterChips(options = listOf("All", "Cricket"), selected = "Cricket", onSelect = {})
                PickOption(label = "Team A", selected = false, onClick = {})
            }
        }

        compose.onNodeWithText("Cricket").assert(hasRole(Role.RadioButton)).assertIsSelected()
            .assertTouchHeightIsEqualTo(48.dp)
        compose.onNodeWithText("All").assert(hasRole(Role.RadioButton)).assertIsNotSelected()
        compose.onNodeWithText("Team A").assert(hasRole(Role.RadioButton)).assertIsNotSelected()
            .assertTouchHeightIsEqualTo(48.dp)
    }

    @Test
    fun titlesAreHeadingsAndTheirHintIsAButton() {
        show {
            androidx.compose.foundation.layout.Column {
                ScreenTitle(title = "Schedule", subtitle = "Five days")
                SectionTitle(text = "Live Now", hint = "SEE ALL", onHint = {})
            }
        }

        compose.onNodeWithText("Schedule").assert(isHeading)
        compose.onNodeWithText("Live Now").assert(isHeading)
        compose.onNodeWithText("SEE ALL").assert(hasRole(Role.Button)).assertHasClickAction()
    }

    @Test
    fun coinChipReadsAsCoins() {
        show { CoinChip(coins = 1250, onClick = {}) }

        compose.onNodeWithContentDescription(coinsLabel(1250)).assert(hasRole(Role.Button))
            .assertTouchHeightIsEqualTo(48.dp)
    }
}
