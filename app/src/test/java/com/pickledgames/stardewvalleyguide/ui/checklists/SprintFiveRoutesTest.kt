package com.pickledgames.stardewvalleyguide.ui.checklists

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRoutes
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.perfection.PerfectionRoutes
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRoutes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-300: sprint 5's hub rows (Monsters, Perfection, Skills, Achievements, Equipment), their Checklists-only pages,
 * their pages on every tab (monster, skill, achievement, an item's equipment page), their search kinds and the item
 * screen's "Equipment details". Every route is asserted with [ShellNavigator.currentRoute] (the back-stack route with its
 * arguments filled in) or the destination's own pattern, never a screen's text, so a screen ticket that replaces a
 * Coming soon never edits this test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class SprintFiveRoutesTest {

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
        context.getSharedPreferences("sprint-five-routes-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(guideData, store, composer)
    private lateinit var nav: NavHostController

    private fun showShell() {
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

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    /** The pattern of the destination on top (`tab/Today/monster/{id}`), which says which registration matched. */
    private fun pattern(): String? = compose.runOnIdle { nav.currentBackStackEntry?.destination?.route }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun hubRow(tab: ShellTab, title: String) = compose.onNode(
        hasContentDescription(title) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(tab))),
    )

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    @Test
    fun sprintFivesHubRows_openTheirRoutes_andBackReturnsToTheHub() {
        showShell()
        tab(ShellTab.Checklists).performClick()
        val rows = listOf(
            "Monsters" to "tab/Checklists/monsters",
            "Perfection" to "tab/Checklists/perfection",
            "Skills" to "tab/Checklists/skills",
            "Achievements" to "tab/Checklists/achievements",
            "Equipment" to "tab/Checklists/equipment",
        )
        for ((title, expected) in rows) {
            compose.onNodeWithTag(hubTestTag(ShellTab.Checklists)).assertIsDisplayed()
            hubRow(ShellTab.Checklists, title).performScrollTo().performClick()
            assertEquals(title, expected, route())
            assertEquals(title, expected, pattern())
            tab(ShellTab.Checklists).assertIsSelected()
            back()
            assertEquals(ShellTab.Checklists.rootRoute, route())
        }
        assertEquals("tab/Checklists/monsters", MonstersRoutes.hub)
        assertEquals("tab/Checklists/perfection", PerfectionRoutes.hub)
        assertEquals("tab/Checklists/skills", SkillsRoutes.hub)
        assertEquals("tab/Checklists/achievements", AchievementsRoutes.hub)
        assertEquals("tab/Checklists/equipment", EquipmentRoutes.hub)
    }

    @Test
    fun sprintFivesChecklistsOnlyPages_openOnTheChecklistsTab() {
        showShell()
        tab(ShellTab.Checklists).performClick()
        val c = "tab/Checklists"
        val cases = listOf(
            Triple(MonstersRoutes.goals, "$c/monsters/goals", "$c/monsters/goals"),
            Triple(MonstersRoutes.list, "$c/monsters/list", "$c/monsters/list"),
            Triple(SkillsRoutes.mastery, "$c/skills/mastery", "$c/skills/mastery"),
            Triple(EquipmentRoutes.list("weapons"), "$c/equipment/list/weapons", "$c/equipment/list/{collection}"),
            Triple(EquipmentRoutes.row("galaxy-sword"), "$c/equipment/row/galaxy-sword", "$c/equipment/row/{rowId}"),
            Triple(EquipmentRoutes.compare, "$c/equipment/compare", "$c/equipment/compare"),
            Triple(PerfectionRoutes.stardrops, "$c/perfection/stardrops", "$c/perfection/stardrops"),
            Triple(PerfectionRoutes.shipping, "$c/perfection/shipping", "$c/perfection/shipping"),
            Triple(MonstersRoutes.monster(ShellTab.Checklists, "green-slime"), "$c/monster/green-slime", "$c/monster/{id}"),
            Triple(SkillsRoutes.skill(ShellTab.Checklists, "farming"), "$c/skill/farming", "$c/skill/{id}"),
            Triple(AchievementsRoutes.achievement(ShellTab.Checklists, "greenhorn"), "$c/achievement/greenhorn", "$c/achievement/{id}"),
            Triple(EquipmentRoutes.item(ShellTab.Checklists, "(W)4"), "$c/equipment/item/(W)4", "$c/equipment/item/{itemId}"),
        )
        for ((pushed, expected, destination) in cases) {
            push(pushed)
            assertEquals(expected, route())
            assertEquals(expected, destination, pattern())
            tab(ShellTab.Checklists).assertIsSelected()
        }
    }

    @Test
    fun sprintFivesPages_pushOnTodayExploreAndFarm_onTheirOwnDestinations() {
        val galaxySword = runBlocking { guideData.untypedTable("Weapons.json").rows }
            .single { it["id"] == "galaxy-sword" }["itemId"] as String
        assertEquals("(W)4", galaxySword)
        showShell()
        for (shellTab in listOf(ShellTab.Today, ShellTab.Explore, ShellTab.Farm)) {
            tab(shellTab).performClick()
            val key = shellTab.key
            val cases = listOf(
                Triple(MonstersRoutes.monster(shellTab, "green-slime"), "tab/$key/monster/green-slime", "tab/$key/monster/{id}"),
                Triple(SkillsRoutes.skill(shellTab, "farming"), "tab/$key/skill/farming", "tab/$key/skill/{id}"),
                Triple(
                    AchievementsRoutes.achievement(shellTab, "greenhorn"),
                    "tab/$key/achievement/greenhorn",
                    "tab/$key/achievement/{id}",
                ),
                Triple(
                    EquipmentRoutes.item(shellTab, galaxySword),
                    "tab/$key/equipment/item/(W)4",
                    "tab/$key/equipment/item/{itemId}",
                ),
            )
            for ((pushed, expected, destination) in cases) {
                push(pushed)
                assertEquals(expected, route())
                assertEquals(expected, destination, pattern())
                tab(shellTab).assertIsSelected()
            }
            tab(shellTab).performClick()
        }
        assertEquals("tab/Today/monster/a%20b%2Fc", MonstersRoutes.monster(ShellTab.Today, "a b/c"))
    }

    @Test
    fun sprintFivesSearchResults_openTheirPages_onTheSearchedTab() {
        showShell()
        val results = listOf(
            SearchEntity("monster:green-slime", SearchKind.MONSTER, "Green Slime", null, emptyList(), null) to "monster/green-slime",
            SearchEntity("skill:farming", SearchKind.SKILL, "Farming", "Skill", emptyList(), null) to "skill/farming",
            SearchEntity("skill:profession.tiller", SearchKind.SKILL, "Tiller", null, emptyList(), null) to
                "skill/profession.tiller",
            SearchEntity("achievement:greenhorn", SearchKind.ACHIEVEMENT, "Greenhorn", null, emptyList(), null) to
                "achievement/greenhorn",
        )
        val patterns = mapOf(
            SearchKind.MONSTER to "monster/{id}",
            SearchKind.SKILL to "skill/{id}",
            SearchKind.ACHIEVEMENT to "achievement/{id}",
        )
        for (shellTab in listOf(ShellTab.Today, ShellTab.Explore, ShellTab.Farm)) {
            tab(shellTab).performClick()
            for ((entity, expected) in results) {
                compose.runOnUiThread { SearchRouting.open(entity, shellTab, navigator()) }
                assertEquals(entity.id, "tab/${shellTab.key}/$expected", route())
                assertEquals(entity.id, "tab/${shellTab.key}/${patterns.getValue(entity.kind)}", pattern())
                tab(shellTab).assertIsSelected()
            }
            tab(shellTab).performClick()
        }
    }

    /**
     * An entity id without its kind's prefix goes to the page whole (never Coming soon, whose feature is null for these
     * kinds); the every-tab page shows its own empty state for an id the tables do not hold.
     */
    @Test
    fun aSearchIdWithoutItsKindsPrefix_opensThePageWithTheIdWhole() {
        showShell()
        val results = listOf(
            SearchEntity("green-slime", SearchKind.MONSTER, "Green Slime", null, emptyList(), null) to
                ("monster/green-slime" to "monster/{id}"),
            SearchEntity("farming", SearchKind.SKILL, "Farming", null, emptyList(), null) to ("skill/farming" to "skill/{id}"),
            SearchEntity("greenhorn", SearchKind.ACHIEVEMENT, "Greenhorn", null, emptyList(), null) to
                ("achievement/greenhorn" to "achievement/{id}"),
        )
        tab(ShellTab.Explore).performClick()
        for ((entity, expected) in results) {
            compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Explore, navigator()) }
            assertEquals(entity.id, "tab/Explore/${expected.first}", route())
            assertEquals(entity.id, "tab/Explore/${expected.second}", pattern())
        }
    }

    @Test
    fun theEquipmentDetailsButton_opensTheItemsEquipmentPage() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { navigator().openItem(ShellTab.Explore, "(W)4") }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Equipment details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Equipment details").performScrollTo().performClick()
        compose.waitUntil(5_000) { navigator().currentRoute() == "tab/Explore/equipment/item/(W)4" }
        assertEquals("tab/Explore/equipment/item/{itemId}", pattern())
        tab(ShellTab.Explore).assertIsSelected()
    }
}
