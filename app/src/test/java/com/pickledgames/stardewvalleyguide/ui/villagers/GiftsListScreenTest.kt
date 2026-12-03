package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileForm
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.villagers.GiftCategory
import com.pickledgames.stardewvalleyguide.villagers.GiftReaction
import com.pickledgames.stardewvalleyguide.villagers.GiftsModel
import com.pickledgames.stardewvalleyguide.villagers.Reaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

/**
 * ASV-171: the Gifts list ([GiftsList]) over iOS's test tables, its screen cases ported by name from
 * `GiftsDisplayOptionsTests` (the `SortLoader` data) and `GiftsFeatureTests` (the `StubLoader` data) at `034ccf35`.
 * The villager-keyed cases there are the villager page's (ASV-169). Tall enough that every tile is composed. No
 * database: the list reads only the model and the list options store.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1500dp-xhdpi")
class GiftsListScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var store: ListDisplayOptionsStore
    private val opened = mutableListOf<String>()

    /** Bumped to recreate the screen: a new composition reads the store again, as a new screen does. */
    private var generation by mutableIntStateOf(0)

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = ListDisplayOptionsStore(preferences)
    }

    // Data

    /**
     * iOS `SortLoader.giftReactions`: `GiftTastes.json`'s string order of ids, Amethyst's category made `""` so a
     * numbered item sits beside the two unnumbered ones under "Other", and Alex's Carp the same item a second time.
     */
    private fun sortContent(): GiftsListContent {
        fun gift(name: String, category: String, reaction: Reaction, villager: String = "Abigail") =
            GiftReaction(villager, name, category, reaction)
        val reactions = listOf(
            gift("Pumpkin", "Vegetable", Reaction.LOVE),
            gift("Amethyst", "", Reaction.LOVE),
            gift("Stardrop Tea", "", Reaction.LOVE),
            gift("All Tackle", "", Reaction.LOVE),
            gift("Carp", "Fish", Reaction.HATE),
            gift("Algae", "Fish", Reaction.HATE),
            gift("Carp", "Fish", Reaction.LOVE, villager = "Alex"),
        )
        return GiftsListContent(GiftsModel(reactions) { SORT_IDS[it] }, itemIdForName = { SORT_IDS[it] }, sprite = NO_GRAPH_SPRITE)
    }

    /** iOS `StubLoader.giftReactions`: one Mineral, one Crop, one Cooking item; only Amethyst has an item id. */
    private fun stubContent(): GiftsListContent {
        val reactions = listOf(
            GiftReaction("Abigail", "Amethyst", "Mineral", Reaction.LOVE),
            GiftReaction("Abigail", "Wheat", "Crop", Reaction.HATE),
            GiftReaction("Alex", "Salmon Dinner", "Cooking", Reaction.LOVE),
        )
        val ids: (String) -> String? = { if (it == "Amethyst") "(O)66" else null }
        return GiftsListContent(GiftsModel(reactions, ids), ids, NO_GRAPH_SPRITE)
    }

    // Driving

    private fun show(content: GiftsListContent? = sortContent()) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                key(generation) {
                    GiftsList(content, store, onOpenItem = { opened += it }, farmName = "Test Farm")
                }
            }
        }
        compose.waitForIdle()
    }

    /** Recreates the screen, as coming back to it does, and waits until it draws [expected]. */
    private fun recreate(expected: List<String>) {
        compose.runOnIdle { generation++ }
        compose.waitUntil(5_000) { tiles() == expected }
    }

    private val inList = hasAnyAncestor(hasTestTag(GiftsListMetric.LIST_TAG))

    /** The drawn tiles' names, top to bottom, left to right (iOS `drawnNames`): every list node that is a tile. */
    private fun tiles(): List<String> = compose.onAllNodes(inList and !isHeading()).fetchSemanticsNodes()
        .filter(::isTile)
        .map { it.config[SemanticsProperties.ContentDescription].single() }

    private fun isTile(node: SemanticsNode): Boolean {
        val description = node.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull() ?: return false
        if (SemanticsProperties.EditableText in node.config) return false
        return description != GiftsListStrings.SEARCH_PLACEHOLDER &&
            !description.startsWith(StardewComponentStrings.SORT_AND_FILTER) &&
            description != StardewComponentStrings.NO_MATCHES
    }

    /** The planks' titles, top to bottom (iOS `livePlanks`): the list's headings. */
    private fun planks(): List<String> = compose.onAllNodes(inList and isHeading()).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.ContentDescription].single() }

    private fun tile(name: String) = compose.onNode(inList and hasContentDescription(name) and !isHeading())

    private fun searchField() = compose.onNode(hasSetTextAction())

    private fun sortAndFilter() = compose.onNode(
        hasContentDescription(StardewComponentStrings.SORT_AND_FILTER) and hasClickAction() and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
    )

    private val inSheet = hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG))

    /** Opens the sheet from the header and picks [title] there, as the sheet's pill does. */
    private fun choose(title: String) {
        sortAndFilter().performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(title) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription(title) and inSheet).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun noMatchesRow() = compose.onNodeWithText(StardewComponentStrings.NO_MATCHES)

    // The ticket's criteria (and iOS GiftsDisplayOptionsTests' list cases, by name)

    /** SVG-486: one tile per item, Alex's Carp not a second time; in-game order within a category by item id, an
     * unnumbered name after the numbered ones, A–Z; A–Z is by name, and it persists under `"gifts"`. */
    @Test
    fun testTheListRunsItemsInGameWithinEachCategoryAndAToZPersists() {
        show()
        assertEquals(IN_GAME_ITEMS, tiles())
        assertEquals(tiles().toSet().size, tiles().size)

        choose(ListDisplayOptionsMenu.ALPHABETICAL_TITLE)

        compose.waitUntil(5_000) { tiles() == A_TO_Z_ITEMS }
        assertEquals(ListSort.ALPHABETICAL, store.options(GiftsListMetric.LIST_ID).sort)
        // The ticket: A–Z survives recreating the screen.
        recreate(A_TO_Z_ITEMS)
        assertEquals(A_TO_Z_ITEMS, tiles())
    }

    /** SVG-486: the planks are the categories A–Z under either sort; an item whose category is `""` is under "Other",
     * last. */
    @Test
    fun testThePlanksAreTheCategoriesAToZWithOtherLastUnderEitherSort() {
        show()
        assertEquals(listOf("Fish", "Vegetable", GiftCategory.OTHER_TITLE), planks())
        assertEquals(listOf("Amethyst", "All Tackle", "Stardrop Tea"), tiles().takeLast(3))

        choose(ListDisplayOptionsMenu.ALPHABETICAL_TITLE)

        compose.waitUntil(5_000) { tiles() == A_TO_Z_ITEMS }
        assertEquals(listOf("Fish", "Vegetable", GiftCategory.OTHER_TITLE), planks())
        assertEquals(listOf("All Tackle", "Amethyst", "Stardrop Tea"), tiles().takeLast(3))
    }

    /** SVG-486: an item tile shows that item's sprite, looked up by its id (and name), and is a button that opens the
     * item detail for that item's id. */
    @Test
    fun testAnItemTileShowsItsSpriteAndOpensThatItem() {
        val sprite: (String?, String) -> String? = { id, name -> if (id == "(O)276" && name == "Pumpkin") PUMPKIN_ART else null }
        val sections = GiftsListSections.of(
            sortContent().model.itemCategories(ListSort.IN_GAME), StardewListSearch(), { SORT_IDS[it] }, sprite, { opened += it },
        )
        val pumpkin = sections.flatMap { it.items }.single { it.form.name == "Pumpkin" }
        assertEquals(StardewTileForm.Name("Pumpkin", sprite = PUMPKIN_ART), pumpkin.form)
        assertEquals(listOf(StardewPlankForm.Plain("Fish"), StardewPlankForm.Plain("Vegetable"), StardewPlankForm.Plain("Other")), sections.map { it.header })

        show()
        tile("Pumpkin").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).performClick()

        assertEquals(listOf("(O)276"), opened)
    }

    /** By item name, across every category; clearing restores every tile. No list header has a Sound control. */
    @Test
    fun testTheSearchFieldNarrowsTheTilesAndClearingRestoresThem() {
        show()
        assertEquals(0, compose.onAllNodes(hasContentDescription("Sound")).fetchSemanticsNodes().size)

        searchField().performTextInput("AL")
        compose.waitUntil(5_000) { tiles() == listOf("Algae", "All Tackle") }
        assertEquals(listOf("Fish", GiftCategory.OTHER_TITLE), planks())

        searchField().performTextClearance()
        compose.waitUntil(5_000) { tiles() == IN_GAME_ITEMS }
        assertEquals(IN_GAME_ITEMS, tiles())
    }

    /** SVG-483: "Sort & filter" is in the controls row, and its sheet holds the sort alone; choosing A–Z reads "· 1". */
    @Test
    fun testTheListsSortAndFilterIsLabelledWithTheSortOnly() {
        show()
        assertNull(sortAndFilter().fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))

        sortAndFilter().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription(IN_GAME_TITLE) and inSheet).fetchSemanticsNodes().isNotEmpty()
        }
        val choices = listOf(IN_GAME_TITLE, ListDisplayOptionsMenu.ALPHABETICAL_TITLE)
        for (choice in choices) compose.onNode(hasContentDescription(choice) and inSheet).assertExists()
        compose.onNode(hasContentDescription(IN_GAME_TITLE) and inSheet)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))

        compose.onNode(hasContentDescription(ListDisplayOptionsMenu.ALPHABETICAL_TITLE) and inSheet).performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER) and hasClickAction())
                .fetchSemanticsNodes().any { it.config.getOrNull(SemanticsProperties.StateDescription) == "1" }
        }
    }

    /** SVG-486: a tap after a sort opens the item drawn there (A–Z's first item is Algae). */
    @Test
    fun testATapAfterASortOpensTheItemDrawnThere() {
        show()
        choose(ListDisplayOptionsMenu.ALPHABETICAL_TITLE)
        compose.waitUntil(5_000) { tiles() == A_TO_Z_ITEMS }
        // Close the sheet, then tap the first tile.
        compose.runOnIdle { generation++ }
        compose.waitUntil(5_000) { tiles() == A_TO_Z_ITEMS }

        tile(A_TO_Z_ITEMS.first()).performClick()

        assertEquals(listOf("(O)153"), opened)
    }

    /** Another copy of the list saved A–Z: coming back to this one (a new screen) draws it. */
    @Test
    fun testPoppingBackToTheListRedrawsWhatAnotherCopySaved() {
        show()
        assertEquals(IN_GAME_ITEMS, tiles())

        store.save(store.options(GiftsListMetric.LIST_ID).copy(sort = ListSort.ALPHABETICAL), GiftsListMetric.LIST_ID)

        recreate(A_TO_Z_ITEMS)
        assertEquals(A_TO_Z_ITEMS, tiles())
    }

    /** SVG-492: GUIDELINES' "Search gifts" and "Sort & filter" in the controls row, and no pill row under it. */
    @Test
    fun testTheHeaderIsThePatternsWithSearchGiftsAndNoPillRow() {
        show()
        searchField().assert(hasContentDescription(GiftsListStrings.SEARCH_PLACEHOLDER))
        sortAndFilter().assertIsDisplayed()
        // No pill: nothing in the list is selectable.
        assertEquals(0, compose.onAllNodes(inList and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).fetchSemanticsNodes().size)
        // The bar title carries the farm line.
        compose.onNode(hasContentDescription("${GiftsListStrings.TITLE}, Test Farm") and isHeading()).assertIsDisplayed()
    }

    /** The sheet holds Sort alone, and its default is the menu's fallback, "In-game order". */
    @Test
    fun testTheSheetHoldsSortAloneWithItsFallbackAsTheDefault() {
        val menu = ListDisplayOptionsMenu.saved(GiftsListMetric.LIST_ID, store, showsCompletedSection = false)
        show()
        sortAndFilter().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription(IN_GAME_TITLE) and inSheet).fetchSemanticsNodes().isNotEmpty()
        }
        val headings = compose.onAllNodes(isHeading() and inSheet).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString("") }
        assertEquals(listOf(ListDisplayOptionsMenu.SORT_TITLE), headings)
        assertEquals(listOf(ListDisplayOptionsMenu.SORT_TITLE), menu.layout().sheet.map { it.title })
        assertEquals(
            listOf(IN_GAME_TITLE),
            menu.layout().sheet.flatMap { it.choices }.filter { it.isDefault }.map { it.title },
        )
    }

    /** "zzzz" shows the `.noMatches` row in place of every tile; its tap clears the query, field and tiles alike. */
    @Test
    fun testNoMatchesShowsTheTileTablesRowAndItsTapClearsTheQuery() {
        show()
        searchField().performTextInput("zzzz")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(StardewComponentStrings.NO_MATCHES)).fetchSemanticsNodes().size == 1 }
        assertEquals(emptyList<String>(), tiles())
        assertEquals(emptyList<String>(), planks())

        noMatchesRow().performClick()
        compose.waitUntil(5_000) { tiles() == IN_GAME_ITEMS }

        assertEquals("", searchField().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        noMatchesRow().assertDoesNotExist()
    }

    /** A tap on the drawn "Sort & filter" presents the filter sheet. */
    @Test
    fun testATapOnSortAndFilterOpensTheSheet() {
        show()
        assertEquals(0, compose.onAllNodes(hasTestTag(StardewFilterSheetMetric.TEST_TAG)).fetchSemanticsNodes().size)

        sortAndFilter().performClick()

        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(StardewFilterSheetMetric.TEST_TAG)).fetchSemanticsNodes().isNotEmpty() }
    }

    // iOS GiftsFeatureTests' list case

    /** The list's tiles keep the opener: Amethyst opens its item, a name with no item is inert, nothing else opens. */
    @Test
    fun testTheListsTilesCarryTheOpener() {
        show(stubContent())
        assertEquals(listOf("Salmon Dinner", "Wheat", "Amethyst"), tiles())
        assertEquals(listOf("Cooking", "Crop", "Mineral"), planks())

        tile("Amethyst").performClick()
        assertFalse(tile("Wheat").fetchSemanticsNode().config.contains(SemanticsProperties.Role))
        tile("Wheat").performClick()

        assertEquals(listOf("(O)66"), opened)
    }

    // Loading

    /** While the model loads, the header shows with no tiles and no empty row. */
    @Test
    fun whileLoading_theHeaderShowsAlone() {
        show(content = null)
        searchField().assertIsDisplayed()
        assertEquals(emptyList<String>(), tiles())
        noMatchesRow().assertDoesNotExist()
    }

    /** The shipped tables, built on the dispatcher given (the screen passes `Dispatchers.Default`, never the main
     * thread): every gift item once, under planks A–Z, Amethyst `(O)66`. */
    @Test
    fun load_buildsTheModelOnTheGivenDispatcher_everyItemOnce() {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "gifts-load").apply { isDaemon = true } }
        val dispatched = AtomicInteger(0)
        val dispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched.incrementAndGet()
                executor.execute(block)
            }
        }
        try {
            val content = runBlocking { GiftsListContent.load(GuideDataTestFiles.guideData(), dispatcher) }
            assertTrue("the load never ran on the dispatcher", dispatched.get() > 0)
            val names = content.model.uniqueItems.map { it.name }
            assertEquals(names.toSet().size, names.size)
            assertEquals(names.size, content.measure.size)
            assertEquals("(O)66", content.itemIdForName("Amethyst"))
            val categories = content.model.itemCategories(ListSort.IN_GAME)
            // Every shipped gift item has a category, so there is no "Other" plank; the planks run A–Z.
            assertTrue(content.model.uniqueItems.none { it.category.isEmpty() })
            val titles = categories.map { it.title }
            assertEquals(titles.sorted(), titles)
            assertTrue(GiftCategory.OTHER_TITLE !in titles)
            assertEquals(names.size, categories.sumOf { it.items.size })
        } finally {
            executor.shutdown()
        }
    }

    /**
     * ASV-171 review: over the shipped tables a tile's art is its item's `Items.json` `spriteKey`, as the item detail's
     * (iOS `ItemSpriteLookup.sprite(id:name:)`). Coffee Bean is one of the 7 gift items whose name resolves to another
     * picture; an id-less name keeps the name.
     */
    @Test
    fun anItemTile_drawsItsItemsSpriteKey_notItsName() {
        val graph = runBlocking { GuideDataTestFiles.guideData().itemGraph() }
        val content = runBlocking { GiftsListContent.load(GuideDataTestFiles.guideData()) }
        val key = graph.item("(O)433")?.spriteKey
        assertNotNull(key)
        val sections = GiftsListSections.of(
            content.model.itemCategories(ListSort.IN_GAME), StardewListSearch("Coffee Bean"), content.itemIdForName,
            content.sprite, {},
        )

        assertEquals(StardewTileForm.Name("Coffee Bean", sprite = key), sections.flatMap { it.items }.single().form)
        assertNotEquals(SpriteResolver.find(context, "Coffee Bean"), SpriteResolver.find(context, key))
        assertEquals("Mystery", content.sprite(null, "Mystery"))
    }

    private companion object {
        const val PUMPKIN_ART = "pumpkin-art"

        /** The shared item-sprite helper with no item graph: a tile with an id draws blank, one without its name. */
        val NO_GRAPH_SPRITE: (String?, String) -> String? = { id, name -> ItemSprite.of(null, id, name) }

        val IN_GAME_TITLE: String = ListDisplayOptionsMenu.InGameSort.STANDARD.title

        val SORT_IDS: Map<String, String> = mapOf(
            "Pumpkin" to "(O)276", "Amethyst" to "(O)66", "Carp" to "(O)142", "Algae" to "(O)153",
            "Stardrop Tea" to "(UNSOURCED)StardropTea", "All Tackle" to "(SVG)AllTackle",
        )

        /** Planks Fish, Vegetable, Other; within each, in-game order. */
        val IN_GAME_ITEMS = listOf("Carp", "Algae", "Pumpkin", "Amethyst", "All Tackle", "Stardrop Tea")

        /** The same planks; within each, A–Z. */
        val A_TO_Z_ITEMS = listOf("Algae", "Carp", "Pumpkin", "All Tackle", "Amethyst", "Stardrop Tea")
    }
}
