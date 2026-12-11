package com.pickledgames.stardewvalleyguide.ui.island

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandCounter
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-585's goldens: `island_counter_card_{light,dark}` (the counter at 0 found, then at 100 found with "Qi's Walnut
 * Room: Unlocked" and the Field Office hint) and `island_walnut_row_{light,dark}` (the shipped golden-coconut row,
 * hidden, with its "Reveal solution" and "Golden Coconut" chips; then the fixture's revealed "A lion plays a memory
 * game." row with its "Needs: Island West" badge). No database is opened. The box art is scaled by `StardewArtScaler`'s
 * integer pre-scale, so the shots are exact on every platform: no threshold. `./gradlew recordRoborazziDebug` rewrites
 * them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp-xhdpi")
class IslandRowsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @After
    fun tearDown() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
    }

    @Test fun counter_card_light() = capture("island_counter_card_light", dark = false) { CounterCards() }

    @Test fun counter_card_dark() = capture("island_counter_card_dark", dark = true) { CounterCards() }

    @Test fun walnut_row_light() = capture("island_walnut_row_light", dark = false) { WalnutRows() }

    @Test fun walnut_row_dark() = capture("island_walnut_row_dark", dark = true) { WalnutRows() }

    @Composable
    private fun CounterCards() {
        IslandCounterCard(IslandCounter(found = 0, spent = 0, total = 130))
        IslandCounterCard(
            IslandCounter(found = 100, spent = 0, total = 130),
            hint = WalnutTrackerModel.fieldOfficeHint(7),
        )
    }

    @Composable
    private fun WalnutRows() {
        WalnutRowView(goldenCoconut, toggle = {}, perform = {})
        WalnutRowView(WalnutRowFixtures.row("crystals", revealed = setOf("crystals")), toggle = {}, perform = {})
    }

    private val goldenCoconut by lazy {
        val guideData = GuideDataTestFiles.guideData()
        val (tables, items) = runBlocking { IslandTables.of(guideData) to guideData.itemGraph() }
        WalnutRowFixtures.state(tables, itemName = { items.item(it)?.name ?: it }).rows.first { it.id == "golden-coconut" }
    }

    private fun capture(name: String, dark: Boolean, content: @Composable () -> Unit) {
        // The box art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
                    modifier = Modifier
                        .testTag(TAG)
                        .fillMaxWidth()
                        .background(StardewTheme.colors.surfaceScreen)
                        .padding(IslandMetric.rowInset),
                ) {
                    content()
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(TAG).captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TAG = "island_rows_screenshot"
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
