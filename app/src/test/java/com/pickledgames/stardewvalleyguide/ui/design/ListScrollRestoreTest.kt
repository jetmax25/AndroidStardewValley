package com.pickledgames.stardewvalleyguide.ui.design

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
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

    private val allRows = (1..100).map { Row("$it", "Row $it") }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = ListDisplayOptionsStore(preferences)
    }

    /** The list, whose rows (none at first) arrive one frame after it is composed, as a list loading on composition. */
    @Composable
    private fun LateList() {
        var rows by remember { mutableStateOf(emptyList<Row>()) }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            rows = allRows
        }
        val menu = remember { trackerMenu(LIST_ID, store, rows = { rows }) }
        StardewTrackerList(
            listId = LIST_ID,
            rows = rows,
            menu = menu,
            placeholder = "Search rows",
            search = "",
            onSearchChange = {},
            progressTitle = "Rows",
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

    @Test
    fun pushedAgainBeforeTheRowsArrive_stillComesBackToRow40() {
        val top = scrollRow40ToTheTop()
        push()
        // Back, then a push again in the very next frame: the list is composed without its rows and never gets them.
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { onPage = false }
        compose.mainClock.advanceTimeByFrame()
        assertEquals("the rows have not arrived", false, isShown("1") || isShown("40"))
        compose.runOnUiThread { onPage = true }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("A page").assertExists()
        pop()
        assertEquals("row 40 is at the top after the second Back", top, rowTop("40"))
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
