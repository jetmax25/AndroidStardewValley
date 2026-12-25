package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.assistant.AssistantReplyPayload
import com.pickledgames.stardewvalleyguide.caveguide.MinesFixtures
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandFixtures
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.assistant.AssistantScreen
import com.pickledgames.stardewvalleyguide.ui.assistant.AssistantTags
import com.pickledgames.stardewvalleyguide.ui.assistant.AssistantViewModel
import com.pickledgames.stardewvalleyguide.ui.assistant.FakeAssistantEngine
import com.pickledgames.stardewvalleyguide.ui.caveguide.FloorBrowserScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.FloorBrowserTags
import com.pickledgames.stardewvalleyguide.ui.caveguide.ResourceFinderScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.ResourceFinderTags
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.crafting.MaterialsPickerMetric
import com.pickledgames.stardewvalleyguide.ui.crafting.MaterialsPickerScreen
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.island.IslandTraderScreen
import com.pickledgames.stardewvalleyguide.ui.island.IslandTraderTags
import com.pickledgames.stardewvalleyguide.ui.machines.ChainCalculatorMetric
import com.pickledgames.stardewvalleyguide.ui.machines.ChainCalculatorScreen
import com.pickledgames.stardewvalleyguide.ui.notes.NotesEditorFrame
import com.pickledgames.stardewvalleyguide.ui.notes.NotesTextField
import com.pickledgames.stardewvalleyguide.ui.search.SearchResultsTags
import com.pickledgames.stardewvalleyguide.ui.search.SearchScreenForTest
import com.pickledgames.stardewvalleyguide.ui.search.SearchTestContent
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailStrings
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersDependencies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.CountDownLatch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/**
 * ASV-704: the player's drag of a scrolling screen takes the focus, and with it the keyboard, from the screen's field
 * ([closesKeyboardOnDrag]), and nothing else does. Then every screen that scrolls a field with its own list or column is
 * dragged; the screens on the shared list are covered by [theSharedList], the festival page by `FestivalScreenTest`.
 * [KeyboardOnScrollSourceTest] keeps the list complete.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class KeyboardOnScrollTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("keyboard-on-scroll-test", Context.MODE_PRIVATE)
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private var composed by mutableStateOf(true)

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        val farm = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, farm).commit()
    }

    /** Disposes the screen before [RoomTestDb] closes the database under its collectors. */
    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        if (composed) StardewTheme(darkTheme = false, language = "en") { content() }
    }

    /** As a finger leaves the window: out of touch mode, a cleared focus can go straight back to a focusable. */
    private fun enterTouchMode() = compose.runOnUiThread {
        ReflectionHelpers.callInstanceMethod<Any>(
            compose.activity.window.decorView.parent,
            "ensureTouchMode",
            ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, true),
        )
        assertTrue("the window is not in touch mode", compose.activity.window.decorView.isInTouchMode)
    }

    private fun exists(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun focusAndType(field: SemanticsMatcher, typed: String = "7") {
        compose.waitUntil(TIMEOUT) { exists(field) }
        enterTouchMode()
        compose.onNode(field).performClick()
        compose.onNode(field).performTextInput(typed)
        compose.onNode(field).assertIsFocused()
    }

    private fun text(field: SemanticsMatcher) =
        compose.onNode(field).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    /**
     * The walk of one screen: focus the field, type, drag [list] down (at its top, so the field stays where it is and
     * only the drag can take its focus), and tap the field again. [list] is the scrolling node that holds the field
     * unless the screen's field stands outside its list.
     */
    private fun dragClosesTheKeyboard(
        field: SemanticsMatcher,
        list: SemanticsMatcher = hasScrollAction() and hasAnyDescendant(field),
    ) {
        focusAndType(field)
        val typed = text(field)
        compose.onNode(list).performTouchInput { swipeDown() }
        compose.waitForIdle()
        compose.onNode(field).assertIsNotFocused()
        assertEquals(typed, text(field))
        tapAgain(field)
    }

    /** Past the double-tap time first: a second tap at once would select the word and raise the magnifier. */
    private fun tapAgain(field: SemanticsMatcher) {
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNode(field).performClick()
        compose.onNode(field).assertIsFocused()
    }

    // The mechanism

    private lateinit var listState: LazyListState
    private lateinit var scope: CoroutineScope

    /** A field above a long list, so no scroll takes the field off the screen. */
    private fun showLongList() {
        show {
            var typed by rememberSaveable { mutableStateOf("") }
            scope = rememberCoroutineScope()
            listState = rememberLazyListState()
            Column(Modifier.fillMaxSize()) {
                StardewSearchField(typed, { typed = it }, FIELD)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).testTag(LIST).closesKeyboardOnDrag(listState.interactionSource),
                ) {
                    items(400) { Text("Row $it", Modifier.testTag("row$it")) }
                }
            }
        }
        focusAndType(field)
    }

    private val field = hasSetTextAction() and hasContentDescription(FIELD)

    @Test
    fun aDragClosesIt_theTextStays_andATapOpensItAgain() {
        showLongList()
        compose.onNodeWithTag(LIST).performTouchInput { swipeUp() }
        compose.waitForIdle()
        compose.onNode(field).assertIsNotFocused()
        assertTrue("the drag scrolled nothing", listState.firstVisibleItemIndex > 0)
        assertEquals("7", text(field))
        tapAgain(field)
    }

    @Test
    fun theAppsOwnScrollsLeaveIt() {
        showLongList()
        compose.runOnIdle { scope.launch { listState.scrollBy(300f) } }
        compose.runOnIdle { scope.launch { listState.animateScrollBy(300f) } }
        compose.runOnIdle { scope.launch { listState.scrollToItem(50) } }
        compose.runOnIdle { scope.launch { listState.animateScrollToItem(100) } }
        compose.waitForIdle()
        assertEquals(100, listState.firstVisibleItemIndex)
        compose.onNode(field).assertIsFocused()
    }

    @Test
    fun aSidewaysSwipeAndATapLeaveIt() {
        showLongList()
        compose.onNodeWithTag(LIST).performTouchInput { swipeLeft() }
        compose.onNodeWithTag(LIST).performTouchInput { down(center); up() }
        compose.waitForIdle()
        compose.onNode(field).assertIsFocused()
    }

    /** A touch that stops an animated scroll starts a drag though the finger never moves; one that then moves closes it. */
    @Test
    fun aTouchThatStopsAnAnimatedScrollLeavesIt_untilItMoves() {
        showLongList()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { scope.launch { listState.animateScrollBy(100_000f, tween(10_000, easing = LinearEasing)) } }
        compose.mainClock.advanceTimeBy(200)
        assertTrue("no scroll is running", listState.isScrollInProgress)
        compose.onNodeWithTag(LIST).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(200)
        compose.onNode(field).assertIsFocused()
        compose.onNodeWithTag(LIST).performTouchInput { moveBy(Offset(0f, 200f)) }
        compose.mainClock.advanceTimeBy(200)
        compose.onNode(field).assertIsNotFocused()
        compose.onNodeWithTag(LIST).performTouchInput { up() }
        compose.mainClock.autoAdvance = true
    }

    /** The shared `Patterns/List`: its field is a row of the list, and the trackers and pages built on it follow. */
    @Test
    fun theSharedList() {
        show {
            var search by rememberSaveable { mutableStateOf("") }
            StardewListScreen(FIELD, search, { search = it }, changedCount = 0, onOpenSheet = {}) {
                item(key = "row") { Text("Row") }
            }
        }
        dragClosesTheKeyboard(field)
    }

    /**
     * The shared list's restored position, applied when its rows arrive after the field was focused, is the app's scroll.
     * The field stands above the list here, so the restore cannot take it off the screen.
     */
    @Test
    fun aRestoredPositionLeavesIt() {
        // What a page shows when it is first composed, and after: a recreated page reads its rows late.
        var atFirst = 200
        lateinit var rows: MutableState<Int>
        lateinit var position: StardewListScrollState
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    var typed by rememberSaveable { mutableStateOf("") }
                    rows = remember { mutableStateOf(atFirst) }
                    scope = rememberCoroutineScope()
                    position = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
                    LaunchedEffect(position) { position.restoreWhenRowsArrive() }
                    Column(Modifier.fillMaxSize()) {
                        StardewSearchField(typed, { typed = it }, FIELD)
                        LazyColumn(
                            state = position.list,
                            modifier = Modifier.weight(1f).closesKeyboardOnDrag(position.list.interactionSource),
                        ) {
                            item { Text("Header") }
                            items(rows.value) { Text("Row $it") }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { scope.launch { position.list.scrollToItem(50) } }
        compose.waitForIdle()
        atFirst = 0
        restoration.emulateSavedInstanceStateRestore()
        focusAndType(field)
        assertEquals(0, position.list.firstVisibleItemIndex)
        compose.runOnIdle { rows.value = 200 }
        compose.waitForIdle()
        assertEquals(50, position.list.firstVisibleItemIndex)
        compose.onNode(field).assertIsFocused()
    }

    // The screens with a list or column of their own

    private fun explore() = ExploreDependencies(
        guideData = guideData,
        farmStore = store,
        push = {},
        openItem = {},
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore.create(context),
        sprite = { 0 },
    )

    private fun showExplore(screen: @Composable (ExploreDependencies) -> Unit) {
        val environment = shellTestEnvironment(guideData, store)
        val deps = explore()
        show { WithShellEnvironment(environment) { screen(deps) } }
    }

    @Test
    fun theResourceFinder() {
        showExplore { ResourceFinderScreen(MinesFixtures.tables(), it, ShellTab.Explore) }
        dragClosesTheKeyboard(hasSetTextAction())
        assertTrue(exists(hasTestTag(ResourceFinderTags.SEARCH)))
    }

    /** The field is drawn before the farm's rows are read: reading them must not take it from the player. */
    @Test
    fun theResourceFindersLoadLeavesIt() {
        loadLeavesIt("zzzz", hasTestTag(ResourceFinderTags.NO_RESULTS)) {
            ResourceFinderScreen(MinesFixtures.tables(), it, ShellTab.Explore)
        }
    }

    @Test
    fun theFloorBrowsersLoadLeavesIt() {
        loadLeavesIt("1", hasTestTag(FloorBrowserTags.row(1))) {
            FloorBrowserScreen(MinesFixtures.tables(), it, ShellTab.Explore)
        }
    }

    /** Holds Room's thread while the player focuses the field and types, then lets [loaded] arrive under them. */
    private fun loadLeavesIt(typed: String, loaded: SemanticsMatcher, screen: @Composable (ExploreDependencies) -> Unit) {
        // Built before the hold: it reads the farm and waits for the answer.
        val environment = shellTestEnvironment(guideData, store)
        val deps = explore()
        val release = CountDownLatch(1)
        room.scope(room.io).launch { release.await() }
        try {
            show { WithShellEnvironment(environment) { screen(deps) } }
            focusAndType(hasSetTextAction(), typed)
            assertFalse("the screen had loaded before the field was focused", exists(loaded))
        } finally {
            release.countDown()
        }
        compose.waitUntil(TIMEOUT) { exists(loaded) }
        compose.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun theFloorBrowser() {
        showExplore { FloorBrowserScreen(MinesFixtures.tables(), it, ShellTab.Explore) }
        dragClosesTheKeyboard(hasSetTextAction())
    }

    @Test
    fun theIslandTrader() {
        val source = IslandSource(
            IslandFixtures.tables, store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default), IslandFixtures.names::get,
        )
        showExplore { IslandTraderScreen(source, it) }
        dragClosesTheKeyboard(hasSetTextAction() and hasTestTag(IslandTraderTags.HAVE))
    }

    @Test
    fun theChainCalculator() {
        val environment = shellTestEnvironment(guideData, store)
        val deps = FarmDependencies(
            guideData = guideData,
            farmStore = store,
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { 0 },
        )
        show { WithShellEnvironment(environment) { ChainCalculatorScreen(deps, null) } }
        dragClosesTheKeyboard(hasSetTextAction() and hasTestTag(ChainCalculatorMetric.SEARCH_TAG))
    }

    private fun checklists() = ChecklistsDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = ListDisplayOptionsStore.create(context),
        sprite = { 0 },
        openItem = {},
        push = {},
    )

    @Test
    fun theMaterialsPicker() {
        val deps = checklists()
        show { WithTestShell(store, guideData) { MaterialsPickerScreen(deps) } }
        dragClosesTheKeyboard(hasSetTextAction() and hasTestTag(MaterialsPickerMetric.SEARCH_TAG))
    }

    @Test
    fun theVillagerPagesGifts() {
        val deps = VillagersDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { 0 },
            openItem = {},
        )
        show { VillagerDetailScreen("Abigail", deps, {}, {}, {}) }
        dragClosesTheKeyboard(hasSetTextAction() and hasContentDescription(VillagerDetailStrings.SEARCH_PLACEHOLDER))
    }

    @Test
    fun globalSearchsResults() = searchDrag("pufferfish")

    @Test
    fun globalSearchsNoResultsMessage() = searchDrag("zzzzqqq")

    /** The field stands above the results, as a hub draws it: the drag is on the results' place. */
    private fun searchDrag(query: String) {
        show { SearchScreenForTest(query, SearchTestContent.state(query)) }
        dragClosesTheKeyboard(
            hasSetTextAction(),
            if (query == "pufferfish") {
                hasScrollAction() and hasAnyDescendant(hasContentDescription("Pufferfish, Fish, Item"))
            } else {
                hasTestTag(SearchResultsTags.MESSAGE)
            },
        )
    }

    /** The animal, to-do and note editors draw their fields in this frame. */
    @Test
    fun theEditors() {
        show {
            var typed by rememberSaveable { mutableStateOf("") }
            NotesEditorFrame("Note", farmName = "Home") {
                NotesTextField(typed, { typed = it }, FIELD, singleLine = false, minLines = 4)
            }
        }
        dragClosesTheKeyboard(field)
    }

    /** iOS's chat closes the keyboard when its messages are dragged; the field stands below them. */
    @Test
    fun theAssistantChat() {
        val engine = FakeAssistantEngine { AssistantReplyPayload("ok") }
        val model = AssistantViewModel(SavedStateHandle())
        show { AssistantScreen(model, engine, {}, {}, announce = { _, _ -> }) }
        dragClosesTheKeyboard(hasSetTextAction(), hasTestTag(AssistantTags.MESSAGES))
    }

    private companion object {
        const val FIELD = "Search"
        const val LIST = "list"
        const val TIMEOUT = 10_000L
    }
}
