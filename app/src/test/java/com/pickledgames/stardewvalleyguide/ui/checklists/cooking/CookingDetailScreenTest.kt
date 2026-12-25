package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.RecipeRow
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.first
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
 * ASV-220: the dish detail ([CookingDetailScreen]) over the real `Recipes.json`, the item graph and an in-memory Room,
 * opened from item detail's "Cooking details" in the shell (routes asserted with [ShellNavigator.currentRoute]) and on
 * its own, its item opener recorded. The window is tall enough that every item is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class CookingDetailScreenTest {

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
        context.getSharedPreferences("cooking-detail-screen-test", Context.MODE_PRIVATE),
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
    private var backs = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell on [tab]. */
    private fun showShell(tab: ShellTab) {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, startTab = tab, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    /** The screen alone for the item [itemId], its item opener and Back recorded; waits for the toggle unless [waitForPage] is false. */
    private fun show(itemId: String, waitForPage: Boolean = true) {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = { openedItems += it },
            push = {},
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { CookingDetailScreen(itemId, deps, onBack = { backs++ }) } }
        }
        if (waitForPage) waitForPage()
    }

    private fun waitForPage() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CookingDetailMetric.TOGGLE_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun recipe(name: String): RecipeRow =
        runBlocking { CookingModel.dishRows(guideData).single { it.name == name } }

    /** An ingredient tile: its caption is its name and its state the count (`StardewTile`). */
    private fun tile(name: String, count: Int): SemanticsNodeInteraction = compose.onNode(
        hasContentDescription(name) and
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, count.toString()),
    )

    private fun toggle(): SemanticsNodeInteraction = compose.onNodeWithTag(CookingDetailMetric.TOGGLE_TAG)

    private fun stored(): List<String> = db.getTrackerProgressDao().allRows(farmId).map { "${it.domain}/${it.entityId} ${it.completed}" }

    // Ticket criteria

    @Test
    fun friedEgg_showsItsIngredientsAndSources_fromRecipesJson() {
        val egg = recipe("Fried Egg")
        assertEquals(listOf("Egg" to 1), egg.ingredients.map { it.name to it.count })
        assertEquals(listOf("Starter"), egg.sources)
        show("(O)194")

        // The header's name is the page's heading; the bar says it too.
        compose.onNode(hasText("Fried Egg") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertExists()
        // The bar says the dish's name alone, as iOS's `title = recipe.name`: no farm line on a detail.
        compose.onNode(hasContentDescription("Fried Egg, Test Farm")).assertDoesNotExist()
        compose.onNode(hasContentDescription("Normal quality: 35 gold, 50 energy, 22 health")).assertExists()
        compose.onNode(hasContentDescription(CookingStrings.RECIPE)).assertExists()
        compose.onNode(hasContentDescription(CookingStrings.HOW_TO_GET)).assertExists()
        egg.ingredients.forEach { tile(it.name, it.count).assertExists() }
        egg.sources.forEach { compose.onNode(hasContentDescription(it)).assertExists() }
        toggle().assertExists()
        compose.onNode(hasTestTag(CookingDetailMetric.TOGGLE_TAG) and hasText(CookingStrings.MARK_COMPLETE)).assertExists()
    }

    @Test
    fun markComplete_storesEventIds28_andReadsMarkIncomplete_andActsOncePerVisit() {
        show("(O)194")
        toggle().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        // Unticked, TalkBack still hears the state.
        toggle().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Cooked, not checked"))

        toggle().performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { stored().isNotEmpty() }

        assertEquals(listOf("${TrackerDomains.COOKED_DISHES}/28 true"), stored())
        assertEquals(listOf("eventIds/28 true"), stored())
        // iOS pops after the toggle: one Back per tap.
        assertEquals(1, backs)
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(CookingStrings.MARK_INCOMPLETE).fetchSemanticsNodes().isNotEmpty() }
        toggle().assertIsSelected()
        compose.onNode(
            hasTestTag(CookingDetailMetric.TOGGLE_TAG) and
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Cooked, checked"),
        ).assertExists()

        // A second tap on the same visit (the page is leaving) does nothing.
        toggle().performClick()
        compose.waitForIdle()
        assertEquals(listOf("eventIds/28 true"), stored())
        assertEquals(1, backs)
    }

    @Test
    fun markIncomplete_onACookedDish_clearsIt() {
        runBlocking { farmStore.setCompleted(farmId, TrackerDomains.COOKED_DISHES, "28", true) }
        show("(O)194")
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(CookingStrings.MARK_INCOMPLETE).fetchSemanticsNodes().isNotEmpty() }

        toggle().performScrollTo().performClick()

        compose.waitUntil(TIMEOUT) {
            runBlocking { farmStore.completedIds(farmId, TrackerDomains.COOKED_DISHES).first() }.isEmpty()
        }
        assertEquals(1, backs)
    }

    @Test
    fun twoQuickTapsInTheShell_storeOneRow_andGoBackOnce() {
        showShell(ShellTab.Explore)
        compose.runOnUiThread { ShellNavigator(nav).openItem(ShellTab.Explore, "(O)194") }
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Cooking details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Cooking details").performScrollTo().performClick()
        waitForPage()
        assertEquals("tab/Explore/dish/(O)194", route())

        // Both taps land before the exit fade ends: the popped page is still composed and on top.
        compose.mainClock.autoAdvance = false
        toggle().performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(100)
        toggle().performClick()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        compose.waitUntil(TIMEOUT) { ShellNavigator(nav).currentRoute() == "tab/Explore/item/(O)194" }
        compose.waitUntil(TIMEOUT) { stored().isNotEmpty() }
        compose.waitForIdle()
        assertEquals(listOf("eventIds/28 true"), stored())
        assertEquals("tab/Explore/item/(O)194", route())
    }

    @Test
    fun inTheShell_theToggleStoresTheDish_andGoesBackToItemDetail_andTheReopenedPageIsRetitled() {
        showShell(ShellTab.Explore)
        compose.runOnUiThread { ShellNavigator(nav).openItem(ShellTab.Explore, "(O)194") }
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Cooking details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Cooking details").performScrollTo().performClick()
        waitForPage()
        assertEquals("tab/Explore/dish/(O)194", route())

        toggle().performScrollTo().performClick()

        compose.waitUntil(TIMEOUT) { ShellNavigator(nav).currentRoute() == "tab/Explore/item/(O)194" }
        compose.waitUntil(TIMEOUT) { stored().isNotEmpty() }
        assertEquals(listOf("eventIds/28 true"), stored())

        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Cooking details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Cooking details").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(CookingStrings.MARK_INCOMPLETE).fetchSemanticsNodes().isNotEmpty() }
        assertEquals("tab/Explore/dish/(O)194", route())
        toggle().assertIsSelected()
        compose.onNode(
            hasTestTag(CookingDetailMetric.TOGGLE_TAG) and
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Cooked, checked"),
        ).assertExists()
    }

    @Test
    fun tappingTheEggTile_opensItsItem() {
        val eggId = recipe("Fried Egg").ingredients.single().itemId
        assertEquals("(O)176", eggId)
        show("(O)194")

        tile("Egg", 1).assertHasClickAction().performClick()

        assertEquals(listOf("(O)176"), openedItems)
        assertTrue(stored().isEmpty())
    }

    @Test
    fun sashimisFishTile_hasNoClickAction() {
        assertEquals(listOf(null), recipe("Sashimi").ingredients.map { it.itemId })
        show("(O)227")

        tile("Fish", 1).assertExists().assertHasNoClickAction()
        tile("Fish", 1).performClick()
        assertEquals(emptyList<String>(), openedItems)
        compose.onNode(hasContentDescription("3+ Hearts with Linus (Mail)")).assertExists()
    }

    @Test
    fun fromItemDetailOfFriedEgg_cookingDetailsOpensThisScreen_onTheSameTab_andItsEggTileOpensTheEgg() {
        showShell(ShellTab.Explore)
        compose.runOnUiThread { ShellNavigator(nav).openItem(ShellTab.Explore, "(O)194") }
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Cooking details").fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithText("Cooking details").performScrollTo().performClick()
        waitForPage()

        assertEquals("tab/Explore/dish/(O)194", route())
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).assertIsSelected()
        compose.onNode(hasTestTag(CookingDetailMetric.TOGGLE_TAG) and hasText(CookingStrings.MARK_COMPLETE)).assertExists()

        tile("Egg", 1).performClick()
        compose.waitUntil(TIMEOUT) { ShellNavigator(nav).currentRoute() == "tab/Explore/item/(O)176" }
    }

    // Beyond the criteria

    @Test
    fun makiRoll_opensSeaweedAndRice_butNotItsFish() {
        show("(O)228")

        tile("Seaweed", 1).performClick()
        tile("Rice", 1).performClick()
        tile("Fish", 1).assertHasNoClickAction()

        assertEquals(listOf("(O)152", "(O)423"), openedItems)
    }

    @Test
    fun anIdNoDishHas_showsTheCookingList() {
        show("(O)24", waitForPage = false)

        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CookingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(CookingDetailMetric.TOGGLE_TAG).assertDoesNotExist()
    }

    @Test
    fun theDishRoute_rendersTheDetailOnEveryTab() {
        showShell(ShellTab.Today)
        for (tab in ShellTab.entries) {
            compose.runOnUiThread { ShellNavigator(nav).push(CookingRoutes.dish(tab, "(O)194")) }
            compose.waitUntil(TIMEOUT) { ShellNavigator(nav).currentRoute() == "${tab.route}/dish/(O)194" }
            waitForPage()
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).assertIsSelected()
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
