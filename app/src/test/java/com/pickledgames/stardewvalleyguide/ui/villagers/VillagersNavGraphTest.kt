package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.COMING_SOON_TAG
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellStrings
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-167: the Villagers tab's routes ([villagersTabDestinations]) and the villager pages on every
 * tab ([villagerDestinations]), each a Coming soon placeholder until its Sprint 3 screen lands; ASV-168
 * put the grid on the Villagers row, ASV-169 the villager's page on `villager/{name}`, ASV-170 the Children screen on `children`,
 * ASV-172 Birthdays on the Birthdays row, ASV-173 Heart Events on its row, `villager/{name}/events` and `event/{id}`,
 * ASV-174 the Schedule on `villager/{name}/schedule`, ASV-176 the Friendship tracker on its row and the villager's Friendship page
 * on `friendship/{name}`, ASV-171 the Gifts list on its row.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class VillagersNavGraphTest {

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
        context.getSharedPreferences("villagers-nav-graph-test", Context.MODE_PRIVATE),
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

    /** Whether [StardewArtCache] was idle when the test began; [closeScreen] only waits for the art then. */
    private var artIdleAtStart = true

    @Before
    fun noteArtCache() {
        artIdleAtStart = StardewArtCache.isIdle
    }

    /** Whether the content is composed; [closeScreen] takes it away first. */
    private var composed by mutableStateOf(true)

    /** Hosts [content] while [composed], so teardown can dispose it (and its store collectors) before the database closes. */
    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    /**
     * Disposes the content, which cancels the screens' `FarmStore` collectors, and waits for the UI to settle; [RoomTestDb]
     * then drains Room's thread and closes the database (A15): closing it under a live collector failed runs with
     * "connection pool has been closed" (ASV-172). It first gives the art up to 10 s to finish decoding, so a face still
     * decoding when the content goes away does not leave [StardewArtCache] busy for later screenshot tests.
     *
     * The wait is best effort, and only when the cache was idle as this test began: in a full run the shell sometimes
     * leaves a load counted that never ends (seen locally: 2 to 82 of them, no decode running, nothing in flight), and a
     * hard wait failed every test of the class (`ComposeTimeoutException`, CI run 46438438293). Only that timeout is
     * ignored: any other failure (a composition crash `waitUntil` re-throws) still fails the test, and the rule closes
     * the database either way.
     */
    @After
    fun closeScreen() {
        if (artIdleAtStart) {
            try {
                compose.waitUntil(ART_WAIT_MS) { StardewArtCache.isIdle }
            } catch (_: ComposeTimeoutException) {
                // A load that never ends (see above): go on and close the screen.
            }
        }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    private fun showShell() {
        setScreen {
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

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    /** The current destination's route pattern and its tab graph's route. */
    private fun current(): Pair<String?, String?> = compose.runOnIdle {
        val entry = nav.currentBackStackEntry!!
        entry.destination.route to entry.destination.parent?.route
    }

    private fun argument(key: String): String? = compose.runOnIdle { nav.currentBackStackEntry?.arguments?.getString(key) }

    private fun waitForText(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    /** Waits for the bar whose heading reads [description] ("Heart Events, Unnamed Farm"). */
    private fun waitForHeading(description: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(description) and isHeading()).fetchSemanticsNodes().isNotEmpty()
    }

    /** ASV-168: the Villagers row opens the grid; a tile pushes that villager's page on the Villagers tab. */
    @Test
    fun theVillagersRow_opensTheGrid_andATileOpensThatVillager_andBackReturnsToTheGrid() {
        showShell()
        tab(ShellTab.Villagers).performClick()
        compose.onNode(
            hasContentDescription("Villagers") and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Villagers))),
        ).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(VillagersGridMetric.TILE_TAG).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.villagerList(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        compose.onNodeWithContentDescription(VillagersGridStrings.SEARCH_PLACEHOLDER).assertIsDisplayed()
        // The list's bar: the screen name with the farm's display name under it (iOS `installBarTitle`).
        waitForHeading("Villagers, Unnamed Farm")
        compose.onNode(hasContentDescription("Villagers, Unnamed Farm") and isHeading()).assertIsDisplayed()

        compose.onNode(hasTestTag(VillagersGridMetric.TILE_TAG) and hasContentDescription("Kent")).performClick()

        // ASV-169: the villager's page.
        waitForText("Spring 4")
        assertEquals(ShellRoutes.villagerPattern(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        assertEquals("Kent", argument(ShellRoutes.NAME))
        tab(ShellTab.Villagers).assertIsSelected()
        back()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(VillagersGridMetric.TILE_TAG).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.villagerList(ShellTab.Villagers) to ShellTab.Villagers.route, current())
    }

    /** ASV-172: the Birthdays row opens Birthdays; a face pushes that villager's page on the Villagers tab. */
    @Test
    fun theBirthdaysRow_opensBirthdays_andAFaceOpensThatVillager_andBackReturnsToBirthdays() {
        showShell()
        tab(ShellTab.Villagers).performClick()
        compose.onNode(
            hasContentDescription("Birthdays") and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Villagers))),
        ).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(BirthdaysMetric.dayTag(4)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.birthdays(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        waitForHeading("Birthdays, Unnamed Farm")
        compose.onNode(hasContentDescription("Birthdays, Unnamed Farm") and isHeading()).assertIsDisplayed()

        compose.onNodeWithContentDescription("Spring 4, Kent's birthday").performClick()

        waitForText("Spring 4")
        assertEquals(ShellRoutes.villagerPattern(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        assertEquals("Kent", argument(ShellRoutes.NAME))
        tab(ShellTab.Villagers).assertIsSelected()
        back()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(BirthdaysMetric.dayTag(4)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.birthdays(ShellTab.Villagers) to ShellTab.Villagers.route, current())
    }

    /**
     * ASV-173: the Heart Events row opens the list (with no farm, its header only); `event/{id}` from it is the event's
     * page on the Villagers tab, and back returns to the list.
     */
    @Test
    fun theHeartEventsRow_opensHeartEvents_andAnEventPagePushesOnTheVillagersTab() {
        showShell()
        tab(ShellTab.Villagers).performClick()
        compose.onNode(
            hasContentDescription("Heart Events") and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Villagers))),
        ).performClick()
        waitForHeading("Heart Events, Unnamed Farm")
        assertEquals(ShellRoutes.events(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        compose.onNodeWithContentDescription(HeartEventsStrings.SEARCH_PLACEHOLDER).assertIsDisplayed()

        compose.runOnUiThread { navigator().openEvent(ShellTab.Villagers, "154") }
        waitForHeading("Abigail — 14♥, Unnamed Farm")
        assertEquals(ShellRoutes.eventPattern(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        tab(ShellTab.Villagers).assertIsSelected()
        back()
        waitForHeading("Heart Events, Unnamed Farm")
        assertEquals(ShellRoutes.events(ShellTab.Villagers) to ShellTab.Villagers.route, current())
    }

    /**
     * ASV-176: the Friendship row opens the tracker ("Friendship" over the farm line); a row pushes the villager's page
     * `friendship/{name}` on the Villagers tab, whose "Gifts" row pushes `villager/{name}` there; back walks down again.
     */
    @Test
    fun theFriendshipRow_opensTheTracker_aRowOpensTheVillagersPage_andGiftsOpensTheVillager() {
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        showShell()
        tab(ShellTab.Villagers).performClick()
        compose.onNode(
            hasContentDescription(FriendshipStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Villagers))),
        ).performClick()
        waitForHeading("${FriendshipStrings.TITLE}, Test Farm")
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(FriendshipMetric.rowTag("Lewis")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.friendshipList(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        assertEquals(0, compose.onAllNodesWithTag(COMING_SOON_TAG).fetchSemanticsNodes().size)

        compose.onNodeWithTag(FriendshipMetric.rowTag("Lewis")).performClick()
        waitForHeading("Lewis, Test Farm")
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(FriendshipEditorMetric.GIFTS_TAG).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.friendshipPattern(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        assertEquals("Lewis", argument(ShellRoutes.NAME))

        compose.onNodeWithTag(FriendshipEditorMetric.GIFTS_TAG).performClick()
        waitForText("Spring 7")
        assertEquals(ShellRoutes.villagerPattern(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        assertEquals("Lewis", argument(ShellRoutes.NAME))
        tab(ShellTab.Villagers).assertIsSelected()

        back()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(FriendshipEditorMetric.GIFTS_TAG).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.friendshipPattern(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        back()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(FriendshipMetric.rowTag("Lewis")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.friendshipList(ShellTab.Villagers) to ShellTab.Villagers.route, current())
    }

    /**
     * ASV-171: the Gifts row opens the Gifts list ("Gifts" over the farm line), not Coming soon; tapping Amethyst pushes
     * the item detail `item/{id}` for its id on the Villagers tab, and back returns to the list. Every hub row now has
     * its screen.
     */
    @Test
    fun theGiftsRow_opensTheGiftsList_andAmethystOpensItsItemDetail_andBackReturnsToTheList() {
        showShell()
        tab(ShellTab.Villagers).performClick()
        assertEquals(
            listOf("Villagers", "Gifts", "Birthdays", "Heart Events", "Friendship"),
            VillagersHubRoute.entries.map { it.title },
        )
        compose.onNode(
            hasContentDescription(GiftsListStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Villagers))),
        ).performClick()
        waitForHeading("${GiftsListStrings.TITLE}, Unnamed Farm")
        val amethyst = hasContentDescription("Amethyst") and hasClickAction() and hasAnyAncestor(hasTestTag(GiftsListMetric.LIST_TAG))
        compose.waitUntil(10_000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.gifts(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        assertEquals(0, compose.onAllNodesWithTag(COMING_SOON_TAG).fetchSemanticsNodes().size)

        // Amethyst is a Mineral, further down the list: search for it.
        compose.onNode(hasSetTextAction()).performTextInput("Amethyst")
        compose.waitUntil(10_000) { compose.onAllNodes(amethyst).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(amethyst).performClick()

        compose.waitUntil(5_000) { current().first == ShellRoutes.itemPattern(ShellTab.Villagers) }
        assertEquals(ShellRoutes.itemPattern(ShellTab.Villagers) to ShellTab.Villagers.route, current())
        assertEquals("(O)66", argument(ShellRoutes.ID))
        tab(ShellTab.Villagers).assertIsSelected()
        back()
        waitForHeading("${GiftsListStrings.TITLE}, Unnamed Farm")
        assertEquals(ShellRoutes.gifts(ShellTab.Villagers) to ShellTab.Villagers.route, current())
    }

    @Test
    fun villagerRoutes_roundTripANameWithASpaceADotOrAnApostrophe() {
        showShell()
        tab(ShellTab.Villagers).performClick()
        for (name in listOf("Mr. Qi", "Qi's Friend")) {
            compose.runOnUiThread { navigator().openVillager(ShellTab.Villagers, name) }
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasContentDescription(VillagerDetailStrings.notFound(name))).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(name, argument(ShellRoutes.NAME))
            compose.runOnUiThread { navigator().openFriendship(name) }
            // ASV-176: the villager's Friendship page, which says the table has no such villager.
            compose.waitUntil(5_000) {
                nav.currentBackStackEntry?.destination?.route == ShellRoutes.friendshipPattern(ShellTab.Villagers) &&
                    compose.onAllNodes(hasContentDescription(VillagerDetailStrings.notFound(name))).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(0, compose.onAllNodesWithTag(COMING_SOON_TAG).fetchSemanticsNodes().size)
            assertEquals(ShellRoutes.friendshipPattern(ShellTab.Villagers) to ShellTab.Villagers.route, current())
            assertEquals(name, argument(ShellRoutes.NAME))
            back()
            back()
            compose.onNodeWithTag(hubTestTag(ShellTab.Villagers)).assertIsDisplayed()
        }
        assertEquals("tab/Villagers/villager/Mr.%20Qi", ShellRoutes.villager(ShellTab.Villagers, "Mr. Qi"))
        assertEquals("tab/Villagers/friendship/Mr.%20Qi", ShellRoutes.friendship(ShellTab.Villagers, "Mr. Qi"))
    }

    @Test
    fun villagerPages_fromTodayAndExplore_pushOnThatTab_asVillagerDestinationsRendersThem() {
        showShell()
        for (shellTab in listOf(ShellTab.Today, ShellTab.Explore)) {
            tab(shellTab).performClick()
            compose.runOnUiThread { navigator().openVillager(shellTab, "Abigail") }
            waitForText("Fall 13")
            assertEquals(ShellRoutes.villagerPattern(shellTab) to shellTab.route, current())
            tab(shellTab).assertIsSelected()

            // ASV-174: the villager's Schedule.
            compose.runOnUiThread { navigator().openVillagerSchedule(shellTab, "Abigail") }
            waitForHeading("Abigail — Schedule, Unnamed Farm")
            assertEquals(ShellRoutes.villagerSchedulePattern(shellTab) to shellTab.route, current())

            // ASV-173: the villager's Heart Events, then an event's page.
            compose.runOnUiThread { navigator().openVillagerEvents(shellTab, "Abigail") }
            waitForHeading("Abigail's Events, Unnamed Farm")
            assertEquals(ShellRoutes.villagerEventsPattern(shellTab) to shellTab.route, current())

            compose.runOnUiThread { navigator().openEvent(shellTab, "134") }
            waitForHeading("Abigail — 4♥, Unnamed Farm")
            assertEquals(ShellRoutes.eventPattern(shellTab) to shellTab.route, current())
            assertEquals("134", argument(ShellRoutes.ID))

            compose.runOnUiThread { navigator().openChildren(shellTab) }
            // The Children screen (ASV-170): its bar, then the wait and the stages.
            compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Newborn")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasContentDescription(VillagerRelationshipStrings.CHILDREN, substring = true) and isHeading()).assertExists()
            assertEquals(ShellRoutes.children(shellTab) to shellTab.route, current())

            // Back walks the same tab's stack down to the villager.
            repeat(4) { back() }
            waitForText("Fall 13")
            assertEquals(ShellRoutes.villagerPattern(shellTab) to shellTab.route, current())
            tab(shellTab).performClick()
        }
    }

    /**
     * ASV-174: `villager/Abigail/schedule` opened on the Today tab is the Schedule screen ("Abigail — Schedule" over the
     * farm line, a new farm's Spring 1 card), not the Coming soon placeholder it replaced.
     */
    @Test
    fun villagerSchedule_fromToday_showsTheScheduleScreen_notComingSoon() {
        showShell()
        tab(ShellTab.Today).performClick()
        compose.runOnUiThread { nav.navigate(ShellRoutes.villagerSchedule(ShellTab.Today, "Abigail")) }
        waitForHeading("Abigail — Schedule, Unnamed Farm")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag(ScheduleMetric.cardTag("abigail-any-other-day")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(ShellRoutes.villagerSchedulePattern(ShellTab.Today) to ShellTab.Today.route, current())
        assertEquals("Abigail", argument(ShellRoutes.NAME))
        assertEquals(0, compose.onAllNodesWithTag(COMING_SOON_TAG).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText(ShellStrings.comingSoon(VillagerDetailStrings.SCHEDULE)).fetchSemanticsNodes().size)
        tab(ShellTab.Today).assertIsSelected()
    }

    @Test
    fun itemDetail_stillResolvesOnEveryTab() {
        showShell()
        for (shellTab in ShellTab.entries) {
            tab(shellTab).performClick()
            compose.runOnUiThread { navigator().openItem(shellTab, "(O)24") }
            compose.waitUntil(5_000) { compose.onAllNodesWithText("Parsnip").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(ShellRoutes.itemPattern(shellTab) to shellTab.route, current())
            assertEquals("(O)24", argument(ShellRoutes.ID))
            tab(shellTab).performClick()
        }
    }

    /** ASV-524: the "Show on map" hook is set on every tab (its link pushes the focused Map on that tab). */
    @Test
    fun dependencies_comeFromTheShell_withItemsOnTheOpenersTab_andTheMapLink() {
        lateinit var deps: VillagersDependencies
        lateinit var everyTab: Map<ShellTab, VillagersDependencies>
        setScreen {
            nav = rememberNavController()
            CompositionLocalProvider(LocalShellEnvironment provides environment) {
                deps = rememberVillagersDependencies(ShellTab.Explore, ShellNavigator(nav))
                everyTab = ShellTab.entries.associateWith { rememberVillagersDependencies(it, ShellNavigator(nav)) }
                StardewTheme(darkTheme = false, language = "en") {
                    StardewShell(farmName = null, startTab = ShellTab.Explore, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        assertSame(store, deps.farmStore)
        assertSame(guideData, deps.guideData)
        assertNotNull(deps.showOnMap)
        for ((shellTab, tabDeps) in everyTab) assertNotNull(shellTab.key, tabDeps.showOnMap)
        assertEquals(SpriteResolver.resolve(context, "Lewis"), deps.sprite("Lewis"))
        compose.runOnUiThread { deps.openItem("(O)24") }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Parsnip").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(ShellRoutes.itemPattern(ShellTab.Explore) to ShellTab.Explore.route, current())
    }

    private companion object {
        const val ART_WAIT_MS = 10_000L
    }
}
