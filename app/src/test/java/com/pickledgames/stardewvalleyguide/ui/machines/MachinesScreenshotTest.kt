package com.pickledgames.stardewvalleyguide.ui.machines

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.machines.MachinesProgress
import com.pickledgames.stardewvalleyguide.models.Farm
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Machines screens' goldens (ASV-463) on the farm "Test" ("Test Farm" on the bar) with Keg owned and nothing else
 * saved: the root (light), the Machine list (light and dark: the bar with its farm line, the header, the rows with
 * their sprites, words and boxes, Keg's ticked) and Keg's page (light: title, source card, Owned ticked, "Open Keg", the
 * Recipes plank and rows); and the chain calculator's (ASV-464, light: with no input, and preset to Ancient Fruit, whose
 * parts draw no sprite). At xhdpi the 48 dp row sprite frame is 96 px, and Keg's drawable (`sv_keg.png`, 48 × 96)
 * fits it at 1:1; any other size goes through `StardewArtScaler`, so the Mac and Linux CI draw the same pixels (LANES
 * rule 4); no threshold. Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class MachinesScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("machines-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val guideData = GuideDataTestFiles.guideData()
    private lateinit var deps: FarmDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        runBlocking { withTimeout(TIMEOUT) { MachinesProgress(farmStore).setOwned(farmId, KEG, true) } }
        deps = FarmDependencies(
            guideData = guideData,
            farmStore = farmStore,
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
        )
    }

    @Test fun root_light() {
        show(dark = false) { MachinesRootScreen(deps, ShellTab.Farm) }
        waitForTag(MachinesRootMetric.SCREEN_TAG)
        capture("machines_root_light")
    }

    @Test fun list_light() = list("machine_list_light", dark = false)

    @Test fun list_dark() = list("machine_list_dark", dark = true)

    @Test fun page_keg_light() {
        show(dark = false) { MachinePageScreen(deps, ShellTab.Farm, KEG) }
        waitForTag(MachinePageMetric.OWNED_TAG)
        capture("machine_page_keg_light")
    }

    /** ASV-464: the calculator with no input: the bar, the field and the prompt. */
    @Test fun calculator_empty_light() {
        show(dark = false) { ChainCalculatorScreen(deps, input = null) }
        waitForTag(ChainCalculatorMetric.EMPTY_TAG)
        capture("chain_calculator_empty_light")
    }

    /** ASV-464: the calculator preset to Ancient Fruit: plank, Quality, Artisan off, the raw card, Dehydrator first. */
    @Test fun calculator_ancient_fruit_light() {
        show(dark = false) { ChainCalculatorScreen(deps, input = ANCIENT_FRUIT) }
        waitForTag(ChainCalculatorMetric.RAW_TAG)
        capture("chain_calculator_ancient_fruit_light")
    }

    private fun list(name: String, dark: Boolean) {
        show(dark) { MachineListScreen(deps, ShellTab.Farm) }
        // Keg's box drawn ticked: the owned flag has been read.
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(
                SemanticsMatcher.expectValue(SemanticsProperties.TestTag, MachineListMetric.rowTag(KEG)) and
                    SemanticsMatcher.expectValue(SemanticsProperties.Selected, true),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        capture(name)
    }

    private fun waitForTag(tag: String) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun show(dark: Boolean, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = ShellEnvironment(guideData, farmStore, FeedbackComposer(NoMail), farmName = MutableStateFlow("Test Farm"))
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) { content() }
            }
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val KEG = "(BC)12"
        const val ANCIENT_FRUIT = "(O)454"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
