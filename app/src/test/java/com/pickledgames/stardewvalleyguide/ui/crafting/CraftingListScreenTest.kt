package com.pickledgames.stardewvalleyguide.ui.crafting

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crafting.CraftingListModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.crafting.CraftingStrings
import com.pickledgames.stardewvalleyguide.crafting.CraftingUnlockKind
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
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
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-246: the Crafting recipe list ([CraftingListScreen]) over the real `CraftingRecipes.json`, the item graph and an
 * in-memory Room, on farm "Test". Opened from the Checklists hub in the shell for the routes (asserted with
 * [ShellNavigator.currentRoute]), and on its own for the rest. Every expected list is computed from the table in the
 * test, never by the model under test. The window is tall enough that every row is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h20000dp")
class CraftingListScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    /** A second, farmless database for [withNoFarm_theScreenShowsItsBarAndNoList]. */
    @get:Rule(order = RoomTestDb.ORDER)
    val emptyRoom = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("crafting-screen-test", Context.MODE_PRIVATE),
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
    private val pushed = mutableListOf<String>()
    private val table: List<CraftingRecipeRow> by lazy { runBlocking { guideData.craftingRecipeRows() } }

    @Before
    fun setUp() {
        // The shell's screens read the app's own options file (ListDisplayOptionsStore.create).
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell, on the Checklists tab, with the hub's "Crafting" row tapped. */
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
            hasContentDescription(CraftingStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForRows()
    }

    /** The screen alone, its pushes recorded. */
    private fun show() {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = { pushed += it },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { CraftingListScreen(deps) } }
        }
        waitForRows()
    }

    private fun waitForRows() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CraftingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun description(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    /** The recipe rows' names, top to bottom (each row reads "name, subtitle"). */
    private fun rows(): List<String> = compose.onAllNodesWithTag(CraftingListMetric.ROW_TAG).fetchSemanticsNodes().map { node ->
        val spoken = node.config[SemanticsProperties.ContentDescription].single()
        table.map { it.name }.filter { spoken.startsWith("$it, ") }.maxBy { it.length }
    }

    private fun row(name: String): SemanticsNodeInteraction = compose.onNode(
        hasTestTag(CraftingListMetric.ROW_TAG) and
            SemanticsMatcher("reads $name") { node ->
                node.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()?.startsWith("$name, ") == true
            },
    )

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(name: String) {
        row(name).performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
        compose.waitForIdle()
    }

    /** An inline pill of the header (never the sheet's), by its row's words and its own. */
    private fun pill(row: String, words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
            hasAnyAncestor(hasContentDescription(row)),
    )

    private fun sheetChoice(words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
    )

    private fun search(text: String) {
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.waitForIdle()
    }

    // The table, read here without the model

    private fun chipOf(ingredient: com.pickledgames.stardewvalleyguide.guidedata.CraftingIngredient): String =
        ingredient.itemId ?: "category:${ingredient.category}"

    // Ticket criteria

    @Test
    fun theFirstRows_readTheCraftedCount_thenIngredientsIHaveNoneChosen() {
        val counting = table.count { it.countsForPerfection }
        assertEquals(149, counting)
        show()

        assertEquals("Crafted 0 / 149", description(CraftingListMetric.COUNT_TAG))
        assertEquals("Ingredients I have, None chosen", description(CraftingListMetric.MATERIALS_TAG))
        // Nothing crafted and hide-completed: every recipe shows.
        assertEquals(table.size, rows().size)
    }

    @Test
    fun tickingBeeHousesBox_storesItCrafted_andHidesIt() {
        show()
        assertTrue(rows().contains("Bee House"))

        tapBox("Bee House")
        compose.waitUntil(TIMEOUT) { !rows().contains("Bee House") }

        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals(CraftingProgress.CRAFTING, stored.domain)
        assertEquals("(BC)10", stored.entityId)
        assertTrue(stored.completed)
        assertEquals("Crafted 1 / 149", description(CraftingListMetric.COUNT_TAG))
        assertEquals(table.size - 1, rows().size)
        assertEquals(emptyList<String>(), pushed)
    }

    @Test
    fun tappingBeeHousesRow_opensItsRecipe_onTheChecklistsTab() {
        openFromTheHub()
        assertEquals("tab/Checklists/crafting", route())
        compose.onNodeWithContentDescription("${CraftingStrings.TITLE}, Test Farm").assertExists()

        row("Bee House").performClick()

        assertEquals("tab/Checklists/crafting/(BC)10", route())
        assertTrue(db.getTrackerProgressDao().allRows(farmId).isEmpty())
    }

    @Test
    fun ingredientsIHave_opensTheMaterialsList() {
        openFromTheHub()

        compose.onNodeWithTag(CraftingListMetric.MATERIALS_TAG).performClick()

        assertEquals("tab/Checklists/crafting/materials", route())
    }

    @Test
    fun theHaveMaterialsPill_hidesRecipesWhoseChipsAreNotChosen() {
        val chosen = setOf("(O)388", "(O)390", "(O)334")
        runBlocking { CraftingProgress(farmStore, farmId).setMaterials(chosen) }
        val expected = table.filter { recipe -> recipe.ingredients.all { chipOf(it) in chosen } }.map { it.name }
        assertTrue(expected.isNotEmpty() && expected.size < table.size)
        show()
        assertEquals("Ingredients I have, 3 chosen", description(CraftingListMetric.MATERIALS_TAG))

        pill(CraftingStrings.MATERIALS, CraftingStrings.HAVE_MATERIALS).performClick()
        compose.waitForIdle()

        pill(CraftingStrings.MATERIALS, CraftingStrings.HAVE_MATERIALS).assertIsSelected()
        assertEquals(expected.toSet(), rows().toSet())
        assertEquals(expected.size, rows().size)
    }

    @Test
    fun searchingChest_leavesTheFourChests() {
        val expected = table.filter { it.name.lowercase(Locale.ROOT).contains("chest") }.map { it.name }
        assertEquals(listOf("Chest", "Stone Chest", "Big Chest", "Big Stone Chest").toSet(), expected.toSet())
        show()

        search("chest")

        assertEquals(expected.toSet(), rows().toSet())
        assertEquals(4, rows().size)
    }

    // Beyond the criteria

    /** The session filters live in the model; the open sheet must redraw when one changes. */
    @Test
    fun learnedOnly_inTheSheet_isShownChosen_andEmptiesTheList() {
        show()
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.waitForIdle()

        sheetChoice(CraftingStrings.LEARNED_ONLY).performScrollTo().performClick()
        compose.waitForIdle()

        assertTrue("rows: ${rows().size}", rows().isEmpty())
        sheetChoice(CraftingStrings.LEARNED_ONLY).assertIsSelected()
    }

    /** ASV-702: A–Z, chosen in the sheet, redraws the recipes by name and is saved. */
    @Test
    fun choosingAToZ_inTheSheet_reordersTheRecipes_andIsSaved() {
        show()
        val byName = rows().sortedBy { it.lowercase() }
        assertNotEquals(byName, rows())
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.waitForIdle()

        sheetChoice(ListDisplayOptionsMenu.ALPHABETICAL_TITLE).performScrollTo().performClick()

        compose.waitUntil(TIMEOUT) { rows() == byName }
        assertEquals(ListSort.ALPHABETICAL, listOptions.options(CraftingListModel.LIST_ID).sort)
    }

    /** ASV-331: a category chosen in the open sheet shows chosen at once (the model's `menu.refresh()`). */
    @Test
    fun aCategory_inTheSheet_isShownChosen_andLeavesItsRecipes() {
        val category = table.groupBy { it.category }.maxBy { it.value.size }.key
        val expected = table.filter { it.category == category }.map { it.name }
        assertTrue(expected.isNotEmpty() && expected.size < table.size)
        show()
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.waitForIdle()

        sheetChoice(category).performScrollTo().performClick()
        compose.waitForIdle()

        sheetChoice(category).assertIsSelected()
        assertEquals(expected.toSet(), rows().toSet())
    }

    /** ASV-331: an unlock kind chosen in the open sheet shows chosen at once (the model's `menu.refresh()`). */
    @Test
    fun anUnlockKind_inTheSheet_isShownChosen_andLeavesItsRecipes() {
        val kind = CraftingUnlockKind.FRIENDSHIP
        val expected = table.filter { it.unlock.kind == kind.raw }.map { it.name }
        assertTrue(expected.isNotEmpty() && expected.size < table.size)
        show()
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.waitForIdle()

        sheetChoice(CraftingStrings.title(kind)).performScrollTo().performClick()
        compose.waitForIdle()

        sheetChoice(CraftingStrings.title(kind)).assertIsSelected()
        assertEquals(expected.toSet(), rows().toSet())
    }

    @Test
    fun theSearch_survivesBackFromARecipe() {
        openFromTheHub()
        search("chest")
        row("Chest").performClick()
        assertEquals("tab/Checklists/crafting/(BC)130", route())

        compose.runOnUiThread { nav.popBackStack() }
        waitForRows()

        assertEquals("tab/Checklists/crafting", route())
        assertEquals(4, rows().size)
    }

    @Test
    fun withNoFarm_theScreenShowsItsBarAndNoList() {
        val empty = emptyRoom.db
        val noFarms = FarmStore(
            empty.getFarmDao(),
            empty.getTrackerProgressDao(),
            context.getSharedPreferences("crafting-screen-test-empty", Context.MODE_PRIVATE),
            emptyRoom.io,
        )
        val deps = ChecklistsDependencies(noFarms, guideData, listOptions, { 0 }, {}, { pushed += it })
        compose.setContent { StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { CraftingListScreen(deps) } } }
        compose.waitForIdle()

        compose.onNodeWithContentDescription(CraftingStrings.TITLE, substring = true).assertExists()
        assertFalse(compose.onAllNodesWithTag(CraftingListMetric.COUNT_TAG).fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodesWithTag(CraftingListMetric.ROW_TAG).fetchSemanticsNodes().isEmpty())
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
