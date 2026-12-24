package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.CoroutineDispatcher
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ItemDetailTags
import com.pickledgames.stardewvalleyguide.search.SearchStrings
import androidx.compose.ui.unit.IntSize
import com.pickledgames.stardewvalleyguide.farm.DailyDomains
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.today.TodayTags
import com.pickledgames.stardewvalleyguide.ui.today.todayPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import androidx.test.core.app.ApplicationProvider
import org.robolectric.util.ReflectionHelpers
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.pro.ProStrings
import com.pickledgames.stardewvalleyguide.pro.PurchasesManagerTest
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The debug-only [ShellActivity] (ASV-007): it warms the sprite manifest on start, binds the
 * current farm from [FarmStore], and routes the five tabs and the hub rows; and (ASV-131) the
 * shared destinations every tab holds: the item detail, the villager routes and the named Coming soon.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ShellActivityTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** Outermost, so the database closes after the seams are restored and the activity is gone. */
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("shell-activity-test", Context.MODE_PRIVATE)
    private val warmUps = mutableListOf<Context>()
    private val prewarms = mutableListOf<Triple<Context, IntSize, Boolean>>()
    private lateinit var store: FarmStore
    private lateinit var sunny: Farm
    private lateinit var hilltop: Farm

    /** Set for a test marked [FarmlessDatabase]: [seams] then stores no farm. */
    private var farmless = false

    /** For a test marked [HeldStoreWrites]: holds the store's writes (the first-farm insert) until it is opened. */
    private var heldWrites: HeldDispatcher? = null

    /**
     * Runs before the activity starts: two farms, Sunny chosen, and the seams pointed at them (no farm and no choice for
     * a [FarmlessDatabase] test).
     */
    private val seams = object : ExternalResource() {
        override fun apply(base: Statement, description: Description): Statement {
            farmless = description.getAnnotation(FarmlessDatabase::class.java) != null
            val held = description.getAnnotation(HeldStoreWrites::class.java) != null
            // A held store would block the seeding writes in before() until after(): only a farmless test may hold it.
            check(!held || farmless) { "@HeldStoreWrites needs @FarmlessDatabase (${description.methodName})" }
            heldWrites = if (held) HeldDispatcher(room.io) else null
            return super.apply(base, description)
        }

        override fun before() {
            store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, heldWrites ?: room.io)
            if (!farmless) storeFarms()
            todayPreferences(context).edit().clear().commit()
            ShellActivity.spriteWarmUp = { warmUps += it }
            // Records the call, then throws as the real prewarm may: the activity must start anyway.
            ShellActivity.backdropPrewarm = { c, size, dark ->
                prewarms += Triple(c, size, dark)
                throw IllegalStateException("prewarm failed")
            }
            ShellActivity.farmStoreProvider = { store }
            ShellActivity.guideDataProvider = { GuideDataTestFiles.guideData() }
        }

        private fun storeFarms() {
            sunny = Farm("Sunny", FarmType.Standard).let { it.copy(id = db.getFarmDao().insertFarm(it)) }
            hilltop = Farm("Hilltop Farm", FarmType.Standard).let { it.copy(id = db.getFarmDao().insertFarm(it)) }
            preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, sunny.id).commit()
            // ASV-136: Sunny is on Alex's birthday, with a daily check-off that Next day clears.
            runBlocking {
                store.updateContext(sunny.id, FarmContext(day = 13, season = Season.SUMMER, year = 1))
                store.setCompleted(sunny.id, DAILY_DOMAIN, "watered", true)
            }
            DailyDomains.register(DAILY_DOMAIN)
        }

        override fun after() {
            // A held write still runs before the database closes (RoomTestDb drains Room's thread after this).
            heldWrites?.open()
            ShellActivity.spriteWarmUp = SpriteResolver::warmUp
            ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
            ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
            ShellActivity.guideDataProvider = { (it.applicationContext as StardewApp).component.guideData() }
        }
    }

    private val compose = createAndroidComposeRule<ShellActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(seams).around(compose)

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun waitForText(description: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun start_warmsTheSpriteManifestOnce_withTheAppContext() {
        compose.waitForIdle()
        assertEquals(1, warmUps.size)
        assertSame(context.applicationContext, warmUps.single())
    }

    @Test
    fun opensOnToday_showingTheCurrentFarm() {
        tab(ShellTab.Today).assertIsSelected()
        waitForText("Today, Sunny Farm")
        compose.onNodeWithContentDescription("Today, Sunny Farm").assertIsDisplayed()
    }

    @Test
    fun farmSettings_showsTheCurrentFarm_andFollowsASwitch() {
        tab(ShellTab.Farm).performClick()
        tab(ShellTab.Farm).assertIsSelected()
        waitForText("Farm Settings, Sunny Farm")
        // The old screens switch farms by writing SELECTED_FARM_ID; the shell follows.
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, hilltop.id).commit()
        waitForText("Farm Settings, Hilltop Farm")
    }

    @Test
    fun hubRow_opensComingSoonNamingTheFeature_andBackReturnsToTheHub() {
        // ASV-612: the Farm hub's "Crop Planner", Coming soon until ASV-616 (the Goal Planner has its screen).
        tab(ShellTab.Farm).performClick()
        compose.onNodeWithTag(hubTestTag(ShellTab.Farm)).assertIsDisplayed()
        compose.onNodeWithContentDescription("Crop Planner").performScrollTo().performClick()
        compose.onNodeWithText(ShellStrings.comingSoon("Crop Planner")).assertIsDisplayed()
        compose.onNodeWithContentDescription("Crop Planner").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag(hubTestTag(ShellTab.Farm)).assertIsDisplayed()
    }

    /** ASV-612: the real app's wiring: a player without Pro sees the planner locked, and its button opens the Pro page. */
    @Test
    @Config(application = PurchasesManagerTest.NoAdsSdkApp::class)
    fun goalPlannerRow_opensTheLockedPlanner_andUnlockProOpensTheProPage() {
        tab(ShellTab.Farm).performClick()
        compose.onNodeWithContentDescription("Goal Planner").performScrollTo().performClick()
        compose.onNodeWithContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true).performClick()
        compose.waitForIdle()
        tab(ShellTab.Explore).assertIsSelected()
        compose.runOnUiThread { assertEquals("tab/Explore/pro", navigator().currentRoute()) }
    }

    /** On the real app class: the Pro page reads the billing manager from its component (debug: the fake store). */
    @Test
    @Config(application = PurchasesManagerTest.NoAdsSdkApp::class)
    fun eachTabKeepsItsPlace_andReselectingReturnsToTheHub() {
        tab(ShellTab.Explore).performClick()
        compose.onNodeWithContentDescription("Notes & To-dos").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pro").performClick()
        compose.onNodeWithText(ProStrings.PRO_TITLE).assertIsDisplayed()
        tab(ShellTab.Farm).performClick()
        // ASV-400: "Crop Planner", Coming soon through sprint 6 (S8); Notes & To-dos gets its screen in ASV-428.
        compose.onNodeWithContentDescription("Crop Planner").performScrollTo().performClick()
        compose.onNodeWithText(ShellStrings.comingSoon("Crop Planner")).assertIsDisplayed()
        // Back on Explore: still on its Pro page, with the debug store's price.
        tab(ShellTab.Explore).performClick()
        tab(ShellTab.Explore).assertIsSelected()
        compose.onNodeWithContentDescription("Price $0.00 (test)").assertIsDisplayed()
        // Tapping the chosen tab again returns it to its hub.
        tab(ShellTab.Explore).performClick()
        compose.onNodeWithTag(hubTestTag(ShellTab.Explore)).assertIsDisplayed()
    }

    // ASV-131: the shared destinations on every tab.

    private fun navigator() = compose.activity.navigator!!

    private fun waitForTextNode(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun openItem_pushesOnTheTabItWasOpenedFrom_andReselectingTheTabPopsToItsHub() {
        for (shellTab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            tab(shellTab).performClick()
            compose.onNodeWithTag(hubTestTag(shellTab)).assertIsDisplayed()
            compose.runOnUiThread { navigator().openItem(shellTab, "(O)24") }
            waitForTextNode("Parsnip")
            compose.onNodeWithText("Parsnip").assertIsDisplayed()
            tab(shellTab).assertIsSelected()
            tab(shellTab).performClick()
            compose.onNodeWithTag(hubTestTag(shellTab)).assertIsDisplayed()
            compose.onAllNodesWithText("Parsnip").assertCountEquals(0)
        }
    }

    @Test
    fun anItemOnOneTab_staysThere_whileAnotherTabIsShown() {
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { navigator().openItem(ShellTab.Explore, "(O)24") }
        waitForTextNode("Parsnip")
        tab(ShellTab.Villagers).performClick()
        compose.onNodeWithTag(hubTestTag(ShellTab.Villagers)).assertIsDisplayed()
        tab(ShellTab.Explore).performClick()
        waitForTextNode("Parsnip")
        compose.onNodeWithText("Parsnip").assertIsDisplayed()
    }

    @Test
    fun theNamedComingSoonRoute_showsItsFeature_andBackReturns() {
        tab(ShellTab.Farm).performClick()
        compose.runOnUiThread { navigator().openComingSoon(ShellTab.Farm, "Show on map") }
        compose.onNodeWithText(ShellStrings.comingSoon("Show on map")).assertIsDisplayed()
        compose.onNodeWithContentDescription("Show on map").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag(hubTestTag(ShellTab.Farm)).assertIsDisplayed()
    }

    @Test
    fun villagerRoutes_roundTripANameWithASpaceAndADot_onEveryTab() {
        val name = "Mr. Qi"
        for (shellTab in ShellTab.entries) {
            tab(shellTab).performClick()
            compose.runOnUiThread { navigator().openVillager(shellTab, name) }
            // ASV-169: the villager's page; the guide has no "Mr. Qi", so it says so under the name.
            waitForVillagerPage(name)
            tab(shellTab).assertIsSelected()
            compose.runOnUiThread { navigator().openVillagerSchedule(shellTab, name) }
            // ASV-174: the Schedule screen; the guide has no "Mr. Qi", so it says "No schedule".
            waitForSchedule("Mr. Qi")
            compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("No schedule").fetchSemanticsNodes().isNotEmpty() }
            // Back from the schedule lands on the villager, on the same tab.
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            waitForVillagerPage(name)
            tab(shellTab).performClick()
        }
        assertEquals("tab/Explore/villager/Mr.%20Qi", ShellRoutes.villager(ShellTab.Explore, name))
    }

    /** The Schedule screen (ASV-174) for [name]: its bar heading "Pierre — Schedule", over the farm line. */
    private fun waitForSchedule(name: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(
            androidx.compose.ui.test.hasContentDescription("$name — Schedule, ", substring = true) and
                androidx.compose.ui.test.isHeading(),
        ).fetchSemanticsNodes().isNotEmpty()
    }

    /** The villager page (ASV-169) for [name], once it has read the tables. */
    private fun waitForVillagerPage(name: String) {
        val message = androidx.compose.ui.test.hasContentDescription(
            com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailStrings.notFound(name),
        )
        compose.waitUntil(5_000) { compose.onAllNodes(message).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(message).assertIsDisplayed()
    }

    // ASV-136: Today is the Today tab's root, over the real view model and stores.

    @Test
    fun start_prewarmsTheBackdropForTheWindowOnce_andAFailedPrewarmIsHarmless() {
        compose.waitForIdle()
        val (prewarmContext, size, _) = prewarms.single()
        assertSame(context.applicationContext, prewarmContext)
        assertTrue("the window has a size: $size", size.width > 0 && size.height > 0)
        compose.onNodeWithTag(TodayTags.SCREEN).assertExists()
    }

    private fun waitForTag(tag: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    /** Waits until Today's date row reads [date] (as text or as its TalkBack description). */
    private fun waitForDate(date: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(TodayTags.DATE) and (hasText(date) or descriptionContains(date)))
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun backToToday() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitForTag(TodayTags.SCREEN)
        tab(ShellTab.Today).assertIsSelected()
    }

    @Test
    fun today_listsAlexUnderBirthdays_andNextDayStoresTheNextDayAndClearsTheDailies() {
        tab(ShellTab.Today).assertIsSelected()
        waitForTag(TodayTags.birthday("Alex"))
        compose.onNodeWithText(TodayStrings.BIRTHDAYS_TODAY, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(TodayTags.birthday("Alex")).assert(descriptionContains("Alex"))
        waitForDate("Summer 13, Year 1 · Saturday")

        compose.onNodeWithText(TodayStrings.NEXT_DAY).performClick()
        waitForDate("Summer 14, Year 1 · Sunday")
        val stored = runBlocking { store.farms().first().single { it.id == sunny.id }.context }
        assertEquals(Triple(Season.SUMMER, 14, 1), Triple(stored.season, stored.day, stored.year))
        assertEquals(emptySet<String>(), runBlocking { store.completedIds(sunny.id, DAILY_DOMAIN).first() })
    }

    @Test
    fun today_aLovedGiftOpensItsItemOnTheTodayTab_andBackReturnsToToday() {
        val gift = "(O)201" // Complete Breakfast, one of Alex's loved gifts.
        waitForTag(TodayTags.gift(gift))
        compose.onNodeWithTag(TodayTags.gift(gift)).performScrollTo().performClick()
        waitForTextNode("Complete Breakfast")
        compose.onNodeWithTag(TodayTags.SCREEN).assertDoesNotExist()
        tab(ShellTab.Today).assertIsSelected()
        backToToday()
    }

    @Test
    fun today_villagerScheduleSectionAndInSeasonRowsOpenTheirRoutesOnTheTodayTab() {
        // A birthday row: the villager, on the Today tab.
        waitForTag(TodayTags.birthday("Alex"))
        compose.onNodeWithTag(TodayTags.birthday("Alex")).performScrollTo().performClick()
        // ASV-169: the real villager page, Alex's name and birthday.
        waitForTextNode("Summer 13")
        compose.onNodeWithText("Alex").assertIsDisplayed()
        tab(ShellTab.Today).assertIsSelected()
        backToToday()

        // A "Where is everyone" row: the villager's schedule.
        waitForTag(TodayTags.where("Pierre"))
        compose.onNodeWithTag(TodayTags.where("Pierre")).performScrollTo().performClick()
        waitForSchedule("Pierre")
        tab(ShellTab.Today).assertIsSelected()
        backToToday()

        // A section row (a bundle item still needed): its item detail.
        val bundleTag = compose.onAllNodes(tagStartsWith("today.bundle.")).fetchSemanticsNodes()
            .first().config[SemanticsProperties.TestTag]
        compose.onNodeWithTag(bundleTag).performScrollTo().performClick()
        waitForTag(ItemDetailTags.SCREEN)
        compose.onNodeWithTag(TodayTags.SCREEN).assertDoesNotExist()
        assertTrue(navigator().currentRoute().orEmpty().startsWith("tab/Today/item/"))
        tab(ShellTab.Today).assertIsSelected()
        backToToday()

        // "In season now" → Crops: the Crops route on the Today tab (ASV-400), asserted by route only, so the
        // placeholder and ASV-420's screen both pass.
        compose.onAllNodes(hasClickAction() and descriptionStartsWith(TodayStrings.CROPS)).onFirst()
            .performScrollTo().performClick()
        compose.waitUntil(5_000) { navigator().currentRoute() == "tab/Today/crops" }
        tab(ShellTab.Today).assertIsSelected()
        backToToday()
    }

    // ASV-143: the global search on every hub; a result pushes on the hub's own tab.

    private fun searchField() = compose.onNode(hasSetTextAction())

    /**
     * Puts the window in touch mode, as a phone is: Robolectric's injected touches skip the view root, so it
     * stays out of touch mode, where Compose gives the first focusable focus by itself (and again after a clear).
     */
    private fun enterTouchMode() {
        compose.runOnUiThread {
            val root = ReflectionHelpers.callInstanceMethod<Any>(compose.activity.window.decorView, "getViewRootImpl")
            ReflectionHelpers.callInstanceMethod<Any>(
                root, "ensureTouchMode", ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, true),
            )
            compose.activity.window.decorView.findFocus()?.clearFocus()
        }
        compose.waitForIdle()
        assertTrue(compose.activity.window.decorView.isInTouchMode)
    }

    private fun results(shellTab: ShellTab) = compose.onNodeWithTag(searchResultsTestTag(shellTab))

    /** Waits until [shellTab]'s results list a row whose TalkBack label starts with [title]. */
    private fun waitForResult(title: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasClickAction() and descriptionStartsWith("$title, ")).fetchSemanticsNodes().isNotEmpty()
    }

    private fun result(title: String) = compose.onAllNodes(hasClickAction() and descriptionStartsWith("$title, ")).onFirst()

    @Test
    fun explore_searchListsPufferfishFirst_opensItsItemOnExplore_backReturnsToTheResults_andCancelShowsTheHub() {
        // As on a phone: in touch mode the system never focuses the field by itself.
        enterTouchMode()
        tab(ShellTab.Explore).performClick()
        compose.onNodeWithText(ShellStrings.CANCEL_SEARCH).assertDoesNotExist()
        searchField().assert(SemanticsMatcher.expectValue(SemanticsProperties.Focused, false))
        // A tap puts the search up: the prompt stands in for the hub, with Cancel in the bar.
        searchField().performClick()
        compose.onNodeWithText(ShellStrings.CANCEL_SEARCH).assertIsDisplayed()
        results(ShellTab.Explore).assertIsDisplayed()
        compose.onNodeWithText(SearchStrings.PROMPT, useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Pro").assertDoesNotExist()
        searchField().performTextInput("pufferfsh")
        waitForResult("Pufferfish")
        results(ShellTab.Explore).assertIsDisplayed()
        compose.onNodeWithContentDescription("Notes & To-dos").assertDoesNotExist()
        compose.onNodeWithText(ShellStrings.CANCEL_SEARCH).assertIsDisplayed()
        // Pufferfish is the first result row.
        val firstRow = compose
            .onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag(searchResultsTestTag(ShellTab.Explore))))
            .fetchSemanticsNodes().first()
        assertEquals("Pufferfish, Fish, Item", firstRow.config[SemanticsProperties.ContentDescription].single())

        result("Pufferfish").performClick()
        waitForTag(ItemDetailTags.SCREEN)
        assertEquals("tab/Explore/item/(O)128", navigator().currentRoute())
        tab(ShellTab.Explore).assertIsSelected()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitForResult("Pufferfish")
        results(ShellTab.Explore).assertIsDisplayed()
        searchField().assert(hasText("pufferfsh"))

        compose.onNodeWithText(ShellStrings.CANCEL_SEARCH).performClick()
        compose.onNodeWithTag(searchResultsTestTag(ShellTab.Explore)).assertDoesNotExist()
        compose.onNodeWithText(ShellStrings.CANCEL_SEARCH).assertDoesNotExist()
        compose.onNodeWithContentDescription("Pro").assertIsDisplayed()
        searchField().assert(SemanticsMatcher.expectValue(SemanticsProperties.Focused, false))
        searchField().assert(hasText("pufferfsh").not())
    }

    @Test
    fun villagers_searchingAbigOpensAbigailsVillagerRouteOnTheVillagersTab() {
        tab(ShellTab.Villagers).performClick()
        searchField().performTextInput("abig")
        waitForResult("Abigail")
        result("Abigail").performClick()
        compose.waitUntil(10_000) { navigator().currentRoute() == "tab/Villagers/villager/Abigail" }
        tab(ShellTab.Villagers).assertIsSelected()
    }

    @Test
    fun farmAndChecklists_keepSeparateSearches() {
        tab(ShellTab.Farm).performClick()
        searchField().performTextInput("parsnip")
        waitForResult("Parsnip")
        tab(ShellTab.Checklists).performClick()
        compose.onNodeWithTag(hubTestTag(ShellTab.Checklists)).assertIsDisplayed()
        searchField().assert(hasText("parsnip").not())
        searchField().performTextInput("abig")
        waitForResult("Abigail")

        tab(ShellTab.Farm).performClick()
        waitForResult("Parsnip")
        results(ShellTab.Farm).assertIsDisplayed()
        searchField().assert(hasText("parsnip"))
        compose.onAllNodes(descriptionStartsWith("Abigail, ")).assertCountEquals(0)

        tab(ShellTab.Checklists).performClick()
        waitForResult("Abigail")
        searchField().assert(hasText("abig"))
    }

    @Test
    fun aBundleResult_opensItsBundleRoute_onTheSearchedTab() {
        tab(ShellTab.Checklists).performClick()
        // "cc" finds only the Community Center bundles (the synonym).
        searchField().performTextInput("cc")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasClickAction() and descriptionContains(", Bundle")).fetchSemanticsNodes().isNotEmpty()
        }
        // The shortest title first (SearchEngine), so "Dye Bundle"; ASV-200 opens its bundle route (the route only), the standard record (ASV-265).
        compose.onAllNodes(hasClickAction() and descriptionContains(", Bundle")).onFirst().performClick()
        compose.waitUntil(10_000) { navigator().currentRoute() == "tab/Checklists/bundle-record/Dye Bundle" }
        assertEquals("tab/Checklists/bundle-record/Dye Bundle", navigator().currentRoute())
    }

    private fun descriptionContains(text: String) = SemanticsMatcher("description contains $text") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { text in it }
    }

    private fun descriptionStartsWith(text: String) = SemanticsMatcher("description starts with $text") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith(text) }
    }

    private fun tagStartsWith(prefix: String) = SemanticsMatcher("tag starts with $prefix") { node ->
        node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    /**
     * ASV-333 (BACKLOG 9.1.6): "Try the new app" on a fresh install, before the old screens ever loaded. The shell makes
     * the first farm, so the Community Center list draws its bundles under "Unnamed Farm" (the S4 demo drew none).
     */
    @Test
    @FarmlessDatabase
    fun aFreshDatabase_getsItsFirstFarm_andCommunityCenterListsItsBundles() {
        tab(ShellTab.Checklists).performClick()
        compose.onNodeWithContentDescription(CommunityCenterStrings.TITLE).performClick()
        waitForText("${CommunityCenterStrings.TITLE}, Unnamed Farm")
        // Bundle planks ("The Missing Bundle, 0 of 5", …): the S4 demo's farmless list drew none.
        compose.waitUntil(10_000) {
            compose.onAllNodes(descriptionContains(" Bundle, 0 of ")).fetchSemanticsNodes().isNotEmpty()
        }
        val rows = db.getFarmDao().getAllFarms().blockingGet()
        assertEquals(listOf("Unnamed"), rows.map { it.name })
        assertEquals(rows.single().id, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
    }

    /**
     * Re-creates the shell (`onCreate` with a saved state) and returns, for each `ShellActivity` created meanwhile,
     * whether it had a saved state and [ShellActivity.shellFarmName]'s value as `onCreate` returns: what `setContent`
     * first draws, read by an activity callback before the main looper runs the farm collection.
     */
    private fun recreateReadingTheFirstFrame(): List<Pair<Boolean, String?>> {
        val firstFrames = mutableListOf<Pair<Boolean, String?>>()
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity !is ShellActivity) return
                firstFrames += (savedInstanceState != null) to activity.shellFarmName?.value
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        }
        val application = context.applicationContext as Application
        application.registerActivityLifecycleCallbacks(callbacks)
        try {
            compose.activityRule.scenario.recreate()
        } finally {
            application.unregisterActivityLifecycleCallbacks(callbacks)
        }
        return firstFrames.toList()
    }

    /**
     * ASV-440 (BACKLOG 11.9.5), ASV-346's saved-state path: a re-created shell reads the farm name before its first
     * frame, as a fresh one does. The first launch made the first farm; the re-creation's step finds it, so the farm
     * line reads "Unnamed Farm" from the first frame and the database still holds one farm. The re-creation gets a long
     * start-up bound (ASV-632).
     */
    @Test
    @FarmlessDatabase
    fun aRecreatedShell_drawsTheFirstFarmsLineInItsFirstFrame_andKeepsOneFarm() {
        waitForText("Today, Unnamed Farm")

        val bound = ShellActivity.firstFarmTimeoutMillis
        ShellActivity.firstFarmTimeoutMillis = 30_000L
        try {
            assertEquals(listOf(true to "Unnamed Farm"), recreateReadingTheFirstFrame())
        } finally {
            ShellActivity.firstFarmTimeoutMillis = bound
        }
        waitForText("Today, Unnamed Farm")
        val rows = db.getFarmDao().getAllFarms().blockingGet()
        assertEquals(listOf("Unnamed"), rows.map { it.name })
        assertEquals(rows.single().id, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
    }

    /** ASV-632: the seam leaves the app's own bound at 1 s (ASV-346). */
    @Test
    fun theAppsFirstFarmBoundIsOneSecond() {
        assertEquals(1_000L, ShellActivity.firstFarmTimeoutMillis)
    }

    /**
     * ASV-440 (BACKLOG 11.9.5, review note 1), the saved-state create on a farmless database: the farm the first launch
     * made is deleted and the selection removed, then the shell is re-created. Its `onCreate` (with a saved state)
     * makes the first farm again and reads its name before the first frame: "Unnamed Farm", one farm, selected.
     * The re-creation gets a long start-up bound (ASV-632): the app's 1 s is real time, which a slow runner misses.
     */
    @Test
    @FarmlessDatabase
    fun aShellRecreatedOnAFarmlessDatabase_makesTheFirstFarm_andDrawsItsLineInItsFirstFrame() {
        waitForText("Today, Unnamed Farm")
        db.getFarmDao().deleteFarm(db.getFarmDao().getAllFarms().blockingGet().single())
        preferences.edit().remove(FarmRepository.SELECTED_FARM_ID).commit()
        assertEquals(emptyList<Farm>(), db.getFarmDao().getAllFarms().blockingGet())
        compose.waitForIdle()

        val bound = ShellActivity.firstFarmTimeoutMillis
        ShellActivity.firstFarmTimeoutMillis = 30_000L
        try {
            assertEquals(listOf(true to "Unnamed Farm"), recreateReadingTheFirstFrame())
        } finally {
            ShellActivity.firstFarmTimeoutMillis = bound
        }
        val rows = db.getFarmDao().getAllFarms().blockingGet()
        assertEquals(listOf("Unnamed"), rows.map { it.name })
        assertEquals(rows.single().id, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
        waitForText("Today, Unnamed Farm")
    }

    /**
     * ASV-440 (BACKLOG 11.9.5), ASV-346's destroyed path: the shell is destroyed, not re-created, while its first-farm
     * insert is in flight. The store's writes are held, so the start-up step misses its bound and `onCreate` goes on
     * with the insert handed but not run; the activity is then destroyed (its `lifecycleScope` cancelled) and the
     * writes released. The insert still commits, being run `NonCancellable`: one "Unnamed" farm, made the current farm,
     * and nothing thrown on the main thread (the looper's `idle()` rethrows).
     */
    @Test
    @FarmlessDatabase
    @HeldStoreWrites
    fun aShellDestroyedDuringTheFirstFarmInsert_stillCommitsIt() {
        val held = checkNotNull(heldWrites)
        assertTrue("the first-farm insert was handed to the store", held.handed.await(5, TimeUnit.SECONDS))
        assertEquals(emptyList<Farm>(), db.getFarmDao().getAllFarms().blockingGet())

        compose.activityRule.scenario.moveToState(Lifecycle.State.DESTROYED)
        held.open()

        val deadline = System.currentTimeMillis() + 10_000
        fun selected() = preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1)
        while (selected() == -1L && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        shadowOf(Looper.getMainLooper()).idle()
        val rows = db.getFarmDao().getAllFarms().blockingGet()
        assertEquals(listOf("Unnamed"), rows.map { it.name })
        assertEquals(rows.single().id, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
    }

    /** Marks a test whose database starts with no farm. */
    @Retention(AnnotationRetention.RUNTIME)
    @Target(AnnotationTarget.FUNCTION)
    private annotation class FarmlessDatabase

    /**
     * Marks a test whose [FarmStore] `io` hops (its writes and its `io` reads) wait until [HeldDispatcher.open]
     * ([heldWrites]). Needs [FarmlessDatabase]: the seeding writes would otherwise wait for `after()`.
     */
    @Retention(AnnotationRetention.RUNTIME)
    @Target(AnnotationTarget.FUNCTION)
    private annotation class HeldStoreWrites

    /**
     * The store's `io` dispatcher for a [HeldStoreWrites] test: each block handed before [open] waits (and counts
     * [handed] down), then runs on [target] (Room's thread, so teardown drains it).
     */
    private class HeldDispatcher(private val target: CoroutineDispatcher) : CoroutineDispatcher() {
        val handed = CountDownLatch(1)
        private val held = mutableListOf<Pair<CoroutineContext, Runnable>>()
        private var isOpen = false

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            synchronized(this) {
                if (!isOpen) {
                    held += context to block
                    handed.countDown()
                    return
                }
            }
            target.dispatch(context, block)
        }

        fun open() {
            val released = synchronized(this) {
                isOpen = true
                held.toList().also { held.clear() }
            }
            released.forEach { (context, block) -> target.dispatch(context, block) }
        }
    }

    private companion object {
        /** A daily domain registered by this test: Next day clears it. */
        const val DAILY_DOMAIN = "asv136.daily"
    }
}
