package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.IntSize
import androidx.room.Room
import com.pickledgames.stardewvalleyguide.farm.DailyDomains
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.today.TodayRouteStrings
import com.pickledgames.stardewvalleyguide.ui.today.TodayTags
import com.pickledgames.stardewvalleyguide.ui.today.todayPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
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
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("shell-activity-test", Context.MODE_PRIVATE)
    private val warmUps = mutableListOf<Context>()
    private val prewarms = mutableListOf<Triple<Context, IntSize, Boolean>>()
    private lateinit var store: FarmStore
    private lateinit var sunny: Farm
    private lateinit var hilltop: Farm

    /** Runs before the activity starts: two farms, Sunny chosen, and the seams pointed at them. */
    private val seams = object : ExternalResource() {
        override fun before() {
            sunny = Farm("Sunny", FarmType.Standard).let { it.copy(id = db.getFarmDao().insertFarm(it)) }
            hilltop = Farm("Hilltop Farm", FarmType.Standard).let { it.copy(id = db.getFarmDao().insertFarm(it)) }
            preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, sunny.id).commit()
            store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences)
            // ASV-136: Sunny is on Alex's birthday, with a daily check-off that Next day clears.
            runBlocking {
                store.updateContext(sunny.id, FarmContext(day = 13, season = Season.SUMMER, year = 1))
                store.setCompleted(sunny.id, DAILY_DOMAIN, "watered", true)
            }
            DailyDomains.register(DAILY_DOMAIN)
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

        override fun after() {
            ShellActivity.spriteWarmUp = SpriteResolver::warmUp
            ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
            ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
            ShellActivity.guideDataProvider = { (it.applicationContext as StardewApp).component.guideData() }
            db.close()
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
        tab(ShellTab.Checklists).performClick()
        compose.onNodeWithTag(hubTestTag(ShellTab.Checklists)).assertIsDisplayed()
        compose.onNodeWithContentDescription("Equipment").performClick()
        compose.onNodeWithText(ShellStrings.comingSoon("Equipment")).assertIsDisplayed()
        compose.onNodeWithContentDescription("Equipment").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag(hubTestTag(ShellTab.Checklists)).assertIsDisplayed()
    }

    @Test
    fun eachTabKeepsItsPlace_andReselectingReturnsToTheHub() {
        tab(ShellTab.Explore).performClick()
        compose.onNodeWithContentDescription("Notes & To-dos").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pro").performClick()
        compose.onNodeWithText(ShellStrings.comingSoon("Pro")).assertIsDisplayed()
        tab(ShellTab.Farm).performClick()
        compose.onNodeWithContentDescription("Notes & To-dos").performClick()
        compose.onNodeWithText(ShellStrings.comingSoon("Notes & To-dos")).assertIsDisplayed()
        // Back on Explore: still on its Pro placeholder.
        tab(ShellTab.Explore).performClick()
        tab(ShellTab.Explore).assertIsSelected()
        compose.onNodeWithText(ShellStrings.comingSoon("Pro")).assertIsDisplayed()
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
            compose.onNodeWithContentDescription("Schedule, Mr. Qi").assertIsDisplayed()
            compose.onNodeWithText(ShellStrings.comingSoon("Schedule")).assertIsDisplayed()
            // Back from the schedule lands on the villager, on the same tab.
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            waitForVillagerPage(name)
            tab(shellTab).performClick()
        }
        assertEquals("tab/Explore/villager/Mr.%20Qi", ShellRoutes.villager(ShellTab.Explore, name))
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
        waitForText("Schedule, Pierre")
        tab(ShellTab.Today).assertIsSelected()
        backToToday()

        // A section row (a bundle item still needed): its item detail.
        val bundleTag = compose.onAllNodes(tagStartsWith("today.bundle.")).fetchSemanticsNodes()
            .first().config[SemanticsProperties.TestTag]
        compose.onNodeWithTag(bundleTag).performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(TodayTags.SCREEN).fetchSemanticsNodes().isEmpty() }
        tab(ShellTab.Today).assertIsSelected()
        backToToday()

        // "In season now" → Crops: Coming soon naming it, until S6 binds the Crops screen.
        compose.onAllNodes(hasClickAction() and descriptionStartsWith(TodayStrings.CROPS)).onFirst()
            .performScrollTo().performClick()
        compose.onNodeWithText(ShellStrings.comingSoon(TodayRouteStrings.CROPS)).assertIsDisplayed()
        tab(ShellTab.Today).assertIsSelected()
        backToToday()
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

    private companion object {
        /** A daily domain registered by this test: Next day clears it. */
        const val DAILY_DOMAIN = "asv136.daily"
    }
}
