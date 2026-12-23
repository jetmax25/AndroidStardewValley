package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * ASV-568: [PrepChecklistModel] over a Room [FarmStore] and iOS's two-category fixture. Ports the seven prep cases of
 * iOS `MinesFinderPrepScreenTests.swift` (at `034ccf35`) by name; `testRemovingACustomLineClearsItsCheckThroughTheEditStore`
 * without its check-off count, as `removingACustomLineClearsItsCheck` (that the removal reports no check-off is
 * `MinesPrepChecklistTest.removingACheckedCustomLineReportsNoCheckOff`'s).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PrepChecklistModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("prep-model-test-farm", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences("prep-model-test-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val displayOptions = ListDisplayOptionsStore(listPreferences)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm: Long = timed { store.createFarm("A", FarmType.Standard) }
    private val opened = mutableListOf<String>()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun model(): PrepChecklistModel = PrepChecklistModel(
        categories = PREP, itemName = NAMES::get, store = store, farm = store.currentFarm(),
        player = ChecklistPlayer.HOST, displayOptions = displayOptions, scope = room.scope(Dispatchers.Default),
    ).also { prep ->
        prep.openItem = { opened += it }
        prep.awaitLoaded()
    }

    /** Waits (bounded, idling the main looper, which carries the farm selection) until [actual] is [expected]. */
    private fun <T> PrepChecklistModel.await(expected: T, message: String = "", actual: (PrepChecklistState) -> T) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (actual(state.value) != expected && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(message, expected, actual(state.value))
    }

    private fun PrepChecklistModel.awaitLoaded() = await(true) { it.isLoaded }

    private fun PrepChecklistModel.row(title: String): PrepChecklistModel.Row =
        checkNotNull(state.value.sections.flatMap { it.rows }.firstOrNull { it.title == title }) { "no row $title" }

    private fun rowOrNull(title: String, state: PrepChecklistState) =
        state.sections.flatMap { it.rows }.firstOrNull { it.title == title }

    /** The row's box, then waits until the list shows the write (the row flipped, or hidden). */
    private fun PrepChecklistModel.toggle(title: String) {
        val before = row(title)
        timed { toggle(before) }
        await(true, "the box did not land: $title") { rowOrNull(title, it)?.isChecked != before.isChecked }
    }

    private fun PrepChecklistModel.add(line: String): Boolean {
        val added = timed { addCustomItem(line) }
        await(true) { s -> s.sections.last().rows.any { it.title == line.trim() } || !added }
        return added
    }

    private fun PrepChecklistModel.select(section: String, choice: String) =
        menu.sections.first { it.title == section }.choices.first { it.title == choice }.select()

    private fun completed(id: String) =
        timed { store.slots(farm, CaveGuideDomains.MINES_PREP, id).completed }

    private fun checkedRows(state: PrepChecklistState) = state.sections.flatMap { it.rows }.filter { it.isChecked }

    @Test
    fun prepChecksPersistTheSameDayClearOnTheDayAdvanceAndCustomLinesSurvive() {
        DailyDomainRegistrations.registerAll()
        val prep = model()
        assertEquals("categories in in-game order", listOf("Food", "Bombs", "Your items"),
            prep.state.value.sections.map { it.title })
        assertEquals(listOf("Salad", "Bread", "Cherry Bomb"), prep.state.value.shownTitles)

        assertTrue(prep.add("Torch"))
        assertFalse("a line already listed is not added twice", prep.add(" Torch "))
        prep.toggle("Bread")
        prep.toggle("Torch")
        assertTrue("the box did not write the store", completed("item.(O)1"))
        assertTrue(completed("custom.Torch"))

        val again = model()
        again.await(true, "a check did not survive a new screen") { s -> s.shownTitles.contains("Torch") }
        assertEquals(true, again.row("Bread").isChecked)
        assertEquals(true, again.row("Torch").isChecked)
        assertEquals(false, again.row("Salad").isChecked)

        // The app's day advance: the daily domains cleared, then the farm's new date.
        timed { store.advanceDay(farm) }
        again.await(emptyList(), "the day advance left a check") { checkedRows(it) }
        assertEquals("the custom line did not survive the day", listOf("Torch"),
            again.state.value.sections.last().rows.map { it.title })
        assertEquals(listOf("Salad", "Bread", "Cherry Bomb", "Torch"), model().state.value.shownTitles)
    }

    @Test
    fun resetClearsChecksAtOnceAndKeepsCustomLines() {
        val prep = model()
        prep.add("Torch")
        prep.toggle("Salad")
        prep.toggle("Torch")
        timed { prep.reset() }
        prep.await(emptyList()) { checkedRows(it) }
        assertFalse(completed("item.(O)2"))
        assertEquals(listOf("Torch"), prep.state.value.sections.last().rows.map { it.title })
    }

    /** iOS switches one store between farm keys 0 and 1; here the current farm switches. */
    @Test
    fun prepChecksArePerFarm() {
        val prep = model()
        prep.toggle("Bread")
        val farmB = timed { store.createFarm("B", FarmType.Standard) }
        timed { store.selectFarm(farmB) }
        prep.await(farmB to false, "farm A's check leaked to farm B") { it.farmId to it.sections[0].rows[1].isChecked }
        timed { store.selectFarm(farm) }
        prep.await(farm to true, "farm A lost its check") { it.farmId to it.sections[0].rows[1].isChecked }
        assertEquals("Bread", prep.state.value.sections[0].rows[1].title)
    }

    @Test
    fun prepHideCompletedAndAToZAreSavedUnderTheListId() {
        val prep = model()
        prep.toggle("Salad")
        prep.select("Completed", "Hide completed")
        prep.await(listOf("Bread", "Cherry Bomb")) { it.shownTitles }
        assertEquals(false, displayOptions.options("caveGuide.prep").showCompleted)
        prep.select("Completed", "Show completed")
        prep.select("Sort", "A–Z")
        prep.await(listOf("Bread", "Salad"), "A–Z inside the category") { it.sections.first().rows.map { r -> r.title } }
        assertEquals(ListSort.ALPHABETICAL, displayOptions.options("caveGuide.prep").sort)
        assertEquals("caveGuide.prep", PrepChecklistModel.LIST_ID)
        assertEquals("Search prep items", PrepChecklistModel.PLACEHOLDER)

        prep.search.value = "bomb"
        prep.await(listOf("Cherry Bomb")) { it.shownTitles }
    }

    /** iOS SVG-538: All done's way out writes `showCompleted` (what "Show completed" writes), not the menu's words. */
    @Test
    fun resolvingAllDoneShowsCompletedWithoutMatchingTheMenuWords() {
        val prep = model()
        val all = prep.state.value.shownTitles
        prep.select("Completed", "Hide completed")
        for (title in all) prep.toggle(title)
        prep.await(emptyList()) { it.shownTitles }
        assertEquals(ListEmptyState.AllDone, prep.state.value.emptyState)

        prep.resolve(ListEmptyState.AllDone)
        assertEquals(true, displayOptions.options("caveGuide.prep").showCompleted)
        prep.await(all) { it.shownTitles }
        assertNull(prep.state.value.emptyState)
    }

    @Test
    fun aSuggestedRowOpensItsItem() {
        val prep = model()
        prep.openItem(checkNotNull(prep.row("Cherry Bomb").itemId))
        assertEquals(listOf("(O)3"), opened)
    }

    /** iOS's "the check-off store saw no second call" is `MinesPrepChecklistTest.removingACheckedCustomLineReportsNoCheckOff`. */
    @Test
    fun removingACustomLineClearsItsCheck() {
        val prep = model()
        prep.add("Torch")
        assertEquals(listOf("Remove Torch"), prep.row("Torch").extraActionNames)
        assertEquals(emptyList<String>(), prep.row("Bread").extraActionNames)
        prep.toggle("Torch")
        timed { prep.removeCustomItem("Torch") }
        prep.await(emptyList<PrepChecklistModel.Row>()) { it.sections.last().rows }
        assertFalse("the removed line kept its check", completed("custom.Torch"))
        assertEquals(PrepChecklistModel.CUSTOM_SECTION_TITLE, prep.state.value.sections.last().title)
        prep.add("Torch")
        assertEquals("a line added again came back checked", false, prep.row("Torch").isChecked)
        assertEquals(emptySet<String>(), timed { store.completedIds(farm, CaveGuideDomains.MINES_PREP).first() })
    }

    /** Review of #355 (R4): A–Z sorts "Your items" too; in-game keeps the order added. */
    @Test
    fun aToZSortsYourItemsToo() {
        val prep = model()
        prep.add("Torch")
        prep.add("Rope")
        assertEquals(listOf("Torch", "Rope"), prep.state.value.sections.last().rows.map { it.title })
        prep.select("Sort", "A–Z")
        prep.await(listOf("Rope", "Torch")) { it.sections.last().rows.map { r -> r.title } }
    }

    /** With no farm the list is loaded and empty of checks, and no write lands anywhere. */
    @Test
    fun withNoFarmNothingIsWritten() {
        val prep = PrepChecklistModel(
            categories = PREP, itemName = NAMES::get, store = store, farm = flowOf(null),
            player = ChecklistPlayer.HOST, displayOptions = displayOptions, scope = room.scope(Dispatchers.Default),
        )
        prep.awaitLoaded()
        assertNull(prep.state.value.farmId)
        assertEquals(listOf("Salad", "Bread", "Cherry Bomb"), prep.state.value.shownTitles)
        assertFalse(timed { prep.addCustomItem("Torch") })
        timed { prep.toggle(prep.row("Bread")) }
        timed { prep.removeCustomItem("Torch") }
        timed { prep.reset() }
        assertEquals("a write with no farm landed", emptyList<String>(),
            room.db.getTrackerProgressDao().allRows(farm).map { it.entityId })
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** iOS `MinesFinderPrepScreenTests.prep`: Bombs before Food in the data, Food first by `inGameOrder`. */
        val PREP = listOf(
            MinePrepCategory(MinePrepKind.BOMBS, "Bombs", inGameOrder = 3, itemIds = listOf("(O)3"), purpose = "Clears rocks."),
            MinePrepCategory(MinePrepKind.FOOD, "Food", inGameOrder = 1, itemIds = listOf("(O)2", "(O)1"), purpose = "Restores energy."),
        )

        val NAMES = mapOf("(O)1" to "Bread", "(O)2" to "Salad", "(O)3" to "Cherry Bomb")
    }
}
