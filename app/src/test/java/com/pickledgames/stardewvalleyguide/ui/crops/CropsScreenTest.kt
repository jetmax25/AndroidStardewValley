package com.pickledgames.stardewvalleyguide.ui.crops

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import com.pickledgames.stardewvalleyguide.crops.CropSort
import com.pickledgames.stardewvalleyguide.crops.CropsDomains
import com.pickledgames.stardewvalleyguide.crops.CropsListModel
import com.pickledgames.stardewvalleyguide.crops.CropsText
import com.pickledgames.stardewvalleyguide.crops.FruitTreeRow
import com.pickledgames.stardewvalleyguide.crops.fruitTrees
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.today.todayDependencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-420: the Crops list ([CropsScreen]) over the real `Crops.json`, `FruitTrees.json`, the item graph and an
 * in-memory Room, on a Spring day-1 farm (a new farm's date). It ports the screen cases of iOS `CropsDisplayOptionsTests`
 * (`Packages/CropsFeature/Tests/CropsFeatureTests/` at `034ccf35`), each named after the case it ports, over the real
 * tables instead of iOS's `SortLoader` (the model cases are `CropsListModelTest`'s, ASV-419). Opened from the Farm hub or
 * Today in the shell for the routes (asserted with [ShellNavigator.currentRoute]), and on its own for the rest. Expected
 * rows are read from the tables in the test, or from what the screen drew, never from the model under test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h12000dp")
class CropsScreenTest {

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
        context.getSharedPreferences("crops-screen-test", Context.MODE_PRIVATE),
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
    private val crops: List<CropRow> by lazy { runBlocking { guideData.crops().rows } }
    private val trees: List<FruitTreeRow> by lazy { runBlocking { guideData.fruitTrees().rows } }

    @Before
    fun setUp() {
        // The shell's screens read the app's own options file (ListDisplayOptionsStore.create).
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    private fun environment() = ShellEnvironment(guideData, farmStore, composer, farmName = MutableStateFlow("Test Farm"))

    private fun showShell() {
        val environment = environment()
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    /** The shell, on the Farm tab, with the hub's "Crops" row tapped. */
    private fun openFromTheFarmHub() {
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.onNode(
            hasContentDescription(CropsText.SCREEN_TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
        ).performScrollTo().performClick()
        waitForRows()
    }

    /** Today's `openCrops`, on the Today tab of a shell already shown. */
    private fun openFromToday() {
        val today = todayDependencies(
            farmStore,
            guideData,
            context.getSharedPreferences("crops-screen-test-today", Context.MODE_PRIVATE),
        ) { ShellNavigator(nav) }
        tab(ShellTab.Today).performClick()
        compose.runOnUiThread { today.openCrops() }
        waitForRows()
    }

    /** The screen alone, its openers recorded. */
    private fun show() {
        val deps = FarmDependencies(
            guideData = guideData,
            farmStore = farmStore,
            push = { pushed += it },
            openItem = { openedItems += it },
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
        )
        val environment = environment()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    CropsScreen(deps, ShellTab.Farm)
                }
            }
        }
        waitForRows()
    }

    private fun waitForRows() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CropsListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForRows(condition: (List<String>) -> Boolean) {
        compose.waitUntil(TIMEOUT) { condition(rows()) }
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    /** Every crop row as TalkBack reads it ("Parsnip, Seeds 20 gold, sells for 35 gold, 4 days"), top to bottom. */
    private fun spoken(tag: String = CropsListMetric.ROW_TAG): List<String> =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().map { it.config[SemanticsProperties.ContentDescription].single() }

    /** The crop rows' names, top to bottom (iOS `drawnTitles`). */
    private fun rows(): List<String> = spoken().map { it.substringBefore(", ") }

    private fun row(name: String, tag: String = CropsListMetric.ROW_TAG): SemanticsNodeInteraction =
        compose.onNode(hasTestTag(tag) and hasContentDescription("$name, ", substring = true))

    /** An inline pill of the header (never the sheet's), by its row's words and its own. */
    private fun pill(row: String, words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
            hasAnyAncestor(hasContentDescription(row)),
    )

    private fun season(words: String) = pill(CropsText.SEASON_TITLE, words)

    /** The words of the header's pill row [row] (not the sheet's), left to right. */
    private fun pillWords(row: String): List<String> = compose.onAllNodes(
        hasClickAction() and hasAnyAncestor(hasContentDescription(row)) and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
    ).fetchSemanticsNodes().map { it.config[SemanticsProperties.ContentDescription].single() }

    private fun openSheet() {
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.waitForIdle()
    }

    /** Back on the sheet's own window (the activity's Back would pop the list). */
    private fun closeSheet() {
        Espresso.pressBack()
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(StardewFilterSheetMetric.TEST_TAG).fetchSemanticsNodes().isEmpty()
        }
    }

