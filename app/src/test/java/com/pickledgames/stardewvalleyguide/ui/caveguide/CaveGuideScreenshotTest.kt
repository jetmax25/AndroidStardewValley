package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideDomains
import com.pickledgames.stardewvalleyguide.caveguide.MinesHomeModel
import com.pickledgames.stardewvalleyguide.caveguide.LuckTier
import com.pickledgames.stardewvalleyguide.caveguide.MinesPrepChecklist
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.caveguide.RunKit
import com.pickledgames.stardewvalleyguide.caveguide.MinesFixtures
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernProgress
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Cave Guide screens' goldens (ASV-569): `caveguide_root_{light,dark}` is the root (the bar "Cave Guide" and its five
 * rows); `caveguide_mines_{light,dark}` is the Mines home over the shipped tables on a farm "Test" past the open date,
 * deepest floor 37 (floors 36–40, the new-area warning, the gear and the Browse rows). ASV-570 adds
 * `caveguide_floors_{light,dark}` (the floor browser on the same farm and floor, floor 41 open under its row and scrolled
 * to, as a monster's spawn row opens it) and `caveguide_treasure_{light,dark}` (the treasure list, floor 10's chest
 * collected, the floors past 37 "Not reached yet"). ASV-571 adds `caveguide_finder_{light,dark}` (the resource finder with
 * Gold Ore picked at deepest floor 37: the chips, its header and "Best floors") and `caveguide_prep_{light,dark}` (the
 * shipped prep list with one custom line, "Torch"). ASV-574 adds `caveguide_skull_{light,dark}` (the Skull Cavern planner
 * with the demo kit, ordinary luck, 10 staircases and 6 bombs, at deepest floor 119 so the locked banner shows). ASV-578 adds
 * `caveguide_volcano_{light,dark}` (the Volcano Dungeon with Ginger Island locked, so the banner shows, and floor 3 reached).
 * ASV-579 adds `caveguide_forge_{light,dark}` (the Forge with "All" picked) and `caveguide_secret_areas_{light,dark}`
 * (the secret areas with Quarry Mine done). Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them. Later tickets of the chain add theirs here.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1800dp-xhdpi")
class CaveGuideScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val farmStore = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("caveguide-screenshot-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )
    private lateinit var deps: ExploreDependencies
    private var farm = 0L

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        deps = ExploreDependencies(
            guideData = guideData,
            farmStore = farmStore,
            push = {},
            openItem = {},
            openVillager = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
        )
        farm = room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    @Test fun root_light() = capture("caveguide_root_light", dark = false, ready = ROOT_ROW) {
        CaveGuideRootScreen(deps, ShellTab.Explore)
    }

    @Test fun root_dark() = capture("caveguide_root_dark", dark = true, ready = ROOT_ROW) {
        CaveGuideRootScreen(deps, ShellTab.Explore)
    }

    @Test fun mines_light() = mines("caveguide_mines_light", dark = false)

    @Test fun mines_dark() = mines("caveguide_mines_dark", dark = true)

    private fun mines(name: String, dark: Boolean) {
        runBlocking {
            farmStore.updateContext(farm) { it.copy(day = 10) }
            MinesProgress(farmStore, farm).setDeepestFloor(37)
        }
        capture(name, dark, ready = MinesHomeTags.browse(MinesHomeModel.Destination.PREP)) { MinesHomeScreen(deps, ShellTab.Explore) }
    }

    @Test fun floors_light() = floors("caveguide_floors_light", dark = false)

    @Test fun floors_dark() = floors("caveguide_floors_dark", dark = true)

    @Test fun treasure_light() = treasure("caveguide_treasure_light", dark = false)

    @Test fun treasure_dark() = treasure("caveguide_treasure_dark", dark = true)

    @Test fun finder_light() = finder("caveguide_finder_light", dark = false)

    @Test fun finder_dark() = finder("caveguide_finder_dark", dark = true)

    @Test fun prep_light() = prep("caveguide_prep_light", dark = false)

    @Test fun prep_dark() = prep("caveguide_prep_dark", dark = true)

    @Test fun prep_prompt_light() = prepPrompt("caveguide_prep_prompt_light", dark = false)

    @Test fun prep_prompt_dark() = prepPrompt("caveguide_prep_prompt_dark", dark = true)

    @Test fun skull_light() = skull("caveguide_skull_light", dark = false)

    @Test fun skull_dark() = skull("caveguide_skull_dark", dark = true)

    @Test fun volcano_light() = volcano("caveguide_volcano_light", dark = false)

    @Test fun volcano_dark() = volcano("caveguide_volcano_dark", dark = true)

    @Test fun forge_light() = forge("caveguide_forge_light", dark = false)

    @Test fun forge_dark() = forge("caveguide_forge_dark", dark = true)

    @Test fun secret_areas_light() = secretAreas("caveguide_secret_areas_light", dark = false)

    @Test fun secret_areas_dark() = secretAreas("caveguide_secret_areas_dark", dark = true)

    /** The Forge with "All" picked (nothing saved). */
    private fun forge(name: String, dark: Boolean) {
        capture(name, dark, ready = ForgeTags.row("artful")) { ForgeScreen(deps) }
    }

    /** The secret areas with Quarry Mine done, written before the screen is composed. */
    private fun secretAreas(name: String, dark: Boolean) {
        runBlocking { farmStore.setCompleted(farm, CaveGuideDomains.CAVE_AREAS, "quarry-mine", true) }
        capture(name, dark, ready = SecretAreasTags.row("quarry-mine")) { SecretAreasScreen(deps) }
    }

    /** The Volcano on a farm with Ginger Island locked (the banner shows), floor 3 reached; written before the screen is composed. */
    private fun volcano(name: String, dark: Boolean) {
        val tables = MinesFixtures.REAL
        runBlocking {
            val progress = VolcanoProgress(tables.caveAreas.volcanoFloors, tables.caveAreas.volcanoDwarfShop, farmStore, farm)
            progress.toggle(progress.floors.first { it.floor == 3 })
        }
        capture(name, dark, ready = VolcanoTags.floor(3)) { VolcanoScreen(deps, ShellTab.Explore) }
    }

    /**
     * The demo kit at deepest 119. The kit and the luck are written before the screen is composed: a luck write is
     * several one-row writes, and no shot may catch a frame in between.
     */
    private fun skull(name: String, dark: Boolean) {
        runBlocking {
            MinesProgress(farmStore, farm).setDeepestFloor(119)
            SkullCavernProgress(farmStore, farm).setLastKit(RunKit(luck = LuckTier.NEUTRAL, staircases = 10, bombs = 6))
        }
        capture(name, dark, ready = SkullCavernTags.ESTIMATE) { SkullCavernScreen(deps) }
    }

    /** Gold Ore picked at deepest 37: its header, "Best floors" lines and the quick chips above them. */
    private fun finder(name: String, dark: Boolean) {
        runBlocking { MinesProgress(farmStore, farm).setDeepestFloor(37) }
        capture(
            name, dark, ready = ResourceFinderTags.chip("(O)384"),
            then = {
                // Pick the item the way the player does, once the chips are drawn.
                compose.onNodeWithTag(ResourceFinderTags.chip("(O)384")).performClick()
                compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(ResourceFinderTags.HEADER)).fetchSemanticsNodes().isNotEmpty() }
            },
        ) { ResourceFinderScreen(deps, ShellTab.Explore) }
    }

    /** The shipped prep list with one custom line, "Torch", scrolled to under "Your items" (the last section). */
    private fun prep(name: String, dark: Boolean) {
        runBlocking { MinesPrepChecklist(farmStore, farm, emptyList()).addCustomItem("Torch") }
        capture(
            name, dark, ready = PrepChecklistTags.RESET,
            then = {
                compose.onNodeWithTag(PrepChecklistTags.LIST).performScrollToNode(hasTestTag(PrepChecklistTags.ADD))
            },
        ) { PrepChecklistScreen(deps) }
    }

    /** "Add an item" over the list: the whole screen is captured, as the alert is its own window. */
    private fun prepPrompt(name: String, dark: Boolean) {
        capture(
            name, dark, ready = PrepChecklistTags.RESET, wholeScreen = true,
            then = {
                compose.onNodeWithTag(PrepChecklistTags.LIST).performScrollToNode(hasTestTag(PrepChecklistTags.ADD))
                compose.onNodeWithTag(PrepChecklistTags.ADD).performClick()
                compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(PrepChecklistTags.PROMPT_FIELD)).fetchSemanticsNodes().isNotEmpty() }
            },
        ) { PrepChecklistScreen(deps) }
    }

    private fun floors(name: String, dark: Boolean) {
        runBlocking { MinesProgress(farmStore, farm).setDeepestFloor(37) }
        capture(name, dark, ready = MinesFloorRowTags.floor(41)) { FloorBrowserScreen(deps, ShellTab.Explore, focusFloor = 41) }
    }

    private fun treasure(name: String, dark: Boolean) {
        runBlocking {
            MinesProgress(farmStore, farm).setDeepestFloor(37)
            MinesProgress(farmStore, farm).toggleTreasure(10)
        }
        capture(name, dark, ready = TreasureTags.row(10)) { TreasureScreen(deps, ShellTab.Explore) }
    }

    private fun capture(
        name: String,
        dark: Boolean,
        ready: String,
        then: () -> Unit = {},
        wholeScreen: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = shellTestEnvironment(guideData, farmStore)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithShellEnvironment(environment) { content() }
            }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(ready)).fetchSemanticsNodes().isNotEmpty() }
        then()
        compose.waitForIdle()
        if (wholeScreen) {
            captureScreenRoboImage("src/test/screenshots/$name.png")
        } else {
            compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** The root's last row: the shot waits until every row is drawn. */
        val ROOT_ROW: String = CaveGuideRootTags.row(CaveGuideRoot.Destination.SECRET_AREAS)

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
