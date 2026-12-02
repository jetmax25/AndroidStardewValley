package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-242: the tracker list screen (iOS `TrackerListView`, tests `TrackerListViewTests.swift` at `034ccf35`) over the
 * iOS `#Preview` rows: the progress plank counts every row, a row's taps go to its detail, else its item, else its box,
 * a row with no box offers no "Mark done", and the empty state's way out is a display choice only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w420dp-h1400dp-xhdpi")
class StardewTrackerListTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var preferences: SharedPreferences
    private lateinit var store: ListDisplayOptionsStore

    private val toggled = mutableListOf<String>()
    private val opened = mutableListOf<String>()
    private val openedItems = mutableListOf<String>()

    private data class Row(
        override val id: String,
        override val title: String,
        override val isCompleted: Boolean = false,
        override val subtitle: String? = null,
        override val sectionTitle: String? = null,
        override val relevantNow: Boolean? = null,
        override val linkedItemId: String? = null,
        override val trailingText: String? = null,
        override val badge: String? = null,
        override val isToggleable: Boolean = true,
    ) : TrackerRow {
        override val inGameOrder: Int get() = id.toInt()
    }

    /** iOS `TrackerListView.swift:252-263`: rows 1, 4 and 9 done. */
    private val previewRows = listOf(
        Row("1", "Coop", isCompleted = true, subtitle = "4,000g", sectionTitle = "Buildings"),
        Row("2", "Big Coop", subtitle = "10,000g", sectionTitle = "Buildings", relevantNow = true),
        Row("3", "Deluxe Coop", sectionTitle = "Buildings", relevantNow = false),
        Row("4", "Barn", isCompleted = true, subtitle = "6,000g", sectionTitle = "Buildings"),
        Row("5", "Silo", sectionTitle = "Buildings", linkedItemId = "(O)178"),
        Row("6", "Copper Axe", sectionTitle = "Tools", linkedItemId = "(T)CopperAxe"),
        Row("7", "Steel Axe", sectionTitle = "Tools"),
        Row("8", "Ship 15 crops", sectionTitle = "Achievements", trailingText = "24 / 30", badge = "Computed"),
        Row("9", "Kitchen", isCompleted = true, sectionTitle = "Renovations"),
        Row("10", "Cellar", sectionTitle = "Renovations"),
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = ListDisplayOptionsStore(preferences)
    }

    private fun show(
        rows: List<Row> = previewRows,
        onOpen: ((String) -> Unit)? = null,
        onOpenItem: ((String) -> Unit)? = { openedItems += it },
        initialSearch: String = "",
    ) {
        val menu = trackerMenu(LIST_ID, store, rows = { rows })
        compose.setContent {
            var search by remember { mutableStateOf(initialSearch) }
            StardewTheme(language = "en") {
                StardewTrackerList(
                    listId = LIST_ID,
                    rows = rows,
                    menu = menu,
                    placeholder = "Search buildings",
                    search = search,
                    onSearchChange = { search = it },
                    progressTitle = "Buildings",
                    onToggle = { toggled += it },
                    onOpen = onOpen,
                    onOpenItem = onOpenItem,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    private fun row(id: String): SemanticsNodeInteraction = compose.onNodeWithTag(StardewTrackerListMetric.rowTag(LIST_ID, id))

    private fun SemanticsNodeInteraction.actionLabels(): List<String> =
        fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    @Test
    fun plank_countsEveryRow_shownOrNot() {
        show()
        compose.onNodeWithContentDescription("Buildings, 3 of 10").assertExists()
        // "Relevant now" is on by default: Deluxe Coop (not relevant) is hidden, still counted.
        row("3").assertDoesNotExist()
        listOf("Buildings", "Tools", "Achievements", "Renovations").forEach {
            compose.onNodeWithContentDescription(it).assertExists()
        }
    }

    @Test
    fun row_readsSubtitleThenBadge_andTheTrailingFigure() {
        show()
        val label = row("8").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()
        assertEquals("Ship 15 crops, Computed, 24 / 30", label)
    }

    @Test
    fun nonToggleableRow_hasNoBox_andNoMarkDone() {
        show(rows = listOf(Row("1", "Coop", isToggleable = false, sectionTitle = "Buildings"), Row("2", "Barn")))
        val plain = row("1").fetchSemanticsNode().config
        assertNull("no box: no Done / Not done", plain.getOrNull(SemanticsProperties.StateDescription))
        assertNull("no Mark done", plain.getOrNull(SemanticsActions.CustomActions))
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), row("2").actionLabels())
        assertEquals(StardewComponentStrings.NOT_DONE, row("2").fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    @Test
    fun linkedItemRow_offersOpenTitle_afterMarkDone() {
        show()
        assertEquals(listOf(StardewComponentStrings.MARK_DONE, "Open Silo"), row("5").actionLabels())
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), row("7").actionLabels())
        val open = row("5").fetchSemanticsNode().config[SemanticsActions.CustomActions].last()
        open.action()
        assertEquals(listOf("(O)178"), openedItems)
        assertTrue("never a completion write", toggled.isEmpty())
    }

    @Test
    fun rowTap_withOnOpen_opensTheRowsDetail() {
        show(onOpen = { opened += it })
        row("5").performClick()
        row("7").performClick()
        assertEquals(listOf("5", "7"), opened)
        assertTrue(openedItems.isEmpty())
        assertTrue(toggled.isEmpty())
    }

    @Test
    fun rowTap_withOnlyALinkedItem_opensTheItem_elseToggles() {
        show()
        row("6").performClick()
        assertEquals(listOf("(T)CopperAxe"), openedItems)
        assertTrue(toggled.isEmpty())
        row("7").performClick()
        assertEquals(listOf("7"), toggled)
    }

    @Test
    fun rowTap_withNoItemOpener_toggles() {
        show(onOpenItem = null)
        row("5").performClick()
        assertEquals(listOf("5"), toggled)
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), row("5").actionLabels())
    }

    @Test
    fun emptyStateWithNoSearch_turnsRelevantNowOff() {
        val rows = listOf(
            Row("1", "Coop", sectionTitle = "Buildings", relevantNow = false),
            Row("2", "Barn", sectionTitle = "Buildings", relevantNow = false),
        )
        show(rows = rows)
        row("1").assertDoesNotExist()
        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).performClick()
        assertEquals(TrackerListState.RELEVANT_NOW_OFF, store.options(LIST_ID).extras[TrackerListState.RELEVANT_NOW_EXTRA])
        row("1").assertExists()
        row("2").assertExists()
        compose.onNodeWithContentDescription("Buildings, 0 of 2").assertExists()
        assertTrue("never a completion write", toggled.isEmpty())
    }

    @Test
    fun emptyStateWithASearch_clearsTheSearch_andSavesNothing() {
        show(initialSearch = "zzz")
        compose.onAllNodesWithText(StardewComponentStrings.NO_MATCHES).assertCountEquals(1)
        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).performClick()
        row("1").assertExists()
        assertNull("no choice saved", preferences.getString(LIST_ID, null))
    }

    /**
     * A list drawn before its rows load, with "Relevant now: Off" saved: the menu offers "Relevant now" only once some
     * row has a relevance, so the button counts it once the rows arrive, though no saved option changed (review of
     * PR #125: a layout remembered on the options kept "Sort & filter" with no count).
     */
    @Test
    fun sortAndFilterCount_followsTheRows_notOnlyTheOptions() {
        store.save(ListDisplayOptions().withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF), LIST_ID)
        var rows by mutableStateOf(emptyList<Row>())
        val menu = trackerMenu(LIST_ID, store, rows = { rows })
        compose.setContent {
            StardewTheme(language = "en") {
                StardewTrackerList(
                    listId = LIST_ID,
                    rows = rows,
                    menu = menu,
                    placeholder = "Search buildings",
                    search = "",
                    onSearchChange = {},
                    progressTitle = "Buildings",
                    onToggle = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        val button = compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER)
        assertNull("no row yet: no Relevant now section", button.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))

        rows = previewRows
        compose.waitForIdle()
        assertEquals("Sort & filter · 1", StardewComponentStrings.sortAndFilter(menu.layout().changedCount))
        assertEquals("1", button.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        row("3").assertExists()
    }

    /**
     * ASV-331: a session filter the feature keeps outside the menu (Crafting's "Learned only" shape). Changing it and
     * calling `menu.refresh()` redraws "Sort & filter · n" though neither the saved options nor the rows changed (the old
     * layout, worked out on each draw, waited for the rows to change).
     */
    @Test
    fun sortAndFilterCount_followsASessionFilter_onTheMenusRefresh() {
        var learnedOnly = false
        val learned = { menu: ListDisplayOptionsMenu ->
            ListDisplayOptionsMenu.Section(
                title = "Learned",
                choices = listOf(
                    ListDisplayOptionsMenu.Choice("Any", isOn = !learnedOnly, isDefault = true) { learnedOnly = false; menu.refresh() },
                    ListDisplayOptionsMenu.Choice("Learned only", isOn = learnedOnly) { learnedOnly = true; menu.refresh() },
                ),
            )
        }
        val menu = trackerMenu(LIST_ID, store, rows = { previewRows }, extraSections = { listOf(learned(it)) })
        compose.setContent {
            StardewTheme(language = "en") {
                StardewTrackerList(
                    listId = LIST_ID,
                    rows = previewRows,
                    menu = menu,
                    placeholder = "Search buildings",
                    search = "",
                    onSearchChange = {},
                    progressTitle = "Buildings",
                    onToggle = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        val button = compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER)
        assertNull(button.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))

        compose.runOnIdle {
            learnedOnly = true
            menu.refresh()
        }
        compose.waitForIdle()

        assertEquals("1", button.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        assertNull("a session filter writes nothing", preferences.getString(LIST_ID, null))
    }

    private companion object {
        const val LIST_ID = "preview"
    }
}
