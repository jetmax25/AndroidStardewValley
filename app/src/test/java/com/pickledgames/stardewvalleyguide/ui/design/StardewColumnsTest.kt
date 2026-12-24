package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.pickledgames.stardewvalleyguide.testing.WideWindows
import com.pickledgames.stardewvalleyguide.testing.enableTalkBack
import com.pickledgames.stardewvalleyguide.testing.talkBackOrder
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-672: the column rule (iOS `StardewListColumnsTests` at `034ccf35`) and the lazy list's grid lines. The window is a
 * tablet's (the split layout); the list is given the width each case needs.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = WideWindows.TABLET)
class StardewColumnsTest {

    @get:Rule
    val compose = createComposeRule()

    private var listWidth by mutableStateOf(1000)
    private var rows by mutableStateOf((0 until 7).toList())
    private var done by mutableStateOf(emptySet<Int>())
    private var helper by mutableStateOf(true)
    private var onPage by mutableStateOf(false)
    /** Which of the two restores the list runs (ASV-693's waits for every row). */
    private var onceReady = false
    private var beforeMeasure = false
    private lateinit var scroll: StardewListScrollState

    // The rule.

    @Test
    fun theRuleGivesColumnsOnARegularWidthAndOneElsewhere() {
        assertEquals(1, StardewColumns.count(390f, regular = false))
        assertEquals("compact is one column at any width", 1, StardewColumns.count(1024f, regular = false))
        assertEquals(3, StardewColumns.count(1024f, regular = true))
        assertEquals(2, StardewColumns.count(874f, regular = true))
        assertEquals(1, StardewColumns.count(514f, regular = true))
        assertEquals(2, StardewColumns.count(1024f, regular = true, maximum = 2))
        assertEquals(1, StardewColumns.count(0f, regular = true))
        assertEquals(1, StardewColumns.count(-10f, regular = true))
        assertEquals(1, StardewColumns.count(Float.POSITIVE_INFINITY, regular = true))
        assertEquals("two columns fit exactly", 2, StardewColumns.count(648f, regular = true))
    }

    @Test
    fun noColumnIsNarrowerThan320AndTheCountIsTheMostThatFit() {
        for (width in 0..1600) {
            val count = StardewColumns.count(width.toFloat(), regular = true)
            assertTrue("$count columns at $width", count in 1..3)
            fun column(n: Int) = (width - (n - 1) * 8f) / n
            if (count >= 2) assertTrue("$count columns at $width", column(count) >= 320f)
            if (count < 3) assertTrue("${count + 1} columns would fit at $width", column(count + 1) < 320f)
        }
    }

    // The list.

    @Composable
    private fun Row(id: Int, subtitle: String? = null) {
        StardewRow(
            title = "Row $id",
            subtitle = subtitle,
            isChecked = id in done,
            onToggle = { done = if (id in done) done - id else done + id },
            modifier = Modifier.stardewRowInset().testTag("row.$id"),
        )
    }

    @Composable
    private fun TestList() {
        val state = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
        scroll = state
        LaunchedEffect(state) {
            when {
                // Unconfined: the restore resumes as the rows' change is applied, before the list is measured again.
                onceReady -> withContext(if (beforeMeasure) Dispatchers.Unconfined else EmptyCoroutineContext) {
                    state.restoreOnceReady { rows.isNotEmpty() }
                }
                else -> state.restoreWhenRowsArrive()
            }
        }
        Box(Modifier.width(listWidth.dp).fillMaxHeight()) {
            StardewColumnsLazyColumn(state, Modifier.fillMaxSize().testTag(LIST)) {
                item(key = "header") { Text("Header") }
                if (helper) {
                    stardewColumnItems(rows, "g", key = { "row.$it" }) { id, _ -> Row(id, if (id == 1) LONG else null) }
                } else {
                    items(rows.size, key = { "row.${rows[it]}" }) { Row(rows[it], if (rows[it] == 1) LONG else null) }
                }
            }
        }
    }

    private fun show(content: @Composable () -> Unit = { TestList() }) {
        compose.setContent { StardewTheme(language = "en") { content() } }
        compose.waitForIdle()
    }

    private fun bounds(id: Int): DpRect = compose.onNodeWithTag("row.$id").getUnclippedBoundsInRoot()

    private fun listTop() = compose.onNodeWithTag(LIST).getUnclippedBoundsInRoot().top

    private fun exists(id: Int) =
        compose.onAllNodes(androidx.compose.ui.test.hasTestTag("row.$id")).fetchSemanticsNodes().isNotEmpty()

    private fun assertNear(message: String, expected: Float, actual: Float) =
        assertEquals(message, expected, actual, 1.5f)

