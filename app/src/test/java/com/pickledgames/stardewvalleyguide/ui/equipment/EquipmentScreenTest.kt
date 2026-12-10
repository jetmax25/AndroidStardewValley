package com.pickledgames.stardewvalleyguide.ui.equipment

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCollection
import com.pickledgames.stardewvalleyguide.equipment.EquipmentPageModel
import com.pickledgames.stardewvalleyguide.equipment.EquipmentProgress
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-315: the Equipment root ([EquipmentRootScreen]), a collection's list ([EquipmentListScreen]) and a row's page
 * ([EquipmentPageScreen]) in the shell, opened from the Checklists hub, over the bundled tables and an in-memory Room.
 * Ports iOS `EquipmentScreenTests.swift` (root rows push, root draws counts, rendered collection acts, hat page reward
 * rows route, trinket page says why it has no box) and AppShell `EquipmentWiringTests.swift:20-110` (`034ccf35`).
 * Routes are asserted with [ShellNavigator.currentRoute]; a box's state by what TalkBack reads.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class EquipmentScreenTest {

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
        context.getSharedPreferences("equipment-screen-test", Context.MODE_PRIVATE),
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

    // Hosts

    /** The shell on the Checklists tab, the hub's "Equipment" row tapped, the root's rows drawn. */
    private fun openFromTheHub() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides remember { liveShellEnvironment(guideData, store, composer, room.scope()) }) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(ChecklistsHubRoute.Equipment.title) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(ROOT_WEAPONS)
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun push(route: String) = compose.runOnUiThread { ShellNavigator(nav).push(route) }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    /** The bar reads "<screen>, <farm>". */
    private fun barSays(screen: String): Boolean =
        compose.onAllNodes(hasContentDescription("$screen, ", substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    /** Scrolls the list on screen to the row [tag] (a lazy list composes only what is near the screen). */
    private fun scrollTo(tag: String) {
        // ASV-530: wait for the list before scrolling it and for the row after, so scroll timing under load cannot throw.
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag(tag))
        waitForTag(tag)
    }

    /**
     * A box's state as TalkBack reads it: "Done" or "Not done"; null while the node is missing (a lazy row scrolled
     * away or recomposing), so a read inside `waitUntil` returns false instead of throwing (ASV-530).
     */
    private fun state(tag: String): String? =
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().firstOrNull()?.config
            ?.getOrNull(SemanticsProperties.StateDescription)

    private fun owned(): Set<String> = runBlocking { EquipmentProgress(store, farmId).ownedIds().first() }

    private fun rowTag(collection: EquipmentCollection, id: String) =
        StardewTrackerListMetric.rowTag(collection.listId, id)

    // Criteria

    /** iOS `testRootRowsPush` / AppShell `testTheEquipmentHubRowOpensTheRootAndItsRowsPushTheirScreens`. */
    @Test
    fun eachRootRow_pushesItsScreen() {
        openFromTheHub()
        assertEquals("tab/Checklists/equipment", route())
        val expected = listOf(
            "Weapons" to "tab/Checklists/equipment/list/weapons",
            "Rings" to "tab/Checklists/equipment/list/rings",
            "Boots" to "tab/Checklists/equipment/list/boots",
            "Hats" to "tab/Checklists/equipment/list/hats",
            "Trinkets" to "tab/Checklists/equipment/list/trinkets",
            "Compare weapons" to "tab/Checklists/equipment/compare",
        )
        for ((key, target) in expected) {
            compose.onNodeWithTag("equipment.root.$key").performClick()
            waitForRoute(target)
            back()
            waitForRoute("tab/Checklists/equipment")
            waitForTag("equipment.root.$key")
        }
        assertTrue(shows("Weapons, 0 / 62 owned"))
        assertTrue(shows("Compare weapons"))
    }

    /**
     * iOS `testRootDrawsCounts` and `testRenderedCollectionActs`, then AppShell
     * `testAWeaponRowOpensItsItemDetailWithEquipmentDetails`: Galaxy Sword's box ticks it and the list stays; Back shows
     * the root "1 / 62 owned"; the row opens `item/(W)4`, whose "Equipment details" opens the page with Owned ticked.
     */
    @Test
    fun tickingGalaxySword_countsOnTheRoot_andItsItemsEquipmentDetailsShowItOwned() {
        openFromTheHub()
        compose.onNodeWithTag(ROOT_WEAPONS).performClick()
        waitForRoute("tab/Checklists/equipment/list/weapons")
        waitFor("Weapons, 0 of 62")
        val sword = rowTag(EquipmentCollection.WEAPONS, GALAXY_SWORD)
        scrollTo(sword)
        compose.waitUntil(TIMEOUT) { state(sword) == NOT_DONE }

        // The box: a check-off; the list stays.
        compose.onNodeWithTag(sword).performCustomAccessibilityActionWithLabel(StardewComponentStrings.MARK_DONE)
        compose.waitUntil(TIMEOUT) { GALAXY_SWORD in owned() }
        waitForTag(sword)
        compose.waitUntil(TIMEOUT) { state(sword) == DONE }
        assertEquals("tab/Checklists/equipment/list/weapons", route())

        back()
        waitForRoute("tab/Checklists/equipment")
        waitFor("Weapons, 1 / 62 owned")

        compose.onNodeWithTag(ROOT_WEAPONS).performClick()
        waitForRoute("tab/Checklists/equipment/list/weapons")
        scrollTo(sword)
        compose.onNodeWithTag(sword).performClick()
        waitForRoute("tab/Checklists/item/(W)4")
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(EQUIPMENT_DETAILS).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(EQUIPMENT_DETAILS).performScrollTo().performClick()
        waitForRoute("tab/Checklists/equipment/item/(W)4")
        compose.waitUntil(TIMEOUT) { state(EquipmentPageTags.OWNED) == DONE }
        assertTrue(barSays("Galaxy Sword"))

        // Owned toggles in place (iOS reloads; no go-back).
        compose.onNodeWithTag(EquipmentPageTags.OWNED).performClick()
        compose.waitUntil(TIMEOUT) { GALAXY_SWORD !in owned() }
        waitForTag(EquipmentPageTags.OWNED)
        compose.waitUntil(TIMEOUT) { state(EquipmentPageTags.OWNED) == NOT_DONE }
        assertEquals("tab/Checklists/equipment/item/(W)4", route())
    }

    /**
     * iOS `testHatPageRewardRowsRoute` / AppShell `testARewardForRowPushesTheAchievementsPage`: Official Cap's
     * "Reward for: Ol' Mariner" pushes `achievement/ol-mariner` on the page's own tab, on the Checklists tab (a row
     * page) and on Explore (an item's equipment page): never a Checklists-only route from an every-tab page.
     */
    @Test
    fun aHatPagesRewardRow_pushesTheAchievementOnTheSameTab() {
        openFromTheHub()
        push(EquipmentRoutes.row(OFFICIAL_CAP))
        waitForRoute("tab/Checklists/equipment/row/$OFFICIAL_CAP")
        waitForTag(EquipmentPageTags.reward(OL_MARINER))
        assertTrue(shows("Reward for: Ol' Mariner"))
        compose.onNodeWithTag(EquipmentPageTags.reward(OL_MARINER)).performScrollTo().performClick()
        waitForRoute("tab/Checklists/achievement/$OL_MARINER")

        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        push(EquipmentRoutes.item(ShellTab.Explore, OFFICIAL_CAP_ITEM))
        waitForRoute("tab/Explore/equipment/item/$OFFICIAL_CAP_ITEM")
        waitForTag(EquipmentPageTags.reward(OL_MARINER))
        assertFalse("a hat states no stats", hasTag(EquipmentPageTags.STATS))
        compose.onNodeWithTag(EquipmentPageTags.reward(OL_MARINER)).performScrollTo().performClick()
        waitForRoute("tab/Explore/achievement/$OL_MARINER")
    }

    /**
     * ASV-447 (BACKLOG 11.4.1, iOS `AppShellCoordinator.swift:1003-1010`): a "Reward for" tap pushes the achievement's
     * page only for an id the achievements table holds. An id it does not hold (injected: every bundled reward row
     * names a held id) pushes nothing and the route stays the hat page's; the known row still opens its page.
     */
    @Test
    fun aRewardForAnUnknownAchievement_pushesNothing() {
        openFromTheHub()
        push(EquipmentRoutes.row(OFFICIAL_CAP))
        val page = "tab/Checklists/equipment/row/$OFFICIAL_CAP"
        waitForRoute(page)
        waitForTag(EquipmentPageTags.reward(OL_MARINER))
        val catalog = compose.runOnIdle { holderIn(nav.getBackStackEntry(EquipmentRoutes.group))!!.source.value!! }.catalog
        assertFalse(catalog.hasAchievement(UNKNOWN_ACHIEVEMENT))

        compose.runOnUiThread {
            openReward(UNKNOWN_ACHIEVEMENT, ShellTab.Checklists, catalog) { ShellNavigator(nav).push(it) }
        }
        compose.waitForIdle()
        assertEquals(page, route())

        compose.onNodeWithTag(EquipmentPageTags.reward(OL_MARINER)).performScrollTo().performClick()
        waitForRoute("tab/Checklists/achievement/$OL_MARINER")
    }

    /**
     * ASV-447 (BACKLOG 11.9.3): a trinket's page shows the "Stats" plank over its card, "Re-forging changes" and "Best"
     * (iOS `facts(of:)`), read as one stop; whatever the farm (no Combat Mastery here).
     */
    @Test
    fun aTrinketPage_showsItsStatsPlank() {
        openFromTheHub()
        push(EquipmentRoutes.row(FAIRY_BOX))
        waitForRoute("tab/Checklists/equipment/row/$FAIRY_BOX")
        waitForTag(EquipmentPageTags.STATS)
        assertTrue("no Stats plank", shows(EquipmentPageModel.STATS_TITLE))
        assertTrue(shows("Re-forging changes: Level\nBest: 5"))
        val plank = compose.onNode(hasContentDescription(EquipmentPageModel.STATS_TITLE)).fetchSemanticsNode()
        val card = compose.onNodeWithTag(EquipmentPageTags.STATS).fetchSemanticsNode()
        assertTrue("the plank is not above its card", plank.boundsInRoot.bottom <= card.boundsInRoot.top)
    }

    /** iOS `testTrinketPageSaysWhyItHasNoBox`: without Combat Mastery, the card and no box; with it, the box. */
    @Test
    fun aTrinketPageWithoutCombatMastery_saysWhyAndHasNoBox() {
        openFromTheHub()
        push(EquipmentRoutes.row(FAIRY_BOX))
        waitForRoute("tab/Checklists/equipment/row/$FAIRY_BOX")
        waitForTag(EquipmentPageTags.WAIT)
        assertTrue(shows(EquipmentPageModel.MASTERY_NOTE))
        assertEquals("Trinkets drop once the Combat Mastery perk is claimed.", EquipmentPageModel.MASTERY_NOTE)
        assertFalse("a trinket page had a box", hasTag(EquipmentPageTags.OWNED))

        runBlocking {
            store.setCompleted(farmId, EquipmentProgress.MASTERY_DOMAIN, EquipmentProgress.COMBAT_MASTERY_ID, true)
        }
        waitForTag(EquipmentPageTags.OWNED)
        assertFalse(hasTag(EquipmentPageTags.WAIT))
    }

    /** A row with no item (a party hat: three hats share the name) pushes its own page, `equipment/row/<slug>`. */
    @Test
    fun aPartyHatRow_pushesItsRowPage() {
        openFromTheHub()
        compose.onNodeWithTag("equipment.root.Hats").performClick()
        waitForRoute("tab/Checklists/equipment/list/hats")
        val partyHat = rowTag(EquipmentCollection.HATS, PARTY_HAT_RED)
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().isNotEmpty() }
        scrollTo(partyHat)
        compose.onNodeWithTag(partyHat).performClick()
        waitForRoute("tab/Checklists/equipment/row/$PARTY_HAT_RED")
        waitForTag(EquipmentPageTags.OWNED)
        assertTrue(barSays("Party Hat"))
    }

    /**
     * Review of #166: a fresh farm's Trinkets list with no search shows "Nothing matches" ("Relevant now" hides every
     * trinket until Combat Mastery); its tap turns "Relevant now" off ("Show all") and the rows show, nothing written.
     */
    @Test
    fun aFreshFarmsTrinkets_showNothingMatches_andShowAllResolvesIt() {
        openFromTheHub()
        compose.onNodeWithTag("equipment.root.Trinkets").performClick()
        waitForRoute("tab/Checklists/equipment/list/trinkets")
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasText(StardewComponentStrings.NO_MATCHES)).fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse(hasTag(rowTag(EquipmentCollection.TRINKETS, FAIRY_BOX)))

        compose.onNode(hasText(StardewComponentStrings.NO_MATCHES)).performClick()
        waitForTag(rowTag(EquipmentCollection.TRINKETS, FAIRY_BOX))
        assertTrue(compose.onAllNodes(hasText(StardewComponentStrings.NO_MATCHES)).fetchSemanticsNodes().isEmpty())
        assertEquals(emptySet<String>(), owned())
    }

    /** An unknown id shows its own empty page (the bar "Equipment" alone), on any tab; an unknown collection likewise. */
    @Test
    fun anUnknownIdOrCollection_showsTheBarAlone() {
        openFromTheHub()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        push(EquipmentRoutes.item(ShellTab.Explore, "(O)128"))
        waitForRoute("tab/Explore/equipment/item/(O)128")
        // The page's own holder (no group on Explore) has read the tables: absence now means "no row", not "loading".
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { holderIn(nav.currentBackStackEntry!!)?.source?.value } != null }
        compose.waitForIdle()
        assertFalse(hasTag(EquipmentPageTags.SCREEN))
        assertTrue(barSays(EquipmentScreenStrings.TITLE))

        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        push(EquipmentRoutes.list("cloaks"))
        waitForRoute("tab/Checklists/equipment/list/cloaks")
        compose.waitForIdle()
        assertTrue(compose.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().none())
    }

    /** DECISIONS A14: the root, a list and a page above them read the group's one holder; the page makes none. */
    @Test
    fun theRootAListAndAPage_shareTheGroupsOneHolder() {
        openFromTheHub()
        val group = compose.runOnIdle { nav.getBackStackEntry(EquipmentRoutes.group) }
        val rootHolder = compose.runOnIdle { holderIn(group) }
        assertNotNull(rootHolder)
        compose.onNodeWithTag(ROOT_WEAPONS).performClick()
        waitForRoute("tab/Checklists/equipment/list/weapons")
        waitFor("Weapons, 0 of 62")
        push(EquipmentRoutes.item(ShellTab.Checklists, GALAXY_SWORD_ITEM))
        waitForRoute("tab/Checklists/equipment/item/$GALAXY_SWORD_ITEM")
        waitForTag(EquipmentPageTags.OWNED)
        assertSame(rootHolder, compose.runOnIdle { holderIn(nav.getBackStackEntry(EquipmentRoutes.group)) })
        assertNull(compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })
    }

    /**
     * DECISIONS A14, as Books' and Raccoon's: opened above the root, a list reads the group's holder; popping the whole
     * group while the list is on top (to the tab's root), reselecting the tab mid-fade and redrawing the fading list (an
     * owned flag written mid-fade) ends on the tab's root with the group gone, and nothing throws.
     */
    @Test
    fun openedFromTheRoot_thenTheGroupPopped_theHolderIsNotReadAgain() {
        openFromTheHub()
        compose.onNodeWithTag(ROOT_WEAPONS).performClick()
        waitForRoute("tab/Checklists/equipment/list/weapons")
        waitFor("Weapons, 0 of 62")
        // The list's own entry holds no holder: it read the group's.
        val list = compose.runOnIdle { nav.currentBackStackEntry!! }
        assertNull(compose.runOnIdle { holderIn(list) })

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { nav.popBackStack(ShellTab.Checklists.rootRoute, inclusive = false) }
        compose.mainClock.advanceTimeBy(FRAME)
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.mainClock.advanceTimeBy(FRAME)
        // A write while the list fades out: it recomposes with its group's entry already popped.
        runBlocking { EquipmentProgress(store, farmId).toggle(GALAXY_SWORD) }
        compose.waitUntil(TIMEOUT) { GALAXY_SWORD in owned() }
        // ASV-447 (BACKLOG 11.9.3): a farm rename mid-fade redraws the list screen itself (its bar's farm line), where
        // the holder is looked up; the frames are counted so the check runs while the list's entry still lives.
        runBlocking { store.updateFarm(farmId, RENAMED, FarmType.Standard) }
        fun renamed() = compose.onAllNodes(hasContentDescription("Weapons, $RENAMED", substring = true))
            .fetchSemanticsNodes().isNotEmpty()
        var frames = 0
        while (!renamed() && frames < FADE_FRAMES / 2) {
            compose.mainClock.advanceTimeBy(FRAME)
            frames += 1
            Thread.sleep(REAL_WAIT_MS)
        }
        assertTrue("the fading list was not redrawn mid-fade", renamed())
        assertEquals(Lifecycle.State.CREATED, compose.runOnIdle { list.lifecycle.currentState })
        // The redrawn list did not look its holder up again: a screen that re-read it would find the group gone and
        // make a second holder in its own, still fading, entry.
        assertNull("the fading list read its holder again", compose.runOnIdle { holderIn(list) })
        repeat(FADE_FRAMES - frames) { compose.mainClock.advanceTimeBy(FRAME) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEquals(ShellTab.Checklists.rootRoute, route())
        assertNull(compose.runOnIdle { ShellNavigator(nav).backStackEntry(EquipmentRoutes.group) })
    }

    /**
     * The fix itself, pinned without Navigation's timing (as Books' and Raccoon's): a screen of the group reads its
     * group's ViewModel store once, on first composition, and never again however often it redraws, so a group entry
     * destroyed under a fading screen (whose store Navigation then refuses with a throw) is never touched. Here the
     * "entry" throws on any later read; the list redraws on two ticks of Galaxy Sword's box.
     */
    @Test
    fun aListRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain() {
        val group = DestroyableOwner()
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            backStackEntry = { route -> if (route == EquipmentRoutes.group) group else null },
        )
        val environment = shellTestEnvironment(guideData, store)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { EquipmentListScreen(deps, EquipmentCollection.WEAPONS) } }
        }
        waitFor("Weapons, 0 of 62")
        assertEquals(1, group.reads)
        group.destroyed = true

        val sword = rowTag(EquipmentCollection.WEAPONS, GALAXY_SWORD)
        scrollTo(sword)
        compose.onNodeWithTag(sword).performCustomAccessibilityActionWithLabel(StardewComponentStrings.MARK_DONE)
        compose.waitUntil(TIMEOUT) { state(sword) == DONE }
        compose.onNodeWithTag(sword).performCustomAccessibilityActionWithLabel(StardewComponentStrings.MARK_NOT_DONE)
        compose.waitUntil(TIMEOUT) { state(sword) == NOT_DONE }

        assertEquals(1, group.reads)
    }

    /** A group entry stand-in: counts reads of its store and, once [destroyed], throws as Navigation does. */
    private class DestroyableOwner : ViewModelStoreOwner {
        private val store = ViewModelStore()
        var reads = 0
        var destroyed = false
        override val viewModelStore: ViewModelStore
            get() {
                check(!destroyed) { "You cannot access the NavBackStackEntry's ViewModels after it is destroyed" }
                reads += 1
                return store
            }
    }

    /** The equipment holder already in [owner]'s ViewModel store, or null: never creates one. */
    private fun holderIn(owner: ViewModelStoreOwner): EquipmentSourceHolder? =
        runCatching {
            ViewModelProvider.create(owner.viewModelStore, NoNewHolder)[
                EquipmentSourceHolder.KEY,
                EquipmentSourceHolder::class,
            ]
        }.getOrNull()

    /** A factory that refuses to create: reading through it finds only a holder already stored. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no equipment holder in this store")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val FRAME = 16L
        const val FADE_FRAMES = 60
        const val ROOT_WEAPONS = "equipment.root.Weapons"
        const val GALAXY_SWORD = "galaxy-sword"
        const val GALAXY_SWORD_ITEM = "(W)4"
        const val OFFICIAL_CAP = "official-cap"
        const val OFFICIAL_CAP_ITEM = "(H)5"
        const val OL_MARINER = "ol-mariner"
        const val FAIRY_BOX = "fairy-box"
        const val PARTY_HAT_RED = "party-hat-red"
        const val UNKNOWN_ACHIEVEMENT = "no-such-achievement"
        const val RENAMED = "Renamed"

        /** Real time given to Room between two paused frames, so the rename lands before the fade ends. */
        const val REAL_WAIT_MS = 200L
        const val EQUIPMENT_DETAILS = "Equipment details"
        const val DONE = "Done"
        const val NOT_DONE = "Not done"
    }
}
