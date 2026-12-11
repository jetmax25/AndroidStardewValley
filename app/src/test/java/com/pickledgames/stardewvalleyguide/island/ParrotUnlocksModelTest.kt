package com.pickledgames.stardewvalleyguide.island

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * ASV-582: [ParrotUnlocksModel] over a Room `FarmStore`, ASV-580's [IslandSource] and [IslandFixtures] (unlocks north 1,
 * west 10, farmhouse 20; walnuts 106). Ports by name the parrot cases of iOS `WalnutTrackerViewModelTests`
 * (`Packages/IslandFeature/Tests/IslandFeatureTests/WalnutTrackerViewModelTests.swift:25` parrot half, `:45`, `:60`,
 * `:236` parrot half, `:283` at `034ccf35`), the walnut halves of which are ASV-581's `WalnutTrackerModelTest`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ParrotUnlocksModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val farmPreferences: SharedPreferences =
        context.getSharedPreferences("parrot-unlocks-farm", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val listPreferences: SharedPreferences =
        context.getSharedPreferences("parrot-unlocks-lists", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val displayOptions = ListDisplayOptionsStore(listPreferences)

    private lateinit var store: FarmStore
    private lateinit var source: IslandSource
    private var farmA = 0L

    @Before
    fun setUp() {
        store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), farmPreferences, room.io)
        farmA = timed { store.createFarm("A", FarmType.Standard) }
        source = IslandSource(
            IslandFixtures.tables, store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default), IslandFixtures.names::get,
        )
    }

    @After
    fun clear() {
        farmPreferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    /** Saved keys and list ids are frozen once shipped: pinned with literals (the walnut half is ASV-581's). */
    @Test
    fun theSavedKeysAndListIDsAreFrozenLiterals() {
        assertEquals("parrotUnlocks", IslandDomains.PARROT_UNLOCKS)
        assertEquals("island.parrotUnlocks", ParrotUnlocksModel.LIST_ID)
        assertEquals("Search unlocks", ParrotUnlocksModel.PLACEHOLDER)
        // One copy of the screen's name, as iOS: the bar title is the walnut tracker's header row.
        assertEquals("Parrot unlocks", ParrotUnlocksModel.SCREEN_NAME)
        assertEquals("Parrot unlocks", WalnutTrackerModel.PARROT_UNLOCKS_TITLE)
        assertEquals("Next", ParrotUnlocksModel.NEXT_TITLE)
        assertEquals("Unlocks", ParrotUnlocksModel.REST_TITLE)
    }

    @Test
    fun buyingAnUnlockLowersAvailableByItsCost() {
        val walnuts = walnutModel()
        val unlocks = model()
        timed { walnuts.toggle("big") }
        walnuts.awaitWalnuts("big found", "Spent 0 · Available 96") { it.counter.balanceText }
        timed { unlocks.toggle("west") }
        assertTrue("the box did not reach the store", "west" in completed(IslandDomains.PARROT_UNLOCKS))
        unlocks.await("west bought", 86) { it.counter.available }
        walnuts.awaitWalnuts("the tracker re-read", "Spent 10 · Available 86") { it.counter.balanceText }
        timed { unlocks.toggle("north") }
        unlocks.await("north bought", "Spent 11 · Available 85") { it.counter.balanceText }
    }

    /** "Affordable now" exactly at `available == cost` (West costs 10), shown and absent. */
    @Test
    fun affordableNowFlipsExactlyAtAvailableEqualsCost() {
        val walnuts = walnutModel()
        val unlocks = model()
        for (id in listOf("shrine", "crystals", "cliff", "frog")) timed { walnuts.toggle(id) } // 3 + 3 + 1 + 2 = 9
        unlocks.await("9 found", 9) { it.counter.available }
        var west = row(unlocks, "west")
        assertEquals("Needs 1 more walnut", west.stateText)
        assertFalse(west.subtitle.contains("Affordable now"))
        timed { walnuts.toggle("dig") } // 10
        unlocks.await("10 found", "Affordable now") { s -> s.shownRows.first { it.id == "west" }.stateText }
        west = row(unlocks, "west")
        assertEquals("Island South · 10 walnuts · Affordable now", west.subtitle)
        assertEquals("Needs 10 more walnuts", row(unlocks, "farmhouse").stateText)
        timed { unlocks.toggle("west") }
        unlocks.await("west bought", "Bought") { s -> s.shownRows.firstOrNull { it.id == "west" }?.stateText }
    }

    @Test
    fun theNextUnboughtUnlockIsPinnedAndHideCompletedHidesBoughtOnes() {
        val model = model()
        model.await("on open", "north") { it.next?.id }
        assertEquals(listOf("west", "farmhouse"), model.state.value.rows.map { it.id })
        timed { model.toggle("north") }
        model.await("the pin did not move to the next unbought unlock", "west") { it.next?.id }
        assertEquals(listOf("north", "farmhouse"), model.state.value.rows.map { it.id })
        select("A–Z", model.menu)
        model.await("A–Z", listOf("farmhouse", "north")) { s -> s.rows.map { it.id } }
        assertEquals("the sort moved the pin", "west", model.state.value.next?.id)
        select("Hide completed", model.menu)
        model.await("hide completed", listOf("west", "farmhouse")) { s -> s.shownRows.map { it.id } }
        model.search.value = "south" // only in West's area ("Island South"), in no name
        model.await("the search matches the area", listOf("west")) { s -> s.shownRows.map { it.id } }
        assertEquals("west", model.state.value.next?.id)
        assertEquals(emptyList<ParrotUnlockRow>(), model.state.value.rows)
        model.search.value = "farm"
        model.await("the pin ignores the search", null) { it.next }
        assertEquals(listOf("farmhouse"), model.state.value.rows.map { it.id })
        model.search.value = "zzz"
        model.await("no matches", ListEmptyState.NoMatches) { it.emptyState }
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
    }

    /** Per farm (iOS `testChecksArePerFarm`, parrot half): bought on A, B clean, back on A intact. */
    @Test
    fun checksArePerFarm() {
        val walnuts = walnutModel()
        val unlocks = model()
        for (id in listOf("shrine", "dig", "frog")) timed { walnuts.toggle(id) }
        timed { unlocks.toggle("north") }
        unlocks.await("farm A", "Spent 1 · Available 5") { it.counter.balanceText }
        val farmB = timed {
            val id = store.createFarm("B", FarmType.Standard)
            store.selectFarm(id)
            id
        }
        awaitTrue("farm B read") { source.snapshots.value?.farmId == farmB }
        unlocks.await("farm B sees farm A's unlocks", true) { s -> s.shownRows.none { it.isBought } }
        assertEquals(3, unlocks.state.value.shownRows.size)
        timed { store.selectFarm(farmA) }
        unlocks.await("back on farm A", listOf("north")) { s -> s.shownRows.filter { it.isBought }.map { it.id } }
        assertEquals("Spent 1 · Available 5", unlocks.state.value.counter.balanceText)
        // Bought wins over affordable: north costs 1 with 5 available.
        val north = row(unlocks, "north")
        assertEquals(5 to 1, north.available to north.cost)
        assertEquals("Bought", north.stateText)
    }

    /**
     * Every unlock bought and bought ones hidden: nothing is pinned or listed and the list says "All done"; its way out
     * turns show-completed back on (saved under the list id), never a completion write.
     */
    @Test
    fun hidingEveryBoughtUnlockSaysAllDoneAndItsWayOutShowsThem() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        for (id in listOf("north", "west", "farmhouse")) timed { model.toggle(id) }
        model.await("all bought", true) { s -> s.shownRows.all { it.isBought } }
        assertNull("a bought unlock stayed pinned", model.state.value.next)
        model.menu.update { it.copy(showCompleted = false) }
        model.await("all done", ListEmptyState.AllDone) { it.emptyState }
        assertEquals(emptyList<ParrotUnlockRow>(), model.state.value.shownRows)
        model.resolve(ListEmptyState.AllDone)
        model.await("shown again", listOf("north", "west", "farmhouse")) { s -> s.rows.map { it.id } }
        assertNull(model.state.value.emptyState)
        assertTrue(displayOptions.options("island.parrotUnlocks").showCompleted)
        assertEquals("the way out wrote a completion", listOf("farmhouse", "north", "west"), completed(IslandDomains.PARROT_UNLOCKS))
    }

    /** LANES rule 6: until the source's first read has answered, the model is not loaded and draws nothing. */
    @Test
    fun theStateIsNotLoadedUntilTheFirstReadAnswers() {
        val farm = MutableSharedFlow<StoredFarm?>(replay = 1)
        val held = IslandSource(
            IslandFixtures.tables, store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default), IslandFixtures.names::get,
            farm = farm,
        )
        val model = ParrotUnlocksModel(held, displayOptions, room.scope(Dispatchers.Default))
        val end = System.currentTimeMillis() + 500
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            val now = model.state.value
            assertFalse("loaded before the first read answered", now.isLoaded)
            assertNull(now.next)
            assertEquals(emptyList<ParrotUnlockRow>(), now.rows)
            assertNull(now.emptyState)
            Thread.sleep(10)
        }
        farm.tryEmit(timed { store.currentFarm().first() })
        model.await("loaded", "north") { it.next?.id }
    }

    // Helpers

    private fun model(): ParrotUnlocksModel = ParrotUnlocksModel(source, displayOptions, room.scope())

    private fun walnutModel(): WalnutTrackerModel = WalnutTrackerModel(source, displayOptions, room.scope())

    private fun row(model: ParrotUnlocksModel, id: String): ParrotUnlockRow =
        checkNotNull(model.state.value.shownRows.firstOrNull { it.id == id }) { "no $id row" }

    private fun completed(domain: String): List<String> =
        room.db.getTrackerProgressDao().allRows(farmA).filter { it.domain == domain && it.completed }.map { it.entityId }.sorted()

    private fun select(title: String, menu: ListDisplayOptionsMenu) {
        checkNotNull(menu.sections.flatMap { it.choices }.firstOrNull { it.title == title }) { "no $title choice" }.select()
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun <T> ParrotUnlocksModel.await(message: String, expected: T, actual: (ParrotUnlocksState) -> T) {
        awaitValue(message, expected, { state.value.isLoaded }) { actual(state.value) }
    }

    private fun <T> WalnutTrackerModel.awaitWalnuts(message: String, expected: T, actual: (WalnutTrackerState) -> T) {
        awaitValue(message, expected, { state.value.isLoaded }) { actual(state.value) }
    }

    /** Waits (bounded, idling the main looper) until [loaded] and [actual] equals [expected], then asserts it. */
    private fun <T> awaitValue(message: String, expected: T, loaded: () -> Boolean, actual: () -> T) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            if ((loaded() && actual() == expected) || System.currentTimeMillis() >= end) break
            Thread.sleep(10)
        }
        assertTrue("$message: not loaded", loaded())
        assertEquals(message, expected, actual())
    }

    private fun awaitTrue(message: String, condition: () -> Boolean) {
        awaitValue(message, true, { true }, condition)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