    @Test
    fun rowsFillColumnsALineAtATimeInListOrder_aLineAsTallAsItsTallest() {
        show()
        val all = (0 until 7).map { bounds(it) }
        for (line in listOf(listOf(0, 1, 2), listOf(3, 4, 5))) {
            line.forEach { assertEquals("row $it stands on its line's top", all[line[0]].top, all[it].top) }
            assertTrue(all[line[0]].left < all[line[1]].left && all[line[1]].left < all[line[2]].left)
        }
        assertEquals(3, all.map { it.left }.distinct().size)
        assertNear("the list's edge inset", 8f, all[0].left.value)
        assertNear("the gap between columns", 8f, (all[1].left - all[0].right).value)
        assertNear("the last column ends an inset short", 992f, all[2].right.value)
        all.forEach { assertTrue("no column under 320: ${it.width}", it.width >= 320.dp) }
        assertTrue("row 1 is the tall one", all[1].height > all[0].height)
        assertTrue("the next line starts under the tallest cell", all[3].top >= all[1].bottom)
        assertEquals("row 6 opens the third line", all[0].left, all[6].left)
        assertNear("a short last line keeps the column width", all[0].width.value, all[6].width.value)
        // The order the semantics tree gives is the list's order, and the list's order is row-major.
        val order = compose.onAllNodes(
            androidx.compose.ui.test.SemanticsMatcher("a row") { node ->
                node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { null }
                    ?.startsWith("row.") == true
            },
        ).fetchSemanticsNodes().map { it.boundsInRoot.top to it.boundsInRoot.left }
        assertEquals(order.sortedWith(compareBy({ it.first }, { it.second })), order)
    }

    @Test
    fun keysNeverRepeatAndStayWhenRowsAreTickedHiddenOrAdded() {
        show()
        fun keys() = compose.runOnIdle { scroll.list.layoutInfo.visibleItemsInfo.map { it.key } }
        val before = keys()
        assertEquals(listOf("header", "stardew.columns.g.0", "stardew.columns.g.1", "stardew.columns.g.2"), before)
        compose.runOnIdle { done = setOf(1) }
        assertEquals("a tick keeps every key", before, keys())
        compose.runOnIdle { rows = rows - 1 }
        assertEquals("a hidden row keeps the lines' keys", before.dropLast(1), keys())
        compose.runOnIdle { rows = listOf(100) + rows }
        assertEquals("an added row keeps them too", before, keys())
    }

    @Test
    fun aTickDoesNotMoveItsRow() {
        show()
        val before = bounds(4)
        assertTrue("row 4 stands in the second column", before.left > bounds(3).left)
        compose.runOnIdle { done = setOf(4) }
        compose.waitForIdle()
        assertEquals(before, bounds(4))
    }

    @Test
    fun oneColumnDrawsPixelForPixelWhatThePlainListDraws() {
        for (width in listOf(400, 655)) {
            listWidth = width
            helper = false
            if (width == 400) show() else compose.waitForIdle()
            val plain = pixels()
            compose.runOnIdle { helper = true }
            compose.waitForIdle()
            assertArrayEquals("one column at $width dp", plain, pixels())
        }
    }

    private fun pixels(): IntArray {
        val image = compose.onRoot().captureToImage().toPixelMap()
        return image.buffer.copyOf()
    }

    @Test
    fun oneColumnKeepsTheItemsKeys() {
        listWidth = 400
        show()
        assertEquals(
            listOf("header", "row.0", "row.1", "row.2"),
            compose.runOnIdle { scroll.list.layoutInfo.visibleItemsInfo.take(4).map { it.key } },
        )
    }

    // Scroll position across layouts. In one column row 60 is item 61; in three it is in item 21.

    private fun assertRow60AtTheTop(message: String) {
        compose.waitUntil(5_000) { exists(60) }
        compose.waitForIdle()
        val offset = (bounds(60).top - listTop()).value
        assertTrue("$message: row 60 is ${offset}dp from the top", offset in 0f..8f)
    }

    private fun aWidthChangeKeepsTheRows(from: Int, to: Int) {
        rows = (0 until 200).toList()
        listWidth = from
        show()
        compose.onNodeWithTag(LIST).performScrollToIndex(if (from < 656) 61 else 21)
        assertRow60AtTheTop("before")
        compose.runOnIdle { listWidth = to }
        compose.waitForIdle()
        assertRow60AtTheTop("after the width changed from $from to $to")
    }

    @Test
    fun aListNarrowedOnScreenToOneColumnKeepsItsRows() = aWidthChangeKeepsTheRows(1000, 400)

    @Test
    fun aListWidenedOnScreenToThreeColumnsKeepsItsRows() = aWidthChangeKeepsTheRows(400, 1000)

