package com.pickledgames.stardewvalleyguide.ui.itemdetail

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailViewModel
import com.pickledgames.stardewvalleyguide.itemdetail.TablePrice
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The item screen's goldens (ASV-131, decision A4) over the shipped tables, on a summer farm: Parsnip
 * out of season (light and dark), Parsnip with "Show all seasons" on, Fried Egg (a price from the
 * recipe table, no source) and an id the guide does not have. A phone's width, tall enough for the
 * whole screen. Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug`
 * rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1100dp-xhdpi")
class ItemDetailScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val guideData = GuideDataTestFiles.guideData()

    @Test fun parsnip_light() = capture("item_parsnip_light", "(O)24", "Parsnip", dark = false)
    @Test fun parsnip_dark() = capture("item_parsnip_dark", "(O)24", "Parsnip", dark = true)
    @Test fun parsnip_allSeasons_light() = capture("item_parsnip_all_seasons_light", "(O)24", "Parsnip", dark = false) {
        compose.onNodeWithText("Show all seasons").performClick()
    }
    @Test fun friedEgg_light() = capture("item_fried_egg_light", "(O)194", "Fried Egg", dark = false)
    @Test fun missing_light() = capture("item_missing_light", "(O)does-not-exist", "Item", dark = false)

    private fun capture(name: String, id: String, title: String, dark: Boolean, before: () -> Unit = {}) {
        val viewModel = ItemDetailViewModel(
            id,
            flowOf(FarmContext(season = Season.SUMMER)),
            loadGraph = { guideData.itemGraph() },
            tablePrice = { TablePrice.load(guideData)(it) },
        )
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                ItemDetailScreen(viewModel, composer, onOpenItem = {})
            }
        }
        // The tables load on the IO dispatcher, which the idling check does not see.
        compose.waitUntil(10_000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
        before()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = SPRITES)
    }

    private companion object {
        val composer = FeedbackComposer(
            object : FeedbackEnvironment {
                override fun startActivity(intent: Intent) = Unit
                override fun copyToClipboard(text: String) = Unit
            },
        )

        /**
         * The sprite and the coin draw nearest-neighbour; Linux CI may sample a source row of a
         * non-integer-scaled sprite differently from macOS (as `ShellScreenshotTest.SPRITES`). 0.05%
         * of an 822 by 2200 shot is about 900 pixels; a changed line of text differs by thousands.
         */
        val SPRITES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