    /** The open sheet's section titles, top to bottom. */
    private fun sheetSections(): List<String> = compose.onAllNodes(
        isHeading() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
    ).fetchSemanticsNodes().map { node -> node.config[SemanticsProperties.Text].joinToString("") { it.text } }

    /** The words of the open sheet's choices, all sections, top to bottom. */
    private fun sheetWords(): List<String> = compose.onAllNodes(
        hasClickAction() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
    ).fetchSemanticsNodes().map { it.config[SemanticsProperties.ContentDescription].single() }

    /** Taps the sheet's choice [words]. */
    private fun sheetChoice(words: String) {
        compose.onNode(
            hasContentDescription(words) and hasClickAction() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** Opens the sheet, taps [words], closes it. */
    private fun choose(words: String) {
        openSheet()
        sheetChoice(words)
        closeSheet()
    }

    private fun itemIdOf(name: String): String = crops.single { it.name == name }.itemId

    private fun inSeason(row: CropRow, season: Season) = season.raw in row.seasons

    // Pills (iOS "Pills")

    /** iOS `testTheInlinePillsAreSeasonAndSortIsInTheSheet`: Season is the one inline row; Sort is in the sheet. */
    @Test
    fun testTheInlinePillsAreSeasonAndSortIsInTheSheet() {
        show()

        assertEquals(listOf("Season"), CropsListModel.PILL_SECTIONS)
        assertEquals(listOf("All", "Spring", "Summer", "Fall", "Winter"), pillWords(CropsText.SEASON_TITLE))
        assertEquals(emptyList<String>(), pillWords(ListDisplayOptionsMenu.SORT_TITLE))
        assertEquals(emptyList<String>(), pillWords(ListDisplayOptionsMenu.COMPLETED_TITLE))

        openSheet()
        // With a farm, "Too late to plant" follows Sort (iOS with its farm services); no Order for the in-game sort.
        assertEquals(listOf("Sort", "Too late to plant", "Giant crops", "Regrowing"), sheetSections())
        assertEquals(
            listOf("In-game order", "A–Z", "Price", "Time", "Gold/Day", "Hide", "Show", "All crops", "Giant only", "All crops", "Regrowing only"),
            sheetWords(),
        )
    }

    /** iOS `testTheHeaderIsThePatternsWithSearchCrops`: the bar, then the field "Search crops", then "Sort & filter". */
    @Test
    fun testTheHeaderIsThePatternsWithSearchCrops() {
        show()

        compose.onNodeWithContentDescription("${CropsText.SCREEN_TITLE}, Test Farm").assertExists()
        compose.onNode(hasSetTextAction() and hasContentDescription(CropsText.PLACEHOLDER)).assertExists()
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).assertExists()
        // The list has no Report button (only the crop page reports).
        assertTrue(compose.onAllNodes(hasContentDescription(StardewReportButtonMetric.LABEL)).fetchSemanticsNodes().isEmpty())
    }

    /** iOS `testATapOnSortAndFilterOpensTheSheet`. */
    @Test
    fun testATapOnSortAndFilterOpensTheSheet() {
        show()
        assertTrue(compose.onAllNodesWithTag(StardewFilterSheetMetric.TEST_TAG).fetchSemanticsNodes().isEmpty())

        openSheet()

        compose.onNodeWithTag(StardewFilterSheetMetric.TEST_TAG).assertExists()
    }

    // Season

    /** iOS `testTheSeasonPillNamesTheSeasonAndNoPlankIsLeft`: the pill says the season; no plank over the crops. */
    @Test
    fun testTheSeasonPillNamesTheSeasonAndNoPlankIsLeft() {
        show()
        season("Spring").assertIsSelected()
        // The one plank is the fruit trees', after the crops: no section header names the season.
        assertEquals(1, compose.onAllNodesWithTag(CropsListMetric.PLANK_TAG).fetchSemanticsNodes().size)
        assertTrue(compose.onAllNodes(hasText("Spring")).fetchSemanticsNodes().isEmpty())

        season("Summer").performClick()
        waitForRows { names -> names.isNotEmpty() && names.all { name -> inSeason(crops.first { it.name == name }, Season.SUMMER) } }
        season("Summer").assertIsSelected()
        season("Spring").assertIsNotSelected()
        val summer = crops.filter { inSeason(it, Season.SUMMER) }.map { it.name }
        assertEquals(summer.sorted(), rows().sorted())

        season(CropsText.ALL_PILL_TITLE).performClick()
        waitForRows { it.size == crops.size }
        season(CropsText.ALL_PILL_TITLE).assertIsSelected()
    }

    /**
     * iOS `testAChosenSeasonSurvivesAReturnUntilTheFarmMoves`: All seasons lasts through Back from a crop's item page;
     * a farm season that moves while the list is hidden moves the choice when it comes back.
     */
    @Test
    fun testAChosenSeasonSurvivesAReturnUntilTheFarmMoves() {
        openFromTheFarmHub()
        season(CropsText.ALL_PILL_TITLE).performClick()
        waitForRows { it.size == crops.size }

        row("Parsnip").performScrollTo().performClick()
        assertEquals("tab/Farm/item/(O)24", route())
        compose.runOnUiThread { nav.popBackStack() }
        waitForRows()
        assertEquals("tab/Farm/crops", route())
        season(CropsText.ALL_PILL_TITLE).assertIsSelected()
        assertEquals(crops.size, rows().size)

        row("Parsnip").performScrollTo().performClick()
        runBlocking { farmStore.updateContext(farmId) { it.copy(season = Season.SUMMER) } }
        compose.runOnUiThread { nav.popBackStack() }
        waitForRows { names -> "Melon" in names && "Parsnip" !in names }

        season("Summer").assertIsSelected()
        season(CropsText.ALL_PILL_TITLE).assertIsNotSelected()
        assertTrue(rows().all { name -> inSeason(crops.first { it.name == name }, Season.SUMMER) })
    }

    // Row under the finger

    /** iOS `testATapAfterASortLandsOnTheRowDrawnThere`: each tap opens the row drawn first after each change. */
    @Test
    fun testATapAfterASortLandsOnTheRowDrawnThere() {
        show()
        val inGame = rows().first()
        compose.onAllNodesWithTag(CropsListMetric.ROW_TAG)[0].performClick()

        choose(ListDisplayOptionsMenu.ALPHABETICAL_TITLE)
        waitForRows { it.firstOrNull() != inGame }
        val aToZ = rows().first()
        compose.onAllNodesWithTag(CropsListMetric.ROW_TAG)[0].performClick()

        season("Summer").performClick()
        waitForRows { names -> names.isNotEmpty() && inSeason(crops.first { it.name == names.first() }, Season.SUMMER) }
        val summer = rows().first()
        compose.onAllNodesWithTag(CropsListMetric.ROW_TAG)[0].performClick()

        assertEquals("Parsnip", inGame)
        assertEquals(crops.filter { inSeason(it, Season.SPRING) }.minOf { it.name }, aToZ)
        assertEquals(crops.filter { inSeason(it, Season.SUMMER) }.minOf { it.name }, summer)
        assertEquals(listOf("(O)24", itemIdOf(aToZ), itemIdOf(summer)), openedItems)
        assertEquals(emptyList<String>(), pushed)
    }

    // Two live lists (iOS "Two live lists")

    /**
     * iOS `testPoppingBackRedrawsWhatTheOtherStackSaved`: the Farm tab's list, under a crop's item page, comes back with
     * the sort the Today tab's list saved meanwhile, and its sheet with that sort's Order section.
     */
    @Test
    fun testPoppingBackRedrawsWhatTheOtherStackSaved() {
        openFromTheFarmHub()
        val inGame = rows()
        row("Parsnip").performScrollTo().performClick()
        assertEquals("tab/Farm/item/(O)24", route())

        openFromToday()
        assertEquals("tab/Today/crops", route())
        choose(CropsText.TIME_TITLE)
        waitForRows { it.isNotEmpty() && it != inGame }
        val byTime = rows()

        tab(ShellTab.Farm).performClick()
        assertEquals("tab/Farm/item/(O)24", route())
        compose.runOnUiThread { nav.popBackStack() }
        waitForRows { it == byTime }

        assertEquals("tab/Farm/crops", route())
        assertEquals(byTime, rows())
        openSheet()
        assertTrue(sheetSections().contains(ListDisplayOptionsMenu.ORDER_TITLE))
    }

    /**
     * iOS `testAListComingBackKeepsWhatItsTwinSaved`: the list underneath takes its twin's Price before its own High to
     * low, so its choice never writes the old sort over the newer one.
     */
    @Test
    fun testAListComingBackKeepsWhatItsTwinSaved() {
        openFromTheFarmHub()
        row("Parsnip").performScrollTo().performClick()
        openFromToday()
        choose(CropsText.PRICE_TITLE)

        tab(ShellTab.Farm).performClick()
        compose.runOnUiThread { nav.popBackStack() }
        waitForRows()
        choose(ListDisplayOptionsMenu.HIGH_TO_LOW_TITLE)

        val saved = listOptions.options(CropsListModel.LIST_ID)
        assertEquals(CropSort.PRICE.raw, saved.customSort)
        assertEquals(CropsListModel.HIGH_FIRST_VALUE, saved.extras[CropsListModel.ORDER_EXTRA])
    }

    // Routes: each on the tab the list is on

    @Test
    fun onTheFarmTab_aCropOpensItsItem_aTreeItsPage_andMyPlantingsItsRoute() {
        openFromTheFarmHub()
        assertEquals("tab/Farm/crops", route())
        checkTheRoutes(ShellTab.Farm)
    }

    @Test
    fun onTheTodayTab_aCropOpensItsItem_aTreeItsPage_andMyPlantingsItsRoute() {
        showShell()
        openFromToday()
        assertEquals("tab/Today/crops", route())
        tab(ShellTab.Today).assertIsSelected()
        checkTheRoutes(ShellTab.Today)
    }

    private fun checkTheRoutes(shellTab: ShellTab) {
        val key = shellTab.key
        val list = "tab/$key/crops"
        val tree = trees.first { Season.SPRING.raw in it.seasons }

        row("Parsnip").performScrollTo().performClick()
        assertEquals("tab/$key/item/(O)24", route())
        compose.runOnUiThread { nav.popBackStack() }
        waitForRows()

        row(tree.name, CropsListMetric.TREE_TAG).performScrollTo().performClick()
        // ASV-540: the fruit's item page, the tree page as its "Crops details" (iOS `openItem(tree.fruitItemID)`).
        assertEquals("tab/$key/fruitTree/${tree.id}/item", route())
        // Its "Crops details" pushes the tree page on the same tab.
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Crops details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Crops details").performScrollTo().performClick()
        assertEquals("tab/$key/fruitTree/${tree.id}", route())
        compose.runOnUiThread { nav.popBackStack() }
        compose.runOnUiThread { nav.popBackStack() }
        waitForRows()

        // A fruit item page's "Loved by" tile pushes the villager on the same tab (Peach: Robin, from GiftTastes.json).
        compose.runOnUiThread { ShellNavigator(nav).push(CropsRoutes.fruitItem(shellTab, "(O)636")) }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription("Robin")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Robin").performScrollTo().performClick()
        assertEquals("tab/$key/villager/Robin", route())
        compose.runOnUiThread { nav.popBackStack() }
        compose.runOnUiThread { nav.popBackStack() }
        waitForRows()

        compose.onNodeWithTag(CropsListMetric.PLANTINGS_TAG).performScrollTo().performClick()
        assertEquals("tab/$key/crops/plantings", route())
        tab(shellTab).assertIsSelected()
        compose.runOnUiThread { nav.popBackStack() }
        assertEquals(list, route())
    }

    /**
     * iOS `CropsPlanningTests.testFruitTreesFollowTheSeasonAndNeverTheCut`'s open half (`opened == ["(O)638"]`, "the
     * fruit's item screen"): Cherry Tree's row opens the item page of `(O)638`, whose "Crops details" (iOS
     * `domainName: "Crops"`) pushes the tree page; Back returns to the item page, Back again to the list. The list half
     * is `CropsListModelTest`'s case of the same name.
     */
    @Test
    fun testFruitTreesFollowTheSeasonAndNeverTheCut_opensTheFruitsItemPage() {
        openFromTheFarmHub()

        row("Cherry Tree", CropsListMetric.TREE_TAG).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Crops details").fetchSemanticsNodes().isNotEmpty() }
        assertEquals("tab/Farm/fruitTree/(O)638/item", route())
        compose.onNodeWithText("Cherry").assertExists()

        compose.onNodeWithText("Crops details").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(FruitTreePageMetric.SCREEN_TAG).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("tab/Farm/fruitTree/(O)638", route())
        assertTrue(compose.onAllNodesWithText("Cherry Tree").fetchSemanticsNodes().isNotEmpty())

        Espresso.pressBack()
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Crops details").fetchSemanticsNodes().isNotEmpty() }
        assertEquals("tab/Farm/fruitTree/(O)638/item", route())

        Espresso.pressBack()
        waitForRows()
        assertEquals("tab/Farm/crops", route())
    }

    /** An id `FruitTrees.json` does not hold opens the item page of no item, never a crash. */
    @Test
    fun anUnknownTreesItemPage_isTheItemPageOfNothing() {
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(CropsRoutes.fruitItem(ShellTab.Farm, "(O)99999")) }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription("This item isn't in the guide.")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("tab/Farm/fruitTree/(O)99999/item", route())
        assertTrue(compose.onAllNodesWithText("Crops details").fetchSemanticsNodes().isEmpty())
    }