    /** A detail column opening beside the list and closing again (ASV-671): 874 dp of two columns to 514 of one. */
    @Test
    fun aDetailOpeningAndClosingBesideTheListKeepsTheRowAtTheTop() {
        rows = (0 until 200).toList()
        listWidth = 874
        show()
        compose.onNodeWithTag(LIST).performScrollToIndex(31)
        assertRow60AtTheTop("two columns")
        assertEquals("row 61 stands beside it", bounds(60).top, bounds(61).top)
        repeat(2) {
            compose.runOnIdle { listWidth = 514 }
            assertRow60AtTheTop("opened")
            assertTrue("one column", bounds(61).top >= bounds(60).bottom)
            compose.runOnIdle { listWidth = 874 }
            assertRow60AtTheTop("closed")
            assertEquals("two columns again", bounds(60).top, bounds(61).top)
        }
    }

    private fun aRestoreAcrossLayoutsKeepsTheRows(from: Int, to: Int, late: Boolean = false) {
        rows = (0 until 200).toList()
        listWidth = from
        show {
            val holder = rememberSaveableStateHolder()
            if (onPage) Text("A page") else holder.SaveableStateProvider("list") { TestList() }
        }
        compose.onNodeWithTag(LIST).performScrollToIndex(if (from < 656) 61 else 21)
        assertRow60AtTheTop("before")
        compose.runOnIdle { onPage = true }
        compose.waitForIdle()
        compose.runOnIdle {
            listWidth = to
            if (late) rows = emptyList()
            onPage = false
        }
        compose.waitForIdle()
        if (late) {
            compose.runOnIdle {
                rows = (0 until 200).toList()
                // Applied here, so an unconfined restore resumes now, before a frame measures the list.
                Snapshot.sendApplyNotifications()
            }
        }
        compose.waitForIdle()
        assertRow60AtTheTop("restored from $from into $to")
    }

    @Test
    fun aPlaceSavedInThreeColumnsIsRestoredInOne() = aRestoreAcrossLayoutsKeepsTheRows(1000, 400)

    @Test
    fun aPlaceSavedInOneColumnIsRestoredInThree() = aRestoreAcrossLayoutsKeepsTheRows(400, 1000)

    @Test
    fun rowsThatArriveLateAreRestoredAcrossLayouts() = aRestoreAcrossLayoutsKeepsTheRows(400, 1000, late = true)

    @Test
    fun aPageThatWaitsForEveryRowRestoresIntoColumns() {
        onceReady = true
        aRestoreAcrossLayoutsKeepsTheRows(400, 1000, late = true)
    }

    @Test
    fun aPageThatWaitsForEveryRowAndHasThemAtOnceRestoresIntoColumns() {
        onceReady = true
        aRestoreAcrossLayoutsKeepsTheRows(400, 1000)
    }

    /** The restore resumes before any frame measures the rows that just arrived, and still counts them. */
    @Test
    fun aRestoreThatRunsBeforeTheListIsMeasuredStillFindsItsRow() {
        onceReady = true
        beforeMeasure = true
        aRestoreAcrossLayoutsKeepsTheRows(400, 1000, late = true)
    }

    /** A list with no rows in columns (tiles) keeps its offset when its width changes the column count. */
    @Test
    fun aListWithNoColumnRowsKeepsItsOffsetWhenItsWidthChanges() {
        show {
            val state = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
            scroll = state
            Box(Modifier.width(listWidth.dp).fillMaxHeight()) {
                StardewColumnsLazyColumn(state, Modifier.fillMaxSize()) {
                    items(50) { Box(Modifier.height(100.dp).fillMaxWidth()) }
                }
            }
        }
        compose.runOnIdle { runBlocking { scroll.list.scrollToItem(6, 88) } }
        compose.waitForIdle()
        compose.runOnIdle { listWidth = 514 }
        compose.waitForIdle()
        assertEquals(6 to 88, compose.runOnIdle { scroll.list.firstVisibleItemIndex to scroll.list.firstVisibleItemScrollOffset })
    }

    /** Removing a row above moves a swiped-open row to another line, where its Delete is still shown. */
    @Test
    fun aSwipedOpenRowStaysOpenWhenItChangesLine() {
        listWidth = 874
        show {
            val state = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
            Box(Modifier.width(listWidth.dp).fillMaxHeight()) {
                StardewColumnsLazyColumn(state, Modifier.fillMaxSize()) {
                    stardewColumnItems(rows, "n", key = { "n.$it" }) { id, _ ->
                        StardewRemovableRow(
                            "Delete",
                            onRemove = {},
                            modifier = Modifier.testTag("row.$id"),
                            swipe = true,
                            swipeTag = "delete.$id",
                        ) { actions -> StardewRow("Note $id", actions = actions) }
                    }
                }
            }
        }
        compose.onNodeWithTag("row.2").performTouchInput { swipe(Offset(centerX + 80f, centerY), Offset(8f, centerY), 200) }
        compose.onNodeWithTag("delete.2").assertExists()
        compose.runOnIdle { rows = rows - 0 }
        compose.waitForIdle()
        compose.onNodeWithTag("delete.2").assertExists()
    }

