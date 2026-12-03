package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.quests.QuestsListModel
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingListMetric
import com.pickledgames.stardewvalleyguide.ui.crafting.CraftingListMetric
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.GiftsListMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-332: Back from a page lands where the player was on the list under it (iOS keeps a table's offset across a push
 * and pop). Each case opens a list from its hub in the shell, scrolls to a row far down, opens that row's page, goes
 * Back, and finds the row still on screen and the list's first row not. Every wait is on what the screen shows, never
 * on the database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h800dp")
class ShellScrollRestoreTest {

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
        context.getSharedPreferences("shell-scroll-restore-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        // Winter, so Fishing's season pill (the farm's season) shows Lingcod.
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, season = "winter"))
    }

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides ShellEnvironment(guideData, store, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun nodes(matcher: SemanticsMatcher): List<SemanticsNode> = compose.onAllNodes(matcher).fetchSemanticsNodes()

    private fun exists(matcher: SemanticsMatcher) = nodes(matcher).isNotEmpty()

    private fun SemanticsNode.name(): String = config[SemanticsProperties.ContentDescription].first()

    /** The one scrolling list on screen (the shown page's). */
    private fun list() = compose.onNode(hasScrollToNodeAction())

    /** On [tab], opens the hub's [hubTitle] row and waits for the list's [rows] to arrive. */
    private fun openList(tab: ShellTab, hubTitle: String, rows: SemanticsMatcher) {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        val hubRow = hasContentDescription(hubTitle) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(tab)))
        list().performScrollToNode(hubRow)
        compose.onNode(hubRow).performClick()
        compose.waitUntil(TIMEOUT) { exists(rows) }
        compose.waitForIdle()
    }

    /** Scrolls the list to item [index] and names the first of [rows] then wholly on screen. */
    private fun rowFarDown(rows: SemanticsMatcher, index: Int): SemanticsMatcher {
        list().performScrollToIndex(index)
        compose.waitForIdle()
        val listTop = list().fetchSemanticsNode().boundsInRoot.top
        val node = nodes(rows).first { it.boundsInRoot.top >= listTop }
        return rows and hasContentDescription(node.name())
    }

    /** [row] (on screen, past the list's [firstRow]) opens its page; Back shows it again, and not [firstRow]. */
    private fun openAndBack(row: SemanticsMatcher, rows: SemanticsMatcher, firstRow: String) {
        compose.onNode(row).assertIsDisplayed()
        assertEquals("the list has scrolled away from its first row", false, exists(rows and hasContentDescription(firstRow)))
        val listRoute = route()
        compose.onNode(row).performClick()
        compose.waitUntil(TIMEOUT) { route() != listRoute }

        back()
        compose.waitUntil(TIMEOUT) { route() == listRoute && exists(row) }
        compose.waitForIdle()
        compose.onNode(row).assertIsDisplayed()
        assertEquals("not back at the list's start", false, exists(rows and hasContentDescription(firstRow)))
    }

    private fun scrollOpenAndBack(tab: ShellTab, hubTitle: String, rows: SemanticsMatcher, index: Int = FAR) {
        openList(tab, hubTitle, rows)
        val firstRow = nodes(rows).first().name()
        val row = rowFarDown(rows, index)
        openAndBack(row, rows, firstRow)
    }

    @Test
    fun fishing_backFromLingcod_keepsLingcodOnScreen() {
        val rows = hasTestTag(FishingListMetric.ROW_TAG)
        openList(ShellTab.Checklists, "Fishing", rows)
        val firstRow = nodes(rows).first().name()
        val lingcod = rows and hasContentDescription("Lingcod", substring = true)
        assertNotEquals("Lingcod is not the first fish", "Lingcod", firstRow)
        list().performScrollToNode(lingcod)
        openAndBack(lingcod, rows, firstRow)
    }

    @Test
    fun crafting_backFromARowFarDown_keepsItOnScreen() =
        scrollOpenAndBack(ShellTab.Checklists, "Crafting", hasTestTag(CraftingListMetric.ROW_TAG))

    @Test
    fun quests_backFromAQuestFarDown_keepsItOnScreen() =
        scrollOpenAndBack(ShellTab.Checklists, "Quests", hasTestTagPrefix("tracker.${QuestsListModel.LIST_ID}."), index = 15)

    @Test
    fun villagersGrid_backFromAVillagerFarDown_keepsTheTileOnScreen() =
        scrollOpenAndBack(ShellTab.Villagers, "Villagers", hasTestTag(VillagersGridMetric.TILE_TAG), index = 8)

    @Test
    fun gifts_backFromAnItemFarDown_keepsTheTileOnScreen() = scrollOpenAndBack(
        ShellTab.Villagers,
        "Gifts",
        hasClickAction() and hasAnyAncestor(hasTestTag(GiftsListMetric.LIST_TAG)) and !hasSetTextAction() and
            !hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true),
    )

    private fun hasTestTagPrefix(prefix: String) = SemanticsMatcher("TestTag starts with $prefix") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** An item well past the first screen of a list. */
        const val FAR = 30
    }
}
