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
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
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
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.crafting.CraftingStrings
import com.pickledgames.stardewvalleyguide.crafting.MaterialsPickerModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-247: the "Ingredients I have" picker ([MaterialsPickerScreen]) in the shell, over the real `CraftingRecipes.json`,
 * the item graph and an in-memory Room, on farm "Test". The picker's route is asserted with the destination's own
 * route (`nav.currentDestination?.route`), since a filled-in `crafting/{id}` would read the same.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h20000dp")
class MaterialsPickerScreenTest {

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
        context.getSharedPreferences("materials-picker-test", Context.MODE_PRIVATE),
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

    /** The shell on the Checklists tab, with the hub's "Crafting" row tapped. */
    private fun openTheList() {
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
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CraftingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForChips() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(MaterialsPickerMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun destination(): String? = compose.runOnIdle { nav.currentDestination?.route }

    private fun description(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    /** The chip row whose title is exactly [title]. */
    private fun chip(title: String): SemanticsNodeInteraction = compose.onNode(
        hasTestTag(MaterialsPickerMetric.ROW_TAG) and
            SemanticsMatcher("reads $title") { node ->
                val spoken = node.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()
                spoken == title || spoken?.startsWith("$title, ") == true
            },
    )

    private fun chosen(): Set<String> = runBlocking { CraftingProgress(farmStore, farmId).materials() }

    // Ticket criteria

    @Test
    fun choosingWood_marksIt_andTheListReadsOneChosenAfterBack() {
        openTheList()
        assertEquals("Ingredients I have, None chosen", description(CraftingListMetric.MATERIALS_TAG))
        compose.onNodeWithTag(CraftingListMetric.MATERIALS_TAG).performClick()
        waitForChips()
        compose.onNodeWithContentDescription("${MaterialsPickerModel.SCREEN_NAME}, Test Farm").assertExists()
        chip("Wood").assert(notDone)

        chip("Wood").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { chosen() == setOf("(O)388") }
        // The box follows the store (Room's invalidation reaches the picker a moment after the write).
        compose.waitUntil(TIMEOUT) { chip("Wood").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true }
        chip("Wood").assertIsSelected()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(TIMEOUT) { destination() == CraftingRoutes.hub }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(CraftingListMetric.MATERIALS_TAG).fetchSemanticsNodes().isNotEmpty() &&
                description(CraftingListMetric.MATERIALS_TAG) == "Ingredients I have, 1 chosen"
        }
        assertEquals("Ingredients I have, ${CraftingStrings.chosen(1)}", description(CraftingListMetric.MATERIALS_TAG))
    }

    @Test
    fun theMaterialsRoute_opensThePicker_notARecipeWithIdMaterials() {
        openTheList()

        compose.runOnUiThread { nav.navigate("tab/Checklists/crafting/materials") }
        waitForChips()

        assertEquals("tab/Checklists/crafting/materials", destination())
        assertEquals(CraftingRoutes.materials, destination())
        compose.onNodeWithTag(MaterialsPickerMetric.SEARCH_TAG).assertExists()
        compose.onNodeWithContentDescription("${MaterialsPickerModel.SCREEN_NAME}, Test Farm").assertExists()
        assertEquals(0, compose.onAllNodesWithTag(CraftingDetailMetric.PAGE_TAG).fetchSemanticsNodes().size)
    }

    // Beyond the criteria

    @Test
    fun theBoxAndTheRow_bothToggle_andSearchingNarrowsTheChips() {
        openTheList()
        compose.onNodeWithTag(CraftingListMetric.MATERIALS_TAG).performClick()
        waitForChips()

        compose.onNodeWithTag(MaterialsPickerMetric.SEARCH_TAG).performTextInput("wood")
        compose.waitForIdle()
        val titles = compose.onAllNodesWithTag(MaterialsPickerMetric.ROW_TAG).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ContentDescription].single().substringBefore(", ") }
        assertEquals(true, titles.all { it.contains("wood", ignoreCase = true) })
        assertEquals(true, "Wood" in titles && "Hardwood" in titles)

        chip("Hardwood").performClick()
        compose.waitUntil(TIMEOUT) { chosen() == setOf("(O)709") }
        // The box, at the row's leading end (its inset, its padding, then the 44 dp box), drops it again.
        chip("Hardwood").performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
        compose.waitUntil(TIMEOUT) { chosen().isEmpty() }
    }

    @Test
    fun aSearchWithNoMatch_showsTheNoResultsRow() {
        openTheList()
        compose.onNodeWithTag(CraftingListMetric.MATERIALS_TAG).performClick()
        waitForChips()

        compose.onNodeWithTag(MaterialsPickerMetric.SEARCH_TAG).performTextInput("zzz")
        compose.waitForIdle()

        compose.onNodeWithContentDescription("No results for", substring = true).assertExists()
        assertEquals(0, compose.onAllNodesWithTag(MaterialsPickerMetric.ROW_TAG).fetchSemanticsNodes().size)
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** An unticked box: the row reads "Not done" (a ticked one is also selected). */
        val notDone = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, StardewComponentStrings.NOT_DONE)
    }
}
