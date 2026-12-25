package com.pickledgames.stardewvalleyguide.ui.calendar

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.swipeDown
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import androidx.core.graphics.Insets
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsFocused
import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.semantics.Role
import androidx.test.espresso.Espresso
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.calendar.CalendarDaySheet
import com.pickledgames.stardewvalleyguide.calendar.CalendarModel
import com.pickledgames.stardewvalleyguide.calendar.FestivalDetailModel
import com.pickledgames.stardewvalleyguide.calendar.FestivalFixtures
import com.pickledgames.stardewvalleyguide.calendar.FestivalTables
import com.pickledgames.stardewvalleyguide.calendar.FestivalTestBed
import com.pickledgames.stardewvalleyguide.calendar.FestivalsListModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.FestivalSearchProvider
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.useTouchMode
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.searchResultsTestTag
import com.pickledgames.stardewvalleyguide.ui.today.TodayTags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange

/**
 * ASV-508: the Festivals list and a festival's page as drawn, iOS `FestivalScreenTests.swift:16-118`,
 * `FestivalsWiringTests.swift:18-52`, `SearchTests.swift:776-813` and `TodayScreenWiringTests.swift:148` at `034ccf35`.
 * The screen's own cases host the screens over ASV-502/503's fixture bed ([FestivalTestBed]); the route cases run the
 * shell ([StardewShell]) over the real tables and assert every push with [ShellNavigator.currentRoute], on the Explore,
 * Farm and Today tabs (sprint-6a LANES rule 5). ASV-509 adds the prize shop (iOS `FestivalScreenTests.swift:119-158`,
 * `FestivalsWiringTests.swift:54-87`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class FestivalScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val shellPreferences = context.getSharedPreferences("festival-screen-test-shell", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** The app's list options file, which the routes' dependencies read: cleared so every festival is shown. */
    private val appListPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    private lateinit var nav: NavHostController

    private val store by lazy {
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), shellPreferences, room.io)
    }

    private val realFestivals by lazy { runBlocking { FestivalTables.load(guideData) }.festivals }

    @After
    fun clear() {
        shellPreferences.edit().clear().commit()
        appListPreferences.edit().clear().commit()
    }

    // Helpers

    private fun waitFor(message: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) { condition() }
        } catch (e: Throwable) {
            fail("$message (${e::class.simpleName}: ${e.message?.take(300)})")
        }
    }

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun exists(tag: String): Boolean = exists(hasTestTag(tag))

    private fun described(label: String): SemanticsNodeInteraction = compose.onNode(hasContentDescription(label))

    private fun heightDp(node: SemanticsNodeInteraction): Float =
        node.fetchSemanticsNode().size.height / context.resources.displayMetrics.density

    private fun widthDp(node: SemanticsNodeInteraction): Float =
        node.fetchSemanticsNode().size.width / context.resources.displayMetrics.density

    private fun actionNames(node: SemanticsNodeInteraction): List<String> =
        node.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun performAction(node: SemanticsNodeInteraction, name: String) {
        val action = node.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().first { it.label == name }
        compose.runOnIdle { action.action() }
        compose.waitForIdle()
    }

    private fun hasStateDescription(value: String) = SemanticsMatcher("stateDescription = $value") {
        it.config.getOrNull(SemanticsProperties.StateDescription) == value
    }

    private fun hasTestTagStartingWith(prefix: String) = SemanticsMatcher("tag starts with $prefix") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    private fun barIs(title: String): Boolean = exists(hasContentDescription(title) and isHeading())

    private fun pump(message: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (!condition() && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(10)
        }
        assertTrue(message, condition())
    }

    // The list, hosted alone (iOS `FestivalScreenTests.swift:16-56`)

    private fun showList(model: FestivalsListModel, initialSearch: String = ""): () -> String {
        var search by mutableStateOf(initialSearch)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                FestivalsListScreen(model, farmName = "A Farm", search = search, onSearchChange = { search = it })
            }
        }
        waitFor("the list did not load") { model.state.value.isLoaded }
        compose.waitForIdle()
        return { search }
    }

    /**
     * iOS `testTheNoMatchesRowIsTheSharedOneAndClearsTheSearch`: a search matching nothing draws the shared no-matches row,
     * one button, whose tap clears the search (the field and the model's) and brings every festival back.
     */
    @Test
    fun theNoMatchesRowIsTheSharedOneAndClearsTheSearch() {
        val bed = FestivalTestBed(room, "festival-screen-no-matches")
        val model = bed.festivalList()
        val search = showList(model, initialSearch = "zzz")
        waitFor("no no-matches row") { exists(hasText(ListEmptyState.NoMatches.message) and hasClickAction()) }
        compose.onNode(hasText(ListEmptyState.NoMatches.message) and hasClickAction()).performClick()
        compose.waitForIdle()
        assertEquals("the field kept the search", "", search())
        assertEquals("the model kept the search", "", model.search.value)
        waitFor("the festivals did not come back") { exists(FestivalsListMetric.rowTag("egg-festival")) }
        assertFalse(exists(hasText(ListEmptyState.NoMatches.message)))
    }

    // The detail, hosted alone (iOS `FestivalScreenTests.swift:60-118`)

    private fun showDetail(model: FestivalDetailModel, prizeShopHave: Int = 0) {
        compose.setContent {
            val scope = rememberCoroutineScope()
            StardewTheme(darkTheme = false, language = "en") {
                FestivalDetailScreen(
                    model,
                    farmName = "A Farm",
                    onToggle = { id -> scope.launchEdit { model.toggle(id) } },
                    prizeShopHave = prizeShopHave,
                )
            }
        }
        waitFor("the page did not load") { model.state.value.isLoaded && exists(FestivalDetailMetric.ROOT_TAG) }
    }

    private fun checkedIds(bed: FestivalTestBed): Set<String> =
        bed.timed { bed.store.completedIds(bed.farm, FestivalDetailModel.FESTIVAL_BRING, ProgressScope.HOST).first() }

    /**
     * iOS `testTheDetailComposesEveryPartAndEachControlActs`: the Egg Festival's facts are one node holding its hours,
     * the three planks are headings, the bring row is one 44 dp stop whose actions are "Mark done" then "Open Strawberry
     * Seeds" and whose tap checks it (the completion flag written, LANES rule 17) while it stays drawn (A12), each shop
     * row opens its item, and the tips are one node.
     */
    @Test
    fun theDetailComposesEveryPartAndEachControlActs() {
        val bed = FestivalTestBed(room, "festival-screen-detail", start = Season.SPRING to 1)
        val egg = bed.detail("egg-festival")
        showDetail(egg)
        compose.onNode(hasContentDescription("Egg Festival", substring = true) and isHeading()).assertExists()
        // The facts: one card, one node.
        val facts = compose.onAllNodes(hasContentDescription("Pelican Town square", substring = true)).fetchSemanticsNodes()
        assertEquals("the facts are not one node", 1, facts.size)
        val factsNode = compose.onNodeWithTag(FestivalDetailMetric.FACTS_TAG)
        factsNode.assert(hasContentDescription("9am–2pm", substring = true))
        factsNode.assert(hasContentDescription("Spring 13 · in 12 days", substring = true))
        // The planks.
        for (title in listOf(FestivalDetailModel.BRING_TITLE, FestivalDetailModel.SHOP_TITLE, FestivalDetailModel.TIPS_TITLE)) {
            described(title).assert(isHeading())
        }
        // The bring row: one stop, 44 dp, its box the activation and "Mark done", its item an action.
        val row = egg.state.value.bringRows.single()
        assertEquals("Before you go, Gold for seeds, Plant by the 16th., Items: Strawberry Seeds", row.accessibilityLabel)
        val bring = compose.onNodeWithTag(FestivalDetailMetric.bringTag(row.id))
        bring.assert(hasContentDescription(row.accessibilityLabel)).assert(hasStateDescription(StardewComponentStrings.NOT_DONE))
        assertTrue("the bring row is under 44 dp", heightDp(bring) >= 44f)
        assertEquals(listOf("Mark done", "Open Strawberry Seeds"), actionNames(bring))
        bring.performClick()
        waitFor("the tap did not check the row") { row.id in checkedIds(bed) }
        waitFor("the checked row is not drawn as Done") {
            exists(hasTestTag(FestivalDetailMetric.bringTag(row.id)) and hasStateDescription(StardewComponentStrings.DONE) and isSelected())
        }
        assertEquals(listOf("Mark not done", "Open Strawberry Seeds"), actionNames(bring))
        performAction(bring, "Open Strawberry Seeds")
        assertEquals(listOf(FestivalFixtures.STRAWBERRY_SEEDS), bed.itemsOpened)
        performAction(bring, "Mark not done")
        waitFor("Mark not done did not uncheck the row") { row.id !in checkedIds(bed) }
        // Each shop row is a stop that opens its item.
        for (stock in egg.stockRows) {
            compose.onNodeWithTag(FestivalDetailMetric.stockTag(stock.id))
                .assert(hasContentDescription("${stock.title}, ${stock.subtitle}"))
                .performScrollTo()
                .performClick()
        }
        assertEquals(
            listOf(FestivalFixtures.STRAWBERRY_SEEDS, FestivalFixtures.PIE_RECIPE, FestivalFixtures.LANTERN),
            bed.itemsOpened.takeLast(3),
        )
        // The tips: one card.
        assertEquals(1, compose.onAllNodes(hasContentDescription("Find nine eggs.", substring = true)).fetchSemanticsNodes().size)
        compose.onNodeWithTag(FestivalDetailMetric.TIPS_TAG).assert(hasContentDescription("Find nine eggs., Start on the left."))
        // The page stayed (A12): the bring row is still drawn.
        compose.onNodeWithTag(FestivalDetailMetric.bringTag(row.id)).assertExists()
    }

    /**
     * A day with no shop, tips or bring list draws only what it has (iOS: every part only when it has content): the
     * Trout Derby's page is the facts card and its prize shop (ASV-509).
     */
    @Test
    fun aPartWithNoContentIsNotDrawn() {
        val bed = FestivalTestBed(room, "festival-screen-empty-parts")
        showDetail(bed.detail("trout-derby"))
        compose.onNodeWithTag(FestivalDetailMetric.FACTS_TAG).assertExists()
        for (title in listOf(FestivalDetailModel.BRING_TITLE, FestivalDetailModel.SHOP_TITLE, FestivalDetailModel.TIPS_TITLE)) {
            assertFalse("$title drawn with no content", exists(hasContentDescription(title) and isHeading()))
        }
        assertFalse(exists(FestivalDetailMetric.TIPS_TAG))
    }

    /**
     * S7a close-out: the parts are placed in iOS's order (`FestivalViews.swift:70-100`). A fixture Egg Festival given the
     * Calico Egg prize shop has every part: "Bring this" above the prize shop, above "Shop", above "Tips".
     */
    @Test
    fun thePartsArePlacedBringThisThenThePrizeShopThenShopThenTips() {
        val bed = FestivalTestBed(room, "festival-screen-placement")
        val tables = FestivalTables(
            FestivalFixtures.festivals,
            listOf(FestivalFixtures.calicoShop.copy(festivalId = FestivalFixtures.egg.id)),
        )
        val egg = bed.detail(FestivalFixtures.egg.id, tables)
        val shop = checkNotNull(egg.prizeShop) { "the fixture has no prize shop" }
        showDetail(egg)
        val titles = listOf(
            FestivalDetailModel.BRING_TITLE, shop.title, FestivalDetailModel.SHOP_TITLE, FestivalDetailModel.TIPS_TITLE,
        )
        val tops = titles.map { title ->
            compose.onNode(hasContentDescription(title) and isHeading()).fetchSemanticsNode().positionInRoot.y
        }
        assertEquals("the parts are out of order: ${titles.zip(tops)}", tops.sorted(), tops)
        assertEquals("two parts share a top: ${titles.zip(tops)}", tops.size, tops.toSet().size)
    }

    /**
     * iOS `testABringChipIsDrawnForTouchAtLeast44PointsWithItsNameAndActs`: a chip alone is at least 44 dp each way, a
     * button named by its item, and its tap acts; in a drawn bring row a tap on the chip opens its item and leaves the
     * box alone, while a tap elsewhere on the row toggles it.
     */
    @Test
    fun aBringChipIsDrawnForTouchAtLeast44DpWithItsNameAndActs() {
        var tapped = 0
        var shortTapped = 0
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    FestivalChip("Strawberry Seeds") { tapped += 1 }
                    FestivalChip("Ax") { shortTapped += 1 }
                }
            }
        }
        val chip = compose.onNode(hasText("Strawberry Seeds") and hasClickAction())
        // iOS: a 44 pt text frame inside `.stardew`'s 20 / 12 padding, so never under 84 × 68.
        assertTrue("the chip is under 68 dp tall: ${heightDp(chip)}", heightDp(chip) >= 68f)
        assertTrue("the chip is under 84 dp wide: ${widthDp(chip)}", widthDp(chip) >= 84f)
        val short = compose.onNode(hasText("Ax") and hasClickAction())
        assertEquals("a short chip is not iOS's 84 dp wide", 84f, widthDp(short), 0.5f)
        assertEquals("a short chip is not iOS's 68 dp tall", 68f, heightDp(short), 0.5f)
        assertTrue("a chip fills its line", widthDp(chip) < 300f)
        chip.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        chip.performClick()
        assertEquals(1, tapped)
        short.performClick()
        assertEquals(1, shortTapped)
    }

    /** In the drawn row, a tap on the chip opens its item and not the box; a tap on the heading toggles the box. */
    @Test
    fun aChipTapInTheRowOpensItsItemAndARowTapTogglesIt() {
        var toggles = 0
        val opened = mutableListOf<String>()
        val row = FestivalDetailModel.BringRow(
            id = "egg-festival.1.other", title = "Before you go", lines = listOf("Gold for seeds"),
            chips = listOf(FestivalDetailModel.ItemChip(FestivalFixtures.STRAWBERRY_SEEDS, "Strawberry Seeds")),
            isChecked = false,
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                FestivalBringRow(row, onToggle = { toggles += 1 }, onOpen = { opened += it.itemId })
            }
        }
        val node = compose.onNodeWithTag(FestivalDetailMetric.bringTag(row.id))
        val density = context.resources.displayMetrics.density
        // The chip stays in the unmerged tree under the row's one stop: a touch on it, not a TalkBack action.
        compose.onNodeWithTag(FestivalDetailMetric.chipTag(row.id, FestivalFixtures.STRAWBERRY_SEEDS), useUnmergedTree = true)
            .performTouchInput { click(center) }
        compose.waitForIdle()
        assertEquals("the chip's tap did not open its item", listOf(FestivalFixtures.STRAWBERRY_SEEDS), opened)
        assertEquals("the chip's tap toggled the box", 0, toggles)
        node.performTouchInput { click(Offset(right - 20 * density, top + 20 * density)) }
        compose.waitForIdle()
        assertEquals("a tap on the row did not toggle it", 1, toggles)
        assertEquals(1, opened.size)
    }

    // The prize shop (ASV-509; iOS `FestivalScreenTests.swift:119-158`)

    private fun stepper() = compose.onNodeWithTag(PrizeShopMetric.STEPPER_TAG)

    private fun field() = compose.onNodeWithTag(PrizeShopMetric.FIELD_TAG)

    private fun setProgress(node: SemanticsNodeInteraction, target: Float) {
        val action = checkNotNull(node.fetchSemanticsNode().config.getOrNull(SemanticsActions.SetProgress)) { "not adjustable" }
        compose.runOnIdle { action.action?.invoke(target) }
        compose.waitForIdle()
    }

    private fun stepperReads(have: Int, currency: String = "Calico Eggs") =
        hasTestTag(PrizeShopMetric.STEPPER_TAG) and hasStateDescription("$have $currency")

    private fun fieldText(): String =
        field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    /** The focused text editor's input type, as the keyboard would be told it. */
    private fun focusedInputType(): Int = compose.runOnIdle {
        fun editor(view: View): View? = when {
            view.onCheckIsTextEditor() && view.hasFocus() -> view
            view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { editor(view.getChildAt(it)) }
            else -> null
        }
        val view = checkNotNull(editor(compose.activity.window.decorView)) { "no focused text editor" }
        EditorInfo().also { view.onCreateInputConnection(it) }.inputType
    }

    /**
     * iOS `testThePrizeShopDrawsItsFieldStepperAndMarks`: the fixture Desert Festival with N = 20 draws the plank and
     * the explanation, the field is a number field, the stepper is one adjustable stop "I have" reading "20 Calico Eggs"
     * (+ gives 21, − gives 20), and every row is one stop "<title>, <subtitle>[, <state>]" opening its item.
     */
    @Test
    fun thePrizeShopDrawsItsFieldStepperAndMarks() {
        val bed = FestivalTestBed(room, "festival-screen-prize-shop")
        val desert = bed.detail("desert-festival")
        val shop = checkNotNull(desert.prizeShop)
        showDetail(desert, prizeShopHave = 20)
        assertEquals("Calico Egg shop", shop.title)
        described(shop.title).assert(isHeading())
        compose.onNode(hasText(shop.explanation)).assertExists()
        // The field: a number keyboard, named "I have, Calico Eggs", showing the count.
        field().assert(hasContentDescription("I have, Calico Eggs")).assert(hasSetTextAction())
        assertEquals("20", fieldText())
        field().performClick()
        assertEquals("the field is not a number field", InputType.TYPE_CLASS_NUMBER, focusedInputType() and InputType.TYPE_MASK_CLASS)
        // The words beside the field are hidden from TalkBack (iOS `.accessibilityHidden(true)`): the field names both.
        for (label in listOf(PrizeShopMetric.I_HAVE, "Calico Eggs")) {
            assertEquals("\"$label\" is a TalkBack stop", 0, compose.onAllNodes(hasText(label)).fetchSemanticsNodes().size)
        }
        // The stepper: one adjustable stop.
        stepper().assert(hasContentDescription(PrizeShopMetric.I_HAVE)).assert(hasStateDescription("20 Calico Eggs"))
        assertTrue("the stepper is under 44 dp", heightDp(stepper()) >= 44f)
        assertEquals(20f, stepper().fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current)
        assertFalse("the stepper's text is a second stop", exists(hasText("I have 20 Calico Eggs")))
        setProgress(stepper(), 21f)
        stepper().assert(hasStateDescription("21 Calico Eggs"))
        assertEquals("the step did not reach the field", "21", fieldText())
        setProgress(stepper(), 20f)
        stepper().assert(hasStateDescription("20 Calico Eggs"))
        // The rows: one stop each, opening its item, marked for N = 20.
        val labels = shop.rows(20).map { row -> listOfNotNull(row.title, row.subtitle, row.stateText).joinToString(", ") }
        assertEquals(
            listOf(
                "Cheap Thing, 10 Calico Eggs, Affordable",
                "Middle Thing, 20 Calico Eggs · up to 10, Affordable",
                "Dear Thing, 30 Calico Eggs · one of these each day",
            ),
            labels,
        )
        shop.rows(20).forEachIndexed { index, row ->
            compose.onNodeWithTag(PrizeShopMetric.rowTag(row.id))
                .assert(hasContentDescription(labels[index]))
                .performScrollTo()
                .performClick()
        }
        assertEquals(listOf(FestivalFixtures.CHEAP, FestivalFixtures.MIDDLE, FestivalFixtures.DEAR), bed.itemsOpened)
        compose.onNode(hasContentDescription("Cheap Thing, 10 Calico Eggs, Affordable")).assertExists()
    }

    /** ASV-687 (BACKLOG 15.32): a − / + step on a focused field leaves the cursor after the new count. */
    @Test
    fun steppingAFocusedHaveFieldLeavesTheCursorAtTheEnd() {
        val bed = FestivalTestBed(room, "festival-screen-prize-cursor")
        showDetail(bed.detail("desert-festival"), prizeShopHave = 20)
        field().performScrollTo().performClick()
        field().assertIsFocused()
        field().performTextInputSelection(TextRange(1))

        compose.onNodeWithTag(PrizeShopMetric.PLUS_TAG, useUnmergedTree = true).performTouchInput { click() }
        compose.waitForIdle()
        assertEquals("21", fieldText())
        assertEquals(TextRange(2), field().fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange])

        // A TalkBack step too.
        field().performTextInputSelection(TextRange(0))
        setProgress(stepper(), 20f)
        assertEquals("20", fieldText())
        assertEquals(TextRange(2), field().fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange])
    }

    private fun boundsOf(tag: String): Rect = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun Float.dp(): Float = this / context.resources.displayMetrics.density

    /** The row's gap, [StardewSpace.xs], in pixels as the layout rounds it. */
    private fun gapPx(): Float = Math.round(StardewSpace.xs.value * context.resources.displayMetrics.density).toFloat()

    /**
     * S7a close-out (review of #342): as iOS's `TextField` in its `HStack`, the "I have" field takes the row's spare width
     * and the currency keeps its own, ending the row.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theHaveFieldTakesTheSpareWidthAndTheCurrencyEndsTheRow() {
        val bed = FestivalTestBed(room, "festival-screen-prize-row")
        showDetail(bed.detail("desert-festival"), prizeShopHave = 100)
        val row = boundsOf(PrizeShopMetric.HAVE_ROW_TAG)
        val words = boundsOf(PrizeShopMetric.WORDS_TAG)
        val field = boundsOf(PrizeShopMetric.FIELD_TAG)
        val currency = boundsOf(PrizeShopMetric.CURRENCY_TAG)
        val gap = gapPx()
        assertEquals("\"I have\" does not start the row", row.left, words.left, 1f)
        assertEquals("the field is not one gap after \"I have\"", words.right + gap, field.left, 1f)
        assertEquals("the currency is not one gap after the field", field.right + gap, currency.left, 1f)
        assertEquals("the currency does not end the row", row.right, currency.right, 1f)
        assertTrue("the field (${field.width.dp()} dp) is not wider than the currency (${currency.width.dp()} dp)", field.width > currency.width)
        assertTrue("the field is under 88 dp: ${field.width.dp()}", field.width.dp() >= 88f - 0.5f)
    }

    /**
     * S7a close-out (review of #342): a long currency at twice the font size wraps; the field keeps its 88 dp minimum
     * (iOS `frame(minWidth: target * 2)`) and the currency stays inside the card's row.
     */
    @Test
    @Config(qualifiers = "w360dp-h2400dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aLongCurrencyAtTwiceTheFontWrapsAndTheFieldKeeps88Dp() {
        val bed = FestivalTestBed(room, "festival-screen-prize-long")
        val names = FestivalFixtures.itemNames + (FestivalFixtures.CALICO_EGG to "Extraordinarily Long Festival Token")
        val desert = bed.detail("desert-festival", itemName = names::get)
        assertTrue("the currency is not long: ${desert.prizeShop?.currencyName}", desert.prizeShop!!.currencyName.length >= 36)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                StardewTheme(darkTheme = false, language = "en") {
                    FestivalDetailScreen(desert, farmName = "A Farm", onToggle = {}, prizeShopHave = 100)
                }
            }
        }
        waitFor("the page did not load") { desert.state.value.isLoaded && exists(FestivalDetailMetric.ROOT_TAG) }
        val row = boundsOf(PrizeShopMetric.HAVE_ROW_TAG)
        val field = boundsOf(PrizeShopMetric.FIELD_TAG)
        val currency = boundsOf(PrizeShopMetric.CURRENCY_TAG)
        assertTrue("the field is under 88 dp: ${field.width.dp()}", field.width.dp() >= 88f - 0.5f)
        assertTrue("the currency (right ${currency.right}) leaves the row (right ${row.right})", currency.right <= row.right + 1f)
        assertTrue("the currency overlaps the field", currency.left >= field.right)
        val words = boundsOf(PrizeShopMetric.WORDS_TAG)
        assertTrue(
            "the currency (${currency.height.dp()} dp) is not taller than \"I have\" (${words.height.dp()} dp): it did not wrap",
            currency.height > words.height + 1f,
        )
    }

    /** iOS `testTheHaveFieldsBoxIsAtLeast44Points`: the empty field's box is at least 44 dp tall and 88 dp wide. */
    @Test
    fun theHaveFieldsBoxIsAtLeast44Dp() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { PrizeShopHaveField("", "Calico Eggs") {} }
        }
        assertTrue("the field is under 44 dp tall: ${heightDp(field())}", heightDp(field()) >= 44f)
        assertTrue("the field is under 88 dp wide: ${widthDp(field())}", widthDp(field()) >= 88f)
        compose.onNode(hasText(PrizeShopMetric.PLACEHOLDER)).assertExists()
    }

    /**
     * The stepper's ends, as iOS's `Stepper` with closures: − and + are never disabled (D1), each 44 dp (D3); a step
     * under 0 or over 999 changes nothing. Touch, TalkBack's slider and its Increase / Decrease actions all step by one,
     * and the marks follow N. The field keeps digits only, and clearing it reads 0.
     */
    @Test
    fun theStepperStepsByOneWithinItsBoundsAndTheFieldReadsDigits() {
        val bed = FestivalTestBed(room, "festival-screen-prize-bounds")
        val desert = bed.detail("desert-festival")
        showDetail(desert)
        stepper().assert(hasStateDescription("0 Calico Eggs"))
        assertEquals("", fieldText())
        for (tag in listOf(PrizeShopMetric.MINUS_TAG, PrizeShopMetric.PLUS_TAG)) {
            val button = compose.onNodeWithTag(tag, useUnmergedTree = true)
            button.assert(hasClickAction()).assertIsEnabled()
            assertEquals("$tag is not 44 dp", 44f, heightDp(button), 0.5f)
            assertEquals("$tag is not 44 dp", 44f, widthDp(button), 0.5f)
        }
        compose.onNodeWithTag(PrizeShopMetric.MINUS_TAG, useUnmergedTree = true).performClick()
        stepper().assert(hasStateDescription("0 Calico Eggs"))
        assertEquals("a step under 0 is not 0", "0", fieldText())
        performAction(stepper(), StardewStepperCard.DECREASE)
        stepper().assert(hasStateDescription("0 Calico Eggs"))
        compose.onNodeWithTag(PrizeShopMetric.PLUS_TAG, useUnmergedTree = true).performClick()
        stepper().assert(hasStateDescription("1 Calico Eggs"))
        performAction(stepper(), StardewStepperCard.INCREASE)
        stepper().assert(hasStateDescription("2 Calico Eggs"))
        performAction(stepper(), StardewStepperCard.DECREASE)
        stepper().assert(hasStateDescription("1 Calico Eggs"))
        setProgress(stepper(), 900f)
        stepper().assert(hasStateDescription("2 Calico Eggs"))
        // The field: letters dropped, the count shown back; then the top end.
        field().performTextReplacement("1x0")
        stepper().assert(hasStateDescription("10 Calico Eggs"))
        assertEquals("10", fieldText())
        compose.onNode(hasContentDescription("Cheap Thing, 10 Calico Eggs, Affordable")).assertExists()
        compose.onNode(hasContentDescription("Middle Thing, 20 Calico Eggs · up to 10")).assertExists()
        field().performTextReplacement("5000")
        stepper().assert(hasStateDescription("999 Calico Eggs"))
        assertEquals("999", fieldText())
        compose.onNodeWithTag(PrizeShopMetric.PLUS_TAG, useUnmergedTree = true).performClick()
        stepper().assert(hasStateDescription("999 Calico Eggs"))
        setProgress(stepper(), 999f)
        stepper().assert(hasStateDescription("999 Calico Eggs"))
        performAction(stepper(), StardewStepperCard.INCREASE)
        stepper().assert(hasStateDescription("999 Calico Eggs"))
        compose.onNodeWithTag(PrizeShopMetric.MINUS_TAG, useUnmergedTree = true).performClick()
        stepper().assert(hasStateDescription("998 Calico Eggs"))
        field().performTextReplacement("")
        stepper().assert(hasStateDescription("0 Calico Eggs"))
        assertEquals("a cleared field shows its placeholder", "", fieldText())
    }

    /**
     * "I have N" is an edit of nothing saved (iOS `FestivalsWiringTests.swift:75`, LANES rule 17): steps and typing write
     * no progress row for the farm.
     */
    @Test
    fun anIHaveEditWritesNothingToTheFarm() {
        val bed = FestivalTestBed(room, "festival-screen-prize-nothing-saved")
        val desert = bed.detail("desert-festival")
        showDetail(desert)
        compose.onNodeWithTag(PrizeShopMetric.PLUS_TAG, useUnmergedTree = true).performClick()
        performAction(stepper(), StardewStepperCard.INCREASE)
        field().performTextReplacement("100")
        stepper().assert(hasStateDescription("100 Calico Eggs"))
        compose.waitForIdle()
        val rows = bed.timed { withContext(Dispatchers.IO) { room.db.getTrackerProgressDao().allRows(bed.farm) } }
        assertEquals("an I have edit wrote progress", emptyList<Any>(), rows)
    }

    /** The Trout Derby's prize shop: "Golden Tag prizes", the first N rows marked "Reached". */
    @Test
    fun theDerbysPrizesAreMarkedReached() {
        val bed = FestivalTestBed(room, "festival-screen-prize-derby")
        val derby = bed.detail("trout-derby")
        val shop = checkNotNull(derby.prizeShop)
        showDetail(derby, prizeShopHave = 2)
        described("Golden Tag prizes").assert(isHeading())
        stepper().assert(hasStateDescription("2 Golden Tags"))
        val rows = shop.rows(2)
        assertEquals(listOf("Reached", "Reached", null), rows.map { it.stateText })
        rows.forEach { row ->
            compose.onNodeWithTag(PrizeShopMetric.rowTag(row.id))
                .assert(hasContentDescription(listOfNotNull(row.title, row.subtitle, row.stateText).joinToString(", ")))
        }
    }

    // The shell (iOS `FestivalsWiringTests.swift`, `SearchTests.swift:776-813`, `TodayScreenWiringTests.swift:148`)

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

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** The route-built list model on [route] (its holder in the screen's entry), once loaded. */
    private fun listModel(route: String): FestivalsListModel {
        var model: FestivalsListModel? = null
        waitFor("the list on $route did not load") {
            model = compose.runOnIdle {
                navigator().backStackEntry(route)?.takeIf { FestivalsListHolder.KEY in it.viewModelStore.keys() }?.let {
                    ViewModelProvider(it)[FestivalsListHolder.KEY, FestivalsListHolder::class.java].model.value
                }
            }
            model?.state?.value?.isLoaded == true
        }
        return model!!
    }

    /** The route-built page model of festival [id] on [tab], once loaded. */
    private fun detailModel(tab: ShellTab, id: String): FestivalDetailModel {
        var model: FestivalDetailModel? = null
        waitFor("the page of $id did not load") {
            model = compose.runOnIdle {
                navigator().backStackEntry(CalendarRoutes.festival(tab, id))
                    ?.takeIf { FestivalDetailHolder.KEY in it.viewModelStore.keys() }?.let {
                    ViewModelProvider(it)[FestivalDetailHolder.KEY, FestivalDetailHolder::class.java].page.value?.detail
                }
            }
            model?.state?.value?.isLoaded == true && exists(FestivalDetailMetric.ROOT_TAG)
        }
        return model!!
    }

    private fun waitForBar(title: String) = waitFor("no bar \"$title\" (route ${route()})") { barIs(title) }

    private fun listRow(id: String) = compose.onNodeWithTag(FestivalsListMetric.rowTag(id))

    private fun calendarModel(shellTab: ShellTab): CalendarModel {
        var model: CalendarModel? = null
        waitFor("the calendar on $shellTab did not load") {
            model = compose.runOnIdle {
                navigator().backStackEntry(CalendarRoutes.calendar(shellTab))
                    ?.takeIf { CalendarModelHolder.KEY in it.viewModelStore.keys() }?.let {
                    ViewModelProvider(it)[CalendarModelHolder.KEY, CalendarModelHolder::class.java].model.value
                }
            }
            model?.state?.value?.isLoaded == true
        }
        return model!!
    }

    /**
     * iOS `testTheListComposesItsHeaderAndRowsAndARowOpens`, on the route over the real tables: the search field's
     * placeholder, "Sort & filter" opening the sheet, every row one node "<name>, <subtitle>" at least 44 dp tall, and
     * the Luau's row pushing its page on the list's tab.
     */
    @Test
    fun theListComposesItsHeaderAndRowsAndARowOpens() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.festivals(ShellTab.Explore))
        val model = listModel(CalendarRoutes.festivals(ShellTab.Explore))
        waitForBar(FestivalsListModel.SCREEN_TITLE)
        val list = hasAnyAncestor(hasTestTag(FestivalsListMetric.LIST_TAG))
        compose.onNode(hasText(FestivalsListModel.PLACEHOLDER) and list).assertExists()
        compose.onNode(hasSetTextAction() and list).assertExists()
        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true) and hasClickAction() and list)
            .performClick()
        waitFor("Sort & filter opened no sheet") { exists(StardewFilterSheetMetric.TEST_TAG) }
        Espresso.pressBack()
        waitFor("the sheet did not close") { !exists(StardewFilterSheetMetric.TEST_TAG) }
        val rows = model.state.value.rows
        assertEquals(realFestivals.size, rows.size)
        for (row in rows) {
            val node = listRow(row.festivalId).performScrollTo()
            node.assert(hasContentDescription("${row.name}, ${row.subtitle}")).assert(hasClickAction())
            assertTrue("${row.name}'s row is under 44 dp", heightDp(node) >= 44f)
        }
        listRow("luau").performScrollTo().performClick()
        assertEquals("tab/Explore/festival/luau", route())
        waitForBar("Luau")
    }

    /**
     * iOS `testTheFestivalsRowPushesTheListAndEachRowItsOwnDetail`: from the Calendar, the Festivals row pushes the list,
     * and every real festival's row pushes its own page, bar titled with its name.
     */
    @Test
    fun theFestivalsRowPushesTheListAndEachRowItsOwnDetail() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        calendarModel(ShellTab.Explore)
        compose.onNodeWithTag(CalendarScreenMetric.FESTIVALS_TAG).performScrollTo().performClick()
        assertEquals("tab/Explore/festivals", route())
        val model = listModel(CalendarRoutes.festivals(ShellTab.Explore))
        waitForBar(FestivalsListModel.SCREEN_TITLE)
        assertEquals(realFestivals.size, model.state.value.rows.size)
        for (row in model.state.value.rows) {
            waitFor("${row.name}'s row is not drawn") { exists(FestivalsListMetric.rowTag(row.festivalId)) }
            listRow(row.festivalId).performScrollTo().performClick()
            assertEquals(CalendarRoutes.festival(ShellTab.Explore, row.festivalId), route())
            val detail = detailModel(ShellTab.Explore, row.festivalId)
            assertEquals(row.festivalId, detail.festival.id)
            waitForBar(row.name)
            back()
            assertEquals("tab/Explore/festivals", route())
        }
    }

    /**
     * iOS `testTheLuausDayOpensItsDetailWithTheBringChecklist`: the Calendar's "Next season", day 11, the Luau's sheet
     * row opens the Luau's page with its one bring row.
     */
    @Test
    fun theLuausDaysRowOpensItsDetailWithTheBringChecklist() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        val calendar = calendarModel(ShellTab.Explore)
        compose.onNodeWithTag(CalendarScreenMetric.buttonTag(CalendarModel.NEXT_TITLE)).performScrollTo().performClick()
        waitFor("Next season did not page") { calendar.state.value.monthTitle == "Summer · Year 1" }
        compose.onNodeWithTag(CalendarScreenMetric.dayTag(11)).performScrollTo().performClick()
        waitFor("the Luau is not a row of day 11") {
            calendar.daySheet.value?.rows?.any { it.target == CalendarDaySheet.Target.Festival("luau") } == true
        }
        val luau = calendar.daySheet.value!!.rows.first { it.target == CalendarDaySheet.Target.Festival("luau") }
        assertEquals("Luau", luau.title)
        compose.onNode(hasContentDescription("Luau", substring = true) and hasClickAction() and
            hasAnyAncestor(hasTestTag(CalendarDaySheetMetric.SHEET_TAG))).performClick()
        compose.waitForIdle()
        assertEquals("tab/Explore/festival/luau", route())
        val detail = detailModel(ShellTab.Explore, "luau")
        waitForBar("Luau")
        assertEquals(listOf("luau.1.luauSoup"), detail.state.value.bringRows.map { it.id })
        assertEquals(1, compose.onAllNodes(hasTestTagStartingWith("calendar.festival.bring.")).fetchSemanticsNodes().size)
        compose.onNodeWithTag(FestivalDetailMetric.bringTag("luau.1.luauSoup")).assertExists()
    }

    /** iOS `testALuauSearchOpensTheFestivalsDetail`: "luau" in Explore's search, its festival result opens the page there. */
    @Test
    fun aLuauSearchOpensTheFestivalsDetail() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Explore)))).performTextInput("luau")
        val result = hasContentDescription("Luau, Summer 11, Festival") and hasClickAction() and
            hasAnyAncestor(hasTestTag(searchResultsTestTag(ShellTab.Explore)))
        try {
            compose.waitUntil(SEARCH_TIMEOUT) { exists(result) }
        } catch (e: Throwable) {
            fail("no Luau festival result (${e.message?.take(200)})")
        }
        // As iOS: "luau" lists exactly one festival, the Luau (every result read as "<title>, …, Festival").
        val festivalResult = SemanticsMatcher("a festival result") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString(", ").endsWith(", Festival")
        } and hasAnyAncestor(hasTestTag(searchResultsTestTag(ShellTab.Explore)))
        assertEquals("not exactly one festival result", 1, compose.onAllNodes(festivalResult).fetchSemanticsNodes().size)
        compose.onNode(result).performScrollTo().performClick()
        assertEquals("tab/Explore/festival/luau", route())
        waitForBar("Luau")
        // As iOS's `viewControllers.count == 2`: the Explore stack is its hub and the festival page.
        assertEquals(
            listOf(ShellTab.Explore.rootRoute, CalendarRoutes.festivalPattern(ShellTab.Explore)),
            compose.runOnIdle {
                nav.currentBackStack.value.filter { it.destination !is NavGraph }.mapNotNull { it.destination.route }
                    .filter { it.startsWith("tab/Explore/") }
            },
        )
    }

    /** iOS `testEveryFestivalOpensItsOwnDetail`: each of the 11 real festivals, as a search result, opens its own page. */
    @Test
    fun everyFestivalOpensItsOwnDetail() {
        val entities = runBlocking { FestivalSearchProvider(guideData).searchEntities() }.filter { it.kind == SearchKind.FESTIVAL }
        assertEquals(11, entities.size)
        showShell()
        tab(ShellTab.Explore).performClick()
        for (entity in entities) {
            val id = checkNotNull(FestivalSearchProvider.festivalId(entity.id))
            compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Explore, navigator()) }
            assertEquals("tab/Explore/festival/$id", route())
            assertEquals(id, detailModel(ShellTab.Explore, id).festival.id)
            waitForBar(entity.title)
            back()
            assertEquals(ShellTab.Explore.rootRoute, route())
        }
    }

    /**
     * iOS `testAFestivalNoLongerInTheTablesFallsBackToTheFestivalList` (LANES rule 16): `festival/nobody` draws the
     * Festivals list in place, whose rows still open their pages.
     */
    @Test
    fun aFestivalNoLongerInTheTablesFallsBackToTheFestivalList() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.festival(ShellTab.Explore, "nobody"))
        assertEquals("tab/Explore/festival/nobody", route())
        val model = listModel(CalendarRoutes.festival(ShellTab.Explore, "nobody"))
        waitForBar(FestivalsListModel.SCREEN_TITLE)
        assertEquals(realFestivals.size, model.state.value.rows.size)
        assertFalse("the unknown page drew a page", exists(FestivalDetailMetric.ROOT_TAG))
        waitFor("the fallback list drew no rows") { exists(FestivalsListMetric.rowTag("luau")) }
        listRow("luau").performScrollTo().performClick()
        assertEquals("tab/Explore/festival/luau", route())
        waitForBar("Luau")
    }

    /** iOS `TodayScreenWiringTests.swift:148` `testAFestivalRowPushesItsDetail`: Today on Spring 13, the Egg Festival row. */
    @Test
    fun aFestivalRowOnTodayPushesItsDetail() {
        runBlocking {
            withTimeout(TIMEOUT) {
                val farm = store.createFarm("Home", FarmType.Standard)
                store.updateContext(farm) { it.copy(season = Season.SPRING, day = 13, year = 1) }
                store.selectFarm(farm)
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        showShell()
        tab(ShellTab.Today).performClick()
        waitFor("Today drew no Egg Festival row") { exists(TodayTags.festival("egg-festival")) }
        compose.onNodeWithTag(TodayTags.festival("egg-festival")).performScrollTo().performClick()
        assertEquals("tab/Today/festival/egg-festival", route())
        tab(ShellTab.Today).assert(isSelected())
        waitForBar("Egg Festival")
    }

    /**
     * Every push from these screens, on Farm and Today (sprint-6a LANES rule 5): a list row pushes its page, and on a
     * page a chip and a shop row push the item, each on the screens' own tab.
     */
    @Test
    fun everyPushFromTheFestivalScreensStaysOnItsTab() {
        showShell()
        for (shellTab in listOf(ShellTab.Farm, ShellTab.Today)) {
            val key = shellTab.key
            tab(shellTab).performClick()
            push(CalendarRoutes.festivals(shellTab))
            listModel(CalendarRoutes.festivals(shellTab))
            waitFor("no Egg Festival row on $key") { exists(FestivalsListMetric.rowTag("egg-festival")) }
            listRow("egg-festival").performScrollTo().performClick()
            assertEquals("tab/$key/festival/egg-festival", route())
            tab(shellTab).assert(isSelected())
            val egg = detailModel(shellTab, "egg-festival")

            val stock = egg.stockRows.first()
            compose.onNodeWithTag(FestivalDetailMetric.stockTag(stock.id)).performScrollTo().performClick()
            assertEquals(ShellRoutes.item(shellTab, stock.itemId), route())
            assertEquals("tab/$key/item/${stock.itemId}", route())
            tab(shellTab).assert(isSelected())
            back()

            val row = detailModel(shellTab, "egg-festival").state.value.bringRows.first { it.chips.isNotEmpty() }
            val bring = compose.onNodeWithTag(FestivalDetailMetric.bringTag(row.id)).performScrollTo()
            performAction(bring, row.chips.first().actionName)
            assertEquals(ShellRoutes.item(shellTab, row.chips.first().itemId), route())
            tab(shellTab).assert(isSelected())
            back()
            assertEquals("tab/$key/festival/egg-festival", route())
            back()
            assertEquals("tab/$key/festivals", route())
            tab(shellTab).performClick()
            assertEquals(shellTab.rootRoute, route())
        }
    }

    /**
     * iOS `testShopAndPrizeRowsOpenTheSharedItemDetail`, on the routes over the real tables: the Egg Festival's first
     * stock row pushes its item page, and the Desert Festival's prize shop (currency `(O)CalicoEgg`, "Calico Eggs")
     * pushes its first prize's item page, both on Explore.
     */
    @Test
    fun shopAndPrizeRowsOpenTheSharedItemDetail() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.festival(ShellTab.Explore, "egg-festival"))
        val egg = detailModel(ShellTab.Explore, "egg-festival")
        val stock = egg.stockRows.first()
        compose.onNodeWithTag(FestivalDetailMetric.stockTag(stock.id)).performScrollTo().performClick()
        assertEquals("tab/Explore/item/${stock.itemId}", route())
        back()
        push(CalendarRoutes.festival(ShellTab.Explore, "desert-festival"))
        val desert = detailModel(ShellTab.Explore, "desert-festival")
        val shop = checkNotNull(desert.prizeShop) { "the Desert Festival has no prize shop" }
        assertEquals("(O)CalicoEgg", shop.shop.currencyItemId)
        assertEquals("Calico Eggs", shop.currencyName)
        val prize = shop.rows(0).first()
        compose.onNodeWithTag(PrizeShopMetric.rowTag(prize.id)).performScrollTo().performClick()
        assertEquals(ShellRoutes.item(ShellTab.Explore, prize.itemId), route())
        assertEquals("tab/Explore/item/${prize.itemId}", route())
    }

    /**
     * A prize row's push on Farm and Today (sprint-6a LANES rule 5) stays on its tab, and "I have N" survives the item
     * page, a hop to Explore and back, and Back (A13).
     */
    @Test
    fun aPrizeRowPushStaysOnItsTabAndIHaveSurvivesBack() {
        showShell()
        for (shellTab in listOf(ShellTab.Farm, ShellTab.Today)) {
            val key = shellTab.key
            tab(shellTab).performClick()
            push(CalendarRoutes.festival(shellTab, "desert-festival"))
            val desert = detailModel(shellTab, "desert-festival")
            val shop = checkNotNull(desert.prizeShop)
            compose.onNodeWithTag(PrizeShopMetric.PLUS_TAG, useUnmergedTree = true).performScrollTo().performClick()
            waitFor("the step was not drawn on $key") { exists(stepperReads(1)) }
            val prize = shop.rows(1).first()
            compose.onNodeWithTag(PrizeShopMetric.rowTag(prize.id)).performScrollTo().performClick()
            assertEquals(ShellRoutes.item(shellTab, prize.itemId), route())
            assertEquals("tab/$key/item/${prize.itemId}", route())
            tab(shellTab).assert(isSelected())
            // A hop to Explore and back keeps the item page on top of this tab's stack (S7a close-out).
            tab(ShellTab.Explore).performClick()
            assertEquals(ShellTab.Explore.rootRoute, route())
            tab(shellTab).performClick()
            assertEquals("the hop lost the item page on $key", "tab/$key/item/${prize.itemId}", route())
            back()
            assertEquals("tab/$key/festival/desert-festival", route())
            waitFor("the Explore hop or Back lost I have on $key") { exists(stepperReads(1)) }
            tab(shellTab).performClick()
            assertEquals(shellTab.rootRoute, route())
        }
    }

    /**
     * iOS `viewWillAppear`'s `menu.reload()`: a sort saved elsewhere while the list is covered is read when the list is
     * shown again (the list's menu does not watch the store itself).
     */
    @Test
    fun aSortSavedElsewhereIsReadWhenTheListIsShownAgain() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.festivals(ShellTab.Explore))
        val list = listModel(CalendarRoutes.festivals(ShellTab.Explore))
        assertEquals(ListSort.IN_GAME, list.menu.options.value.sort)
        push(CalendarRoutes.festival(ShellTab.Explore, "luau"))
        detailModel(ShellTab.Explore, "luau")
        ListDisplayOptionsStore.create(context).save(ListDisplayOptions(sort = ListSort.ALPHABETICAL), FestivalsListModel.LIST_ID)
        compose.waitForIdle()
        assertEquals("the covered list read the store", ListSort.IN_GAME, list.menu.options.value.sort)
        back()
        assertEquals("tab/Explore/festivals", route())
        waitFor("the list shown again did not re-read its saved sort") { list.menu.options.value.sort == ListSort.ALPHABETICAL }
        waitFor("the rows are not A–Z") {
            list.state.value.rows.map { it.name } == list.state.value.rows.map { it.name }.sorted()
        }
    }

    /**
     * The route's own check-off (A12, A13, LANES rule 17): on a farm, the Egg Festival's page on Farm, a tap on the bring
     * row writes its completion flag and the page stays; a second tap then Back at once still lands its write
     * (`launchEdit`).
     */
    @Test
    fun theRoutesBringTapChecksTheRowAndAWriteSurvivesBack() {
        val farm = runBlocking {
            withTimeout(TIMEOUT) {
                store.createFarm("Home", FarmType.Standard).also { id ->
                    store.updateContext(id) { it.copy(season = Season.SPRING, day = 1, year = 1) }
                    store.selectFarm(id)
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        fun checked(): Set<String> = runBlocking {
            withTimeout(TIMEOUT) { store.completedIds(farm, FestivalDetailModel.FESTIVAL_BRING, ProgressScope.HOST).first() }
        }
        val rowId = "egg-festival.1.other"
        showShell()
        tab(ShellTab.Farm).performClick()
        push(CalendarRoutes.festival(ShellTab.Farm, "egg-festival"))
        val egg = detailModel(ShellTab.Farm, "egg-festival")
        waitFor("the page is not on the farm") { egg.state.value.farmId == farm }
        compose.onNodeWithTag(FestivalDetailMetric.bringTag(rowId)).performScrollTo().performClick()
        waitFor("the tap wrote no completion flag") { rowId in checked() }
        assertEquals("the check-off left the page", "tab/Farm/festival/egg-festival", route())
        waitFor("the row is not drawn as Done") {
            exists(hasTestTag(FestivalDetailMetric.bringTag(rowId)) and hasStateDescription(StardewComponentStrings.DONE))
        }
        compose.onNodeWithTag(FestivalDetailMetric.bringTag(rowId)).performClick()
        back()
        assertEquals(ShellTab.Farm.rootRoute, route())
        waitFor("Back right after the tap dropped its write") { rowId !in checked() }
    }

    /** A22: a covered list or page keeps no opener; shown again, it sets it again. */
    @Test
    fun aCoveredListOrPageDropsItsOpener() {
        showShell()
        tab(ShellTab.Farm).performClick()
        push(CalendarRoutes.festivals(ShellTab.Farm))
        val list = listModel(CalendarRoutes.festivals(ShellTab.Farm))
        waitFor("the shown list has no opener") { list.openFestival != null }
        push(CalendarRoutes.festival(ShellTab.Farm, "luau"))
        val luau = detailModel(ShellTab.Farm, "luau")
        waitFor("the covered list kept its opener") { list.openFestival == null }
        waitFor("the shown page has no opener") { luau.openItem != null }
        push(ShellRoutes.item(ShellTab.Farm, FestivalFixtures.STRAWBERRY_SEEDS))
        waitFor("the covered page kept its opener") { luau.openItem == null }
        back()
        waitFor("the page shown again did not set its opener") { luau.openItem != null }
        back()
        waitFor("the list shown again did not set its opener") { list.openFestival != null }
    }

    /**
     * A13: the list's search text and a page's scroll survive a tab switch and Back, and the same models are shown
     * again (A22: each in its own entry's holder).
     */
    @Test
    @Config(qualifiers = "w411dp-h640dp")
    fun aTabSwitchAndBackKeepTheSearchAndTheScroll() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.festivals(ShellTab.Explore))
        val list = listModel(CalendarRoutes.festivals(ShellTab.Explore))
        val field = hasSetTextAction() and hasAnyAncestor(hasTestTag(FestivalsListMetric.LIST_TAG))
        // A player's taps: see [useTouchMode]. Without it the page's scroll was lost now and then (770 to 725).
        compose.runOnUiThread { useTouchMode(compose.activity) }
        compose.onNode(field).performTextInput("egg")
        waitFor("the search did not reach the model") { list.state.value.rows.map { it.festivalId } == listOf("egg-festival") }
        fun assertSearchKept(after: String) {
            assertTrue("$after built another list", listModel(CalendarRoutes.festivals(ShellTab.Explore)) === list)
            waitFor("$after lost the search") { exists(field and hasText("egg")) }
            assertEquals("$after cleared the model's search", "egg", list.search.value)
        }
        tab(ShellTab.Farm).performClick()
        tab(ShellTab.Explore).performClick()
        assertEquals("tab/Explore/festivals", route())
        assertSearchKept("a tab switch")

        listRow("egg-festival").performClick()
        val egg = detailModel(ShellTab.Explore, "egg-festival")
        compose.onNodeWithTag(FestivalDetailMetric.TIPS_TAG).performScrollTo()
        fun page() = compose.onNodeWithTag(FestivalDetailMetric.ROOT_TAG).fetchSemanticsNode()
        fun scrolled() = page().config[SemanticsProperties.VerticalScrollAxisRange].value()
        // For a failure: CI has lost this scroll now and then, so say where the page is, not only that it moved.
        fun where(): String = page().let { node ->
            val range = node.config[SemanticsProperties.VerticalScrollAxisRange]
            "at ${range.value()} of ${range.maxValue()}, ${node.size.height} px high, from ${node.boundsInRoot.top}"
        }
        val offset = scrolled()
        val before = where()
        assertTrue("the page did not scroll", offset > 0f)
        tab(ShellTab.Farm).performClick()
        tab(ShellTab.Explore).performClick()
        assertEquals("tab/Explore/festival/egg-festival", route())
        assertTrue("a tab switch built another page", detailModel(ShellTab.Explore, "egg-festival") === egg)
        try {
            compose.waitUntil(TIMEOUT) { scrolled() == offset }
        } catch (e: ComposeTimeoutException) {
            fail("a tab switch lost the page's scroll: was $before, now ${where()}")
        }
        assertTrue(compose.onNodeWithTag(FestivalDetailMetric.TIPS_TAG).isDisplayed())

        back()
        assertEquals("tab/Explore/festivals", route())
        assertSearchKept("Back from the page")
    }

    /** A13 after a process death: the list's saved search comes back into a new holder's model. */
    @Test
    fun aRestoredListKeepsItsSearch() {
        val owners = Owners()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val owner = remember { owners.current() }
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides owner,
                LocalShellEnvironment provides ShellEnvironment(guideData, store, composer),
            ) {
                StardewTheme(darkTheme = false, language = "en") { FestivalsListDestination(deps(), ShellTab.Explore) }
            }
        }
        pump("the first list did not load") { holderModel(owners.first) != null }
        val first = holderModel(owners.first)!!
        compose.onNode(hasSetTextAction()).performTextInput("lu")
        pump("the search did not reach the model") { first.search.value == "lu" }
        owners.next()
        restoration.emulateSavedInstanceStateRestore()
        pump("the restored list did not load") { holderModel(owners.second)?.state?.value?.isLoaded == true }
        val restored = holderModel(owners.second)!!
        assertTrue(restored !== first)
        pump("the restored model lost the search") { restored.search.value == "lu" }
        compose.onNode(hasSetTextAction() and hasText("lu")).assertExists()
    }

    /** A13 after a process death: a page's saved scroll comes back over a new holder's model. */
    @Test
    @Config(qualifiers = "w411dp-h640dp")
    fun aRestoredPageKeepsItsScroll() {
        val owners = Owners()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val owner = remember { owners.current() }
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides owner,
                LocalShellEnvironment provides ShellEnvironment(guideData, store, composer),
            ) {
                StardewTheme(darkTheme = false, language = "en") {
                    FestivalDetailDestination(deps(), ShellTab.Explore, "egg-festival")
                }
            }
        }
        pump("the first page did not load") { exists(FestivalDetailMetric.ROOT_TAG) }
        compose.onNodeWithTag(FestivalDetailMetric.TIPS_TAG).performScrollTo()
        fun page() = compose.onNodeWithTag(FestivalDetailMetric.ROOT_TAG).fetchSemanticsNode()
        fun scrolled() = page().config[SemanticsProperties.VerticalScrollAxisRange].value()
        // For a failure: CI has lost this scroll now and then, so say where the page is, not only that it moved.
        fun where(): String = page().let { node ->
            val range = node.config[SemanticsProperties.VerticalScrollAxisRange]
            "at ${range.value()} of ${range.maxValue()}, ${node.size.height} px high, from ${node.boundsInRoot.top}"
        }
        val offset = scrolled()
        val before = where()
        assertTrue("the page did not scroll", offset > 0f)
        val first = holderPage(owners.first)
        owners.next()
        restoration.emulateSavedInstanceStateRestore()
        pump("the restored page did not load") {
            holderPage(owners.second)?.state?.value?.isLoaded == true && exists(FestivalDetailMetric.ROOT_TAG)
        }
        assertTrue(holderPage(owners.second) !== first)
        pump("the restored page lost its scroll") { scrolled() == offset }
    }

    /** A13 after a process death: the prize shop's "I have N" (stepper and field) comes back over a new holder's model. */
    @Test
    fun aRestoredPageKeepsIHave() {
        val owners = Owners()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val owner = remember { owners.current() }
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides owner,
                LocalShellEnvironment provides ShellEnvironment(guideData, store, composer),
            ) {
                StardewTheme(darkTheme = false, language = "en") {
                    FestivalDetailDestination(deps(), ShellTab.Explore, "desert-festival")
                }
            }
        }
        pump("the first page did not load") { exists(PrizeShopMetric.STEPPER_TAG) }
        val first = holderPage(owners.first)
        repeat(3) { compose.onNodeWithTag(PrizeShopMetric.PLUS_TAG, useUnmergedTree = true).performScrollTo().performClick() }
        pump("the steps were not drawn") { exists(stepperReads(3)) }
        owners.next()
        restoration.emulateSavedInstanceStateRestore()
        pump("the restored page did not load") {
            holderPage(owners.second)?.state?.value?.isLoaded == true && exists(PrizeShopMetric.STEPPER_TAG)
        }
        assertTrue(holderPage(owners.second) !== first)
        pump("the restored page lost I have") { exists(stepperReads(3)) }
        assertEquals("the restored field lost its text", "3", fieldText())
    }

    /**
     * BACKLOG 15.33: the player's scroll closes the "I have" field's keyboard and keeps the number; a scroll the app
     * makes, the keyboard's own arrival and a sideways drag in the field leave it open.
     */
    @Test
    @Config(qualifiers = "w411dp-h640dp")
    fun aDragOnThePageClosesTheKeyboardAndNothingElseDoes() {
        val bed = FestivalTestBed(room, "festival-screen-keyboard")
        showDetail(bed.detail("desert-festival"))
        // From the start, or a focus wrongly cleared below would come straight back and go unseen.
        compose.runOnUiThread { useTouchMode(compose.activity) }
        field().performScrollTo().performClick()
        field().performTextInput("120")
        field().assertIsFocused()

        fun scrolled() = compose.onNodeWithTag(FestivalDetailMetric.ROOT_TAG)
            .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        // A scroll the app makes, which moves the page and reaches nested scrolling as user input.
        val before = scrolled()
        compose.onNodeWithTag(FestivalDetailMetric.ROOT_TAG)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 40f) }
        compose.waitForIdle()
        assertTrue("the app's scroll moved nothing from $before", scrolled() > before)
        field().assertIsFocused()
        compose.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(
                compose.activity.window.decorView,
                WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 300)).build(),
            )
        }
        compose.waitForIdle()
        field().assertIsFocused()
        field().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        field().assertIsFocused()

        compose.onNodeWithTag(FestivalDetailMetric.ROOT_TAG).performTouchInput { swipeDown() }
        compose.waitForIdle()
        field().assertIsNotFocused()
        assertEquals("120", fieldText())
        assertTrue("the stepper lost the number", exists(stepperReads(120)))
    }

    /**
     * ASV-505/506's side effect, fixed here: a day's festival stays a row of the open day's sheet through a tab switch
     * and Back from the festival list (the opener's presence no longer toggles), and a covered Calendar still pushes
     * nothing (A22).
     */
    @Test
    fun aTabSwitchNeverRedrawsTheDaysFestivalAsAFact() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(CalendarRoutes.calendar(ShellTab.Explore))
        val model = calendarModel(ShellTab.Explore)
        compose.runOnIdle { model.select(EGG_FESTIVAL_DAY) }
        waitFor("the Egg Festival is not a row") { model.daySheet.value?.rows?.any { it.target is CalendarDaySheet.Target.Festival } == true }
        val seen = mutableListOf<CalendarDaySheet?>()
        val watch = CoroutineScope(Dispatchers.Unconfined)
        watch.launch { model.daySheet.collect { synchronized(seen) { seen += it } } }
        try {
            tab(ShellTab.Farm).performClick()
            compose.waitForIdle()
            tab(ShellTab.Explore).performClick()
            waitFor("the sheet was not drawn again") { exists(CalendarDaySheetMetric.SHEET_TAG) }
            push(CalendarRoutes.festivals(ShellTab.Explore))
            listModel(CalendarRoutes.festivals(ShellTab.Explore))
            // Covered, the Calendar pushes nothing: its festival opener forwards to no screen.
            compose.runOnUiThread { model.showFestival?.invoke("luau") }
            assertEquals("a covered Calendar pushed", "tab/Explore/festivals", route())
            back()
            assertEquals("tab/Explore/calendar", route())
            waitFor("the sheet was not drawn again after Back") { exists(CalendarDaySheetMetric.SHEET_TAG) }
        } finally {
            watch.cancel()
        }
        val sheets = synchronized(seen) { seen.toList() }.filterNotNull()
        assertTrue("no sheet was seen", sheets.isNotEmpty())
        for (sheet in sheets) {
            assertTrue(
                "the festival was drawn as a fact: ${sheet.facts}",
                sheet.rows.any { it.target is CalendarDaySheet.Target.Festival },
            )
        }
    }

    // Restoration helpers

    private fun deps() = ExploreDependencies(
        guideData = guideData, farmStore = store, push = {}, openItem = {}, openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore(appListPreferences), sprite = { 0 },
    )

    /** Two ViewModel stores: the first process's and the restored one's (read on (re)composition only). */
    private class Owners {
        val first = owner()
        val second = owner()
        private var useSecond = false

        fun current(): ViewModelStoreOwner = if (useSecond) second else first

        fun next() {
            useSecond = true
        }

        private fun owner(): ViewModelStoreOwner = object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }

    private fun holderModel(owner: ViewModelStoreOwner): FestivalsListModel? = compose.runOnIdle {
        if (FestivalsListHolder.KEY !in owner.viewModelStore.keys()) null
        else ViewModelProvider(owner)[FestivalsListHolder.KEY, FestivalsListHolder::class.java].model.value
    }

    private fun holderPage(owner: ViewModelStoreOwner): FestivalDetailModel? = compose.runOnIdle {
        if (FestivalDetailHolder.KEY !in owner.viewModelStore.keys()) null
        else ViewModelProvider(owner)[FestivalDetailHolder.KEY, FestivalDetailHolder::class.java].page.value?.detail
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SEARCH_TIMEOUT = 30_000L

        /** Real tables, year 1: the Egg Festival (Spring 13). */
        const val EGG_FESTIVAL_DAY = 13
    }
}
