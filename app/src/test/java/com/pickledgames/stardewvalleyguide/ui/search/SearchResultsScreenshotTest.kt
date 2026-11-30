package com.pickledgames.stardewvalleyguide.ui.search

import android.app.Application
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.search.SearchState
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The search screen's goldens (ASV-142, decision A4): the field over its results on the backdrop, at a phone's
 * size, over the shipped tables. Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug`
 * rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class SearchResultsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test fun prompt_light() = capture("search_prompt_light", "", SearchState.Prompt, dark = false)
    @Test fun prompt_dark() = capture("search_prompt_dark", "", SearchState.Prompt, dark = true)
    @Test fun puffer_light() = capture("search_results_puffer_light", "puffer", SearchTestContent.state("puffer"), dark = false)
    @Test fun noMatch_light() = capture("search_no_match_light", "zzqqx", SearchTestContent.state("zzqqx"), dark = false)

    private fun capture(name: String, query: String, state: SearchState, dark: Boolean) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { SearchScreenForTest(query, state) }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = SPRITES)
    }

    private companion object {
        /**
         * The sprites draw nearest-neighbour; Linux CI may sample a source row of a non-integer-scaled sprite
         * differently from macOS (as `ItemDetailScreenshotTest.SPRITES`). A changed line of text differs by thousands
         * of pixels, far over 0.05%.
         */
        val SPRITES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
