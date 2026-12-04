package com.pickledgames.stardewvalleyguide.ui.equipment

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.equipment.CompareWeaponsModel
import com.pickledgames.stardewvalleyguide.equipment.CompareWeaponsSession
import com.pickledgames.stardewvalleyguide.equipment.WeaponComparison
import com.pickledgames.stardewvalleyguide.equipment.WeaponKind
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-316: Compare weapons ([CompareWeaponsScreen]) in the shell, opened from the Equipment root on the Checklists tab,
 * over the bundled tables and an in-memory Room (the screen opens the database through the shell). Ports iOS
 * `EquipmentScreenTests.testTheRenderedComparisonDrawsTheTableAndThePicker` (`034ccf35`): the prompt, the table in pick
 * order with "Best" on the higher damage, the picker's "Comparing", a fourth pick dropping the first, the Type filter
 * (inline and in the open sheet), the session ending with the screen but surviving a recreation, and nothing written.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class CompareWeaponsScreenTest {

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
        context.getSharedPreferences("compare-weapons-screen-test", Context.MODE_PRIVATE),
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

    /** Every test: a pick, a Type and a search are session state, never a `tracker_progress` row. */
    @After
    fun nothingIsWritten() {
        assertEquals(emptyList<Any>(), db.getTrackerProgressDao().allRows(farmId))
    }

    // Hosts

    @Composable
    private fun Shell() {
        nav = rememberNavController()
        StardewTheme(darkTheme = false, language = "en") {
            CompositionLocalProvider(LocalShellEnvironment provides remember { liveShellEnvironment(guideData, store, composer, room.scope()) }) {
                StardewShell(farmName = null, navController = nav)
            }
        }
    }

    /** The shell on the Checklists tab, the hub's "Equipment" row, then the root's "Compare weapons": the prompt. */
    private fun openFromTheRoot(setContent: (@Composable () -> Unit) -> Unit = { compose.setContent(it) }) {
        setContent { Shell() }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(ChecklistsHubRoute.Equipment.title) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(ROOT_COMPARE)
        compose.onNodeWithTag(ROOT_COMPARE).performClick()
        waitForRoute(COMPARE_ROUTE)
        waitForTag(CompareWeaponsTags.PROMPT)
    }

    // Reading and acting on the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    private fun scrollTo(tag: String) {
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag(tag))
    }

    private fun pick(id: String) {
        val tag = CompareWeaponsTags.pick(id)
        waitForTag(tag)
        scrollTo(tag)
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    /** What TalkBack reads for the node [tag]. */
    private fun label(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()

    private fun isComparing(id: String): Boolean = label(CompareWeaponsTags.pick(id)).endsWith(", Comparing")

    private fun cell(stat: WeaponComparison.Stat, id: String) = WeaponComparisonTableTags.cell(stat, id)

    private fun cellState(tag: String): String? =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun left(tag: String): Float = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.left

    /** A pill of the open sheet, by its words. */
    private fun sheetPill(words: String) =
        compose.onNode(hasContentDescription(words) and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)))

    private fun isSelected(node: SemanticsNodeInteraction): Boolean =
        node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true

    // Criteria

    /**
     * The prompt with no picks; Galaxy Sword then Lava Katana draw two columns in pick order with "Best" on Galaxy
     * Sword's higher damage (one TalkBack stop per cell); the picker says "Comparing" on both; a fourth pick drops the
     * first.
     */
    @Test
    fun picks_drawTheTableInPickOrder_markTheBestDamage_andAFourthPickDropsTheFirst() {
        openFromTheRoot()
        assertEquals(COMPARE_ROUTE, route())
        assertFalse(hasTag(WeaponComparisonTableTags.TABLE))
        assertEquals(CompareWeaponsModel.PROMPT, label(CompareWeaponsTags.PROMPT))

        pick(GALAXY_SWORD)
        assertTrue("one pick drew a table", hasTag(CompareWeaponsTags.PROMPT))
        pick(LAVA_KATANA)
        waitForTag(WeaponComparisonTableTags.TABLE)
        assertFalse(hasTag(CompareWeaponsTags.PROMPT))

        val galaxyDamage = cell(WeaponComparison.Stat.DAMAGE, GALAXY_SWORD)
        val lavaDamage = cell(WeaponComparison.Stat.DAMAGE, LAVA_KATANA)
        assertTrue("columns are not in pick order", left(galaxyDamage) < left(lavaDamage))
        assertEquals("Galaxy Sword, Damage 60–80, best", label(galaxyDamage))
        assertEquals(WeaponComparisonTableTags.BEST_VALUE, cellState(galaxyDamage))
        assertEquals("Lava Katana, Damage 55–64", label(lavaDamage))
        assertNull(cellState(lavaDamage))
        // Defense: Lava Katana's +3 is the best.
        assertEquals("Lava Katana, Defense +3, best", label(cell(WeaponComparison.Stat.DEFENSE, LAVA_KATANA)))
        assertTrue(isComparing(GALAXY_SWORD))
        assertTrue(isComparing(LAVA_KATANA))
        assertFalse(isComparing(RUSTY_SWORD))

        pick(RUSTY_SWORD)
        pick(CARVING_KNIFE)
        waitForTag(cell(WeaponComparison.Stat.DAMAGE, CARVING_KNIFE))
        assertFalse("the first pick stayed", hasTag(galaxyDamage))
        assertFalse(isComparing(GALAXY_SWORD))
        assertTrue(left(lavaDamage) < left(cell(WeaponComparison.Stat.DAMAGE, RUSTY_SWORD)))
        assertTrue(
            left(cell(WeaponComparison.Stat.DAMAGE, RUSTY_SWORD)) < left(cell(WeaponComparison.Stat.DAMAGE, CARVING_KNIFE)),
        )

        // A tap on a picked row unpicks it in place.
        pick(LAVA_KATANA)
        assertFalse(isComparing(LAVA_KATANA))
        assertEquals(COMPARE_ROUTE, route())
    }

    /**
     * Type = Slingshot from the open sheet: the sheet shows Slingshot chosen at once (the model's `menu.refresh()`; the
     * Type is not a saved option, so nothing else redraws the sheet), and the list narrows to the two slingshots.
     */
    @Test
    fun typeSlingshot_inTheOpenSheet_showsAtOnce_andNarrowsTheList() {
        openFromTheRoot()
        assertTrue(hasTag(CompareWeaponsTags.pick(GALAXY_SWORD)))

        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).performClick()
        compose.waitForIdle()
        assertTrue(isSelected(sheetPill(CompareWeaponsModel.ALL_TYPES_TITLE)))
        sheetPill("Slingshot").performClick()
        compose.waitForIdle()
        assertTrue("the open sheet kept the old Type", isSelected(sheetPill("Slingshot")))
        assertFalse(isSelected(sheetPill(CompareWeaponsModel.ALL_TYPES_TITLE)))

        compose.waitUntil(TIMEOUT) { !hasTag(CompareWeaponsTags.pick(GALAXY_SWORD)) }
        assertTrue(hasTag(CompareWeaponsTags.pick(SLINGSHOT)))
        assertTrue(hasTag(CompareWeaponsTags.pick(MASTER_SLINGSHOT)))
        assertFalse(hasTag(CompareWeaponsTags.pick(RUSTY_SWORD)))
    }

    /** iOS keeps the session as long as the screen: Back to the root and in again starts over. */
    @Test
    fun backToTheRootAndReturn_keepsNothing() {
        openFromTheRoot()
        pick(GALAXY_SWORD)
        pick(LAVA_KATANA)
        waitForTag(WeaponComparisonTableTags.TABLE)

        back()
        waitForRoute("tab/Checklists/equipment")
        waitForTag(ROOT_COMPARE)
        compose.onNodeWithTag(ROOT_COMPARE).performClick()
        waitForRoute(COMPARE_ROUTE)
        waitForTag(CompareWeaponsTags.PROMPT)
        assertFalse(hasTag(WeaponComparisonTableTags.TABLE))
        assertFalse(isComparing(GALAXY_SWORD))
    }

    /** A recreation (a rotation) keeps the picks in order, the Type and the search (DECISIONS A13). */
    @Test
    fun aRecreation_keepsThePicksTheTypeAndTheSearch() {
        val restoration = StateRestorationTester(compose)
        openFromTheRoot { content -> restoration.setContent(content) }
        pick(GALAXY_SWORD)
        pick(LAVA_KATANA)
        waitForTag(WeaponComparisonTableTags.TABLE)
        compose.onNode(hasContentDescription("Sword") and hasClickAction()).performClick()
        compose.waitForIdle()
        // ASV-447 (BACKLOG 11.9.3): a search typed before the recreation; it leaves Galaxy Sword, not Lava Katana.
        compose.onNode(hasSetTextAction()).performTextInput(SEARCH)
        compose.waitUntil(TIMEOUT) { !hasTag(CompareWeaponsTags.pick(LAVA_KATANA)) }
        assertTrue(hasTag(CompareWeaponsTags.pick(GALAXY_SWORD)))

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        waitForRoute(COMPARE_ROUTE)
        waitForTag(WeaponComparisonTableTags.TABLE)
        val galaxyDamage = cell(WeaponComparison.Stat.DAMAGE, GALAXY_SWORD)
        assertTrue(left(galaxyDamage) < left(cell(WeaponComparison.Stat.DAMAGE, LAVA_KATANA)))
        assertEquals("Galaxy Sword, Damage 60–80, best", label(galaxyDamage))
        assertTrue(isComparing(GALAXY_SWORD))
        assertTrue("the Type was lost", isSelected(compose.onNode(hasContentDescription("Sword") and hasClickAction())))
        assertFalse(hasTag(CompareWeaponsTags.pick(SLINGSHOT)))
        val field = compose.onNode(hasSetTextAction()).fetchSemanticsNode()
        assertEquals("the search was lost", SEARCH, field.config.getOrNull(SemanticsProperties.EditableText)?.text)
        assertTrue(hasTag(CompareWeaponsTags.pick(GALAXY_SWORD)))
        assertFalse("the search no longer filters", hasTag(CompareWeaponsTags.pick(LAVA_KATANA)))
    }

    /** The saver stores the picks in order, the Type as its raw value and the search; a raw no kind has is every type. */
    @Test
    fun theSessionSaver_roundTripsPicksTypeAndSearch() {
        val saver = CompareWeaponsTags.sessionSaver
        val scope = SaverScope { true }
        val session = CompareWeaponsSession(listOf(LAVA_KATANA, GALAXY_SWORD), WeaponKind.SLINGSHOT, "sl")
        val saved = with(saver) { scope.save(session) }!!
        assertEquals(listOf(listOf(LAVA_KATANA, GALAXY_SWORD), "slingshot", "sl"), saved)
        assertEquals(session, saver.restore(saved))
        assertEquals(CompareWeaponsSession(), saver.restore(with(saver) { scope.save(CompareWeaponsSession()) }!!))
        assertNull(saver.restore(listOf(arrayListOf<String>(), "cloak", ""))!!.type)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val ROOT_COMPARE = "equipment.root.Compare weapons"
        const val COMPARE_ROUTE = "tab/Checklists/equipment/compare"
        const val GALAXY_SWORD = "galaxy-sword"
        const val LAVA_KATANA = "lava-katana"
        const val RUSTY_SWORD = "rusty-sword"
        const val CARVING_KNIFE = "carving-knife"
        const val SLINGSHOT = "slingshot"
        const val MASTER_SLINGSHOT = "master-slingshot"
        const val SEARCH = "galaxy"
    }
}
