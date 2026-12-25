package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.test.hasText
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
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingSort
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-219: the Cooking list ([CookingScreen]) over the real `Recipes.json`, the item graph and an in-memory Room,
 * opened from the Checklists hub in the shell (every route asserted with [ShellNavigator.currentRoute]), and on its
 * own for the rules past the ticket's criteria. The window is tall enough that every row is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h12000dp")
class CookingScreenTest {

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
        context.getSharedPreferences("cooking-screen-test", Context.MODE_PRIVATE),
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

    @Before
    fun setUp() {
        // The shell's screens read the app's own options file (ListDisplayOptionsStore.create).
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell, on the Checklists tab, with the hub's "Cooking" row tapped. */
    private fun openFromTheHub() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(CookingStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForRows()
    }

    /** The screen alone, its item opener recorded; waits for dish rows unless [waitForRows] is false. */
    private fun show(waitForRows: Boolean = true) {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = { openedItems += it },
            push = {},
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { CookingScreen(deps) } }
        }
        if (waitForRows) waitForRows()
    }

    private fun waitForRows() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CookingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    /**
     * Waits until the rows on screen satisfy [condition] (ASV-335, backlog 9.2.1). A menu, pill, search or tick re-runs
     * `CookingModel.state`, which reads the dishes through `GuideData.cached` on `Dispatchers.IO` and the cooked set
     * through a Room invalidation; `waitForIdle` tracks neither, so a read right after it can still see the old list.
     */
    private fun waitForRows(condition: (List<String>) -> Boolean) {
        compose.waitUntil(TIMEOUT) { condition(rows()) }
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    /** Every row as TalkBack reads it ("Fried Egg, 35 gold, 22 health, 50 energy"), top to bottom. */
    private fun spoken(): List<String> = compose.onAllNodesWithTag(CookingListMetric.ROW_TAG).fetchSemanticsNodes().map {
        it.config[SemanticsProperties.ContentDescription].single()
    }

    /** The dish rows' names, top to bottom. */
    private fun rows(): List<String> = spoken().map { it.substringBefore(", ") }

    private fun row(name: String): SemanticsNodeInteraction =
        compose.onNode(hasTestTag(CookingListMetric.ROW_TAG) and hasContentDescription("$name, ", substring = true))

    /** An inline pill of the header (never the sheet's), by its row's words and its own. */
    private fun pill(row: String, words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
            hasAnyAncestor(hasContentDescription(row)),
    )

    /** A pill in the open "Sort & filter" sheet. */
    private fun sheetPill(words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
    )

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(name: String) {
        row(name).performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    private fun stored(): List<String> = db.getTrackerProgressDao().allRows(farmId).map { "${it.domain}/${it.entityId} ${it.completed}" }

    // Ticket criteria

    @Test
    fun theHubsCookingRow_opensIt_with81Rows() {
        openFromTheHub()

        assertEquals("tab/Checklists/cooking", route())
        compose.onNodeWithContentDescription("${CookingStrings.TITLE}, Test Farm").assertExists()
        assertEquals(81, rows().size)
        assertEquals(81, rows().toSet().size)
    }

    @Test
    fun friedEggsRow_reads35Gold22Health50Energy_fromRecipesJson() {
        openFromTheHub()
        val egg = runBlocking { guideData.recipes().rows.single { it.kind == "cooking" && it.name == "Fried Egg" } }
        assertEquals(listOf(35, 22, 50), listOf(egg.stats.price, egg.stats.health, egg.stats.energy))

        assertTrue(spoken().contains("Fried Egg, 35 gold, 22 health, 50 energy"))
        row("Fried Egg").assertExists()
    }

    @Test
    fun sortPriceHighToLow_putsTheHighestPriceFirst() {
        openFromTheHub()
        val dishes = runBlocking { CookingModel.dishRows(guideData) }
        val highest = dishes.maxOf { it.stats.price!! }
        val expectedFirst = dishes.filter { it.stats.price == highest }.minOf { it.name }

        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).performClick()
        compose.waitForIdle()
        sheetPill(CookingModel.PRICE_TITLE).performScrollTo().performClick()
        compose.waitForIdle()
        sheetPill(ListDisplayOptionsMenu.HIGH_TO_LOW_TITLE).performScrollTo().performClick()
        waitForRows { it.firstOrNull() == expectedFirst }

        assertEquals(expectedFirst, rows().first())
        val prices = rows().map { name -> dishes.single { it.name == name }.stats.price!! }
        assertEquals(prices.sortedDescending(), prices)
        val saved = listOptions.options(CookingModel.LIST_ID)
        assertEquals(CookingSort.PRICE.raw, saved.customSort)
        assertEquals(CookingModel.HIGH_FIRST_VALUE, saved.extras[CookingModel.ORDER_EXTRA])
    }

    /** ASV-702: the sheet's Energy and Health sorts, high first, reorder the dishes by that figure and are saved. */
    @Test
    fun sortEnergyThenHealth_highToLow_reordersTheDishes_andIsSaved() {
        openFromTheHub()
        val dishes = runBlocking { CookingModel.dishRows(guideData) }.associateBy { it.name }
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).performClick()
        compose.waitForIdle()

        fun check(title: String, sort: CookingSort, figure: (String) -> Int) {
            sheetPill(title).performScrollTo().performClick()
            compose.waitForIdle()
            sheetPill(ListDisplayOptionsMenu.HIGH_TO_LOW_TITLE).performScrollTo().performClick()
            waitForRows { names -> names.map(figure).let { it == it.sortedDescending() } }
            assertEquals(sort.raw, listOptions.options(CookingModel.LIST_ID).customSort)
        }
        check(CookingModel.ENERGY_TITLE, CookingSort.ENERGY) { dishes.getValue(it).stats.energy!! }
        // Back to name order in between: Energy's order alone could satisfy the Health check.
        sheetPill(ListDisplayOptionsMenu.ALPHABETICAL_TITLE).performScrollTo().performClick()
        waitForRows { it == it.sorted() }
        check(CookingModel.HEALTH_TITLE, CookingSort.HEALTH) { dishes.getValue(it).stats.health!! }
    }

    @Test
    fun tickingFriedEgg_storesEventIds28_andMissingHidesIt() {
        openFromTheHub()

        tapBox("Fried Egg")
        compose.waitUntil(TIMEOUT) { stored().isNotEmpty() }

        assertEquals(listOf("${TrackerDomains.COOKED_DISHES}/28 true"), stored())
        assertEquals(listOf("eventIds/28 true"), stored())
        // The box cooked in place: the list is still up.
        assertEquals("tab/Checklists/cooking", route())

        pill(ListDisplayOptionsMenu.COMPLETED_TITLE, ListDisplayOptionsMenu.MISSING_PILL_TITLE).performClick()
        // On the screen, not the database: the cooked set reaches the list through a Room invalidation.
        waitForRows { it.size == 80 && "Fried Egg" !in it }

        pill(ListDisplayOptionsMenu.COMPLETED_TITLE, ListDisplayOptionsMenu.MISSING_PILL_TITLE).assertIsSelected()
        assertTrue("Fried Egg" !in rows())
        assertEquals(80, rows().size)
    }

    // Beyond the criteria

    /**
     * A row's tap opens the dish's item and writes nothing. ASV-444 (BACKLOG 11.9.10): the store is read only after
     * the route has changed, the screen has gone idle with the clock run on past any delayed write, and Room's thread
     * has run everything handed to it, so a write the tap started late is caught, not raced.
     */
    @Test
    fun tappingARow_opensItsItemScreen() {
        openFromTheHub()

        row("Fried Egg").performClick()
        compose.waitUntil(TIMEOUT) { ShellNavigator(nav).currentRoute() == "tab/Checklists/item/(O)194" }
        compose.mainClock.advanceTimeBy(SETTLE_MS)
        compose.waitForIdle()
        drainRoom()
        compose.waitForIdle()

        assertEquals("tab/Checklists/item/(O)194", route())
        assertEquals(emptyList<String>(), stored())
    }

    /** Waits until Room's one thread ([RoomTestDb.io]) has run every write handed to it so far. */
    private fun drainRoom() = runBlocking { withContext(room.io) {} }

    @Test
    fun aSearchThatLeavesNothing_drawsNoMatches_andItsTapClearsTheSearch() {
        show()
        compose.onNode(hasSetTextAction()).performTextInput("zzzz")
        waitForRows { it.isEmpty() }

        assertEquals(emptyList<String>(), rows())
        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).performClick()
        waitForRows { it.size == 81 }
        assertEquals(81, rows().size)
        assertEquals(emptyList<String>(), openedItems)
    }

    @Test
    fun everyDishCookedUnderMissing_drawsAllDone_andItsTapShowsCompletedAgain() {
        val keys = runBlocking { CookingModel.dishRows(guideData).map { it.legacyKey.toString() } }
        runBlocking { keys.forEach { farmStore.setCompleted(farmId, TrackerDomains.COOKED_DISHES, it, true) } }
        listOptions.save(ListDisplayOptions(showCompleted = false), CookingModel.LIST_ID)
        show(waitForRows = false)
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(StardewComponentStrings.ALL_DONE)).fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithText(StardewComponentStrings.ALL_DONE).performClick()
        waitForRows { it.size == 81 }

        assertEquals(81, rows().size)
        assertTrue(listOptions.options(CookingModel.LIST_ID).showCompleted)
    }

    @Test
    fun aSavedCustomSortTheListNoLongerOffers_fallsBackToTheSavedStandardSort() {
        listOptions.save(ListDisplayOptions(sort = ListSort.ALPHABETICAL).withCustomSort("calories"), CookingModel.LIST_ID)
        show()

        val names = runBlocking { CookingModel.dishRows(guideData).map { it.name } }
        assertEquals(names.sorted(), rows())
    }

    @Test
    fun theRowsSpriteIsItsItemsSpriteKey() = runBlocking {
        val graph = guideData.itemGraph()
        val egg = CookingModel.dishRows(guideData).single { it.name == "Fried Egg" }
        val dish = Dish.of(egg, isCompleted = false)
        assertEquals("Fried_Egg", CookingListMetric.sprite(dish, graph))
        // ASV-220: an item with no spriteKey draws nothing (iOS `ItemSpriteLookup`), never its name; no item id, the name.
        assertEquals(null, CookingListMetric.itemSprite("(O)829", "Ginger", graph))
        assertEquals("Fish", CookingListMetric.itemSprite(null, "Fish", graph))
        assertEquals(null, CookingListMetric.sprite(dish, graph = null))
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** How far the clock runs past a row tap before the store is read: longer than any write a tap could delay. */
        const val SETTLE_MS = 5_000L
    }
}