    /** A cell of two stops is read whole, then the cell beside it. */
    @Test
    fun talkBackReadsACellBeforeTheOneBesideIt() {
        enableTalkBack()
        lateinit var host: View
        show {
            host = LocalView.current
            val state = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
            Box(Modifier.width(874.dp).fillMaxHeight()) {
                StardewColumnsLazyColumn(state, Modifier.fillMaxSize()) {
                    stardewColumnItems(listOf(0, 1, 2), "g", key = { "cell.$it" }) { id, _ ->
                        Column {
                            StardewRow("Top $id", Modifier.stardewRowInset())
                            StardewRow("Bottom $id", Modifier.stardewRowInset())
                        }
                    }
                }
            }
        }
        assertEquals(
            listOf("Top 0", "Bottom 0", "Top 1", "Bottom 1", "Top 2", "Bottom 2"),
            compose.talkBackOrder(host).filter { it.startsWith("Top") || it.startsWith("Bottom") },
        )
    }

    @Test
    fun aListCountsItsItemsInOneColumnUnits() {
        rows = (0 until 7).toList()
        show()
        assertEquals(listOf(1, 3, 3, 1), compose.runOnIdle { scroll.columns.units })
        assertEquals(4, scroll.columns.unitOf(2))
        assertEquals(2, scroll.columns.lazyIndexOf(4))
        assertEquals(2, scroll.columns.lazyIndexOf(6))
        assertEquals("past the end, one item each", 5, scroll.columns.lazyIndexOf(9))
    }

    // Large text in German at the narrowest column: a cell takes its natural height, so nothing is cut.

    @Test
    @Config(qualifiers = "w1194dp-h3000dp-xhdpi")
    fun largeGermanTextAt320DpPerColumnIsNotCut() {
        val names = listOf(
            "Gemeinschaftszentrum-Wiederherstellungsbündel" to "Sommer · Regenwetter · Gebirgssee, Waldteich und Fluss",
            "Vorratskammer" to "Noch nicht gespendet",
            "Schwertfisch" to "Frühling, Sommer, Herbst und Winter · 06:00 bis 02:00 Uhr",
            "Silberbarren" to "Schmelzofen: 5 Silbererz und 1 Kohle",
        )
        show {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                Box(Modifier.width(664.dp)) {
                    val state = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
                    Column {
                        // Each row alone at a column's width, then the same rows in the grid.
                        Column(Modifier.width(336.dp)) {
                            names.forEachIndexed { i, (title, subtitle) ->
                                StardewRow(title, Modifier.stardewRowInset().testTag("alone.$i"), subtitle)
                            }
                        }
                        StardewColumnsLazyColumn(state, Modifier.fillMaxSize()) {
                            stardewColumnItems(names.indices.toList(), "de", key = { it }) { i, _ ->
                                StardewRow(names[i].first, Modifier.stardewRowInset().testTag("row.$i"), names[i].second)
                            }
                        }
                    }
                }
            }
        }
        names.indices.forEach { i ->
            val alone = compose.onNodeWithTag("alone.$i").getUnclippedBoundsInRoot()
            val cell = bounds(i)
            assertNear("row $i is a 320 dp column", 320f, cell.width.value)
            assertNear("row $i is as tall as it is alone", alone.height.value, cell.height.value)
        }
        assertEquals("two columns", bounds(0).top, bounds(1).top)
    }

    @Test
    fun aGridThatIsNotLazyHonoursItsMaximum() {
        show {
            Box(Modifier.width(1100.dp)) {
                Column {
                    StardewColumnsGrid(inset = 0.dp, maximum = 2) {
                        (0 until 3).forEach { Row(it) }
                    }
                }
            }
        }
        assertEquals(bounds(0).top, bounds(1).top)
        assertEquals("the third starts the second line", bounds(0).left, bounds(2).left)
        assertTrue(bounds(2).top >= bounds(0).bottom)
    }

    @Test
    @Config(qualifiers = WideWindows.PHONE_LANDSCAPE)
    fun aWideWindowTooShortForTheSplitLayoutHasOneColumn() {
        listWidth = 900
        show()
        assertTrue(bounds(1).top >= bounds(0).bottom)
    }

    private companion object {
        const val LIST = "columns.list"
        const val LONG = "A second line long enough to wrap onto two lines inside a column of the grid, and then some more words"
    }
}
