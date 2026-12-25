package com.pickledgames.stardewvalleyguide.ui.perfection

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.buildings.BuildingsDomains
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.NextBestStepSuggestion
import com.pickledgames.stardewvalleyguide.perfection.NextBestStepTarget
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.FARMER_LEVEL
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.GOLDEN_CLOCK
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.GOLDEN_WALNUTS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.GREAT_FRIENDS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.OBELISKS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionText
import com.pickledgames.stardewvalleyguide.skills.SkillsData
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.island.IslandRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.StardewSidebarMetric
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridStrings
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-320: the Perfection screen ([PerfectionScreen]) in the shell, opened from the Checklists hub, over the bundled
 * tables and an in-memory Room ([RoomTestDb], A15). Ports iOS `PerfectionScreenTests` (11 rows in data order,
 * Unavailable, the next step card, rows open their routes, no-route rows have no arrow, reading writes nothing).
 * Routes are asserted with [ShellNavigator.currentRoute]; a row by what TalkBack reads.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class PerfectionScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("perfection-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController
    private var farmId: Long = 0

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell on the Checklists tab, the hub's "Perfection" row tapped, the categories and the next step drawn. */
    private fun openTheScreen(environment: (() -> ShellEnvironment)? = null) {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(
                    LocalShellEnvironment provides remember {
                        environment?.invoke() ?: liveShellEnvironment(guideData, store, composer, room.scope())
                    },
                ) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        // The tab is in the strip, or in the sidebar on a wide window.
        compose.onNode(
            hasTestTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)) or
                hasTestTag(StardewSidebarMetric.rowTag(ShellTab.Checklists.key)),
        ).performClick()
        compose.onNode(
            hasContentDescription(PerfectionStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(PerfectionTags.category(GOLDEN_WALNUTS))
        waitForTag(PerfectionTags.NEXT_STEP)
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    /** What TalkBack reads for the row tagged [tag]. */
    private fun spoken(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
            ?.joinToString().orEmpty()

    private fun opens(tag: String): Boolean =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick) != null

    private fun waitForSpoken(tag: String, part: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) && spoken(tag).contains(part) }

    private fun storedRows(): Int = db.getTrackerProgressDao().allRows(farmId).size

    // Criteria

    @Test
    fun elevenCategoryRows_inTheTablesOrder() {
        openTheScreen()
        assertEquals("tab/Checklists/perfection", route())
        val tops = PerfectionCategoryKind.entries.associateWith { kind ->
            compose.onNodeWithTag(PerfectionTags.category(kind)).fetchSemanticsNode().boundsInRoot.top
        }
        val drawn = tops.entries.sortedBy { it.value }.map { it.key }
        val expected = listOf(
            PerfectionCategoryKind.PRODUCE_SHIPPED, OBELISKS, GOLDEN_CLOCK, PerfectionCategoryKind.MONSTER_SLAYER,
            GREAT_FRIENDS, FARMER_LEVEL, PerfectionCategoryKind.STARDROPS, PerfectionCategoryKind.COOKING_RECIPES,
            PerfectionCategoryKind.CRAFTING_RECIPES, PerfectionCategoryKind.FISH_CAUGHT, GOLDEN_WALNUTS,
        )
        assertEquals(expected, drawn)
        assertTrue(spoken(PerfectionTags.category(PerfectionCategoryKind.PRODUCE_SHIPPED)).startsWith("Produce & Forage Shipped, 15% of Perfection, 0 / 154 · 0%"))
        PerfectionText.run {
            listOf(COMMUNITY_CENTER_BUNDLES, MUSEUM_DONATIONS, LOST_BOOKS).forEach { goal ->
                assertTrue(goal, hasTag(PerfectionTags.goal(goal)))
                assertFalse("an other checklist opens nothing", opens(PerfectionTags.goal(goal)))
            }
        }
    }

    /**
     * ASV-589: Golden Walnuts read their count ("0 / 130 · 0%", not "Unavailable") and open Ginger Island on the
     * Checklists stack (iOS `AppShellCoordinator.swift:1191`); ASV-473: Obelisks and the Golden Clock read their
     * `building` counts and each opens the Buildings list on the Checklists stack (iOS `AppShellCoordinator.swift:1183-1184`).
     */
    /** ASV-672: on a wide window the categories stand three to a line. */
    @Test
    @Config(qualifiers = "w1194dp-h4000dp")
    fun onAWideWindowTheCategoriesStandInColumns() {
        openTheScreen()
        val (first, second) = PerfectionCategoryKind.entries
            .map { compose.onNodeWithTag(PerfectionTags.category(it)).getUnclippedBoundsInRoot() }
            .sortedWith(compareBy({ it.top }, { it.left }))
        assertEquals("the first two share a line", first.top, second.top)
        assertTrue(second.left >= first.right)
    }

    /** ASV-673: the other checklists stand in the same columns. */
    @Test
    @Config(qualifiers = "w1194dp-h4000dp")
    fun onAWideWindowTheOtherChecklistsStandInColumns() {
        openTheScreen()
        val (first, second) = with(PerfectionText) { listOf(COMMUNITY_CENTER_BUNDLES, MUSEUM_DONATIONS, LOST_BOOKS) }
            .map { compose.onNodeWithTag(PerfectionTags.goal(it)).getUnclippedBoundsInRoot() }
            .sortedWith(compareBy({ it.top }, { it.left }))
        assertEquals("the first two share a line", first.top, second.top)
        assertTrue(second.left >= first.right)
    }

    @Test
    fun walnutsObelisksAndClockOpenTheirScreens() {
        openTheScreen()
        val walnuts = PerfectionTags.category(GOLDEN_WALNUTS)
        waitForSpoken(walnuts, "5% of Perfection, 0 / 130 · 0%")
        assertFalse(spoken(walnuts), spoken(walnuts).contains(PerfectionText.UNAVAILABLE))
        assertTrue("Golden Walnuts open Ginger Island", opens(walnuts))
        waitForSpoken(PerfectionTags.category(OBELISKS), "4% of Perfection, 0 / 4 · 0%")
        waitForSpoken(PerfectionTags.category(GOLDEN_CLOCK), "10% of Perfection, 0 / 1 · 0%")
        val overall = spoken(PerfectionTags.OVERALL)
        assertTrue(overall, overall.contains("11 of 11 categories tracked in this app"))
        assertTrue(
            "the footer names the tracked weight, 100%",
            compose.onAllNodes(hasText(PerfectionStrings.overallFooter(11, 100))).fetchSemanticsNodes().isNotEmpty(),
        )
        assertTrue(overall, overall.startsWith("Perfection, 0%, "))

        assertEquals("tab/Checklists/buildings", BuildingsRoutes.buildings(ShellTab.Checklists))
        listOf(OBELISKS, GOLDEN_CLOCK).forEach { kind ->
            val tag = PerfectionTags.category(kind)
            assertTrue("$kind opens Buildings", opens(tag))
            compose.onNodeWithTag(tag).performScrollTo().performClick()
            waitForRoute("tab/Checklists/buildings")
            assertEquals("tab/Checklists/buildings", route())
            back()
            waitForRoute(PerfectionRoutes.hub)
            waitForTag(tag)
        }

        assertEquals("tab/Checklists/island", IslandRoutes.island(ShellTab.Checklists))
        compose.onNodeWithTag(walnuts).performScrollTo().performClick()
        waitForRoute("tab/Checklists/island")
        assertEquals("tab/Checklists/island", route())
        back()
        waitForRoute(PerfectionRoutes.hub)
        waitForTag(walnuts)
    }

    /** A walnut ticked while Perfection is open recounts Golden Walnuts in place (the `walnuts` flow re-emits). */
    @Test
    fun walnutsTickedWhileOpen_recountGoldenWalnuts() {
        openTheScreen()
        waitForSpoken(PerfectionTags.category(GOLDEN_WALNUTS), "0 / 130 · 0%")
        val walnut = runBlocking { IslandTables.of(guideData).walnuts.first { it.count == 1 } }
        runBlocking { withTimeout(TIMEOUT) { store.setCompleted(farmId, IslandDomains.WALNUTS, walnut.id, true) } }
        waitForSpoken(PerfectionTags.category(GOLDEN_WALNUTS), "1 / 130 · 0%")
    }

    /** A box ticked on Buildings while Perfection is open recounts both rows in place (the `building` flow re-emits). */
    @Test
    fun buildingsTickedWhileOpen_recountObelisksAndTheClock() {
        openTheScreen()
        waitForSpoken(PerfectionTags.category(OBELISKS), "0 / 4 · 0%")
        runBlocking {
            withTimeout(TIMEOUT) {
                store.setCompleted(farmId, BuildingsDomains.BUILDING, "earthObelisk", true)
                store.setCompleted(farmId, BuildingsDomains.BUILDING, "goldClock", true)
            }
        }
        waitForSpoken(PerfectionTags.category(OBELISKS), "1 / 4 · 25%")
        waitForSpoken(PerfectionTags.category(GOLDEN_CLOCK), "1 / 1 · 100%")
        compose.waitUntil(TIMEOUT) { spoken(PerfectionTags.OVERALL).startsWith("Perfection, 11%, ") }
    }

    @Test
    fun farmingLevel10_makesFarmerLevelFiveOfTwentyFive() {
        runBlocking { SkillsProgress(store, farmId, SkillsData.load(guideData).professions).setLevel("farming", 10) }
        openTheScreen()
        waitForSpoken(PerfectionTags.category(FARMER_LEVEL), "5 / 25 · 20%")
    }

    /** The hearts re-emit (review note): a heart set while the screen is open recounts Great Friends in place. */
    @Test
    fun heartsSetWhileOpen_recountGreatFriends() {
        openTheScreen()
        waitForSpoken(PerfectionTags.category(GREAT_FRIENDS), "0 / 34 · 0%")
        runBlocking { store.setValue(farmId, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail", 10) }
        waitForSpoken(PerfectionTags.category(GREAT_FRIENDS), "1 / 34 · 2%")
    }

    @Test
    fun eachRoutedRow_pushesItsRoute() {
        openTheScreen()
        val routes = mapOf(
            PerfectionCategoryKind.PRODUCE_SHIPPED to "tab/Checklists/perfection/shipping",
            PerfectionCategoryKind.MONSTER_SLAYER to "tab/Checklists/monsters",
            GREAT_FRIENDS to "tab/Checklists/perfection/villagers",
            FARMER_LEVEL to "tab/Checklists/skills",
            PerfectionCategoryKind.STARDROPS to "tab/Checklists/perfection/stardrops",
            PerfectionCategoryKind.COOKING_RECIPES to "tab/Checklists/cooking",
            PerfectionCategoryKind.CRAFTING_RECIPES to "tab/Checklists/crafting",
            PerfectionCategoryKind.FISH_CAUGHT to "tab/Checklists/fishing",
            // iOS `testEachOtherFeatureCategoryOpensItsTracker`, the walnut entry (`PerfectionWiringTests.swift:153`).
            GOLDEN_WALNUTS to "tab/Checklists/island",
        )
        routes.forEach { (kind, expected) ->
            compose.onNodeWithTag(PerfectionTags.category(kind)).performScrollTo().performClick()
            waitForRoute(expected)
            back()
            waitForRoute(PerfectionRoutes.hub)
            waitForTag(PerfectionTags.category(kind))
        }
    }

    /** Great Friends draws the Villagers grid on the Checklists stack; a tile pushes the every-tab villager page there. */
    @Test
    fun greatFriends_villagerTile_pushesTheVillagerOnTheChecklistsTab() {
        openTheScreen()
        compose.onNodeWithTag(PerfectionTags.category(GREAT_FRIENDS)).performScrollTo().performClick()
        waitForRoute("tab/Checklists/perfection/villagers")
        waitForTag(VillagersGridMetric.TILE_TAG)
        compose.onNode(hasTestTag(VillagersGridMetric.TILE_TAG) and hasContentDescription("Abigail")).performScrollTo().performClick()
        waitForRoute("tab/Checklists/villager/Abigail")
    }

    /**
     * ASV-536 (BACKLOG 13.3.3, the 10.1.8 regression on this path): the grid the Great Friends row pushes draws the
     * shell's farm line in its first frame. The shell's line ("Shell Farm") differs from the store's farm ("Test"), so
     * only the shell's can pass. The clock is held after the tap and stepped one frame at a time; the first frame that
     * draws the grid's bar must already read "Villagers, Shell Farm". Without `farmName` passed to the grid's
     * dependencies, that frame reads "Villagers" alone (the store's read has not landed).
     */
    @Test
    fun greatFriendsGrid_drawsTheFarmLineInItsFirstFrame() {
        openTheScreen {
            buildTestShellEnvironment(
                guideData, store, composer, MutableStateFlow(SHELL_FARM), null, MutableStateFlow(ProgressScope.HOST),
            )
        }
        waitForSpoken(PerfectionTags.category(GREAT_FRIENDS), "0 / 34")
        assertTrue("the Perfection bar reads the shell's line", hasDescription("${PerfectionStrings.TITLE}, $SHELL_FARM"))
        compose.onNodeWithTag(PerfectionTags.category(GREAT_FRIENDS)).performScrollTo()
        // Bare "Villagers" nodes already drawn (the tab strip's Villagers tab), so the grid's bar is the one more.
        val before = descriptions().count { it == VillagersGridStrings.TITLE }
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithTag(PerfectionTags.category(GREAT_FRIENDS)).performClick()
            var frames = 0
            while (gridBar(before) == null && frames < MAX_FRAMES) {
                compose.mainClock.advanceTimeByFrame()
                frames += 1
            }
            assertEquals(
                "the grid's bar in its first frame (after $frames frames)",
                "${VillagersGridStrings.TITLE}, $SHELL_FARM",
                gridBar(before),
            )
        } finally {
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
        }
        waitForRoute(PerfectionRoutes.villagers)
    }

    /** Whether a node reads exactly [description]. */
    private fun hasDescription(description: String): Boolean =
        compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()

    /** Every content description drawn that starts with the grid's title. */
    private fun descriptions(): List<String> =
        compose.onAllNodes(hasContentDescription(VillagersGridStrings.TITLE, substring = true))
            .fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() }

    /**
     * What the Villagers grid's bar reads: "Villagers, <farm>", or "Villagers" alone when one more bare "Villagers" node
     * is drawn than the [bare] before the push; null while the grid's bar is not drawn.
     */
    private fun gridBar(bare: Int): String? {
        val drawn = descriptions()
        return drawn.firstOrNull { it.startsWith("${VillagersGridStrings.TITLE}, ") }
            ?: VillagersGridStrings.TITLE.takeIf { drawn.count { it == VillagersGridStrings.TITLE } > bare }
    }

    /** A fresh farm's next step is Great Friends (11 % over 34, the highest per-unit gain), and it opens the grid. */
    @Test
    fun theNextStep_opensWhatItNames() {
        openTheScreen()
        val text = spoken(PerfectionTags.NEXT_STEP)
        assertTrue(text, text.startsWith("Befriend another villager (+0.32%)"))
        compose.onNodeWithTag(PerfectionTags.NEXT_STEP).performClick()
        waitForRoute("tab/Checklists/perfection/villagers")
    }

    @Test
    fun theNextStepsDestinations_followIOS() {
        val held = setOf("(O)24")
        fun step(kind: PerfectionCategoryKind, target: NextBestStepTarget) = NextBestStepSuggestion(kind, target, 0.1, "x")
        val holds: (String) -> Boolean = { it in held }
        assertEquals(
            PerfectionDestination.Route(PerfectionRoutes.stardrops),
            PerfectionDestinations.nextStep(step(PerfectionCategoryKind.STARDROPS, NextBestStepTarget.Stardrop("mines-floor-100")), holds),
        )
        assertEquals(
            PerfectionDestination.Item("(O)24"),
            PerfectionDestinations.nextStep(step(PerfectionCategoryKind.PRODUCE_SHIPPED, NextBestStepTarget.Shipped("parsnip", "(O)24")), holds),
        )
        assertEquals(
            PerfectionDestination.Route(PerfectionRoutes.shipping),
            PerfectionDestinations.nextStep(step(PerfectionCategoryKind.PRODUCE_SHIPPED, NextBestStepTarget.Shipped("x", "(UNSOURCED)")), holds),
        )
        assertEquals(
            PerfectionDestination.Route("tab/Checklists/fishing"),
            PerfectionDestinations.nextStep(step(PerfectionCategoryKind.FISH_CAUGHT, NextBestStepTarget.Fish("Sturgeon", null)), holds),
        )
        // ASV-589: the walnut step ("Find a Golden Walnut") opens Ginger Island on the Checklists stack (iOS
        // `.goldenWalnuts` pushes `makeGingerIslandScreen`, `AppShellCoordinator.swift:1191`).
        assertEquals(
            PerfectionDestination.Route(IslandRoutes.island(ShellTab.Checklists)),
            PerfectionDestinations.nextStep(step(GOLDEN_WALNUTS, NextBestStepTarget.Category), holds),
        )
        // ASV-536 (BACKLOG 14.3.5): Obelisks and the Golden Clock open the Buildings list on the Checklists stack (iOS
        // `perfectionRoutes(on:)`, `.obelisks` and `.goldenClock` both `makeBuildingsScreen(on:)`).
        listOf(OBELISKS, GOLDEN_CLOCK).forEach { kind ->
            assertEquals(
                "$kind's step",
                PerfectionDestination.Route(BuildingsRoutes.buildings(ShellTab.Checklists)),
                PerfectionDestinations.nextStep(step(kind, NextBestStepTarget.Category), holds),
            )
        }
    }

    @Test
    fun openingTheScreen_writesNoRow() {
        assertEquals(0, storedRows())
        openTheScreen()
        compose.waitForIdle()
        assertEquals(0, storedRows())
    }

    /**
     * As ASV-259's: the screen reads its group's ViewModel store once, on first composition, and never again however
     * often it redraws, so a group entry destroyed under a fading screen (whose store Navigation then refuses with a
     * throw) is never touched. Here the "entry" throws on any later read; a heart write makes the screen redraw.
     */
    @Test
    fun aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain() {
        val group = DestroyableOwner()
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            backStackEntry = { route -> if (route == PerfectionRoutes.group) group else null },
        )
        val environment = shellTestEnvironment(guideData, store)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { PerfectionScreen(deps) } }
        }
        waitForSpoken(PerfectionTags.category(GREAT_FRIENDS), "0 / 34")
        assertEquals(1, group.reads)
        group.destroyed = true

        runBlocking { store.setValue(farmId, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail", 10) }
        waitForSpoken(PerfectionTags.category(GREAT_FRIENDS), "1 / 34")
        compose.waitForIdle()

        assertEquals(1, group.reads)
        // No NavHost clears this stand-in's store: left alone, its holder's scope outlives the database (ASV-631).
        group.clear()
    }

    /**
     * ASV-448 (BACKLOG 11.6.1): a load that throws (here `PerfectionCategories.json` cannot be opened) ends in the
     * screen's failure row under the bar, not a blank group forever. On the old holder (no `catch`) the load's throw
     * escaped the holder's scope and nothing but the bar was ever drawn.
     */
    @Test
    fun aLoadThatThrows_showsTheFailureNotABlankGroup() {
        val broken = GuideData(GuideDataSource { path ->
            if (path.startsWith("PerfectionCategories")) throw IOException("unreadable: $path")
            File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = broken,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            backStackEntry = { null },
        )
        val environment = shellTestEnvironment(guideData, store)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { PerfectionScreen(deps) } }
        }
        waitForTag(PerfectionTags.LOAD_FAILED)
        assertEquals(PerfectionStrings.LOAD_FAILED, spoken(PerfectionTags.LOAD_FAILED))
        assertFalse("no section is drawn", hasTag(PerfectionTags.OVERALL))
    }

    /**
     * ASV-536 (BACKLOG 13.4.3, Perfection half): a table read lazily, after the source is built, that throws ends in the
     * failure row too. `Festivals.json` is not read by `PerfectionData.load`; `NextBestStepFeed.state` reads it first
     * when the source's next-step flow starts collecting. Its throw fails the source's scope (the per-player
     * `channelFlow` of `sourcePerPlayer`), which that flow's `catch` hands to the holder's `onFailure`: the failure row
     * draws, and the test process does not crash.
     */
    @Test
    fun aLazilyReadTableThatThrows_showsTheFailureRow() {
        val reads = CopyOnWriteArrayList<String>()
        val broken = GuideData(GuideDataSource { path ->
            reads += path
            if (path.startsWith("Festivals")) throw IOException("unreadable: $path")
            File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = broken,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            backStackEntry = { null },
        )
        val environment = shellTestEnvironment(guideData, store)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { PerfectionScreen(deps) } }
        }
        waitForTag(PerfectionTags.LOAD_FAILED)
        assertEquals(PerfectionStrings.LOAD_FAILED, spoken(PerfectionTags.LOAD_FAILED))
        // Every table `PerfectionData.load` reads (recorded on a GuideData of its own) is read before Festivals, so
        // the throw comes after the source is built: a Festivals read moved into `load` fails here.
        val loadReads = CopyOnWriteArrayList<String>()
        runBlocking {
            PerfectionData.load(GuideData(GuideDataSource { path ->
                loadReads += path
                File(GuideDataTestFiles.assetsDir, path).inputStream()
            }))
        }
        val festivals = reads.indexOfFirst { it.startsWith("Festivals") }
        assertTrue("Festivals was read: $reads", festivals >= 0)
        assertFalse("load reads no Festivals: $loadReads", loadReads.any { it.startsWith("Festivals") })
        loadReads.distinct().forEach { table ->
            assertTrue("$table (read by load) before Festivals: $reads", reads.indexOf(table) in 0 until festivals)
        }
        assertFalse("no next step is drawn", hasTag(PerfectionTags.NEXT_STEP))
    }

    /** A group entry stand-in: counts reads of its store and, once [destroyed], throws as Navigation does. */
    private class DestroyableOwner : ViewModelStoreOwner {
        private val store = ViewModelStore()
        var reads = 0
        var destroyed = false

        fun clear() = store.clear()

        override val viewModelStore: ViewModelStore
            get() {
                check(!destroyed) { "You cannot access the NavBackStackEntry's ViewModels after it is destroyed" }
                reads += 1
                return store
            }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SHELL_FARM = "Shell Farm"
        const val MAX_FRAMES = 30
    }
}
