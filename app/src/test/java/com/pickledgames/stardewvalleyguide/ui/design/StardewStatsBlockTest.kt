package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-210: each stats row is one TalkBack stop read "Gold quality: 1125 gold, 15 energy, 35 health"; a missing value
 * draws "—" and is left out of what is read.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewStatsBlockTest {

    @get:Rule
    val compose = createComposeRule()

    private fun setUp(rows: List<StardewStatsRow>) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewStatsBlock(rows)
            }
        }
    }

    @Test
    fun eachRow_readsItsQualityAndValues_goldEnergyHealth() {
        setUp(
            listOf(
                StardewStatsRow(StardewStatsQuality.Normal, gold = 750, health = 25, energy = 10),
                StardewStatsRow(StardewStatsQuality.Gold, gold = 1125, health = 35, energy = 15),
            ),
        )
        compose.onNodeWithContentDescription("Normal quality: 750 gold, 10 energy, 25 health").assertExists()
        compose.onNodeWithContentDescription("Gold quality: 1125 gold, 15 energy, 35 health").assertExists()
        // One stop per row: the numbers are not their own nodes.
        compose.onAllNodesWithText("1125").assertCountEquals(0)
    }

    @Test
    fun aMissingValue_drawsADash_andIsNotRead() {
        setUp(listOf(StardewStatsRow(StardewStatsQuality.Silver, gold = 90, health = null, energy = 20)))
        val description = "Silver quality: 90 gold, 20 energy"
        compose.onNodeWithContentDescription(description).assertExists()
        compose.onAllNodesWithContentDescription("health", substring = true).assertCountEquals(0)
        compose.onAllNodesWithContentDescription("—", substring = true).assertCountEquals(0)
        // What the row draws: the dash in health's place (gold, health, energy on screen).
        assertEquals(
            listOf("90", "—", "20"),
            StardewStatsRow(StardewStatsQuality.Silver, gold = 90, health = null, energy = 20).shownValues,
        )
    }

    @Test
    fun accessibilityText_leavesOutEveryMissingValue() {
        assertEquals("Iridium quality: 15 energy", StardewStatsRow(StardewStatsQuality.Iridium, gold = null, health = null, energy = 15).accessibilityText)
        assertEquals("Normal quality", StardewStatsRow(StardewStatsQuality.Normal, gold = null, health = null, energy = null).accessibilityText)
    }

    @Test
    fun stars_byIosAssetName_noneForNormal() {
        assertEquals(listOf(null, "Silver_Icon", "Gold_Icon", "Iridium_Icon_Icon"), StardewStatsQuality.entries.map { it.star })
    }
}
