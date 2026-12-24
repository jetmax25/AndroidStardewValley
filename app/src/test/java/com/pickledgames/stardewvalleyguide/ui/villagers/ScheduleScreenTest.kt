package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.HeartEventProgress
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleFilters
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleScreenModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-174: the Schedule screen over the shipped `Schedules.json` and a Room in-memory farm. Ports iOS `ScheduleScreenTests`
 * at `034ccf35` (`Packages/ScheduleFeature/Tests/ScheduleFeatureTests/ScheduleScreenTests.swift`):
 * `testTheRenderedScreenComposesEveryPartAndItsControlsAct` and `testTheHostedScreenKeepsItsTitleAndReportsAsTheSchedule`;
 * then the ticket's cases on the composed screen: the farm's season and weekday, Rain (Abigail's
 * `abigail-rainy-days-option-1` / `-option-2` pair), Back and opening again resetting the filters, and "Married to
 * Abigail" starting on (iOS `ScheduleMarriedTests.testTheSpouseStartsWithMarriedOn`), plus the hearts and heart events
 * the farm feeds the resolver, the search, and "No schedule". ASV-344: the choices survive a tab switch and a
 * recreated activity (A13), Today's Next day included, and the open sheet redraws on a choice in the frame that draws it (the session-filter
 * signal, ASV-331, in place of the old options mirror).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h2000dp-xhdpi")
class ScheduleScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("schedule-screen-test", Context.MODE_PRIVATE),
        Dispatchers.Unconfined,
    )

    /** Whether the screen is composed; [closeScreen] takes it away first, and a test takes it away to leave the screen. */
    private var composed by mutableStateOf(true)

    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    /**
     * Before [RoomTestDb] drains and closes the database (A15): a best-effort wait for the art (only its timeout is
     * ignored), then the screen is disposed, cancelling the farm-line collector.
     */
    @After
    fun closeScreen() {
        try {
            compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
        } catch (_: ComposeTimeoutException) {
            // A load that never ends: go on and close the screen.
        }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    // Harness

    private fun farm(context: FarmContext): Long = runBlocking {
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard)).also { store.updateContext(it, context) }
    }

    private fun deps() = VillagersDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = ListDisplayOptionsStore(context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)),
        sprite = { 0 },
        openItem = {},
    )

    /** Shows [name]'s schedule and waits until the bar reads [heading] and the card [firstCard] is drawn. */
    private fun show(name: String, heading: String, firstCard: String) {
        val deps = deps()
        setScreen { StardewTheme(darkTheme = false, language = "en") { ScheduleScreen(name, deps) } }
        waitForHeading(heading)
        waitForCards { firstCard in it }
    }

    private fun waitForHeading(description: String) = compose.waitUntil(WAIT_MS) {
        compose.onAllNodes(hasContentDescription(description) and isHeading()).fetchSemanticsNodes().isNotEmpty()
    }

    /** The variant ids of the cards drawn, top to bottom. */
    private fun cards(): List<String> = compose.onAllNodes(isCard).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.TestTag].removePrefix(CARD_PREFIX) }

    /** Waits until the cards drawn satisfy [condition]; returns either way, so the assertion after reports the values. */
    private fun waitForCards(condition: (List<String>) -> Boolean) {
        try {
            compose.waitUntil(WAIT_MS) { condition(cards()) }
        } catch (_: ComposeTimeoutException) {
            // The assertion that follows fails with the values.
        }
    }

    /** An inline pill of the list header (not the sheet's). */
    private fun pill(words: String) =
        compose.onNode(hasContentDescription(words) and hasClickAction() and hasAnyAncestor(hasTestTag(ScheduleMetric.LIST_TAG)))

    private fun sheetPills(words: String) =
        compose.onAllNodes(hasContentDescription(words) and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)))

    private fun openSheet() {
        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true) and hasClickAction())
            .performClick()
        compose.waitUntil(WAIT_MS) { compose.onAllNodesWithTag(StardewFilterSheetMetric.TEST_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    /**
     * The shell on its first tab with [name]'s schedule pushed on Explore, waited for until [firstCard] is drawn. The
     * shell's tab switch saves Explore's stack (Navigation `saveState` / `restoreState`).
     */
    private fun showInShell(name: String, firstCard: String): NavHostController {
        lateinit var nav: NavHostController
        val environment = ShellEnvironment(guideData, store, composer)
        setScreen {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        selectTab(ShellTab.Explore)
        compose.runOnUiThread { ShellNavigator(nav).push(ShellRoutes.villagerSchedule(ShellTab.Explore, name)) }
        waitForCards { firstCard in it }
        return nav
    }

    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    private fun selectTab(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        compose.waitForIdle()
    }

    /** Fall (pill), Tue (pill), then Rain in the sheet, left open; waits for Abigail's rain pair. */
    private fun pickFallTuesdayRain() {
        pill("Fall").performClick()
        pill("Tue").performClick()
        openSheet()
        sheetPills(ScheduleScreenModel.RAIN_TITLE).onFirst().performClick()
        waitForCards { it == listOf(RAIN_1, RAIN_2) }
        assertEquals(listOf(RAIN_1, RAIN_2), cards())
    }

    /** Fall, Tue and Rain are on (Rain read in the sheet, which the screen keeps open), and the rows are the rain pair. */
    private fun assertFallTuesdayRain() {
        waitForCards { it == listOf(RAIN_1, RAIN_2) }
        assertEquals(listOf(RAIN_1, RAIN_2), cards())
        pill("Fall").assertIsSelected()
        pill("Tue").assertIsSelected()
        pill("Summer").assertIsNotSelected()
        pill("Wed").assertIsNotSelected()
        compose.waitUntil(WAIT_MS) { sheetPills(ScheduleScreenModel.RAIN_TITLE).fetchSemanticsNodes().isNotEmpty() }
        sheetPills(ScheduleScreenModel.RAIN_TITLE).onFirst().assertIsSelected()
        sheetPills(ScheduleScreenModel.DRY_TITLE).onFirst().assertIsNotSelected()
    }

    // iOS ScheduleScreenTests

    /**
     * iOS `testTheRenderedScreenComposesEveryPartAndItsControlsAct`: Abigail on Summer 3 (a Wednesday). "Search places",
     * "Sort & filter" opening the sheet, the Season and Weekday pills with Wed selected, the Wednesday card read as one
     * stop; Fri chooses Friday's card; Rain shows the rain pair with "or (game picks)" between.
     */
    @Test
    fun theRenderedScreenComposesEveryPartAndItsControlsAct() {
        farm(FarmContext(season = Season.SUMMER, day = 3))
        show("Abigail", "Abigail — Schedule, Test Farm", WEDNESDAYS)

        compose.onNode(hasSetTextAction()).assertExists()
        compose.onNodeWithText(ScheduleScreenModel.PLACEHOLDER).assertExists()
        assertEquals(listOf(WEDNESDAYS), cards())
        compose.onNodeWithTag(CARD_PREFIX + WEDNESDAYS).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ContentDescription,
                listOf(
                    "Wednesdays in Spring, Summer & Winter, 6:00 AM — Pierre's General Store, " +
                        "10:00 AM — Museum and library, 6:00 PM — Graveyard, 10:00 PM — Pierre's General Store",
                ),
            ),
        )
        for (words in listOf("Spring", "Summer", "Fall", "Winter", "Mon", "Wed", "Sun")) pill(words).assertExists()
        pill("Summer").assertIsSelected()
        pill("Wed").assertIsSelected()

        pill("Fri").performClick()
        waitForCards { it == listOf(FRIDAYS) }
        assertEquals(listOf(FRIDAYS), cards())
        pill("Fri").assertIsSelected()
        pill("Wed").assertIsNotSelected()

        openSheet()
        sheetPills(ScheduleScreenModel.RAIN_TITLE).onFirst().performClick()
        waitForCards { it == listOf(RAIN_1, RAIN_2) }
        assertEquals(listOf(RAIN_1, RAIN_2), cards())
        compose.onNodeWithTag(ScheduleMetric.ALTERNATIVE_TAG).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(ScheduleScreenModel.ALTERNATIVE_TEXT)),
        )
        // The sheet redraws with the choice: Rain on, Dry off.
        sheetPills(ScheduleScreenModel.RAIN_TITLE).onFirst().assertIsSelected()
        sheetPills(ScheduleScreenModel.DRY_TITLE).onFirst().assertIsNotSelected()
    }

    /**
     * iOS `testTheHostedScreenKeepsItsTitleAndReportsAsTheSchedule`: "Abigail — Schedule"; a new farm is on Spring 1, a
     * Monday, so the one card is "Any other day". With no farm the bar says "Unnamed Farm" and the day is the same.
     */
    @Test
    fun theScreenKeepsItsTitle_andANewFarmShowsAnyOtherDay() {
        assertEquals("Abigail — Schedule", ScheduleStrings.title("Abigail"))
        show("Abigail", "Abigail — Schedule, Unnamed Farm", ANY_OTHER_DAY)
        assertEquals(listOf(ANY_OTHER_DAY), cards())
    }

    /** ASV-672: on a wide window a card and its "or (game picks)" line are one cell, beside the card before it. */
    @Test
    @Config(qualifiers = "w874dp-h2000dp-xhdpi")
    fun onAWideWindowTheAlternativeStandsBesideTheFirstCard() {
        farm(FarmContext(season = Season.SUMMER, day = 3))
        show("Abigail", "Abigail — Schedule, Test Farm", WEDNESDAYS)
        openSheet()
        sheetPills(ScheduleScreenModel.RAIN_TITLE).onFirst().performClick()
        waitForCards { it == listOf(RAIN_1, RAIN_2) }
        val first = compose.onNodeWithTag(CARD_PREFIX + RAIN_1).getUnclippedBoundsInRoot()
        val second = compose.onNodeWithTag(CARD_PREFIX + RAIN_2).getUnclippedBoundsInRoot()
        val line = compose.onNodeWithTag(ScheduleMetric.ALTERNATIVE_TAG).getUnclippedBoundsInRoot()
        assertTrue("the second card is beside the first", second.left >= first.right)
        assertEquals("the line heads the second cell", first.top, line.top)
        assertTrue(line.left == second.left && line.bottom <= second.top)
    }

    // The ticket's cases

    /** The filters open on the farm's season and weekday: Fall 3 is a Wednesday, so Fall and Wed are on. */
    @Test
    fun opensOnTheFarmsSeasonAndWeekday() {
        farm(FarmContext(season = Season.FALL, day = 3))
        show("Abigail", "Abigail — Schedule, Test Farm", "abigail-wednesdays-in-fall")
        assertEquals(listOf("abigail-wednesdays-in-fall"), cards())
        pill("Fall").assertIsSelected()
        pill("Wed").assertIsSelected()
        pill("Summer").assertIsNotSelected()
    }

    /** Rain (in the sheet) swaps Abigail's Wednesday card for her rain pair (`Schedules.json` priority 12, group `rain`). */
    @Test
    fun switchingToRainChangesTheShownCards() {
        farm(FarmContext(season = Season.SUMMER, day = 3))
        show("Abigail", "Abigail — Schedule, Test Farm", WEDNESDAYS)
        openSheet()
        sheetPills(ScheduleScreenModel.RAIN_TITLE).onFirst().performClick()
        waitForCards { it == listOf(RAIN_1, RAIN_2) }
        assertEquals(listOf(RAIN_1, RAIN_2), cards())
        assertEquals(1, compose.onAllNodesWithTag(ScheduleMetric.ALTERNATIVE_TAG).fetchSemanticsNodes().size)
    }

    /**
     * The filters are session state: Back (Navigation pops the entry and drops its saved state) and opening the schedule
     * again starts from the farm (dry, Summer, Wednesday), though a tab switch keeps them.
     */
    @Test
    fun backThenOpeningAgainResetsTheFilters() {
        farm(FarmContext(season = Season.SUMMER, day = 3))
        val nav = showInShell("Abigail", WEDNESDAYS)
        pickFallTuesdayRain()

        compose.runOnUiThread { nav.popBackStack() }
        compose.waitUntil(WAIT_MS) { cards().isEmpty() }
        compose.runOnUiThread { ShellNavigator(nav).push(ShellRoutes.villagerSchedule(ShellTab.Explore, "Abigail")) }
        waitForCards { it == listOf(WEDNESDAYS) }
        assertEquals(listOf(WEDNESDAYS), cards())
        pill("Summer").assertIsSelected()
        pill("Wed").assertIsSelected()
        pill("Tue").assertIsNotSelected()
        assertTrue(compose.onAllNodesWithTag(StardewFilterSheetMetric.TEST_TAG).fetchSemanticsNodes().isEmpty())
    }

    // ASV-344: the choices are kept while the screen is on the stack, and the sheet redraws at once

    /** Fall, Tuesday, Rain on Explore's schedule; Today and back to Explore: the same filters and rows (A13). */
    @Test
    fun aTabSwitchKeepsTheFiltersAndRows() {
        farm(FarmContext(season = Season.SUMMER, day = 3))
        val nav = showInShell("Abigail", WEDNESDAYS)
        pickFallTuesdayRain()

        selectTab(ShellTab.Today)
        compose.waitUntil(WAIT_MS) { cards().isEmpty() }
        selectTab(ShellTab.Explore)
        assertEquals(ShellRoutes.villagerSchedule(ShellTab.Explore, "Abigail"), compose.runOnIdle { ShellNavigator(nav).currentRoute() })
        assertFallTuesdayRain()
    }

    /**
     * Today's Next day while the schedule waits on Explore: back on Explore it is the same screen, as iOS keeps its view
     * model and the farm date taken at push. Spring 11 (a Thursday) keeps its day-11 card and Thu.
     */
    @Test
    fun aDayChangeDuringATabSwitchKeepsTheSameScreen() {
        val farmId = farm(FarmContext(season = Season.SPRING, day = 11))
        val nav = showInShell("Abigail", DAY_ELEVEN)
        assertEquals(listOf(DAY_ELEVEN), cards())
        pill("Thu").assertIsSelected()

        selectTab(ShellTab.Today)
        compose.waitUntil(WAIT_MS) { cards().isEmpty() }
        runBlocking { store.advanceDay(farmId) }
        compose.waitForIdle()
        selectTab(ShellTab.Explore)
        assertEquals(ShellRoutes.villagerSchedule(ShellTab.Explore, "Abigail"), compose.runOnIdle { ShellNavigator(nav).currentRoute() })
        waitForCards { it.isNotEmpty() }
        assertEquals(listOf(DAY_ELEVEN), cards())
        pill("Thu").assertIsSelected()
        pill("Fri").assertIsNotSelected()
    }

    /** The saved state round-trips every field, facts and search included; nothing saved restores nothing. */
    @Test
    fun theChoicesSaverRoundTripsEveryField() {
        val filters = ScheduleFilters(
            season = Season.FALL, weekday = FarmWeekday.TUESDAY, rain = true, showAll = true,
            flags = setOf(ScheduleFlag.BUS_RESTORED, ScheduleFlag.GREEN_RAIN),
            farmSeason = Season.SPRING, farmDay = 11, farmWeekday = FarmWeekday.THURSDAY, farmYear = 3,
        )
        val choices = ScheduleChoices(filters, "saloon")
        val scope = SaverScope { true }
        val saved = with(ScheduleChoices.Saver) { scope.save(choices) }
        assertEquals(choices, saved?.let { ScheduleChoices.Saver.restore(it) })
        assertNull(with(ScheduleChoices.Saver) { scope.save(null) })
    }

    /** Fall, Tuesday, Rain; the activity is recreated (saved instance state restored): the same filters and rows. */
    @Test
    fun aRecreatedActivityKeepsTheFiltersAndRows() {
        farm(FarmContext(season = Season.SUMMER, day = 3))
        val deps = deps()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            if (composed) StardewTheme(darkTheme = false, language = "en") { ScheduleScreen("Abigail", deps) }
        }
        waitForHeading("Abigail — Schedule, Test Farm")
        waitForCards { WEDNESDAYS in it }
        pickFallTuesdayRain()

        restoration.emulateSavedInstanceStateRestore()
        assertFallTuesdayRain()
    }

    /**
     * With the sheet open, a choice shows in the sheet in the very next frame: the model bumps the menu's session-filter
     * signal itself. The old mirror copied the filters into the options from an effect, so the sheet lagged a frame.
     */
    @Test
    fun theOpenSheetShowsAFilterChangeAtOnce() {
        farm(FarmContext(season = Season.SUMMER, day = 3))
        show("Abigail", "Abigail — Schedule, Test Farm", WEDNESDAYS)
        openSheet()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        try {
            sheetPills(ScheduleScreenModel.RAIN_TITLE).onFirst().performClick()
            compose.mainClock.advanceTimeByFrame()
            sheetPills(ScheduleScreenModel.RAIN_TITLE).onFirst().assertIsSelected()
            sheetPills(ScheduleScreenModel.DRY_TITLE).onFirst().assertIsNotSelected()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    /** iOS `ScheduleMarriedTests.testTheSpouseStartsWithMarriedOn` on the screen: Spring 1 (a Monday), spouse Abigail. */
    @Test
    fun withAbigailAsSpouse_marriedToAbigailStartsOn() {
        val farmId = farm(FarmContext(season = Season.SPRING, day = 1))
        runBlocking { FriendshipProgress(store, farmId) { ProgressScope.HOST }.setSpouse("Abigail") }
        show("Abigail", "Abigail — Schedule, Test Farm", "abigail-married-mondays")
        assertEquals(listOf("abigail-married-mondays"), cards())
        // One sheet section off its default.
        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER) and hasStateDescription("1")).assertExists()
        openSheet()
        compose.onNode(hasText("Married to Abigail") and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG))).assertExists()
        // The sheet's facts, in order: Bus repaired, Green Rain, Married to Abigail; Yes is on for the last only.
        val yes = sheetPills(ScheduleScreenModel.YES_TITLE)
        assertEquals(3, yes.fetchSemanticsNodes().size)
        yes.get(0).assertIsNotSelected()
        yes.get(1).assertIsNotSelected()
        yes.get(2).assertIsSelected()
    }

    /** The stored hearts reach the resolver: on Spring 11, under 6 hearts with both Sebastian and Abigail picks that variant. */
    @Test
    fun storedHearts_pickTheHeartsVariant() {
        val farmId = farm(FarmContext(season = Season.SPRING, day = 11))
        runBlocking {
            val friendship = FriendshipProgress(store, farmId) { ProgressScope.HOST }
            friendship.setHearts(3, "Sebastian")
            friendship.setHearts(3, "Abigail")
        }
        show("Abigail", "Abigail — Schedule, Test Farm", UNDER_SIX_HEARTS)
        assertEquals(listOf(UNDER_SIX_HEARTS), cards())
    }

    /** ASV-671: hearts written while the schedule stays shown (a villager's page beside it) reach the resolver. */
    @Test
    fun heartsStoredWhileTheScheduleIsShown_pickTheHeartsVariant() {
        val farmId = farm(FarmContext(day = 11, season = Season.SPRING))
        val friendship = FriendshipProgress(store, farmId, ProgressScope.HOST) { ProgressScope.HOST }
        val deps = deps()
        setScreen { StardewTheme(darkTheme = false, language = "en") { ScheduleScreen("Abigail", deps) } }
        waitForHeading("Abigail — Schedule, Test Farm")
        waitForCards { it.isNotEmpty() }
        assertTrue(cards().toString(), UNDER_SIX_HEARTS !in cards())
        // A chosen season is kept across the re-read.
        val spring = cards()
        pill("Summer").performClick()
        waitForCards { it != spring }
        val summer = cards()
        runBlocking {
            friendship.setHearts(3, "Sebastian")
            friendship.setHearts(3, "Abigail")
        }
        repeat(30) {
            compose.waitForIdle()
            Thread.sleep(10)
        }
        pill("Summer").assertIsSelected()
        assertEquals(summer, cards())
        // Back on the farm's season, the new hearts pick their variant.
        pill("Spring").performClick()
        waitForCards { UNDER_SIX_HEARTS in it }
        assertEquals(listOf(UNDER_SIX_HEARTS), cards())
    }

    /** Nothing stored: a hearts bound is unmet (gate G3), so Spring 11 shows the plain day-11 variant. */
    @Test
    fun noStoredHearts_leaveTheHeartsVariantUnmet() {
        farm(FarmContext(season = Season.SPRING, day = 11))
        show("Abigail", "Abigail — Schedule, Test Farm", "abigail-day-11-25-of-every-season")
        assertEquals(listOf("abigail-day-11-25-of-every-season"), cards())
    }

    /** A seen heart event reaches the resolver as the JSON's string id: Alex's 14-heart event (155) on a Sunday. */
    @Test
    fun aSeenHeartEvent_picksItsVariant() {
        val farmId = farm(FarmContext(season = Season.SPRING, day = 7))
        runBlocking { HeartEventProgress(store, farmId, ProgressScope.HOST) { ProgressScope.HOST }.setSeen(155, true) }
        show("Alex", "Alex — Schedule, Test Farm", "alex-sundays-after-alex-s-14-heart-event")
        assertTrue(cards().toString(), "alex-sundays-after-alex-s-14-heart-event" in cards())
    }

    /** A search that matches no place shows the no-matches row; tapping it clears the search and brings the card back. */
    @Test
    fun aSearchWithNoMatches_showsTheEmptyState_whichClearsIt() {
        farm(FarmContext(season = Season.SUMMER, day = 3))
        show("Abigail", "Abigail — Schedule, Test Farm", WEDNESDAYS)
        compose.onNode(hasSetTextAction()).performTextInput("zzzz")
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasText(StardewComponentStrings.NO_MATCHES)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList<String>(), cards())
        compose.onNode(hasText(StardewComponentStrings.NO_MATCHES)).performClick()
        waitForCards { it == listOf(WEDNESDAYS) }
        assertEquals(listOf(WEDNESDAYS), cards())
    }

    /** A villager with no schedule says so. */
    @Test
    fun aVillagerWithNoSchedule_saysNoSchedule() {
        val deps = deps()
        setScreen { StardewTheme(darkTheme = false, language = "en") { ScheduleScreen("Nobody", deps) } }
        waitForHeading("Nobody — Schedule, Unnamed Farm")
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasContentDescription(ScheduleScreenModel.NO_SCHEDULE_TEXT)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(emptyList<String>(), cards())
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val CARD_PREFIX = "schedule.variant."
        const val WEDNESDAYS = "abigail-wednesdays-in-spring-summer-winter"
        const val FRIDAYS = "abigail-fridays"
        const val ANY_OTHER_DAY = "abigail-any-other-day"
        const val RAIN_1 = "abigail-rainy-days-option-1"
        const val RAIN_2 = "abigail-rainy-days-option-2"
        const val DAY_ELEVEN = "abigail-day-11-25-of-every-season"
        const val UNDER_SIX_HEARTS = "abigail-day-11-25-of-every-season-under-6-hearts-with-sebastian-abigail"

        val isCard = SemanticsMatcher("is a schedule card") { node ->
            node.config.getOrElse(SemanticsProperties.TestTag) { "" }.startsWith(CARD_PREFIX)
        }
    }
}
