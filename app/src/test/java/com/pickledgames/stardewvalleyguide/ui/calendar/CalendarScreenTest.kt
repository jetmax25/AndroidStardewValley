package com.pickledgames.stardewvalleyguide.ui.calendar

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
import org.robolectric.util.ReflectionHelpers
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.input.key.Key
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import androidx.core.graphics.Insets
import android.view.inspector.WindowInspector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.espresso.Espresso
import com.pickledgames.stardewvalleyguide.calendar.CalendarEngineTest.Fixtures
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.calendar.CalendarCell
import com.pickledgames.stardewvalleyguide.calendar.CalendarDaySheet
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntryKind
import com.pickledgames.stardewvalleyguide.calendar.CalendarModel
import com.pickledgames.stardewvalleyguide.calendar.CalendarModelState
import com.pickledgames.stardewvalleyguide.calendar.CalendarMonth
import com.pickledgames.stardewvalleyguide.calendar.CalendarTestBed
import com.pickledgames.stardewvalleyguide.calendar.CalendarTodo
import com.pickledgames.stardewvalleyguide.calendar.days
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadgeMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.Shadows.shadowOf

/**
 * ASV-506: the Calendar as drawn, iOS `CalendarScreenTests.swift:17-163` and `CalendarWiringTests.swift:37-67` at
 * `034ccf35`. The screen's own cases host [CalendarScreen] over ASV-504/505's fixture bed ([CalendarTestBed]: the farm on
 * Spring 4, year 1); the route cases run the shell ([StardewShell]) over the real tables and assert every push with
 * [ShellNavigator.currentRoute], on the Explore, Farm and Today tabs (sprint-6a LANES rule 5). ASV-507 adds the day
 * sheet as drawn ([CalendarDaySheetView]; iOS `CalendarScreenTests.swift:166-203`, `CalendarWiringTests.swift:71`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class CalendarScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val shellPreferences = context.getSharedPreferences("calendar-screen-test-shell", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** The app's list options file, which the route's dependencies read: cleared so every kind is shown. */
    private val appListPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    private var fontScale by mutableFloatStateOf(1f)
    private lateinit var nav: NavHostController

    @After
    fun clear() {
        shellPreferences.edit().clear().commit()
        appListPreferences.edit().clear().commit()
    }

    // Hosting the screen alone

    private fun show(model: CalendarModel) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { CalendarScreen(model, farmName = "A Farm", coop = null) }
        }
        waitFor("the calendar did not load") { model.state.value.isLoaded && exists(CalendarScreenMetric.ROOT_TAG) }
    }

    private fun waitFor(message: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) { condition() }
        } catch (e: Throwable) {
            fail("$message (${e::class.simpleName}: ${e.message?.take(300)})")
        }
    }

    private fun exists(tag: String): Boolean =
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun count(tag: String): Int = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun described(label: String): SemanticsNodeInteraction = compose.onNode(hasContentDescription(label))

    private fun isShown(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    private fun cell(day: Int): SemanticsNodeInteraction = compose.onNodeWithTag(CalendarScreenMetric.dayTag(day))

    private fun button(title: String): SemanticsNodeInteraction = compose.onNodeWithTag(CalendarScreenMetric.buttonTag(title))

    private fun sortAndFilter(): SemanticsNodeInteraction =
        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER) and hasClickAction())

    /** Every cell's drawn sprites, by day. */
    private fun sprites(): Map<Int, List<String>> = (1..28).associateWith { day ->
        cell(day).fetchSemanticsNode().config[CalendarCellSprites]
    }

    private fun CalendarModel.awaitState(message: String, condition: (CalendarModelState) -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) { condition(state.value) }
        } catch (_: Throwable) {
            val last = state.value
            fail("$message (farm ${last.farmId}, ${last.monthTitle}, to-dos on ${last.days(showing = CalendarEntryKind.TODO)})")
        }
        compose.waitForIdle()
    }

    // The composed screen

    /** iOS `CalendarScreenTests.swift:17` `testTheRenderedScreenComposesEveryPartAndItsControlsAct`. */
    @Test
    fun theRenderedScreenComposesEveryPartAndItsControlsAct() {
        val model = CalendarTestBed(room, "calendar-screen-parts").festivalModel()
        show(model)
        val state = model.state.value
        // The bar, and the controls row with "Sort & filter" alone (no list search).
        compose.onNode(hasContentDescription("Calendar, A Farm") and isHeading()).assertExists()
        assertEquals("the calendar has a list search", 0, compose.onAllNodes(androidx.compose.ui.test.hasSetTextAction()).fetchSemanticsNodes().size)
        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER) and hasAnyAncestor(hasTestTag(CalendarScreenMetric.CONTROLS_TAG)))
            .assertExists()
        assertTrue("Sort & filter under 44 dp", sortAndFilter().fetchSemanticsNode().size.height >= px(44))
        // The Festivals row with the next festival.
        val subtitle = state.festivalsSubtitle
        assertNotNull(subtitle)
        assertTrue(subtitle!!.startsWith("Next: "))
        compose.onNodeWithTag(CalendarScreenMetric.FESTIVALS_TAG).assertExists()
        described("Festivals, $subtitle").assertExists()
        // Upcoming: its plank and a row per day with something on.
        described(CalendarModel.UPCOMING_TITLE).assertExists()
        assertTrue("no upcoming day in the fixtures", state.upcoming.isNotEmpty())
        for (day in state.upcoming) described("${day.title}, ${day.subtitle}").assertExists()
        // The season plank and its paging button (no "Previous season" at Spring of year 1).
        described("Spring · Year 1").assertExists()
        assertFalse(exists(CalendarScreenMetric.buttonTag(CalendarModel.PREVIOUS_TITLE)))
        assertFalse(exists(CalendarScreenMetric.buttonTag(CalendarModel.TODAY_TITLE)))
        // The 28 cells, each by its label.
        assertEquals(28, state.cells.size)
        for (c in state.cells) cell(c.day).assertExists().assert(hasContentDescription(c.label))
        assertEquals(28, state.cells.map { it.label }.toSet().size)
        // The weekday heads are no stops: every cell names its weekday (iOS `.accessibilityHidden(true)`).
        for (head in listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")) {
            assertEquals("$head is a TalkBack stop", 0, compose.onAllNodes(hasText(head)).fetchSemanticsNodes().size)
            assertEquals("$head is a TalkBack stop", 0, compose.onAllNodes(hasContentDescription(head)).fetchSemanticsNodes().size)
        }

        // Each control acts. A cell opens its day.
        cell(4).performScrollTo().performClick()
        waitFor("a cell did not open its day") { model.daySheet.value?.title == "Spring 4 · Thursday" }
        compose.runOnIdle { model.closeSheet() }
        waitFor("the sheet did not close") { model.daySheet.value == null }
        // An upcoming row opens its day.
        val first = state.upcoming.first()
        compose.onNodeWithTag(CalendarScreenMetric.upcomingTag(first)).performScrollTo().performClick()
        waitFor("an upcoming row did not open its day") { model.daySheet.value?.title == first.title }
        compose.runOnIdle { model.closeSheet() }
        // "Next season" pages; "Back to today" returns.
        button(CalendarModel.NEXT_TITLE).performScrollTo().performClick()
        model.awaitState("Next season did not page") { it.monthTitle == "Summer · Year 1" }
        described("Summer · Year 1").assertExists()
        // "Previous season" pages back onto the farm's season.
        button(CalendarModel.PREVIOUS_TITLE).performScrollTo().performClick()
        model.awaitState("Previous season did not page back") { it.monthTitle == "Spring · Year 1" && !it.isPagedAway }
        described("Spring · Year 1").assertExists()
        assertFalse(exists(CalendarScreenMetric.buttonTag(CalendarModel.PREVIOUS_TITLE)))
        button(CalendarModel.NEXT_TITLE).performScrollTo().performClick()
        model.awaitState("Next season did not page again") { it.monthTitle == "Summer · Year 1" }
        button(CalendarModel.TODAY_TITLE).performScrollTo().performClick()
        model.awaitState("Back to today did not return") { it.monthTitle == "Spring · Year 1" }
        described("Spring · Year 1").assertExists()
        assertFalse("Back to today on today's season", exists(CalendarScreenMetric.buttonTag(CalendarModel.TODAY_TITLE)))
        // "Sort & filter" opens the filter sheet with a section per kind.
        sortAndFilter().performScrollTo().performClick()
        waitFor("Sort & filter opened nothing") { exists(StardewFilterSheetMetric.TEST_TAG) }
        for (kind in CalendarEntryKind.entries) {
            compose.onNode(hasText(com.pickledgames.stardewvalleyguide.calendar.CalendarText.kindTitle(kind)) and
                hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG))).assertExists()
        }
    }

    /** iOS `CalendarScreenTests.swift:81` `testSortAndFilterCountsTheHiddenKinds`. */
    @Test
    fun sortAndFilterCountsTheHiddenKinds() {
        val model = CalendarTestBed(room, "calendar-screen-count").model()
        show(model)
        assertEquals(StardewComponentStrings.sortAndFilter(0), "Sort & filter")
        sortAndFilter().assert(hasStateDescription(null))
        compose.runOnIdle { model.setShown(false, CalendarEntryKind.BIRTHDAY) }
        waitFor("the button did not count the hidden kind") {
            compose.onAllNodes(hasText("Sort & filter · 1"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        sortAndFilter().assert(hasStateDescription("1"))
    }

    /** iOS `CalendarUpcomingSection`: with nothing in the next 7 days, its one card says so and no row is drawn. */
    @Test
    fun upcomingWithNothingOnSaysSo() {
        val model = CalendarTestBed(room, "calendar-screen-empty").model()
        show(model)
        compose.runOnIdle { for (kind in CalendarEntryKind.entries) model.setShown(false, kind) }
        model.awaitState("hiding every kind left an upcoming day") { it.upcoming.isEmpty() }
        waitFor("no empty Upcoming card") { exists(CalendarScreenMetric.UPCOMING_EMPTY_TAG) }
        compose.onNode(hasText(CalendarModel.UPCOMING_EMPTY)).assertExists()
        assertEquals(0, compose.onAllNodes(hasTestTagStartingWith("calendar.upcoming.") and hasClickAction()).fetchSemanticsNodes().size)
    }

    // The day sheet (ASV-507, iOS `CalendarScreenTests.swift:166-203`)

    private fun inSheet() = hasAnyAncestor(hasTestTag(CalendarDaySheetMetric.SHEET_TAG))

    private fun sheetDrawn(): Boolean = exists(CalendarDaySheetMetric.SHEET_TAG)

    /** The drawn sheet's row at [index] (rows are tagged by place, never by their words). */
    private fun sheetRow(index: Int): SemanticsNodeInteraction = compose.onNodeWithTag(CalendarDaySheetMetric.rowTag(index))

    /** Taps [day]'s cell and waits for its sheet to be drawn; the open sheet. */
    private fun openDay(model: CalendarModel, day: Int): CalendarDaySheet {
        cell(day).performScrollTo().performClick()
        waitFor("day $day's sheet was not drawn") { model.daySheet.value?.day?.day == day && sheetDrawn() }
        compose.waitForIdle()
        return model.daySheet.value!!
    }

    /** Taps the drawn sheet's first row whose target is a [T]; the row tapped. */
    private inline fun <reified T : CalendarDaySheet.Target> tapRow(sheet: CalendarDaySheet): CalendarDaySheet.Row {
        val index = sheet.rows.indexOfFirst { it.target is T }
        assertTrue("${sheet.title} has no ${T::class.simpleName} row: ${sheet.rows}", index >= 0)
        val row = sheet.rows[index]
        sheetRow(index).assert(hasContentDescription(listOfNotNull(row.title, row.subtitle).joinToString(", ")))
        sheetRow(index).performClick()
        compose.waitForIdle()
        return sheet.rows[index]
    }

    private fun assertSheetClosed(model: CalendarModel, after: String) {
        waitFor("$after left the sheet open") { model.daySheet.value == null && !sheetDrawn() }
    }

    /** iOS `CalendarScreenTests.swift:166` `testTheDaySheetDrawsItsRowsAndOneCardOfFactsAndEachActs`. */
    @Test
    fun theDaySheetDrawsItsRowsAndOneCardOfFactsAndEachActs() {
        val bed = CalendarTestBed(room, "calendar-screen-sheet")
        val model = bed.model()
        show(model)
        assertFalse("a sheet is drawn before a day is opened", sheetDrawn())
        val sheet = openDay(model, 7)
        // The date's plank.
        assertEquals("Spring 7 · Sunday", sheet.title)
        compose.onNode(hasContentDescription(sheet.title) and inSheet()).assertExists()
        // The recipe's row: one stop named by its title, a button.
        val recipeTitle = "Queen of Sauce: ${CalendarTestBed.RECIPE_NAME}"
        val recipe = compose.onNode(hasContentDescription(recipeTitle) and hasClickAction() and inSheet())
        recipe.assertExists()
        assertEquals(listOf(recipeTitle), recipe.fetchSemanticsNode().config[SemanticsProperties.ContentDescription])
        assertEquals(Role.Button, recipe.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        recipe.onChildren().assertCountEquals(0)
        // The facts: one stop holding the cart and its note.
        val cards = compose.onAllNodes(hasContentDescription("Traveling Cart", substring = true) and inSheet())
            .fetchSemanticsNodes()
        assertEquals("the facts are not one stop: ${cards.map { it.config[SemanticsProperties.ContentDescription] }}", 1, cards.size)
        assertTrue(cards.single().config[SemanticsProperties.ContentDescription].single().contains(CalendarTestBed.CART_NOTE))
        compose.onNodeWithTag(CalendarDaySheetMetric.FACTS_TAG)
            .assert(hasContentDescription(CalendarTestBed.CART_NOTE, substring = true))
            .onChildren().assertCountEquals(0)
        // The recipe's row opens the recipe, and the sheet closes.
        recipe.performClick()
        waitFor("the recipe row opened ${bed.itemsOpened}") { bed.itemsOpened.toList() == listOf(Fixtures.RECIPE_YEAR_1) }
        assertSheetClosed(model, "the recipe row")
        assertEquals("the recipe row reached another opener", emptyList<String>(), bed.villagersShown.toList())
        // "Done" closes.
        openDay(model, 7)
        button(CalendarDaySheetMetric.DONE_TITLE).assert(inSheet()).performClick()
        assertSheetClosed(model, "Done")
        assertEquals("Done opened something", listOf(Fixtures.RECIPE_YEAR_1), bed.itemsOpened.toList())
    }

    /** iOS `CalendarScreenTests.swift:192` `testAClosureDaysSheetShowsTheNoteInItsCard`. */
    @Test
    fun aClosureDaysSheetShowsTheNoteInItsCard() {
        val model = CalendarTestBed(room, "calendar-screen-closure").model()
        show(model)
        openDay(model, 2)
        assertEquals(0, model.daySheet.value!!.rows.size)
        compose.onNodeWithTag(CalendarDaySheetMetric.FACTS_TAG)
            .assert(hasContentDescription(CalendarTestBed.TUESDAY_SHOP_NOTE, substring = true))
        assertEquals(1, compose.onAllNodes(hasContentDescription(CalendarTestBed.TUESDAY_SHOP_NOTE, substring = true)).fetchSemanticsNodes().size)
    }

    private fun sheetTop(): Float =
        compose.onNodeWithTag(CalendarDaySheetMetric.BACKDROP_TAG).fetchSemanticsNode().boundsInWindow.top

    private fun windowHeight(): Float = context.resources.displayMetrics.heightPixels.toFloat()

    private fun isAtHalf(): Boolean = abs(sheetTop() - windowHeight() / 2) < windowHeight() * EDGE_SLACK

    private fun isAtTop(): Boolean = sheetTop() < windowHeight() * EDGE_SLACK

    private fun handle(): SemanticsNodeInteraction = compose.onNodeWithTag(CalendarDaySheetMetric.HANDLE_TAG)

    private fun handleHas(action: androidx.compose.ui.semantics.SemanticsPropertyKey<*>): Boolean =
        compose.onAllNodes(hasTestTag(CalendarDaySheetMetric.HANDLE_TAG)).fetchSemanticsNodes()
            .singleOrNull()?.config?.contains(action) == true

    /**
     * iOS's `.medium` and `.large` detents: a short day's sheet still opens at half the window (its backdrop fills the
     * sheet), and a swipe up takes it to the top.
     */
    @Test
    fun aShortDaysSheetOpensAtHalfTheWindowAndASwipeUpTakesItToTheTop() {
        val model = CalendarTestBed(room, "calendar-screen-detents").model()
        show(model)
        openDay(model, 2)
        waitFor("the sheet did not open at half the window (top ${sheetTop()} of ${windowHeight()})") { isAtHalf() }
        compose.onNodeWithTag(CalendarDaySheetMetric.BACKDROP_TAG).performTouchInput { swipeUp() }
        waitFor("a swipe up did not take the sheet to the top (top ${sheetTop()})") { isAtTop() }
        assertNotNull("the swipe closed the sheet", model.daySheet.value)
    }

    /**
     * The drag handle is one TalkBack stop with Material's handle actions: Expand at half height, Collapse at full
     * height, and Dismiss, which closes the sheet in the model.
     */
    @Test
    fun theHandleIsOneStopThatExpandsCollapsesAndDismisses() {
        val bed = CalendarTestBed(room, "calendar-screen-handle")
        val model = bed.model()
        show(model)
        openDay(model, 7)
        waitFor("the handle offers no Expand at half height") { isAtHalf() && handleHas(SemanticsActions.Expand) }
        assertTrue("the handle offers no Dismiss", handleHas(SemanticsActions.Dismiss))
        // Each action carries Material's own label (S7a close-out; `m3c_bottom_sheet_*`).
        assertEquals("Dismiss bottom sheet", handleLabel(SemanticsActions.Dismiss))
        assertEquals("Expand bottom sheet", handleLabel(SemanticsActions.Expand))
        handle().onChildren().assertCountEquals(0)
        handle().performSemanticsAction(SemanticsActions.Expand)
        waitFor("Expand did not take the sheet to the top") { isAtTop() && handleHas(SemanticsActions.Collapse) }
        assertEquals("Collapse bottom sheet", handleLabel(SemanticsActions.Collapse))
        handle().performSemanticsAction(SemanticsActions.Collapse)
        waitFor("Collapse did not bring the sheet back to half") { isAtHalf() && handleHas(SemanticsActions.Expand) }
        handle().performSemanticsAction(SemanticsActions.Dismiss)
        assertSheetClosed(model, "the handle's Dismiss")
        assertEquals("Dismiss opened something", emptyList<String>(), bed.itemsOpened.toList())
    }

    private fun handleLabel(action: SemanticsPropertyKey<AccessibilityAction<() -> Boolean>>): String? =
        handle().fetchSemanticsNode().config[action].label

    /**
     * S7a close-out: a tap on the handle cycles half to full and full to half, as iOS's grabber cycles its detents; it
     * never closes the sheet (Material 1.4.0's own handle dismisses on a tap at full height).
     */
    @Test
    fun aTapOnTheHandleCyclesHalfAndFullAndNeverCloses() {
        val model = CalendarTestBed(room, "calendar-screen-handle-tap").model()
        show(model)
        openDay(model, 7)
        waitFor("the sheet did not open at half the window") { isAtHalf() }
        handle().performClick()
        waitFor("a tap at half did not take the sheet to the top (top ${sheetTop()})") { isAtTop() }
        handle().performClick()
        waitFor("a tap at the top did not bring the sheet back to half (top ${sheetTop()})") { isAtHalf() }
        assertNotNull("a handle tap closed the sheet", model.daySheet.value)
    }

    /** A swipe down and Back on the sheet's own window close the sheet in the model, as "Done" does. */
    @Test
    fun aSwipeDownOrBackClosesTheSheetInTheModel() {
        val bed = CalendarTestBed(room, "calendar-screen-dismiss")
        val model = bed.model()
        show(model)
        openDay(model, 7)
        compose.onNodeWithTag(CalendarDaySheetMetric.SHEET_TAG).performTouchInput { swipeDown() }
        assertSheetClosed(model, "a swipe down")
        openDay(model, 7)
        Espresso.pressBack()
        assertSheetClosed(model, "Back")
        assertEquals("a dismissal opened something", emptyList<String>(), bed.itemsOpened.toList())
    }

    /** BACKLOG 15.34: the sheet's "Done", scrolled to, stands above a navigation bar. */
    @Test
    @Config(qualifiers = "w411dp-h400dp")
    fun theDaySheetsDoneClearsTheNavigationBar() {
        val model = CalendarTestBed(room, "calendar-screen-nav-bar").model()
        show(model)
        openDay(model, 7)
        handle().performSemanticsAction(SemanticsActions.Expand)
        waitFor("the sheet did not reach the top (top ${sheetTop()})") { isAtTop() }
        val bar = 120
        var height = 0
        compose.runOnUiThread {
            val window = WindowInspector.getGlobalWindowViews().last()
            height = window.height
            ViewCompat.dispatchApplyWindowInsets(
                window,
                WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bar))
                    .build(),
            )
        }
        compose.waitForIdle()
        val done = button(CalendarDaySheetMetric.DONE_TITLE).performScrollTo().fetchSemanticsNode()
        val bottom = done.positionInWindow.y + done.size.height
        assertTrue("\"Done\" ends at $bottom, under the bar at ${height - bar}", bottom <= height - bar)
        assertEquals("\"Done\" is cut off", done.size.height.toFloat(), done.boundsInRoot.height, 0.5f)
    }

    // A cell

    /**
     * BACKLOG 15.16: a pressed cell dims, its fill and today's outline with it, and is itself again when the finger
     * lifts, the press is cancelled or the finger scrolls away (which opens nothing).
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aPressedCellDimsUntilItIsReleasedCancelledOrScrolledAway() {
        val today = CalendarCell(4, FarmWeekday.THURSDAY, emptyList(), isToday = true, label = "Spring 4, Thursday")
        var opened = 0
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                // On white, a pixel at alpha a reads back as its rest value × a + white × (1 − a).
                Column(Modifier.background(Color.White).height(200.dp).verticalScroll(rememberScrollState())) {
                    CalendarDayCell(today, onOpen = { opened++ }, Modifier.width(60.dp))
                    Spacer(Modifier.height(600.dp))
                }
            }
        }
        fun pixels(): IntArray {
            compose.mainClock.advanceTimeBy(PRESS_DELAY)
            compose.waitForIdle()
            val image = cell(4).captureToImage()
            return IntArray(image.width * image.height).also { image.readPixels(it) }
        }
        fun assertDimmed(rest: IntArray, pressed: IntArray) {
            for (i in rest.indices) {
                for (shift in listOf(16, 8, 0)) {
                    val alpha = CalendarScreenMetric.PRESSED_ALPHA
                    val expected = ((rest[i] shr shift) and 0xFF) * alpha + 255 * (1 - alpha)
                    assertEquals("pixel $i while pressed", expected, ((pressed[i] shr shift) and 0xFF).toFloat(), 3f)
                }
            }
        }
        // A keyboard's Enter still opens it (first, out of touch mode: in it a clickable takes no focus).
        compose.runOnUiThread {
            ReflectionHelpers.callInstanceMethod<Any>(
                compose.activity.window.decorView.parent,
                "ensureTouchMode",
                ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, false),
            )
        }
        cell(4).performSemanticsAction(SemanticsActions.RequestFocus)
        cell(4).performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        assertEquals("Enter did not open the day", 1, opened)
        compose.runOnUiThread { opened = 0 }

        val rest = pixels()
        // The middle of the left edge is today's outline, the bottom middle the cell's fill: neither is the white behind.
        val image = cell(4).fetchSemanticsNode().size
        for (i in listOf(image.height / 2 * image.width + 1, (image.height - 8) * image.width + image.width / 2)) {
            assertTrue("pixel $i is not the cell's own at rest", (rest[i] and 0xFFFFFF) != 0xFFFFFF)
        }

        cell(4).performTouchInput { down(center) }
        assertDimmed(rest, pixels())
        cell(4).performTouchInput { up() }
        assertTrue("released, the cell stayed dim", pixels().contentEquals(rest))
        assertEquals(1, opened)

        cell(4).performTouchInput { down(center) }
        assertDimmed(rest, pixels())
        cell(4).performTouchInput { cancel() }
        assertTrue("cancelled, the cell stayed dim", pixels().contentEquals(rest))

        cell(4).performTouchInput { down(center) }
        assertDimmed(rest, pixels())
        cell(4).performTouchInput { moveBy(Offset(0f, -viewConfiguration.touchSlop - 1f)) }
        compose.waitForIdle()
        cell(4).performTouchInput { moveBy(Offset(0f, -10f)) }
        val scrolled = pixels()
        val node = cell(4).fetchSemanticsNode()
        assertTrue("the page did not scroll: ${node.positionInRoot}", node.positionInRoot.y < 0f)
        // Only part of the cell is on the screen now: its fill, at the bottom, is at full strength.
        val shown = cell(4).captureToImage()
        assertEquals("scrolled away, the cell stayed dim", rest[rest.size - 8 * image.width + image.width / 2],
            scrolled[(shown.height - 8) * shown.width + shown.width / 2])
        cell(4).performTouchInput { up() }
        compose.waitForIdle()
        assertEquals("a scroll opened the day", 1, opened)
    }

    /** iOS `CalendarScreenTests.swift:92` `testACellIsOneStopNamedForItsEntriesAtLeast44PointsThatOpensItsDay`. */
    @Test
    fun aCellIsOneStopNamedForItsEntriesAtLeast44DpThatOpensItsDay() {
        val model = CalendarTestBed(room, "calendar-screen-cell").model()
        show(model)
        val friday = cell(5)
        friday.assert(hasContentDescription("Spring 5, Friday: Traveling Cart; Krobus's special"))
        val node = friday.fetchSemanticsNode()
        assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
        assertNull("a day that is not today reads as selected", node.config.getOrNull(SemanticsProperties.Selected))
        assertTrue("the cell is under 44 dp tall", node.size.height >= px(44))
        assertTrue("the cell is under 44 dp wide", node.size.width >= px(44))
        // One stop: nothing inside it is a node of its own.
        friday.onChildren().assertCountEquals(0)
        assertEquals(1, compose.onAllNodes(hasContentDescription("Spring 5, ", substring = true)).fetchSemanticsNodes().size)
        assertNull("the cell opened a day before its tap", model.daySheet.value)
        friday.performScrollTo().performClick()
        waitFor("the tap did not open the cell's day") { model.daySheet.value?.title == "Spring 5 · Friday" }
        compose.runOnIdle { model.closeSheet() }
        waitFor("the sheet did not close") { model.daySheet.value == null }
        // TalkBack's activation (the cell's one stop) opens it too.
        cell(6).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("TalkBack's activation did not open the cell's day") { model.daySheet.value?.title == "Spring 6 · Saturday" }
        // The farm's day reads as selected.
        assertEquals(true, cell(4).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
    }

    /** iOS `CalendarScreenTests.swift:117` `testACellDrawsItsKindsSpritesAndNotAHiddenOnes`. */
    @Test
    fun aCellDrawsItsKindsSpritesAndNotAHiddenOnes() {
        val model = CalendarTestBed(room, "calendar-screen-sprites").model()
        show(model)
        val drawn = sprites().values.flatten().toSet()
        for (name in listOf("Traveling_Cart", "CakeIcon", "Krobus", "Fried_Egg")) {
            assertTrue("no $name drawn: $drawn", name in drawn)
        }
        // At most three sprites a cell, then "+n"; each cell's sprites are its first kinds' own.
        val state = model.state.value
        for (c in state.cells) {
            assertEquals("day ${c.day}", c.kinds.take(3).map(CalendarKindIcon::assetName), sprites().getValue(c.day))
        }
        compose.runOnIdle { model.setShown(false, CalendarEntryKind.TRAVELING_CART) }
        waitFor("a hidden kind's sprite is still drawn") { "Traveling_Cart" !in sprites().values.flatten() }
        assertTrue("CakeIcon" in sprites().values.flatten())
    }

    /** A day with more kinds than a cell draws shows its first three, then "+n" (iOS `CalendarDayCell`, `:263-270`). */
    @Test
    fun aCellPastThreeKindsDrawsThreeSpritesThenPlusTheRest() {
        val kinds = listOf(
            CalendarEntryKind.BIRTHDAY, CalendarEntryKind.FESTIVAL, CalendarEntryKind.QUEEN_OF_SAUCE,
            CalendarEntryKind.TRAVELING_CART, CalendarEntryKind.TODO,
        )
        val crowded = CalendarCell(7, FarmWeekday.SUNDAY, kinds, isToday = false, label = "Spring 7, Sunday: five things")
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { CalendarDayCell(crowded, onOpen = {}) }
        }
        assertEquals(listOf("CakeIcon", "Gift_Icon", "Fried_Egg"), cell(7).fetchSemanticsNode().config[CalendarCellSprites])
        assertTrue("no +2", compose.onAllNodes(hasText("+2"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    /** iOS `CalendarScreenTests.swift:133` `testADayWithATodoDrawsTheTodoSpriteAndNotOnceHidden`. */
    @Test
    fun aDayWithATodoDrawsTheTodoSpriteAndNotOnceHidden() {
        val bed = CalendarTestBed(room, "calendar-screen-todo")
        bed.todos = mapOf(CalendarTestBed.todoKey(Season.SPRING, 9) to listOf(CalendarTodo("t1", "Buy seeds")))
        val model = bed.model()
        show(model)
        waitFor("no to-do sprite drawn") { "Dwarf_Scroll_II" in sprites().getValue(9) }
        cell(9).assert(hasContentDescription("To-do: Buy seeds", substring = true))
        compose.runOnIdle { model.setShown(false, CalendarEntryKind.TODO) }
        waitFor("a hidden to-do's sprite is still drawn") { "Dwarf_Scroll_II" !in sprites().values.flatten() }
    }

    /** iOS `CalendarScreenTests.swift:146` `testEveryKindHasItsGuidelinesSprite`: each name has its exported art. */
    @Test
    fun everyKindHasItsGuidelinesSprite() {
        val names = CalendarEntryKind.entries.map(CalendarKindIcon::assetName)
        assertEquals(
            listOf("CakeIcon", "Gift_Icon", "sign", "Fried_Egg", "Lost Book", "Traveling_Cart", "Krobus", "Midnight_Squid", "Dwarf_Scroll_II"),
            names,
        )
        for (name in names) assertNotNull("$name has no exported sprite", SpriteResolver.find(context, name))
    }

    /** iOS `CalendarScreenTests.swift:153` `testAtTheLargestTextSizeTheSeasonButtonsFitTheScreen`. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE) // text is measured by its real font only in native graphics
    fun atTheLargestTextSizeTheSeasonButtonsFitTheScreen() {
        val model = CalendarTestBed(room, "calendar-screen-large").model()
        model.awaitState("the model did not load") { it.isLoaded }
        compose.runOnIdle { model.showNextSeason() }
        model.awaitState("Next season did not page") { it.isLoaded && it.isPagedAway && it.canGoBack }
        val state = model.state.value
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                StardewTheme(darkTheme = false, language = "en") { CalendarMonthHeader(state, {}, {}, {}) }
            }
        }
        val titles = listOf(CalendarModel.PREVIOUS_TITLE, CalendarModel.NEXT_TITLE, CalendarModel.TODAY_TITLE)
        fun header() = compose.onNodeWithTag(CalendarScreenMetric.HEADER_TAG).fetchSemanticsNode().boundsInRoot
        compose.waitForIdle()
        val large = header()
        compose.runOnIdle { fontScale = 2f }
        compose.waitForIdle()
        val largest = header()
        assertTrue("the font scale did not reach the header: $large -> $largest", largest.height > large.height)
        val width = compose.onRoot().fetchSemanticsNode().size.width
        val buttons = titles.map { button(it).fetchSemanticsNode().boundsInRoot }
        for ((title, bounds) in titles.zip(buttons)) {
            assertTrue("$title runs off the screen at 2x: $bounds in $width", bounds.left >= 0f && bounds.right <= width)
            assertTrue("$title under 44 dp at 2x", bounds.height >= px(44))
        }
        assertTrue("the buttons did not wrap at 2x", buttons.map { it.top }.toSet().size > 1)
    }

    // The route (iOS `CalendarWiringTests.swift`)

    private val store by lazy {
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), shellPreferences, room.io)
    }

    private fun showShell(environment: ShellEnvironment = ShellEnvironment(guideData, store, composer)) {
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

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    /** The route-built model of the Calendar on [shellTab] (its holder in the screen's entry), once loaded. */
    private fun routeModel(shellTab: ShellTab): CalendarModel {
        waitFor("the calendar on $shellTab did not load") { exists(CalendarScreenMetric.ROOT_TAG) }
        val model = compose.runOnIdle {
            val entry = checkNotNull(navigator().backStackEntry(CalendarRoutes.calendar(shellTab)))
            ViewModelProvider(entry)[CalendarModelHolder.KEY, CalendarModelHolder::class.java].model.value
        }
        return checkNotNull(model) { "no model on $shellTab" }
    }

    /** Opens [day]'s sheet on [model] and performs its first row whose target is a [T], as a tap on it does. */
    private inline fun <reified T : CalendarDaySheet.Target> performRow(model: CalendarModel, day: Int): T {
        compose.runOnIdle { model.select(day) }
        waitFor("Spring $day's sheet has no ${T::class.simpleName} row") {
            model.daySheet.value?.rows?.any { it.target is T } == true
        }
        val row = model.daySheet.value!!.rows.first { it.target is T }
        compose.runOnIdle { model.perform(row) }
        compose.waitForIdle()
        return row.target as T
    }

    /** iOS `CalendarWiringTests.swift:55` `testTheCalendarHubRowOpensTheCalendar`, by route and bar. */
    @Test
    fun theCalendarHubRowOpensTheCalendar() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.onNode(
            hasContentDescription("Calendar") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Explore))),
        ).performScrollTo().performClick()
        assertEquals("tab/Explore/calendar", route())
        routeModel(ShellTab.Explore)
        waitFor("no Calendar bar") {
            compose.onAllNodes(hasContentDescription("Calendar") and isHeading()).fetchSemanticsNodes().size == 1
        }
        described(CalendarModel.UPCOMING_TITLE).assertExists()
    }

    /** iOS `CalendarWiringTests.swift:37` `testTheDefaultDependenciesCarryTheBundledTables`: the route's model. */
    @Test
    fun theDefaultDependenciesCarryTheBundledTables() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        val model = routeModel(ShellTab.Explore)
        model.awaitState("the route's model did not load") { it.isLoaded }
        val state = model.state.value
        assertEquals("Spring · Year 1", state.monthTitle)
        assertEquals(listOf(5, 7, 12, 14, 19, 21, 26, 28), state.days(showing = CalendarEntryKind.TRAVELING_CART))
        assertNotNull("the Festivals row has no subtitle", state.festivalsSubtitle)
        assertTrue("the notes did not come from the tables", model.shopClosures.isNotEmpty() && model.recurringEvents.isNotEmpty())
        // iOS `deps.showFestival` is set: a day's festival opens its page.
        assertNotNull("a day's festival opens nothing", model.showFestival)
    }

    /**
     * The route wires the to-dos once for every farm (`CalendarTodoSource.forFarms`, ASV-505): the current farm's to-do
     * marks its day, and after a farm switch the same model marks only the new farm's.
     */
    @Test
    fun theRouteMarksTheCurrentFarmsTodosAndFollowsAFarmSwitch() {
        fun timed(block: suspend () -> Unit) = runBlocking { withTimeout(TIMEOUT) { block() } }
        var first = 0L
        var second = 0L
        timed {
            first = store.createFarm("First", FarmType.Standard)
            second = store.createFarm("Second", FarmType.Standard)
            store.selectFarm(first)
        }
        fun todos(farmId: Long) = TodoStore(store, farmId, today = { 1 })
        timed {
            todos(first).add("Buy seeds", dueDay = FarmDate(day = 9, season = Season.SPRING).absoluteDay)
            todos(second).add("Fix fence", dueDay = FarmDate(day = 12, season = Season.SPRING).absoluteDay)
        }
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        val model = routeModel(ShellTab.Explore)
        model.awaitState("the first farm's to-do is not marked") { it.days(showing = CalendarEntryKind.TODO) == listOf(9) }
        cell(9).assert(hasContentDescription("To-do: Buy seeds", substring = true))
        timed { store.selectFarm(second) }
        // The selection reaches the store's listener through the main looper, so the looper is pumped while waiting.
        pump({ "the switch did not move the marks to the second farm (farm ${model.state.value.farmId})" }) {
            model.state.value.let { it.farmId == second && it.days(showing = CalendarEntryKind.TODO) == listOf(12) }
        }
    }

    /**
     * A22: the holder keeps the paged season and the open day across a tab switch and across Back from a page pushed
     * over the Calendar (iOS keeps the view model with its controller).
     */
    @Test
    fun aTabSwitchAndBackKeepThePageAndTheOpenDay() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        val model = routeModel(ShellTab.Explore)
        button(CalendarModel.NEXT_TITLE).performScrollTo().performClick()
        model.awaitState("Next season did not page") { it.monthTitle == "Summer · Year 1" }
        compose.runOnIdle { model.select(9) }
        waitFor("Summer 9 did not open") { model.daySheet.value?.title == SUMMER_9 }
        fun assertKept(after: String) {
            val shown = routeModel(ShellTab.Explore)
            assertTrue("$after built another model", shown === model)
            waitFor("$after lost the page") { isShown("Summer · Year 1") }
            assertEquals("$after lost the open day", SUMMER_9, model.daySheet.value?.title)
        }
        tab(ShellTab.Farm).performClick()
        assertEquals(ShellTab.Farm.rootRoute, route())
        tab(ShellTab.Explore).performClick()
        assertEquals("tab/Explore/calendar", route())
        assertKept("a tab switch")
        push(CalendarRoutes.festivals(ShellTab.Explore))
        assertEquals("tab/Explore/festivals", route())
        back()
        assertEquals("tab/Explore/calendar", route())
        assertKept("Back from the festivals")
    }

    /** In the shell, Back on the open sheet closes the sheet and leaves the Calendar where it is. */
    @Test
    fun backOnTheSheetClosesItAndStaysOnTheCalendar() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        val model = routeModel(ShellTab.Explore)
        openDay(model, 9)
        Espresso.pressBack()
        assertSheetClosed(model, "Back")
        assertEquals("tab/Explore/calendar", route())
    }

    /** The open day's sheet is drawn again, as it was, when the Calendar is shown again after a tab switch and Back. */
    @Test
    fun aTabSwitchAndBackDrawTheOpenDaysSheetAgain() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        val model = routeModel(ShellTab.Explore)
        val sheet = openDay(model, 9)
        fun assertDrawn(after: String) {
            waitFor("$after did not draw the open day's sheet again") { sheetDrawn() }
            compose.onNode(hasContentDescription(sheet.title) and inSheet()).assertExists()
            assertEquals("$after changed the open day", sheet, model.daySheet.value)
        }
        tab(ShellTab.Farm).performClick()
        assertEquals(ShellTab.Farm.rootRoute, route())
        waitFor("the sheet is drawn over another tab") { !sheetDrawn() }
        tab(ShellTab.Explore).performClick()
        assertEquals("tab/Explore/calendar", route())
        assertDrawn("a tab switch")
        push(CalendarRoutes.festivals(ShellTab.Explore))
        assertEquals("tab/Explore/festivals", route())
        waitFor("the sheet is drawn over the festivals") { !sheetDrawn() }
        back()
        assertEquals("tab/Explore/calendar", route())
        assertDrawn("Back from the festivals")
    }

    /**
     * iOS `CalendarWiringTests.swift:71` `testABirthdayOpensTheVillagerAndARecipeOpensItsItem`, over the real tables and
     * by taps on the drawn sheet: a birthday row pushes the villager's page and a recipe row the item's, on the
     * Calendar's tab, each closing the sheet.
     */
    @Test
    fun aBirthdayOpensTheVillagerAndARecipeOpensItsItem() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        val model = routeModel(ShellTab.Explore)
        model.awaitState("the route's model did not load") { it.isLoaded }
        val birthdayDay = model.state.value.cells.first { CalendarEntryKind.BIRTHDAY in it.kinds }.day
        val birthday = tapRow<CalendarDaySheet.Target.Villager>(openDay(model, birthdayDay))
        val name = (birthday.target as CalendarDaySheet.Target.Villager).id
        assertEquals("$name's birthday", birthday.title)
        assertEquals(ShellRoutes.villager(ShellTab.Explore, name), route())
        assertSheetClosed(model, "the birthday row")
        back()
        assertEquals("tab/Explore/calendar", route())
        assertFalse("Back reopened the sheet", sheetDrawn())

        button(CalendarModel.NEXT_TITLE).performScrollTo().performClick()
        model.awaitState("Next season did not page") { it.isPagedAway }
        button(CalendarModel.TODAY_TITLE).performScrollTo().performClick()
        model.awaitState("Back to today did not return") { !it.isPagedAway }
        val season = model.state.value.season
        val airing = runBlocking { CalendarTables(guideData).queenOfSauce() }.first { it.year == 1 && it.season == season.raw }
        val recipe = tapRow<CalendarDaySheet.Target.Item>(openDay(model, airing.day))
        assertFalse("the recipe row shows a raw id: ${recipe.title}", recipe.title.contains("("))
        assertEquals(CalendarDaySheet.Target.Item(airing.recipeItemId), recipe.target)
        assertEquals(ShellRoutes.item(ShellTab.Explore, airing.recipeItemId), route())
        assertEquals("tab/Explore/item/${airing.recipeItemId}", route())
        assertSheetClosed(model, "the recipe row")
    }

    /**
     * Every push from the drawn sheet, on Farm and Today (sprint-6a LANES rule 5): a festival's row, a birthday's row and
     * a recipe's row, each tapped, push on the Calendar's own tab and close the sheet.
     */
    @Test
    fun everyRowOfTheDrawnSheetPushesOnTheCalendarsTab() {
        showShell()
        for (shellTab in listOf(ShellTab.Farm, ShellTab.Today)) {
            val key = shellTab.key
            tab(shellTab).performClick()
            push(CalendarRoutes.calendar(shellTab))
            assertEquals("tab/$key/calendar", route())
            val model = routeModel(shellTab)

            val festivalSheet = openDay(model, EGG_FESTIVAL_DAY)
            // The festival's row names its location under its title (iOS `Row.subtitle`); `tapRow` checks it is read.
            val location = festivalSheet.rows.first { it.target is CalendarDaySheet.Target.Festival }.subtitle
            assertFalse("the festival row has no location", location.isNullOrBlank())
            val festival = tapRow<CalendarDaySheet.Target.Festival>(festivalSheet)
            assertEquals(CalendarRoutes.festival(shellTab, (festival.target as CalendarDaySheet.Target.Festival).id), route())
            assertSheetClosed(model, "the festival row on $key")
            tab(shellTab).assertIsSelectedTab()
            back()

            val villager = tapRow<CalendarDaySheet.Target.Villager>(openDay(routeModel(shellTab), BIRTHDAY_DAY))
            assertEquals(ShellRoutes.villager(shellTab, (villager.target as CalendarDaySheet.Target.Villager).id), route())
            assertSheetClosed(model, "the birthday row on $key")
            tab(shellTab).assertIsSelectedTab()
            back()

            val item = tapRow<CalendarDaySheet.Target.Item>(openDay(routeModel(shellTab), RECIPE_DAY))
            assertEquals(ShellRoutes.item(shellTab, (item.target as CalendarDaySheet.Target.Item).id), route())
            assertSheetClosed(model, "the recipe row on $key")
            tab(shellTab).assertIsSelectedTab()
            back()
            assertEquals("tab/$key/calendar", route())
            tab(shellTab).performClick()
            assertEquals(shellTab.rootRoute, route())
        }
    }

    /** The villager opener's tab binding: on the Villagers tab a birthday row pushes the villager's page there. */
    @Test
    fun aBirthdayRowOnTheVillagersTabPushesTheVillagerThere() {
        showShell()
        tab(ShellTab.Villagers).performClick()
        push(CalendarRoutes.calendar(ShellTab.Villagers))
        assertEquals("tab/Villagers/calendar", route())
        val model = routeModel(ShellTab.Villagers)
        val villager = tapRow<CalendarDaySheet.Target.Villager>(openDay(model, BIRTHDAY_DAY))
        assertEquals(ShellRoutes.villager(ShellTab.Villagers, (villager.target as CalendarDaySheet.Target.Villager).id), route())
        tab(ShellTab.Villagers).assertIsSelectedTab()
        assertSheetClosed(model, "the birthday row")
        back()
        assertEquals("tab/Villagers/calendar", route())
    }

    /** A13: after a process death the paged season comes back from the screen's saved state into a new holder. */
    @Test
    fun aRestoredCalendarOpensOnTheSavedPage() {
        for (season in Season.entries) {
            val month = CalendarMonth(season, 3)
            assertEquals(month, decodePage(encodePage(month)))
        }
        assertNull(decodePage("monsoon/1"))
        assertNull(decodePage("summer"))
        val deps = ExploreDependencies(
            guideData = guideData, farmStore = store, push = {}, openItem = {}, openVillager = {},
            listDisplayOptions = ListDisplayOptionsStore(appListPreferences), sprite = { 0 },
        )
        // The owner is read on (re)composition only: swapped before the restore, it stands for the new process's.
        var owner: ViewModelStoreOwner = storeOwner()
        var model: CalendarModel? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                model = rememberCalendarModel(deps, ShellTab.Explore)
            }
        }
        // No shell draws frames here: the holder's main-thread work runs as the looper and the clock are pumped.
        pump("the first model did not load") { model?.state?.value?.isLoaded == true }
        val first = model!!
        compose.runOnIdle { first.showNextSeason() }
        pump("Next season did not page") { first.state.value.monthTitle == "Summer · Year 1" }
        owner = storeOwner()
        restoration.emulateSavedInstanceStateRestore()
        pump("the restored model did not load") { model !== first && model?.state?.value?.isLoaded == true }
        assertEquals("the restored Calendar lost its page", "Summer · Year 1", model!!.state.value.monthTitle)
    }

    private fun pump(message: String, condition: () -> Boolean) = pump({ message }, condition)

    /** [message] is built when the wait fails, so it reports the state then. */
    private fun pump(message: () -> String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (!condition() && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(10)
        }
        assertTrue(message(), condition())
    }

    private fun storeOwner(): ViewModelStoreOwner = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    /** The Festivals row pushes the list on the Calendar's tab. */
    @Test
    fun theFestivalsRowPushesTheFestivalsRoute() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        routeModel(ShellTab.Explore)
        compose.onNodeWithTag(CalendarScreenMetric.FESTIVALS_TAG).performScrollTo().performClick()
        assertEquals("tab/Explore/festivals", route())
    }

    /**
     * Every push from the Calendar, on Farm and Today (sprint-6a LANES rule 5): the Festivals row, a festival's row, a
     * birthday's row and a recipe's row each push on the Calendar's own tab.
     */
    @Test
    fun everyPushFromTheCalendarStaysOnItsTab() {
        showShell()
        for (shellTab in listOf(ShellTab.Farm, ShellTab.Today)) {
            val key = shellTab.key
            tab(shellTab).performClick()
            push(CalendarRoutes.calendar(shellTab))
            assertEquals("tab/$key/calendar", route())
            routeModel(shellTab)
            compose.onNodeWithTag(CalendarScreenMetric.FESTIVALS_TAG).performScrollTo().performClick()
            assertEquals("tab/$key/festivals", route())
            tab(shellTab).assertIsSelectedTab()
            back()

            val festival = performRow<CalendarDaySheet.Target.Festival>(routeModel(shellTab), EGG_FESTIVAL_DAY)
            assertEquals("tab/$key/festival/${festival.id}", route())
            back()

            val villager = performRow<CalendarDaySheet.Target.Villager>(routeModel(shellTab), BIRTHDAY_DAY)
            assertEquals("tab/$key/villager/${villager.id}", route())
            back()

            val item = performRow<CalendarDaySheet.Target.Item>(routeModel(shellTab), RECIPE_DAY)
            assertEquals("tab/$key/item/${item.id}", route())
            back()
            assertEquals("tab/$key/calendar", route())
            tab(shellTab).performClick()
            assertEquals(shellTab.rootRoute, route())
        }
    }

    /**
     * A22: a Calendar no longer drawn keeps no opener, so its model pushes nothing over another screen. The festival
     * row's opener is the holder's target behind the model's one forwarder (ASV-508: its presence never toggles, so a
     * day's festival stays a sheet row): covered, the target is dropped and the forwarder pushes nothing.
     */
    @Test
    fun aCoveredCalendarDropsItsOpeners() {
        showShell()
        tab(ShellTab.Farm).performClick()
        push(CalendarRoutes.calendar(ShellTab.Farm))
        val model = routeModel(ShellTab.Farm)
        val holder = compose.runOnIdle {
            val entry = checkNotNull(navigator().backStackEntry(CalendarRoutes.calendar(ShellTab.Farm)))
            ViewModelProvider(entry)[CalendarModelHolder.KEY, CalendarModelHolder::class.java]
        }
        assertNotNull(model.showFestival)
        assertNotNull(holder.festivalTarget)
        push(CalendarRoutes.festivals(ShellTab.Farm))
        waitFor("the covered Calendar kept its openers") {
            holder.festivalTarget == null && model.openFestivals == null && model.showVillager == null && model.openItem == null
        }
        assertNotNull("the festival forwarder's presence toggled", model.showFestival)
        compose.runOnUiThread { model.showFestival?.invoke("luau") }
        assertEquals("a covered Calendar pushed its festival", "tab/Farm/festivals", route())
        back()
        waitFor("the Calendar shown again did not set its openers") { holder.festivalTarget != null && model.openFestivals != null }
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun SemanticsNodeInteraction.assertIsSelectedTab() = assert(isSelected())

    // Co-op

    /** iOS `AppShellCoop.swift:69` (`.calendar: [.domain("festivalBring")]`): the Shared badge on a co-op farm. */
    @Test
    fun theCalendarBarShowsTheSharedBadgeOnACoopFarm() {
        val home = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        shellPreferences.edit().putLong(FarmStore.SELECTED_FARM_ID, home).commit()
        val coop = CoopPlayers(store, ActivePlayerPreference(shellPreferences), room.scope())
        showShell(ShellEnvironment(guideData, store, composer, MutableStateFlow("Home Farm"), coop, coop.viewedPlayer()))
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        routeModel(ShellTab.Explore)
        // A single-player farm draws neither.
        assertEquals(0, count(StardewSharedBadgeMetric.TEST_TAG))
        assertEquals(0, count(StardewPlayerSwitcherMetric.TEST_TAG))
        runBlocking { withTimeout(TIMEOUT) { coop.addPlayer(home, PlayerRecord(id = "sam", name = "Sam")) } }
        waitFor("no Shared badge on a two-player farm") { count(StardewSharedBadgeMetric.TEST_TAG) == 1 }
        assertEquals("the Calendar drew a player switcher", 0, count(StardewPlayerSwitcherMetric.TEST_TAG))
    }

    private fun px(dp: Int): Int = (dp * context.resources.displayMetrics.density).toInt()

    private fun hasText(text: String) = androidx.compose.ui.test.hasText(text)

    private fun hasTestTagStartingWith(prefix: String) = androidx.compose.ui.test.SemanticsMatcher("tag starts with $prefix") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    private fun hasStateDescription(value: String?) = androidx.compose.ui.test.SemanticsMatcher("stateDescription = $value") {
        it.config.getOrNull(SemanticsProperties.StateDescription) == value
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** Past the delay a press waits in a scrolling parent (`ViewConfiguration.getTapTimeout`). */
        const val PRESS_DELAY = 200L

        /** How far from half the window, or from its top, a sheet may sit: 5 % of the window's height. */
        const val EDGE_SLACK = 0.05f

        const val SUMMER_9 = "Summer 9 · Tuesday"

        /** Real tables, year 1: the Egg Festival (Spring 13), Kent's birthday (Spring 4), the Queen of Sauce (Spring 7). */
        const val EGG_FESTIVAL_DAY = 13
        const val BIRTHDAY_DAY = 4
        const val RECIPE_DAY = 7
    }
}
