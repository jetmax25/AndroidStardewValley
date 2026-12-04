package com.pickledgames.stardewvalleyguide.ui.crops

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.crops.Planting
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * My plantings' goldens (ASV-424): [PlantingsScreen] on the farm "Pelican" on Spring 12, year 1, nothing saved for the
 * list (Next harvest, Harvested hidden), light and dark: the bar with its farm line, the header, then a Cauliflower ×12
 * planted Spring 1 with Speed-Gro ("Ready to harvest", with its box), a Green Bean ×6 planted Spring 1 ("Next regrow:
 * Spring 14, year 1 (in 2 days)", no box) and a Parsnip ×3 planted Spring 10 ("Ready in 2 days"); and light on a farm
 * with none ("No plantings yet…"). At xhdpi the 48 dp row sprite is 96 px, a whole multiple of the 16 px art, so the Mac
 * and Linux CI draw the same pixels (LANES rule 4); no threshold. `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
class PlantingsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val store = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("plantings-screenshot-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )
    private val listOptions = ListDisplayOptionsStore(
        context.getSharedPreferences("plantings-screenshot-test-lists", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
    )
    private var composed by mutableStateOf(true)
    private val farms = mutableListOf<Long>()

    /** Disposes the screen, then waits for the farm's plantings lock, before [RoomTestDb] closes the database. */
    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        // Polled on the main looper: a write resumes on the main thread to release the lock.
        compose.waitUntil(TIMEOUT) { farms.none { PlantingsStore.lockFor(it).isLocked } }
    }

    @Test fun plantings_light() = capture("plantings_light", dark = false, withPlantings = true)

    @Test fun plantings_dark() = capture("plantings_dark", dark = true, withPlantings = true)

    @Test fun plantings_empty_light() = capture("plantings_empty_light", dark = false, withPlantings = false)

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun capture(name: String, dark: Boolean, withPlantings: Boolean) {
        val farmId = timed {
            val id = store.createFarm("Pelican", FarmType.Standard)
            store.updateContext(id) { it.copy(day = 12, season = Season.SPRING, year = 1) }
            id
        }
        farms += farmId
        if (withPlantings) {
            val plantings = PlantingsStore(store)
            timed {
                plantings.add(farmId, planting("A", "(O)190", day = 1, quantity = 12, fertilizerId = "(O)465"))
                plantings.add(farmId, planting("B", "(O)188", day = 1, quantity = 6))
                plantings.add(farmId, planting("C", "(O)24", day = 10, quantity = 3))
            }
        }
        val deps = FarmDependencies(
            guideData = guideData,
            farmStore = store,
            push = {},
            openItem = {},
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
        )
        val environment = ShellEnvironment(guideData, store, FeedbackComposer(NoMail), farmName = MutableStateFlow("Pelican Farm"))
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            if (composed) {
                StardewTheme(darkTheme = dark, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides environment) {
                        PlantingsScreen(deps, ShellTab.Farm)
                    }
                }
            }
        }
        waitFor(
            if (withPlantings) hasContentDescription("Parsnip ×3", substring = true)
            else hasTestTag(PlantingsMetric.NONE_YET_TAG),
        )
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun planting(id: String, cropItemId: String, day: Int, quantity: Int, fertilizerId: String? = null) = Planting(
        id = id,
        cropItemId = cropItemId,
        plantedOn = Planting.PlantedOn(FarmDate(day, Season.SPRING, 1)),
        modifiers = Planting.Modifiers(fertilizerId, agriculturist = false, paddyNearWater = false),
        location = FarmLocation.OUTDOOR.raw,
        quantity = quantity,
    )

    /** The plural fetch: a wait never throws on a missing node. */
    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