    // Beyond the criteria

    /** iOS `CropsDisplayOptionsTests`' row label: Parsnip's seeds 20g, sells for 35g, 4 days (literals from `Crops.json`). */
    @Test
    fun parsnipsRow_readsItsSeedSellAndDays_andTheFruitTreesFollowThePlank() {
        show()

        // On the farm's season the row adds its last safe day after iOS's three figures.
        assertTrue(spoken().any { it.startsWith("Parsnip, Seeds 20 gold, sells for 35 gold, 4 days, last safe day ") })
        season("Summer").performClick()
        season(CropsText.ALL_PILL_TITLE).performClick()
        waitForRows { it.size == crops.size }
        assertTrue(spoken().contains("Parsnip, Seeds 20 gold, sells for 35 gold, 4 days"))
        season("Spring").performClick()
        waitForRows { it.size < crops.size }
        val springTrees = trees.filter { Season.SPRING.raw in it.seasons }.map { it.name }
        assertTrue(springTrees.isNotEmpty())
        assertEquals(springTrees.sorted(), spoken(CropsListMetric.TREE_TAG).map { it.substringBefore(", ") }.sorted())
        compose.onNodeWithTag(CropsListMetric.PLANK_TAG).assertExists()
    }

    /** "My plantings" counts the plantings not marked Harvested: none on a new farm. */
    @Test
    fun myPlantings_saysNoneGrowing_onANewFarm() {
        show()
        assertEquals(listOf("${CropsText.MY_PLANTINGS_TITLE}, ${CropsText.growing(0)}"), spoken(CropsListMetric.PLANTINGS_TAG))
        assertEquals("plantings", CropsDomains.PLANTINGS)
    }

