package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-332: a list keeps its scroll position on Back even when its rows arrive after the screen (iOS keeps a table's
 * offset across a push and pop). The push and pop are a [rememberSaveableStateHolder] swapping the list for a page and
 * back, as Navigation's back stack does; each time the list comes back its rows arrive one frame after composition.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h800dp")
class ListScrollRestoreTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var store: ListDisplayOptionsStore
    private var onPage by mutableStateOf(false)

    /** Whether the list's rows may arrive; off, [LateList] draws its header alone, as a list does while it loads. */
    private var rowsArrive by mutableStateOf(true)

    /** Whether the rows are there on the list's first frame (a list that waits for its data before it draws). */
    private var rowsOnFirstFrame by mutableStateOf(false)

    /** How many rows the list has when they arrive. */
    private var rowCount by mutableStateOf(100)

    private data class Row(override val id: String, override val title: String) : TrackerRow {
        override val isCompleted: Boolean = false
        override val subtitle: String? = null
        override val sectionTitle: String? = null
        override val relevantNow: Boolean? = null
        override val linkedItemId: String? = null
        override val trailingText: String? = null
        override val badge: String? = null
        override val isToggleable: Boolean = true
        override val inGameOrder: Int get() = id.toInt()
    }


    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = ListDisplayOptionsStore(preferences)
    }

    /**
     * The list, whose [rowCount] rows arrive one frame after it is composed, as a list loading on composition; not while
     * [rowsArrive] is off. Until then it draws its header alone, as every app list that loads does (no plank, no empty
     * row). With [rowsOnFirstFrame] the rows are there at once. A later change to [rowCount] changes them at once.
     */
    @Composable
    private fun LateList() {
        var loaded by remember { mutableStateOf(rowsOnFirstFrame) }
        LaunchedEffect(rowsArrive) {
            if (rowsArrive) {
                withFrameNanos { }
                loaded = true
            }
        }
        val rows = remember(loaded, rowCount) { if (loaded) (1..rowCount).map { Row("$it", "Row $it") } else emptyList() }
        val menu = remember { trackerMenu(LIST_ID, store, rows = { rows }) }
        StardewTrackerList(
            listId = LIST_ID,
            rows = rows,
            menu = menu,
            placeholder = "Search rows",
            search = "",
            onSearchChange = {},
            progressTitle = if (loaded) "Rows" else null,
            onToggle = {},
            modifier = Modifier.fillMaxSize().testTag(LIST_TAG),
        )
    }

    private fun show() {
        compose.setContent {
            val holder = rememberSaveableStateHolder()
            StardewTheme(language = "en") {
                if (onPage) {
                    holder.SaveableStateProvider("page") { Text("A page") }
                } else {
                    holder.SaveableStateProvider("list") { LateList() }
                }
            }
        }
    }

    private fun row(id: String) = compose.onNodeWithTag(StardewTrackerListMetric.rowTag(LIST_ID, id))

    private fun rowTop(id: String) = row(id).getUnclippedBoundsInRoot().top

    private fun hasRowTag(id: String) = hasTestTag(StardewTrackerListMetric.rowTag(LIST_ID, id))

    private fun isShown(id: String) = compose.onAllNodes(hasRowTag(id)).fetchSemanticsNodes().isNotEmpty()

    private fun scrollRow40ToTheTop(): Dp {
        show()
        compose.waitUntil(5_000) { isShown("1") }
        // The header, the progress plank, then row 1: row 40 is item 41.
        compose.onNodeWithTag(LIST_TAG).performScrollToIndex(41)
        val top = rowTop("40")
        // At the top: the row's own 1dp edge inset below the list's.
        assertTrue("row 40 is at the top before the push", top - listTop() in 0.dp..StardewSpace.s)
        return top
    }

    /** The list's item count, from its collection semantics. */
    private fun itemCount(): Int =
        compose.onNodeWithTag(LIST_TAG).fetchSemanticsNode().config[SemanticsProperties.CollectionInfo].rowCount

    private fun listTop() = compose.onNodeWithTag(LIST_TAG).getUnclippedBoundsInRoot().top

    private fun push() {
        compose.runOnIdle { onPage = true }
        compose.onNodeWithText("A page").assertExists()
    }

    private fun pop() {
        compose.runOnIdle { onPage = false }
        compose.waitUntil(5_000) { isShown("40") }
        compose.waitForIdle()
    }

    @Test
    fun scrolledToRow40_pushedAndPopped_showsRow40AtTheTop() {
        val top = scrollRow40ToTheTop()
        push()
        pop()
        assertEquals("row 40 is at the top after Back", top, rowTop("40"))
        // Applied once: afterwards the list stays where the player puts it.
        compose.onNodeWithTag(LIST_TAG).performScrollToIndex(2)
        compose.waitForIdle()
        assertEquals("row 1 where row 40 was", top, rowTop("1"))
    }

    /** Back to the list with its rows held back: it composes and measures on its placeholder alone. */
    private fun popWithoutRows() {
        compose.runOnIdle { rowsArrive = false }
        compose.runOnIdle { onPage = false }
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Search rows")).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        assertEquals("the rows have not arrived", false, isShown("1") || isShown("40"))
        assertEquals("the header alone", 1, itemCount())
    }

    @Test
    fun pushedAgainBeforeTheRowsArrive_stillComesBackToRow40() {
        val top = scrollRow40ToTheTop()
        push()
        // Back, measured without rows (its index clamped to the placeholder), then a page again: the save must keep row 40.
        popWithoutRows()
        push()
        compose.runOnIdle { rowsArrive = true }
        pop()
        assertEquals("row 40 is at the top after the second Back", top, rowTop("40"))
    }

    @Test
    fun aScrollBeforeTheRowsArrive_dropsTheRestore() {
        scrollRow40ToTheTop()
        push()
        popWithoutRows()
        compose.onNodeWithTag(LIST_TAG).performTouchInput { swipeUp() }
        compose.waitForIdle()
        compose.runOnIdle { rowsArrive = true }
        compose.waitUntil(5_000) { isShown("1") }
        compose.waitForIdle()
        assertEquals("the list stays at its top", false, isShown("40"))
        assertEquals(true, isShown("1"))
    }

    /** Back over a list cut to 30 rows while its page was open, then grown to 100 with no scroll. */
    private fun backShorterThenGrow() {
        scrollRow40ToTheTop()
        push()
        compose.runOnIdle { rowCount = 30 }
        compose.runOnIdle { onPage = false }
        compose.waitUntil(5_000) { isShown("30") }
        compose.waitForIdle()
        // Clamped to its last rows, as a table clamps its offset: row 30 on screen, row 1 and the header above it.
        row("30").assertIsDisplayed()
        assertEquals("clamped, not back at the top", false, isShown("1"))
        // Then it grows back with no scroll (a pill tap, "Show completed"): it does not jump to row 40.
        compose.runOnIdle { rowCount = 100 }
        compose.waitForIdle()
        assertEquals("no jump to row 40", false, isShown("40"))
        row("30").assertIsDisplayed()
    }

    @Test
    fun shorterOnBack_thenGrowing_staysPut() = backShorterThenGrow()

    @Test
    fun rowsOnTheFirstFrame_shorterOnBack_thenGrowing_staysPut() {
        rowsOnFirstFrame = true
        backShorterThenGrow()
    }

    /**
     * Rows that are ready at once wait for the list's first measure, when its columns are counted (ASV-673): else row 40
     * of a wide window is looked for at lazy item 40, which holds row 120.
     */
    @Test
    @Config(qualifiers = "w1194dp-h800dp")
    fun readyBeforeTheListIsMeasured_findsTheRowInItsColumns() {
        // Saved in one column: lazy item 40, row 40.
        val state = StardewListScrollState(index = 40, offset = 0)
        var drawn by mutableStateOf(false)
        compose.setContent {
            LaunchedEffect(state) { state.restoreOnceReady { true } }
            if (drawn) {
                StardewColumnsLazyColumn(state, Modifier.fillMaxSize()) {
                    stardewColumnItems((0 until 200).toList(), "rows", key = { it }) { row, _ -> Text("Row $row") }
                }
            }
        }
        compose.waitForIdle()
        assertTrue("held while the list is not measured", state.pending != null)
        compose.runOnIdle { drawn = true }
        compose.waitForIdle()
        compose.onNodeWithText("Row 40").assertIsDisplayed()
        compose.onNodeWithText("Row 30").assertDoesNotExist()
    }

    /** An item that wraps to half its height keeps the same share of itself above the top edge (ASV-673). */
    @Test
    fun aShorterItem_keepsItsShareAboveTheTopEdge() {
        val state = StardewListScrollState(index = 2, offset = 150, unit = 2, height = 200)
        compose.setContent {
            LaunchedEffect(state) { state.restoreOnceReady { true } }
            val side = with(LocalDensity.current) { 100.toDp() }
            LazyColumn(state = state.list, modifier = Modifier.fillMaxSize()) {
                items(100) { Box(Modifier.fillMaxWidth().height(side)) }
            }
        }
        compose.waitForIdle()
        assertEquals(2, state.list.firstVisibleItemIndex)
        assertEquals(75, state.list.firstVisibleItemScrollOffset)
    }

    @Test
    fun aNewList_startsAtTheTop() {
        show()
        compose.waitUntil(5_000) { isShown("1") }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Search rows").assertExists()
        assertEquals(false, isShown("40"))
    }

    private companion object {
        const val LIST_ID = "scroll-restore"
        const val LIST_TAG = "scroll-restore.list"
    }
}
