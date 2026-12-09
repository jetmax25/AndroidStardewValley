package com.pickledgames.stardewvalleyguide.ui.buildings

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
import com.pickledgames.stardewvalleyguide.buildings.BuildingsCatalog
import com.pickledgames.stardewvalleyguide.buildings.BuildingsListModel
import com.pickledgames.stardewvalleyguide.buildings.BuildingsReads
import com.pickledgames.stardewvalleyguide.buildings.UpgradeKind
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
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
 * The Buildings screens' goldens (ASV-471) on the farm "Test" ("Test Farm" on the bar) with Coop built and Big Coop in
 * the upgrade plan, nothing else saved: the list (light and dark: the bar with its farm line, the header, "Built, 1 of
 * 58", the planner row "1 target · 10,000g", the Buildings plank and rows with their boxes and badges), Big Coop's page
 * (light: "Built" empty, "In upgrade plan" ticked, the facts, Wood and Stone) and the Gold Pickaxe's page (light:
 * "Upgraded", the facts, Gold Bar). ASV-472 adds the upgrade planner (light: with Coop and the Copper Pickaxe planned
 * too, the three targets, Clint's line, the gold and the three materials; and with no target, the empty text). At xhdpi each sprite goes through `StardewArtScaler`, so the Mac and Linux CI draw
 * the same pixels (LANES rule 4); no threshold. Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class BuildingsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("buildings-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val guideData = GuideDataTestFiles.guideData()
    private lateinit var deps: FarmDependencies
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        runBlocking {
            withTimeout(TIMEOUT) {
                val progress = BuildingsReads(BuildingsCatalog.load(guideData), farmStore, ChecklistPlayer.HOST).progress(farmId)
                progress.toggleBuilding("coop")
                progress.setPlanned(BIG_COOP, true)
            }
        }
        deps = FarmDependencies(
            guideData = guideData,
            farmStore = farmStore,
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
        )
    }

    @Test fun list_light() = list("buildings_list_light", dark = false)

    @Test fun list_dark() = list("buildings_list_dark", dark = true)

    @Test fun page_big_coop_light() {
        show(dark = false) { UpgradePageScreen(deps, ShellTab.Farm, BIG_COOP.rowId) }
        waitForTag(UpgradePageMetric.PLAN_TAG, selected = true)
        capture("upgrade_page_big_coop_light")
    }

    @Test fun page_pickaxe_gold_light() {
        show(dark = false) { UpgradePageScreen(deps, ShellTab.Farm, "toolUpgrade:pickaxe.gold") }
        waitForTag(UpgradePageMetric.DONE_TAG)
        capture("upgrade_page_pickaxe_gold_light")
    }

    /** The planner with Coop (built: " · Done"), Big Coop and the Copper Pickaxe planned, on the farm's first day. */
    @Test fun planner_light() {
        runBlocking {
            withTimeout(TIMEOUT) {
                val progress = BuildingsReads(BuildingsCatalog.load(guideData), farmStore, ChecklistPlayer.HOST).progress(farmId)
                progress.setPlanned(COOP, true)
                progress.setPlanned(COPPER_PICKAXE, true)
            }
        }
        show(dark = false) { UpgradePlannerScreen(deps, ShellTab.Farm) }
        waitForTag(UpgradePlannerMetric.targetTag(COPPER_PICKAXE.rowId))
        capture("upgrade_planner_light")
    }

    /** The planner with no target: the empty text alone. */
    @Test fun planner_empty_light() {
        runBlocking {
            withTimeout(TIMEOUT) {
                BuildingsReads(BuildingsCatalog.load(guideData), farmStore, ChecklistPlayer.HOST).progress(farmId).setPlanned(BIG_COOP, false)
            }
        }
        show(dark = false) { UpgradePlannerScreen(deps, ShellTab.Farm) }
        waitForTag(UpgradePlannerMetric.EMPTY_TAG)
        capture("upgrade_planner_empty_light")
    }

    private fun list(name: String, dark: Boolean) {
        show(dark) { BuildingsListScreen(deps, ShellTab.Farm) }
        // Coop's box drawn ticked: the farm's progress has been read.
        waitForTag(StardewTrackerListMetric.rowTag(BuildingsListModel.LIST_ID, "building:coop"), selected = true)
        capture(name)
    }

    private fun waitForTag(tag: String, selected: Boolean? = null) {
        val matcher = SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag).let { byTag ->
            if (selected == null) byTag else byTag and SemanticsMatcher.expectValue(SemanticsProperties.Selected, selected)
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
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
        val BIG_COOP = UpgradeRef(UpgradeKind.BUILDING, "bigCoop")
        val COOP = UpgradeRef(UpgradeKind.BUILDING, "coop")
        val COPPER_PICKAXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.copper")

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