    /**
     * LANES rule 6 and iOS `testNoMatchesClearsTheQueryThenTheSeason` (its search half): a search that leaves nothing
     * draws the empty-state row under the header, and no "My plantings"; its tap clears the search and keeps the season.
     */
    @Test
    fun aSearchThatLeavesNothing_drawsNoMatches_andItsTapClearsTheSearch() {
        show()
        val spring = rows()

        compose.onNode(hasSetTextAction()).performTextInput("zzzz")
        waitForRows { it.isEmpty() }

        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).assertExists()
        assertTrue(compose.onAllNodesWithTag(CropsListMetric.PLANTINGS_TAG).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).performClick()
        waitForRows { it == spring }

        season("Spring").assertIsSelected()
        assertEquals(emptyList<String>(), openedItems)
    }

    /** LANES rule 6: while the tables load the list draws its header alone: no row, no empty-state row. */
    @Test
    fun whileItLoads_theListDrawsItsHeaderAlone() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CropsList(
                    state = null,
                    menu = null,
                    farmName = null,
                    graph = null,
                    onSearch = {},
                    onAllSeasons = {},
                    onOpenCrop = {},
                    onOpenTree = {},
                    onOpenPlantings = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onNode(hasSetTextAction() and hasContentDescription(CropsText.PLACEHOLDER)).assertExists()
        assertTrue(compose.onAllNodesWithTag(CropsListMetric.ROW_TAG).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithTag(CropsListMetric.PLANTINGS_TAG).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(hasText(StardewComponentStrings.NO_MATCHES)).fetchSemanticsNodes().isEmpty())
    }

    /** The seasons the screen saves: "all" for All seasons, else the season's raw value. */
    @Test
    fun theSavedSeasonWords_roundTrip() {
        for (season in listOf<Season?>(null) + Season.entries) {
            assertEquals(season, CropsListMetric.season(CropsListMetric.seasonRaw(season)))
        }
        assertNotEquals(CropsListMetric.seasonRaw(null), Season.SPRING.raw)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
