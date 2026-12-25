package com.pickledgames.stardewvalleyguide.ui.checklists.fishing

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.FishRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.today.todayDependencies
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-217: the Fishing list ([FishingScreen]) over the real `Fish.json`, the item graph and an in-memory Room, on a
 * Spring farm (a new farm's season). Opened from the Checklists hub or Today in the shell for the routes (asserted
 * with [ShellNavigator.currentRoute]), and on its own for the filters. Every expected count is computed from the
 * table in the test, never by the model under test. The window is tall enough that every row is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h12000dp")
class FishingScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("fishing-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var listOptions: ListDisplayOptionsStore
    private lateinit var nav: NavHostController
    private var farmId: Long = 0
    private val openedItems = mutableListOf<String>()
    private val pushed = mutableListOf<String>()
    private val table: List<FishRow> by lazy { runBlocking { guideData.fish().rows } }

    /** Bumped to recreate the screen: a new composition, as a list opened fresh. */
    private var generation by mutableIntStateOf(0)

    @Before
    fun setUp() {
        // The shell's screens read the app's own options file (ListDisplayOptionsStore.create).
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    /** The shell, on the Checklists tab, with the hub's "Fishing" row tapped. */
    private fun openFromTheHub() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(FishingStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForRows()
    }

    /** The screen alone, its openers recorded. */
    private fun show() {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = { openedItems += it },
            push = { pushed += it },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                key(generation) { WithTestShell(deps.farmStore, deps.guideData) { FishingScreen(deps, ShellTab.Checklists) } }
            }
        }
        waitForRows()
    }

    private fun waitForRows() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(FishingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    /** The fish rows' names, top to bottom. */
    private fun rows(): List<String> = compose.onAllNodesWithTag(FishingListMetric.ROW_TAG).fetchSemanticsNodes().map {
        it.config[SemanticsProperties.ContentDescription].single()
    }

    private fun row(name: String): SemanticsNodeInteraction =
        compose.onNode(hasTestTag(FishingListMetric.ROW_TAG) and hasContentDescription(name))

    /** An inline pill of the header (never the sheet's), by its row's words and its own. */
    private fun pill(row: String, words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
            hasAnyAncestor(hasContentDescription(row)),
    )

    private fun season(words: String) = pill(FishingModel.SEASON_TITLE, words)

    private fun openSheet() {
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.waitForIdle()
    }

    /** Taps the sheet's choice [words]. */
    private fun sheetChoice(words: String) {
        compose.onNode(
            hasContentDescription(words) and hasClickAction() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(name: String) {
        row(name).performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    // The table, read here without the model

    private fun inSpring(row: FishRow) = "spring" in row.seasons

    private fun atTheOcean(row: FishRow) = row.locations.any { location ->
        val text = location.lowercase(Locale.ROOT)
        listOf("ocean", "beach", "pier", "saltwater").any { text.contains(it) }
    }

    // Ticket criteria

    @Test
    fun onASpringFarm_theSpringPillIsOn_andTheListShowsTheSpringFish() {
        openFromTheHub()

        assertEquals("tab/Checklists/fishing", route())
        compose.onNodeWithContentDescription("${FishingStrings.TITLE}, Test Farm").assertExists()
        season("Spring").assertIsSelected()
        val spring = table.filter(::inSpring).map { it.name }
        assertTrue(spring.isNotEmpty() && spring.size < table.size)
        assertEquals(spring.size, rows().size)
        assertEquals(spring.toSet(), rows().toSet())
    }

    @Test
    fun allSeasons_shows77() {
        show()

        season(FishingModel.ALL_PILL_TITLE).performClick()
        compose.waitForIdle()

        season(FishingModel.ALL_PILL_TITLE).assertIsSelected()
        assertEquals(77, table.size)
        assertEquals(77, rows().size)
    }

    @Test
    fun weatherRainy_withLocationOcean_narrowsToTheTablesCount() {
        show()
        openSheet()
        sheetChoice("Rainy")
        sheetChoice("Ocean")

        val expected = table.filter { inSpring(it) && it.weather != "sunny" && atTheOcean(it) }.map { it.name }
        assertTrue(expected.isNotEmpty() && expected.size < table.count(::inSpring))
        assertEquals(expected.toSet(), rows().toSet())
        assertEquals(expected.size, rows().size)
    }

    /**
     * No `Fish.json` fish has a window ending at exactly 21, so the test picks, from the table, a Spring fish whose only
     * window ends latest at or before 21 (the Night preset's start): Night must leave it out and keep an all-day fish.
     */
    @Test
    fun night_excludesAFishWhoseOnlyWindowEndsBy21() {
        val dayFish = table.first { inSpring(it) && it.times.size == 1 && it.times.single().end <= 21 }
        assertTrue(dayFish.name, dayFish.times.single().end <= 21)
        val allDay = table.first { inSpring(it) && it.times.any { window -> window.end > 21 } }
        show()
        assertTrue(rows().contains(dayFish.name))

        openSheet()
        sheetChoice("Night (9pm–2am)")

        assertFalse(rows().contains(dayFish.name))
        assertTrue(rows().contains(allDay.name))
    }

    @Test
    fun locationWeatherAndTime_surviveRecreatingTheScreen_theSeasonDoesNot() {
        show()
        season("Summer").performClick()
        openSheet()
        sheetChoice("Rainy")
        sheetChoice("Ocean")
        sheetChoice("Night (9pm–2am)")
        val before = rows()
        assertTrue(before.isNotEmpty())

        generation++
        waitForRows()

        // Season is back at the farm's (Spring); the three stored filters are kept.
        season("Spring").assertIsSelected()
        val saved = listOptions.options(FishingModel.LIST_ID).extras
        assertEquals("rainy", saved[FishingModel.WEATHER_EXTRA])
        assertEquals("ocean", saved[FishingModel.LOCATION_EXTRA])
        assertEquals("night", saved[FishingModel.TIME_OF_DAY_EXTRA])
        val expected = table.filter {
            inSpring(it) && it.weather != "sunny" && atTheOcean(it) && it.times.any { window -> window.end > 21 && window.start < 26 }
        }.map { it.name }
        assertEquals(expected.toSet(), rows().toSet())
    }

    @Test
    fun tickingPufferfish_storesItsFishRow() {
        show()
        season("Summer").performClick()
        compose.waitForIdle()

        tapBox("Pufferfish")
        compose.waitUntil(TIMEOUT) { db.getTrackerProgressDao().allRows(farmId).isNotEmpty() }

        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals(TrackerDomains.FISH, stored.domain)
        assertEquals("fish", stored.domain)
        assertEquals("(O)128", stored.entityId)
        assertTrue(stored.completed)
        assertEquals(emptyList<String>(), openedItems)
    }

    @Test
    fun tappingPufferfishsRow_opensItsItemScreen() {
        openFromTheHub()
        season(FishingModel.ALL_PILL_TITLE).performClick()
        compose.waitForIdle()

        row("Pufferfish").performClick()

        assertEquals("tab/Checklists/item/(O)128", route())
        assertTrue(db.getTrackerProgressDao().allRows(farmId).isEmpty())
    }

    @Test
    fun todaysFishingLink_opensTheListOnTheTodayTab() {
        showShell()
        val today = todayDependencies(
            farmStore,
            guideData,
            context.getSharedPreferences("fishing-screen-test-today", Context.MODE_PRIVATE),
        ) { ShellNavigator(nav) }

        compose.runOnUiThread { today.openFishing() }
        waitForRows()

        assertEquals("tab/Today/fishing", route())
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Today.key)).assertIsSelected()
    }

    // Route clash (review notes): the hub row and the per-tab list never register one route twice.

    @Test
    fun theListRoute_isRegisteredPerTab_exceptOnChecklists_whereTheHubRowOwnsIt() {
        assertEquals(FishingRoutes.hub, FishingRoutes.list(ShellTab.Checklists))
        assertNull(FishingRoutes.perTabList(ShellTab.Checklists))
        for (tab in ShellTab.entries.filter { it != ShellTab.Checklists }) {
            assertEquals("tab/${tab.key}/fishing", FishingRoutes.perTabList(tab))
            assertTrue(FishingRoutes.perTabList(tab) != FishingRoutes.hub)
        }
    }

    @Test
    fun theListOpens_onEveryTab() {
        showShell()
        for (tab in ShellTab.entries) {
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
            compose.runOnUiThread { ShellNavigator(nav).push(FishingRoutes.list(tab)) }
            waitForRows()
            assertEquals("tab/${tab.key}/fishing", route())
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).assertIsSelected()
        }
    }

    // Beyond the criteria

    /** Review lesson (PR #113): the screen-held season lasts through Back from a pushed screen. */
    @Test
    fun theSeasonChoice_survivesBackFromTheItemScreen() {
        openFromTheHub()
        season(FishingModel.ALL_PILL_TITLE).performClick()
        compose.waitForIdle()
        row("Pufferfish").performClick()
        assertEquals("tab/Checklists/item/(O)128", route())

        compose.runOnUiThread { nav.popBackStack() }
        waitForRows()

        assertEquals("tab/Checklists/fishing", route())
        season(FishingModel.ALL_PILL_TITLE).assertIsSelected()
        assertEquals(77, rows().size)
    }

    /**
     * Every `Fish.json` fish has an `Items.json` item (even the unsourced Goby and jellies), so every row opens the item
     * screen; the fish-detail fallback for a fish with no item (iOS `didSelectRowAt`) is never reached by today's table.
     */
    @Test
    fun anUnsourcedFish_opensItsItemScreen_asEveryFishHasAnItem() {
        val graph = runBlocking { guideData.itemGraph() }
        assertEquals(emptyList<String>(), table.filter { graph.item(it.itemId) == null }.map { it.name })
        val goby = table.first { it.itemId.startsWith("(UNSOURCED)") }
        show()
        season(FishingModel.ALL_PILL_TITLE).performClick()
        compose.waitForIdle()

        row(goby.name).performClick()

        assertEquals(listOf(goby.itemId), openedItems)
        assertEquals(emptyList<String>(), pushed)
    }

    /**
     * iOS `perform(.noMatches)` with a search: only the search clears; the filters stay. (No combination of `Fish.json`
     * filters alone leaves nothing, so the second step, clearing the filters, is the model's `clearFilters`, covered by
     * ASV-206.)
     */
    @Test
    fun noMatchesFromTheSearch_clearsOnlyTheSearch() {
        show()
        val spring = rows()
        compose.onNode(hasSetTextAction()).performTextInput("zzzz")
        compose.waitForIdle()
        assertEquals(emptyList<String>(), rows())

        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).performClick()
        waitForRows()

        season("Spring").assertIsSelected()
        assertEquals(spring, rows())
    }

    /** ASV-702: A–Z, chosen in the sheet, redraws the fish by name and is saved. */
    @Test
    fun choosingAToZ_inTheSheet_reordersTheFish_andIsSaved() {
        show()
        val byName = rows().sortedBy { it.lowercase() }
        assertNotEquals(byName, rows())

        openSheet()
        sheetChoice(ListDisplayOptionsMenu.ALPHABETICAL_TITLE)

        compose.waitUntil(TIMEOUT) { rows() == byName }
        assertEquals(ListSort.ALPHABETICAL, listOptions.options(FishingModel.LIST_ID).sort)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
