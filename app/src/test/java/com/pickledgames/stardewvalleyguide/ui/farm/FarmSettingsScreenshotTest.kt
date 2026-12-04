package com.pickledgames.stardewvalleyguide.ui.farm

import android.app.Application
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsState
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.ContentPack
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Farm Settings' goldens (ASV-403, decision A4): the form light and dark with no pack installed (`farm_settings_light`,
 * `farm_settings_dark`: the Date and Farm planks, then the Co-op plank with the unnamed host and "Add Player", as on
 * every farm since ASV-406), and light with two packs, one on (`farm_settings_packs_light`: the Content Packs plank
 * too). ASV-406: `farm_settings_coop_light`, a host named "Mira" and a farmhand "Ben" (both captioned, no Players
 * stepper). "Home Farm" on Summer 12 of year 3, a Four Corners farm on the Community Center route with Remixed Bundles
 * on. Drawn from a fixed state, with no database. The screen draws no sprite: only the backdrop
 * and the planks' sign, as `FarmsScreenshotTest`'s exact goldens at the same density. Goldens live in
 * `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them. Exact on every platform: no threshold.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1200dp-xhdpi")
class FarmSettingsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @After
    fun waitForArt() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
    }

    @Test fun settings_light() = capture("farm_settings_light", dark = false, state(packs = emptyList()))

    @Test fun settings_dark() = capture("farm_settings_dark", dark = true, state(packs = emptyList()))

    @Test fun settings_packs_light() = capture(
        "farm_settings_packs_light",
        dark = false,
        state(packs = listOf(EXPANDED, FIXTURE), enabled = listOf("test")),
        waitFor = EXPANDED.name,
    )

    @Test fun settings_coop_light() = capture(
        "farm_settings_coop_light",
        dark = false,
        state(packs = emptyList(), players = listOf(PlayerRecord.host(1).copy(name = "Mira"), PlayerRecord("player-ben", "Ben"))),
        waitFor = FarmSettingsStrings.ADD_PLAYER,
    )

    private fun state(
        packs: List<ContentPack>,
        enabled: List<String> = emptyList(),
        players: List<PlayerRecord> = listOf(PlayerRecord.host(1)),
    ) = FarmSettingsState(
        farmId = 1,
        farmName = "Home Farm",
        context = FarmContext(
            day = 12,
            season = Season.SUMMER,
            year = 3,
            farmType = FarmType.FourCorners,
            remixedBundles = true,
            enabledPacks = enabled,
        ),
        packs = packs,
        players = players,
    )

    private fun capture(name: String, dark: Boolean, state: FarmSettingsState, waitFor: String = FarmSettingsStrings.PLAYERS) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                FarmSettingsContent(state = state, onChange = {}, onPack = { _, _ -> })
            }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription(waitFor) or hasText(waitFor)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val FIXTURE = ContentPack("test", "Test Fixture Pack", "1.0.0", "Fixture", "1.6.15", isFixture = true)
        val EXPANDED = ContentPack("sve", "Expanded", "1.0.0", "Someone", "1.6.15", isFixture = false)

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
