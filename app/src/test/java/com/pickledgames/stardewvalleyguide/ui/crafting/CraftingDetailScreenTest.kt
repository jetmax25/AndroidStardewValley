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
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-247: a recipe's page ([CraftingDetailScreen]) over the real `CraftingRecipes.json`, the item graph and an
 * in-memory Room, on farm "Test": on its own (pushes and opened items recorded) and in the shell for the fallback
 * route. The window is tall enough that every row is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h20000dp")
class CraftingDetailScreenTest {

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
        context.getSharedPreferences("crafting-detail-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var listOptions: ListDisplayOptionsStore
    private lateinit var nav: NavHostController
    private var farmId: Long = 0
    private val pushed = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The page for [recipeId] alone, on the Checklists tab, its pushes and opened items recorded. */
    private fun show(recipeId: String) {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = { opened += it },
            push = { pushed += it },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { CraftingDetailScreen(recipeId, ShellTab.Checklists, deps) } }
        }
    }

    private fun waitForPage() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CraftingDetailMetric.CRAFTED_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun showShell() {
        val composer = FeedbackComposer(
            object : FeedbackEnvironment {
                override fun startActivity(intent: Intent) = Unit
                override fun copyToClipboard(text: String) = Unit
            },
        ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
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

    // Reading the page

    private fun description(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    private fun ingredients(): List<String> =
        compose.onAllNodesWithTag(CraftingDetailMetric.INGREDIENT_TAG).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ContentDescription].single() }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    /** Taps a row's box, at its leading end (the row's padding, then the 44 dp box; the page's rows have no inset). */
    private fun tapBox(tag: String) {
        compose.onNodeWithTag(tag).performTouchInput {
            val x = (StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
        compose.waitForIdle()
    }

    private fun isDone(tag: String): Boolean =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true

    private fun storedCrafting(): List<Triple<String, String, Boolean>> =
        db.getTrackerProgressDao().allRows(farmId).map { Triple(it.domain, it.entityId, it.completed) }

    // Ticket criteria

    @Test
    fun beeHouse_showsMakesBeeHouse_andWoodTimesForty() {
        show("(BC)10")
        waitForPage()

        assertEquals("Makes Bee House", description(CraftingDetailMetric.OUTPUT_TAG))
        assertTrue(ingredients().toString(), "Wood × 40" in ingredients())
        assertEquals(listOf("Wood × 40", "Coal × 8", "Iron Bar", "Maple Syrup"), ingredients())

        compose.onNodeWithTag(CraftingDetailMetric.OUTPUT_TAG).performClick()
        compose.onNode(hasTestTag(CraftingDetailMetric.INGREDIENT_TAG) and readsExactly("Wood × 40")).performClick()
        assertEquals(listOf("(BC)10", "(O)388"), opened)
    }

    @Test
    fun crafted_togglesTheSameRowAsTheListsBox() {
        show("(BC)10")
        waitForPage()
        compose.onNodeWithTag(CraftingDetailMetric.CRAFTED_TAG).assert(notDone)

        tapBox(CraftingDetailMetric.CRAFTED_TAG)
        compose.waitUntil(TIMEOUT) { storedCrafting().isNotEmpty() }

        // The list's box (ASV-246's test) stores exactly this row: domain crafting, the recipe's id, completed.
        assertEquals(listOf(Triple(CraftingProgress.CRAFTING, "(BC)10", true)), storedCrafting())
        // The box follows the store (Room's invalidation reaches the page a moment after the write).
        compose.waitUntil(TIMEOUT) { isDone(CraftingDetailMetric.CRAFTED_TAG) }
        compose.onNodeWithTag(CraftingDetailMetric.CRAFTED_TAG).assertIsSelected()
        assertTrue(runBlocking { CraftingProgress(farmStore, farmId).isCrafted("(BC)10") })
        compose.onNodeWithTag(CraftingDetailMetric.LEARNED_TAG).assert(notDone)

        // The whole row also toggles, back off.
        compose.onNodeWithTag(CraftingDetailMetric.CRAFTED_TAG).performClick()
        compose.waitUntil(TIMEOUT) { storedCrafting().none { it.third } }
        compose.waitUntil(TIMEOUT) { !isDone(CraftingDetailMetric.CRAFTED_TAG) }
        compose.onNodeWithTag(CraftingDetailMetric.CRAFTED_TAG).assert(notDone)
        assertEquals(emptyList<String>(), pushed)
    }

    @Test
    fun miniJukeboxsShowGus_pushesGusOnTheChecklistsTab() {
        show("(BC)209")
        waitForPage()
        assertEquals("Show Gus", description(CraftingDetailMetric.VILLAGER_TAG))

        compose.onNodeWithTag(CraftingDetailMetric.VILLAGER_TAG).performScrollTo().performClick()

        assertEquals(listOf("tab/Checklists/villager/Gus"), pushed)
    }

    @Test
    fun anUnknownId_showsTheRecipeList() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()

        compose.runOnUiThread { nav.navigate(CraftingRoutes.recipe(ShellTab.Checklists, "(ZZ)none")) }
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CraftingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }

        assertEquals("tab/Checklists/crafting/(ZZ)none", route())
        assertEquals(0, compose.onAllNodesWithTag(CraftingDetailMetric.CRAFTED_TAG).fetchSemanticsNodes().size)
    }

    // Beyond the criteria

    /** The fallback list is on the opener's tab: a recipe tapped there opens on that tab. */
    @Test
    fun anUnknownIdOnToday_showsTheList_whoseRecipesOpenOnToday() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Today.key)).performClick()
        compose.runOnUiThread { nav.navigate(CraftingRoutes.recipe(ShellTab.Today, "(ZZ)none")) }
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CraftingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }

        compose.onNode(hasTestTag(CraftingListMetric.ROW_TAG) and startsWith("Bee House, ")).performClick()
        waitForPage()

        assertEquals("tab/Today/crafting/(BC)10", route())
    }

    @Test
    fun aCategoryIngredient_isALineInTheCard_notARow() {
        // The first recipe in the table with a category ingredient, read here without the model.
        val rows = runBlocking { guideData.craftingRecipeRows() }
        val recipe = rows.first { recipe -> recipe.ingredients.any { it.itemId == null && it.category != null } }
        show(recipe.id)
        waitForPage()

        val card = description(CraftingDetailMetric.CATEGORIES_TAG)
        recipe.ingredients.filter { it.itemId == null }.forEach { assertTrue(card, card.contains("Any ${it.category}")) }
        assertEquals(recipe.ingredients.count { it.itemId != null }, ingredients().size)
    }

    private fun readsExactly(text: String) = SemanticsMatcher("reads $text") {
        it.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull() == text
    }

    private fun startsWith(text: String) = SemanticsMatcher("starts with $text") {
        it.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()?.startsWith(text) == true
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** An unticked box: the row reads "Not done" (a ticked one is also selected). */
        val notDone = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, StardewComponentStrings.NOT_DONE)
    }
    /** ASV-702: the "Learned" box saves the recipe's learned flag, and leaves "Crafted" alone. */
    @Test
    fun learned_togglesTheLearnedRowAlone() {
        show("(BC)10")
        waitForPage()

        tapBox(CraftingDetailMetric.LEARNED_TAG)

        compose.waitUntil(TIMEOUT) { storedCrafting().isNotEmpty() }
        assertEquals(listOf(Triple(CraftingProgress.CRAFTING_LEARNED, "(BC)10", true)), storedCrafting())
        compose.waitUntil(TIMEOUT) { isDone(CraftingDetailMetric.LEARNED_TAG) }
        compose.onNodeWithTag(CraftingDetailMetric.CRAFTED_TAG).assert(notDone)

        compose.onNodeWithTag(CraftingDetailMetric.LEARNED_TAG).performClick()
        compose.waitUntil(TIMEOUT) { storedCrafting().none { it.third } }
    }

}
