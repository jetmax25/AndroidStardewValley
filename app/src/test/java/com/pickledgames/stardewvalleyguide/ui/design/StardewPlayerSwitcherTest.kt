package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-407 (iOS `StardewCoopChromeTests` and `StardewPlayerSwitcherChip`): the chip opens a menu titled "Viewing" listing
 * the players in order with the viewed one checked; choosing the viewed player again calls nothing, choosing another
 * calls `onSelect` once; TalkBack reads "Player" and the hint as the label and the viewed name as the state; and the
 * Shared badge and the initials follow iOS.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewPlayerSwitcherTest {

    @get:Rule
    val compose = createComposeRule()

    private val players = listOf(
        StardewSwitcherPlayer("host-1", "Mike"),
        StardewSwitcherPlayer("player-B", "Ben"),
        StardewSwitcherPlayer("player-A", "Ana"),
    )

    private fun chip(current: String = "player-B", picks: MutableList<String> = mutableListOf()) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewPlayerSwitcherChip(players, current, onSelect = { picks += it })
            }
        }
    }

    private fun open() {
        compose.onNodeWithTag(StardewPlayerSwitcherMetric.TEST_TAG).performClick()
        compose.waitForIdle()
    }

    @Test
    fun theMenu_isTitledViewing_andListsThePlayersInOrder_withTheViewedOneChecked() {
        chip()
        compose.onNodeWithText(StardewPlayerSwitcherMetric.MENU_TITLE).assertDoesNotExist()
        open()

        compose.onNodeWithText("Viewing").assert(isHeading())
        val tops = players.map { compose.onNodeWithTag(StardewPlayerSwitcherMetric.rowTag(it.id)).fetchSemanticsNode().boundsInRoot.top }
        assertEquals("host first, then in the given order", tops.sorted(), tops)
        compose.onNodeWithTag("coop.playerSwitcher.player-B").assertIsSelected()
        compose.onNodeWithTag("coop.playerSwitcher.host-1").assertIsNotSelected()
        compose.onNodeWithTag("coop.playerSwitcher.player-A").assertIsNotSelected()
        listOf("Mike", "Ben", "Ana").forEach { compose.onAllNodesWithText(it).fetchSemanticsNodes().single() }
    }

    @Test
    fun choosingTheViewedPlayerAgain_callsNothing_andClosesTheMenu() {
        val picks = mutableListOf<String>()
        chip(picks = picks)
        open()
        compose.onNodeWithTag("coop.playerSwitcher.player-B").performClick()
        compose.waitForIdle()

        assertEquals(emptyList<String>(), picks)
        compose.onNodeWithText(StardewPlayerSwitcherMetric.MENU_TITLE).assertDoesNotExist()
    }

    @Test
    fun choosingAnotherPlayer_callsOnSelectOnceWithTheirId() {
        val picks = mutableListOf<String>()
        chip(picks = picks)
        open()
        compose.onNodeWithTag("coop.playerSwitcher.player-A").performClick()
        compose.waitForIdle()

        assertEquals(listOf("player-A"), picks)
        compose.onNodeWithText(StardewPlayerSwitcherMetric.MENU_TITLE).assertDoesNotExist()
    }

    @Test
    fun choose_ignoresTheViewedPlayerAndAnIdNotInTheMenu() {
        val picks = mutableListOf<String>()
        StardewPlayerSwitcherMetric.choose(players, "host-1", "host-1") { picks += it }
        StardewPlayerSwitcherMetric.choose(players, "host-1", "player-gone") { picks += it }
        StardewPlayerSwitcherMetric.choose(players, "host-1", "player-B") { picks += it }
        assertEquals(listOf("player-B"), picks)
    }

    @Test
    fun talkBack_readsPlayerAndTheHintAsTheLabel_andTheViewedNameAsTheState() {
        chip()
        compose.onNodeWithTag(StardewPlayerSwitcherMetric.TEST_TAG)
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ContentDescription,
                    listOf("Player. Chooses whose progress this screen shows"),
                ),
            )
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Ben"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    fun theAvatar_growsWithTheTextSize_upToTheBarsCap() {
        assertEquals(24.dp, StardewPlayerSwitcherMetric.avatarSide(1f))
        assertEquals(26.4.dp.value, StardewPlayerSwitcherMetric.avatarSide(1.1f).value, 0.001f)
        assertEquals(28.dp, StardewPlayerSwitcherMetric.avatarSide(2f))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, fontScale = 3f)) {
                StardewTheme(darkTheme = false, language = "en") {
                    StardewPlayerSwitcherChip(players, "host-1", onSelect = {})
                }
            }
        }
        // 28 dp of avatar, 8 of indicator, 4 between and 4 each side: 48 dp, past the 44 dp minimum.
        assertEquals(48f, compose.onNodeWithTag(StardewPlayerSwitcherMetric.TEST_TAG).fetchSemanticsNode().size.width / 2f)
    }

    @Test
    fun theSharedBadge_readsSharedAndItsHint() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { StardewSharedBadge() }
        }
        compose.onNodeWithTag(StardewSharedBadgeMetric.TEST_TAG).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ContentDescription,
                listOf("Shared. Every player on this farm shares this progress"),
            ),
        )
    }

    @Test
    fun initials_takeTheFirstLetterOfTheFirstTwoWordsThatHaveOne() {
        assertEquals("PF", StardewInitialsAvatar.initials("Pack Fixture"))
        assertEquals("A", StardewInitialsAvatar.initials("Abigail"))
        assertEquals("MQ", StardewInitialsAvatar.initials("Mr. Qi"))
        assertEquals("AL", StardewInitialsAvatar.initials("  ana   lucía  extra"))
        assertEquals("B", StardewInitialsAvatar.initials("42 Ben"))
        assertEquals("?", StardewInitialsAvatar.initials("42 !"))
        assertEquals("?", StardewInitialsAvatar.initials(""))
    }
}
