package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.ForgeModel
import com.pickledgames.stardewvalleyguide.caveguide.MinesHomeModel
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.caveguide.SecretAreasModel
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernModel
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.monsters.MonsterArea
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.monsters.MonsterDetailTags
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.COMING_SOON_TAG
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-569: the Cave Guide's routes through the shell over the bundled tables. Ports by name iOS
 * `SkullCavernScreenTests.swift:58` `testActivatingEachRootRowPushesItsOwnScreen`, `MinesScreenTests.swift:87`
 * `testTheFourBrowseRowsOpenTheirOwnScreens` and `Packages/AppShell/Tests/AppShellTests/MonstersWiringTests.swift:101`
 * `testACaveGuideMonsterNameOpensItsDetailOnTheSameStack` at `034ccf35`. iOS asserts `nav.viewControllers.count` and the
 * pushed controller's title; here every push is asserted with [ShellNavigator.currentRoute] and the pushed bar's title
 * (every screen is real since ASV-579 replaced the last placeholders, the Forge's and the secret areas'). ASV-570
 * adds by name iOS `MonstersWiringTests.swift:123` `testAMinesSpawnRowOpensTheCaveGuidesFloorOnTheSameStack` and
 * `MinesScreenTests.swift:332` `testMakeFloorOpensTheFloorBrowserOnTheMinesFloorOnly`. ASV-574 adds the route half of
 * `CaveGuideWiringTests.swift:156` `testABombLabelOpensTheSharedItemDetail` ([aBombLabelOpensTheSharedItemDetail]). ASV-578 adds
 * the push half of `CaveAreasScreenTests.swift:179` `testTheFeatureChipsOpenTheForgeAndShowTheDwarfShop`
 * ([openForgePushesTheForgeAndShowDwarfShopPushesNothing]). ASV-579 adds by name iOS `CaveGuideWiringTests.swift:122`
 * `testAForgeCostChipOpensTheSharedItemDetail` ([aForgeCostChipOpensTheSharedItemDetail]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class CaveGuideRoutesTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("cave-guide-routes-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private lateinit var nav: NavHostController
    private var farmId = 0L

    @Before
    fun setUp() {
        farmId = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmId).commit()
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    private fun showShell() {
        val environment = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), room.scope(), null)
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { StardewShell(farmName = null, navController = nav) }
            }
        }
        compose.waitForIdle()
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(message: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) { condition() }
        } catch (e: Throwable) {
            fail("$message (${e::class.simpleName}: ${e.message?.take(300)})")
        }
    }

    private fun waitForBar(title: String) =
        waitFor("no bar \"$title\" (route ${route()})") {
            exists(hasContentDescription(title, substring = true) and isHeading())
        }

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun openRoot(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        push(CaveGuideRoutes.caveGuide(tab))
        waitForBar(CaveGuideRoot.TITLE)
        waitFor("the root's rows are not drawn") { exists(hasTestTag(CaveGuideRootTags.row(CaveGuideRoot.Destination.MINES))) }
    }

    /** The y of the root row [destination]'s node: rows are listed top to bottom. */
    private fun top(destination: CaveGuideRoot.Destination): Float =
        compose.onNodeWithTag(CaveGuideRootTags.row(destination)).fetchSemanticsNode().positionInRoot.y

    /**
     * iOS `testActivatingEachRootRowPushesItsOwnScreen`: the root lists "The Mines", "Skull Cavern", "Volcano Dungeon",
     * "Forge", "Secret areas" in order, and activating each pushes its own screen, whose bar title is the row's title;
     * on the Explore tab and on the Villagers tab, each on its own tab's graph.
     */
    @Test
    fun activatingEachRootRowPushesItsOwnScreen() {
        assertEquals(
            listOf("The Mines", "Skull Cavern", "Volcano Dungeon", "Forge", "Secret areas"),
            CaveGuideRoot.rows.map { it.title },
        )
        showShell()
        val routes = mapOf(
            CaveGuideRoot.Destination.MINES to "mines",
            CaveGuideRoot.Destination.SKULL_CAVERN to "skull",
            CaveGuideRoot.Destination.VOLCANO to "volcano",
            CaveGuideRoot.Destination.FORGE to "forge",
            CaveGuideRoot.Destination.SECRET_AREAS to "secretAreas",
        )
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            openRoot(tab)
            assertEquals("tab/${tab.key}/caveGuide", route())
            val tops = CaveGuideRoot.rows.map { top(it.destination) }
            assertEquals("the rows are not drawn top to bottom: $tops", tops.sorted(), tops)
            for (row in CaveGuideRoot.rows) {
                compose.onNodeWithTag(CaveGuideRootTags.row(row.destination)).performClick()
                assertEquals("${row.title} on ${tab.key}", "tab/${tab.key}/caveGuide/${routes.getValue(row.destination)}", route())
                waitForBar(row.title)
                back()
                assertEquals("tab/${tab.key}/caveGuide", route())
                waitForBar(CaveGuideRoot.TITLE)
            }
        }
    }

    /**
     * iOS `testTheFourBrowseRowsOpenTheirOwnScreens`: the Mines home's Browse rows "Floor browser", "Treasure",
     * "Resource finder" and "Prep checklist" each push their route, whose bar title is the row's title.
     */
    @Test
    fun theFourBrowseRowsOpenTheirOwnScreens() {
        assertEquals(
            listOf("Floor browser", "Treasure", "Resource finder", "Prep checklist"),
            MinesHomeModel.BROWSE_ROWS.map { it.title },
        )
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        push(CaveGuideRoutes.mines(ShellTab.Explore))
        waitForBar("The Mines")
        val expected = mapOf(
            MinesHomeModel.Destination.FLOOR_BROWSER to "tab/Explore/caveGuide/floors",
            MinesHomeModel.Destination.TREASURE to "tab/Explore/caveGuide/treasure",
            MinesHomeModel.Destination.RESOURCE_FINDER to "tab/Explore/caveGuide/finder",
            MinesHomeModel.Destination.PREP to "tab/Explore/caveGuide/prep",
        )
        for (row in MinesHomeModel.BROWSE_ROWS) {
            waitFor("${row.title}'s row is not drawn") { exists(hasTestTag(MinesHomeTags.browse(row.destination))) }
            compose.onNodeWithTag(MinesHomeTags.browse(row.destination)).performClick()
            assertEquals(row.title, expected.getValue(row.destination), route())
            waitForBar(row.title)
            back()
            assertEquals("tab/Explore/caveGuide/mines", route())
            waitForBar("The Mines")
        }
    }

    /**
     * iOS `testACaveGuideMonsterNameOpensItsDetailOnTheSameStack`: on the Mines home at floor 0 a floor row's "Show
     * Green Slime" action pushes the monster's page on the same tab, and the same on the Villagers tab; an id the
     * monster table does not hold pushes nothing (iOS `showMonster("not-a-monster")`).
     */
    @Test
    fun aMonsterNameOpensItsDetailOnTheSameStack() {
        showShell()
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
            push(CaveGuideRoutes.mines(tab))
            waitForBar("The Mines")
            waitFor("no floor rows") { exists(hasTestTag(MinesFloorRowTags.floor(1))) }
            val show = (1..5).firstNotNullOfOrNull { floor ->
                compose.onNodeWithTag(MinesFloorRowTags.floor(floor)).fetchSemanticsNode()
                    .config.getOrNull(SemanticsActions.CustomActions).orEmpty().firstOrNull { it.label == "Show Green Slime" }
            }
            assertNotNull("no floor among the next five offers \"Show Green Slime\"", show)
            compose.runOnIdle { show!!.action() }
            compose.waitForIdle()
            assertEquals(MonstersRoutes.monster(tab, "green-slime"), route())
            back()
            assertEquals(CaveGuideRoutes.mines(tab), route())
        }
        val tables = runBlocking { CaveGuideTables.of(guideData) }
        val pushes = mutableListOf<String>()
        pushMonster(tables, ShellTab.Explore, "not-a-monster") { pushes += it }
        assertTrue("an unknown id pushed ${pushes}", pushes.isEmpty())
        pushMonster(tables, ShellTab.Explore, "green-slime") { pushes += it }
        assertEquals(listOf("tab/Explore/monster/green-slime"), pushes)
    }


    /**
     * iOS `CaveGuideWiringTests.swift:219` `testAnOreIconOpensTheSharedItemDetail`: at deepest floor 1 on the shipped
     * tables the Mines home's next floors offer "Open Copper Ore" (floor 1 has no ore node, floor 2 has copper), and
     * running it opens the shared item page of `(O)378` on the same tab (`deps.openItem`'s route), on Explore and on
     * Villagers; Back is the Mines home.
     */
    @Test
    fun anOreIconOpensTheSharedItemDetail() {
        runBlocking { MinesProgress(store, farmId).setDeepestFloor(1) }
        showShell()
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
            push(CaveGuideRoutes.mines(tab))
            waitForBar("The Mines")
            waitFor("no floor rows") { exists(hasTestTag(MinesFloorRowTags.floor(2))) }
            val open = (2..6).firstNotNullOfOrNull { floor ->
                compose.onNodeWithTag(MinesFloorRowTags.floor(floor)).fetchSemanticsNode()
                    .config.getOrNull(SemanticsActions.CustomActions).orEmpty().firstOrNull { it.label == "Open Copper Ore" }
            }
            assertNotNull("no floor among the next five offers \"Open Copper Ore\"", open)
            compose.runOnIdle { open!!.action() }
            compose.waitForIdle()
            assertEquals("tab/${tab.key}/item/(O)378", route())
            assertEquals(ShellRoutes.item(tab, "(O)378"), route())
            back()
            assertEquals(CaveGuideRoutes.mines(tab), route())
        }
    }

    /**
     * The finder and the prep checklist on the Villagers tab: a drop row pushes the monster's page on that tab (not
     * Explore's), and the prep checklist opens there with its rows.
     */
    @Test
    fun theFinderAndThePrepChecklistWorkOnTheVillagersTab() {
        showShell()
        val tab = ShellTab.Villagers
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        push(CaveGuideRoutes.finder(tab))
        waitForBar("Resource finder")
        waitFor("no chips") { exists(hasTestTag("caveGuide.finder.chip.(O)384")) }
        compose.onNodeWithTag("caveGuide.finder.chip.(O)384").performClick()
        val drop = SemanticsMatcher("a drop row") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("caveGuide.finder.drop.") == true
        }
        waitFor("no monster drop row") { exists(drop) }
        val id = compose.onAllNodes(drop).fetchSemanticsNodes().first().config[SemanticsProperties.TestTag].removePrefix("caveGuide.finder.drop.")
        compose.onAllNodes(drop).onFirst().performClick()
        assertEquals(MonstersRoutes.monster(tab, id), route())
        back()
        assertEquals(CaveGuideRoutes.finder(tab), route())

        push(CaveGuideRoutes.prep(tab))
        waitForBar("Prep checklist")
        waitFor("no Reset") { exists(hasTestTag(PrepChecklistTags.RESET)) }
        assertEquals(CaveGuideRoutes.prep(tab), route())
    }

    /**
     * iOS `CaveGuideWiringTests.swift:156` `testABombLabelOpensTheSharedItemDetail`: on the Skull Cavern planner (route
     * `skull`, on Explore and on Villagers) the Mega Bomb row's "Open Mega Bomb" opens the shared item page of `(O)288`
     * on the same tab, and, after Back, the banner's "Open Skull Key" opens `(UNSOURCED)SkullKey`; Back is the planner.
     */
    @Test
    fun aBombLabelOpensTheSharedItemDetail() {
        showShell()
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
            push(CaveGuideRoutes.skull(tab))
            waitForBar("Skull Cavern")
            waitFor("the planner's banner is not drawn") { exists(hasTestTag(SkullCavernTags.BANNER)) }
            assertEquals("tab/${tab.key}/caveGuide/skull", route())

            val mega = SkullCavernTags.count(SkullCavernModel.Count.MEGA_BOMBS)
            val open = compose.onNodeWithTag(mega).fetchSemanticsNode()
                .config.getOrNull(SemanticsActions.CustomActions).orEmpty().firstOrNull { it.label == "Open Mega Bomb" }
            assertNotNull("no \"Open Mega Bomb\" action", open)
            compose.runOnIdle { open!!.action() }
            compose.waitForIdle()
            assertEquals(ShellRoutes.item(tab, "(O)288"), route())
            back()
            assertEquals(CaveGuideRoutes.skull(tab), route())

            waitFor("the planner's banner is not drawn") { exists(hasTestTag(SkullCavernTags.BANNER)) }
            val key = compose.onNodeWithTag(SkullCavernTags.BANNER).fetchSemanticsNode()
                .config.getOrNull(SemanticsActions.CustomActions).orEmpty().firstOrNull { it.label == "Open Skull Key" }
            assertNotNull("no \"Open Skull Key\" action", key)
            compose.runOnIdle { key!!.action() }
            compose.waitForIdle()
            assertEquals(ShellRoutes.item(tab, "(UNSOURCED)SkullKey"), route())
            back()
            assertEquals(CaveGuideRoutes.skull(tab), route())
        }
    }

    /** The monster page of [id] on [tab], its spawn rows drawn. */
    private fun openMonster(tab: ShellTab, id: String) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        push(MonstersRoutes.monster(tab, id))
        waitFor("no spawn row on $id's page (route ${route()})") { exists(hasTestTag(MonsterDetailTags.spawn(0))) }
    }

    private fun hasClick(tag: String): Boolean =
        SemanticsActions.OnClick in compose.onNodeWithTag(tag).fetchSemanticsNode().config

    /**
     * iOS `testAMinesSpawnRowOpensTheCaveGuidesFloorOnTheSameStack`: on the Shadow Brute page (Mines floor 81) the spawn
     * row's click pushes `floor/mines/81` on the same tab (Explore and Villagers), and the bar reads "Floor browser" with
     * floor 81 open under its row; Back is the monster page. The "Elsewhere" row has no click. `floorFor(tab, "volcano",
     * 1)` is null, and on the Magma Sprite page (its one row is the Volcano) the row has no click action and pushes
     * nothing.
     */
    @Test
    fun aMinesSpawnRowOpensTheCaveGuidesFloorOnTheSameStack() {
        showShell()
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            openMonster(tab, "shadow-brute")
            assertTrue("the Mines row has no click", hasClick(MonsterDetailTags.spawn(0)))
            assertFalse("the Elsewhere row has a click", hasClick(MonsterDetailTags.spawn(1)))
            compose.onNodeWithTag(MonsterDetailTags.spawn(0)).performClick()
            assertEquals("tab/${tab.key}/caveGuide/floor/mines/81", route())
            assertEquals(CaveGuideRoutes.floor(tab, "mines", 81), route())
            waitForBar("Floor browser")
            waitFor("floor 81 is not open under its row") { exists(hasTestTag(MinesFloorRowTags.floor(81))) }
            assertTrue(exists(hasTestTag(FloorBrowserTags.row(81))))
            back()
            assertEquals(MonstersRoutes.monster(tab, "shadow-brute"), route())
        }
        assertNull(CaveGuideRoutes.floorFor(ShellTab.Explore, "volcano", 1))
        openMonster(ShellTab.Explore, "magma-sprite")
        assertFalse("the Volcano row has a click", hasClick(MonsterDetailTags.spawn(0)))
        val before = route()
        compose.onNodeWithTag(MonsterDetailTags.spawn(0)).performClick()
        compose.waitForIdle()
        assertEquals("the Volcano row pushed something", before, route())
        assertEquals(MonstersRoutes.monster(ShellTab.Explore, "magma-sprite"), route())
    }

    /**
     * iOS `testMakeFloorOpensTheFloorBrowserOnTheMinesFloorOnly`: `floorFor` returns a route for the Mines only and null
     * for every other monster area; the floor route focuses 81 (open under its row, the list scrolled to it, no other
     * floor open); a link to another area's floor lands on the plain browser, nothing focused.
     */
    @Test
    fun makeFloorOpensTheFloorBrowserOnTheMinesFloorOnly() {
        for (area in MonsterArea.entries) {
            val expected = if (area == MonsterArea.MINES) "tab/Explore/caveGuide/floor/mines/81" else null
            assertEquals(area.raw, expected, CaveGuideRoutes.floorFor(ShellTab.Explore, area.raw, 81))
        }
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        push(CaveGuideRoutes.floorFor(ShellTab.Explore, "mines", 81)!!)
        waitForBar("Floor browser")
        waitFor("floor 81 is not open") { exists(hasTestTag(MinesFloorRowTags.floor(81))) }
        val open = compose.onAllNodes(
            SemanticsMatcher("an open floor") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("caveGuide.floor.") == true },
        ).fetchSemanticsNodes()
        assertEquals("only floor 81 is open", 1, open.size)
        assertFalse("the list did not scroll to floor 81", exists(hasTestTag(FloorBrowserTags.row(1))))
        back()

        push(CaveGuideRoutes.floor(ShellTab.Explore, "volcano", 1))
        waitForBar("Floor browser")
        waitFor("no first floor") { exists(hasTestTag(FloorBrowserTags.row(1))) }
        assertFalse("a Volcano link opened a floor", exists(hasTestTag(MinesFloorRowTags.floor(1))))
    }

    /** The Volcano screen on [tab], its floor rows drawn. */
    private fun openVolcano(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        push(CaveGuideRoutes.volcano(tab))
        waitForBar(VolcanoModel.SCREEN_NAME)
        waitFor("the Volcano's floors are not drawn") { exists(hasTestTag(VolcanoTags.floor(1))) }
    }

    private fun volcanoAction(floor: Int, name: String): (() -> Boolean)? =
        compose.onNodeWithTag(VolcanoTags.floor(floor)).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.CustomActions).orEmpty().firstOrNull { it.label == name }?.action

    /**
     * The push half of iOS `testTheFeatureChipsOpenTheForgeAndShowTheDwarfShop`: on the Volcano screen (Explore and
     * Villagers) "Open Forge" on floor 10 pushes the Forge on the same tab (`CaveGuideRoutes.forge(tab)`, ASV-579's screen) and
     * Back is the Volcano; "Show Dwarf shop" on floor 5 pushes nothing
     * (the route stays the Volcano). The scroll to the section is pinned by
     * `VolcanoScreenTest.showDwarfShopScrollsToTheShopOnceAndPushesNothing`, in a window short enough to need it.
     */
    @Test
    fun openForgePushesTheForgeAndShowDwarfShopPushesNothing() {
        showShell()
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            openVolcano(tab)
            assertEquals("tab/${tab.key}/caveGuide/volcano", route())
            scrollToFloor(10)
            val forge = volcanoAction(10, "Open Forge")
            assertNotNull("no \"Open Forge\" action on floor 10", forge)
            compose.runOnIdle { forge!!() }
            compose.waitForIdle()
            assertEquals("Open Forge on ${tab.key}", CaveGuideRoutes.forge(tab), route())
            assertEquals("tab/${tab.key}/caveGuide/forge", route())
            waitForBar("Forge")
            back()
            assertEquals(CaveGuideRoutes.volcano(tab), route())
            waitFor("the Volcano's floors are not drawn after Back") { exists(hasTestTag(VolcanoTags.floor(10))) }

            scrollToFloor(5)
            val shop = volcanoAction(5, "Show Dwarf shop")
            assertNotNull("no \"Show Dwarf shop\" action on floor 5", shop)
            compose.runOnIdle { shop!!() }
            compose.waitForIdle()
            assertEquals("Show Dwarf shop pushed a screen on ${tab.key}", CaveGuideRoutes.volcano(tab), route())
        }
    }

    /**
     * On the Volcano screen of each tab a resource icon opens the shared item page of its item on that tab, a monster
     * name pushes the monster's page on that tab, and a floor's box writes without going back; Back is the Volcano.
     */
    @Test
    fun aVolcanoIconAndMonsterNameOpenTheirPagesOnTheSameTab() {
        showShell()
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            openVolcano(tab)
            scrollToFloor(1)
            val copper = volcanoAction(1, "Open Copper Ore")
            assertNotNull("no \"Open Copper Ore\" action", copper)
            compose.runOnIdle { copper!!() }
            compose.waitForIdle()
            assertEquals(ShellRoutes.item(tab, "(O)378"), route())
            back()
            assertEquals(CaveGuideRoutes.volcano(tab), route())

            scrollToFloor(1)
            val sprite = volcanoAction(1, "Show Magma Sprite")
            assertNotNull("no \"Show Magma Sprite\" action", sprite)
            compose.runOnIdle { sprite!!() }
            compose.waitForIdle()
            assertEquals(MonstersRoutes.monster(tab, "magma-sprite"), route())
            back()
            assertEquals(CaveGuideRoutes.volcano(tab), route())

            // A box is an edit in place: the route stays the Volcano.
            scrollToFloor(10)
            compose.onNodeWithTag(VolcanoTags.floor(10)).performSemanticsAction(SemanticsActions.OnClick)
            waitFor("floor 10 was not checked") {
                compose.onNodeWithTag(VolcanoTags.floor(10)).fetchSemanticsNode().config
                    .getOrNull(SemanticsProperties.StateDescription) == "Reached"
            }
            assertEquals("the box went back", CaveGuideRoutes.volcano(tab), route())
            compose.onNodeWithTag(VolcanoTags.floor(10)).performSemanticsAction(SemanticsActions.OnClick)
            waitFor("floor 10 was not unchecked") {
                compose.onNodeWithTag(VolcanoTags.floor(10)).fetchSemanticsNode().config
                    .getOrNull(SemanticsProperties.StateDescription) == "Not reached"
            }
        }
    }

    /** Scrolls the Volcano's list to [floor]'s row; retried until the list has laid out its rows (after a Back it is slower on CI). */
    private fun scrollToFloor(floor: Int) {
        var last: Throwable? = null
        try {
            compose.waitUntil(TIMEOUT) {
                last = runCatching {
                    compose.onNodeWithTag(VolcanoTags.LIST).performScrollToNode(hasTestTag(VolcanoTags.floor(floor)))
                }.exceptionOrNull()
                last == null && exists(hasTestTag(VolcanoTags.floor(floor)))
            }
        } catch (e: Throwable) {
            // Built after the wait, so it carries the last scroll's failure.
            fail("the Volcano's list did not scroll to floor $floor (${e::class.simpleName}; last failure: ${last?.message?.take(300)})")
        }
        compose.waitForIdle()
    }

    /**
     * Back from a page keeps the list's scroll (iOS keeps the controller): scrolled to the last dwarf-shop row, "Open
     * Forge" is reached through the scroll back to floor 10, and Back returns with the list where it was left.
     */
    @Test
    fun backFromAPageKeepsTheVolcanosScroll() {
        showShell()
        val tab = ShellTab.Explore
        openVolcano(tab)
        scrollToFloor(10)
        val forge = volcanoAction(10, "Open Forge")
        compose.onNodeWithTag(VolcanoTags.LIST).performScrollToNode(hasTestTag(VolcanoTags.shop("pink-bow")))
        compose.waitForIdle()
        assertFalse("the list did not scroll", exists(hasTestTag(VolcanoTags.floor(1))))
        compose.runOnIdle { forge!!() }
        compose.waitForIdle()
        assertEquals(CaveGuideRoutes.forge(tab), route())
        back()
        assertEquals(CaveGuideRoutes.volcano(tab), route())
        waitFor("the shop row is not back in view") { exists(hasTestTag(VolcanoTags.shop("pink-bow"))) }
        assertFalse("Back put the list at the top", exists(hasTestTag(VolcanoTags.floor(1))))
    }

    /**
     * Every root row reaches a real screen, on the Explore tab and on the Villagers tab: the pushed route is the row's
     * own, its screen's list is drawn, and the Coming soon placeholder is not.
     */
    @Test
    fun everyRootRowReachesARealScreen() {
        val screens = mapOf(
            CaveGuideRoot.Destination.MINES to ("mines" to MinesHomeTags.browse(MinesHomeModel.Destination.PREP)),
            CaveGuideRoot.Destination.SKULL_CAVERN to ("skull" to SkullCavernTags.LIST),
            CaveGuideRoot.Destination.VOLCANO to ("volcano" to VolcanoTags.LIST),
            CaveGuideRoot.Destination.FORGE to ("forge" to ForgeTags.LIST),
            CaveGuideRoot.Destination.SECRET_AREAS to ("secretAreas" to SecretAreasTags.LIST),
        )
        assertEquals(CaveGuideRoot.rows.map { it.destination }.toSet(), screens.keys)
        showShell()
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            openRoot(tab)
            for (row in CaveGuideRoot.rows) {
                val (path, tag) = screens.getValue(row.destination)
                compose.onNodeWithTag(CaveGuideRootTags.row(row.destination)).performClick()
                assertEquals("${row.title} on ${tab.key}", "tab/${tab.key}/caveGuide/$path", route())
                waitFor("${row.title} on ${tab.key} did not draw its screen") { exists(hasTestTag(tag)) }
                assertFalse("${row.title} on ${tab.key} is Coming soon", exists(hasTestTag(COMING_SOON_TAG)))
                back()
                waitForBar(CaveGuideRoot.TITLE)
            }
        }
    }

    private fun scrollForgeTo(tag: String) {
        var last: Throwable? = null
        try {
            compose.waitUntil(TIMEOUT) {
                last = runCatching { compose.onNodeWithTag(ForgeTags.LIST).performScrollToNode(hasTestTag(tag)) }.exceptionOrNull()
                last == null && exists(hasTestTag(tag))
            }
        } catch (e: Throwable) {
            fail("the Forge's list did not scroll to $tag (${e::class.simpleName}; last failure: ${last?.message?.take(300)})")
        }
        compose.waitForIdle()
    }

    private fun action(tag: String, name: String): (() -> Boolean)? =
        compose.onNodeWithTag(tag).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.CustomActions).orEmpty().firstOrNull { it.label == name }?.action

    /**
     * iOS `testAForgeCostChipOpensTheSharedItemDetail`: with "All" picked, "Artful"'s "Open Cinder Shard" opens the
     * shared item page of `(O)848` on the same tab (Explore and Villagers); Back is the Forge. The Sewers' "Open Rusty
     * Key" does the same from the secret areas.
     */
    @Test
    fun aForgeCostChipOpensTheSharedItemDetail() {
        showShell()
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
            push(CaveGuideRoutes.forge(tab))
            waitForBar(ForgeModel.SCREEN_NAME)
            waitFor("no All pill") { exists(hasContentDescription(ForgeModel.ALL_TITLE)) }
            compose.onNode(hasContentDescription(ForgeModel.ALL_TITLE)).performClick()
            val artful = ForgeTags.row("artful")
            scrollForgeTo(artful)
            val cinder = action(artful, "Open Cinder Shard")
            assertNotNull("no \"Open Cinder Shard\" action on Artful", cinder)
            compose.runOnIdle { cinder!!() }
            compose.waitForIdle()
            assertEquals(ShellRoutes.item(tab, "(O)848"), route())
            back()
            assertEquals(CaveGuideRoutes.forge(tab), route())
            back()

            push(CaveGuideRoutes.secretAreas(tab))
            waitForBar(SecretAreasModel.SCREEN_NAME)
            val sewers = SecretAreasTags.row("sewers")
            waitFor("the Sewers row is not drawn") { exists(hasTestTag(sewers)) }
            val key = action(sewers, "Open Rusty Key")
            assertNotNull("no \"Open Rusty Key\" action", key)
            compose.runOnIdle { key!!() }
            compose.waitForIdle()
            assertEquals(ShellRoutes.item(tab, "(UNSOURCED)RustyKey"), route())
            back()
            assertEquals(CaveGuideRoutes.secretAreas(tab), route())
            back()
        }
    }

    /** Back from an item's page keeps the Forge's scroll, although the list reloads header first. */
    @Test
    fun backFromAPageKeepsTheForgesScroll() {
        showShell()
        val tab = ShellTab.Explore
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        push(CaveGuideRoutes.forge(tab))
        waitForBar(ForgeModel.SCREEN_NAME)
        val tables = runBlocking { CaveGuideTables.of(guideData) }
        val rows = ForgeModel(tables, ListDisplayOptionsStore(listPreferences), room.scope(), openItem = {}).state.value.rows
        val first = ForgeTags.row(rows.first().id)
        val last = ForgeTags.row(rows.last().id)
        scrollForgeTo(last)
        assertFalse("the list did not scroll", exists(hasTestTag(first)))
        val open = action(last, rows.last().actions.first().name)
        compose.runOnIdle { open!!() }
        compose.waitForIdle()
        assertEquals(ShellRoutes.item(tab, rows.last().costs.first().itemId), route())
        back()
        assertEquals(CaveGuideRoutes.forge(tab), route())
        waitFor("the last row is not back in view") { exists(hasTestTag(last)) }
        assertFalse("Back put the list at the top", exists(hasTestTag(first)))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
