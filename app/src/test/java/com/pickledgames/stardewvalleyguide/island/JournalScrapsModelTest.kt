package com.pickledgames.stardewvalleyguide.island

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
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
 * ASV-582: [JournalScrapsModel] over a Room `FarmStore`, ASV-580's [IslandSource] and [IslandFixtures] (scraps 1, 2,
 * 10). Ports by name the Journal Scraps cases of iOS `IslandChecklistTests`
 * (`Packages/IslandFeature/Tests/IslandFeatureTests/IslandChecklistTests.swift:19` journal half, `:141`, `:157` at
 * `034ccf35`), plus the per-player write (A20) and the loading state (LANES rule 6).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class JournalScrapsModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val farmPreferences: SharedPreferences =
        context.getSharedPreferences("journal-scraps-farm", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val listPreferences: SharedPreferences =
        context.getSharedPreferences("journal-scraps-lists", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val displayOptions = ListDisplayOptionsStore(listPreferences)

    private lateinit var store: FarmStore
    private var farmA = 0L

    @Before
    fun setUp() {
        store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), farmPreferences, room.io)
        farmA = timed { store.createFarm("A", FarmType.Standard) }
    }

    @After
    fun clear() {
        farmPreferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    /** Persisted names: changing one loses every farm's progress or saved list choices (the Field Office half is ASV-583's). */
    @Test
    fun theSavedKeysAndListIDsAreFrozenLiterals() {
        assertEquals("journalScraps", IslandDomains.JOURNAL_SCRAPS)
        assertEquals("island.journalScraps", JournalScrapsModel.LIST_ID)
        assertEquals("Search scraps", JournalScrapsModel.PLACEHOLDER)
        // One copy of the screen's name, as iOS: the bar title is the walnut tracker's header row.
        assertEquals("Journal Scraps", JournalScrapsModel.SCREEN_NAME)
        assertEquals("Journal Scraps", WalnutTrackerModel.JOURNAL_SCRAPS_TITLE)
    }

    /** Hide-completed removes found scraps; all found and hidden shows "all done", whose tap shows them. */
    @Test
    fun journalScrapsHonourHideCompleted() {
        val model = model()
        model.await("on open", listOf("Journal Scrap 1", "Journal Scrap 2", "Journal Scrap 10")) { s -> s.rows.map { it.title } }
        timed { model.toggle("scrap-2") }
        assertEquals(listOf("scrap-2"), completed(farmA, IslandDomains.JOURNAL_SCRAPS))
        model.await("scrap 2 found", true) { s -> s.rows.first { it.id == "scrap-2" }.isFound }
        model.menu.update { it.copy(showCompleted = false) }
        model.await("hidden", listOf("scrap-1", "scrap-10")) { s -> s.rows.map { it.id } }
        timed { model.toggle("scrap-1") }
        timed { model.toggle("scrap-10") }
        model.await("all found", emptyList<JournalScrapRow>()) { it.rows }
        assertEquals(ListEmptyState.AllDone, model.state.value.emptyState)
        model.resolve(ListEmptyState.AllDone)
        model.await("shown again", 3) { it.rows.size }
        assertTrue(model.state.value.rows.all { it.isFound })
        assertNull(model.state.value.emptyState)
        assertTrue(displayOptions.options("island.journalScraps").showCompleted)
    }

    @Test
    fun journalScrapsSortSearchAndArePerFarm() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        model.await("A–Z by the clue", listOf(10, 2, 1)) { s -> s.rows.map { it.number } }
        model.search.value = "dig spot"
        model.await("the clue", listOf(2)) { s -> s.rows.map { it.number } }
        val clue = model.state.value.rows.single().subtitle
        assertEquals("the row's second line is its clue", "Map: a dig spot by a palm.", clue)
        model.search.value = "scrap 10"
        model.await("the title", listOf(10)) { s -> s.rows.map { it.number } }
        model.search.value = ""
        model.await("cleared", 3) { it.rows.size }
        timed { model.toggle("scrap-10") }
        model.await("scrap 10 found", true) { s -> s.rows.first { it.id == "scrap-10" }.isFound }
        val farmB = timed {
            val id = store.createFarm("B", FarmType.Standard)
            store.selectFarm(id)
            id
        }
        awaitTrue("farm B read") { model.source.snapshots.value?.farmId == farmB }
        model.await("farm B sees farm A's scrap", false) { s -> s.rows.any { it.isFound } }
        timed { store.selectFarm(farmA) }
        model.await("back on farm A", true) { s -> s.rows.firstOrNull { it.id == "scrap-10" }?.isFound ?: false }
    }

    /** A search with no match says so; its way out clears the search (never a completion write) and every scrap shows. */
    @Test
    fun aSearchWithNoMatchesSaysSoAndItsWayOutClearsIt() {
        val model = model()
        model.await("loaded", 3) { it.rows.size }
        model.search.value = "zzz"
        model.await("no matches", ListEmptyState.NoMatches) { it.emptyState }
        assertEquals(emptyList<JournalScrapRow>(), model.state.value.rows)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        model.await("cleared", listOf(1, 2, 10)) { s -> s.rows.map { it.number } }
        assertNull(model.state.value.emptyState)
        assertEquals("the way out wrote a completion", emptyList<String>(), completed(farmA, IslandDomains.JOURNAL_SCRAPS))
    }

    /**
     * A20: `journalScraps` is per player. Viewing the farmhand Sam, the scrap's box lands on Sam's row (the player viewed
     * at write time, even when ticked straight after the switch), and the host's row stays unticked.
     */
    @Test
    fun aScrapTickedWhileViewingAFarmhandIsTheFarmhandsAlone() {
        val coop = CoopPlayers(store, ActivePlayerPreference(farmPreferences), room.scope())
        val sam = timed { coop.addPlayer(farmA, "Sam") }
        val model = model(ChecklistPlayer(coop))
        model.await("viewing the host", 3) { it.rows.size }
        // Switched and ticked at once (no read in between): the write asks who is viewed now, not the snapshot drawn.
        timed {
            assertTrue(coop.setViewedPlayer(farmA, sam.id))
            model.toggle("scrap-1")
        }
        assertEquals(
            listOf(Triple("scrap-1", sam.id, true)),
            room.db.getTrackerProgressDao().allRows(farmA)
                .filter { it.domain == IslandDomains.JOURNAL_SCRAPS }
                .map { Triple(it.entityId, it.playerId, it.completed) },
        )
        awaitTrue("viewing Sam") { model.source.snapshots.value?.playerId == sam.id }
        model.await("Sam's scrap found", true) { s -> s.rows.first { it.id == "scrap-1" }.isFound }
        timed { assertTrue(coop.setViewedPlayer(farmA, PlayerRecord.hostId(farmA))) }
        awaitTrue("viewing the host again") { model.source.snapshots.value?.playerId == ProgressScope.HOST }
        model.await("the host's scrap stays unticked", false) { s -> s.rows.first { it.id == "scrap-1" }.isFound }
    }

    /** LANES rule 6: until the source's first read has answered, the model is not loaded and draws nothing. */
    @Test
    fun theStateIsNotLoadedUntilTheFirstReadAnswers() {
        val farm = MutableSharedFlow<StoredFarm?>(replay = 1)
        val held = IslandSource(
            IslandFixtures.tables, store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default), IslandFixtures.names::get,
            farm = farm,
        )
        val model = Scraps(held, JournalScrapsModel(held, displayOptions, room.scope(Dispatchers.Default)))
        val end = System.currentTimeMillis() + 500
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            val now = model.model.state.value
            assertFalse("loaded before the first read answered", now.isLoaded)
            assertEquals(emptyList<JournalScrapRow>(), now.rows)
            assertNull(now.emptyState)
            Thread.sleep(10)
        }
        farm.tryEmit(timed { store.currentFarm().first() })
        model.await("loaded", listOf(1, 2, 10)) { s -> s.rows.map { it.number } }
    }

    // Helpers

    /** The model with the source it reads (for the farm and player the snapshot follows). */
    private class Scraps(val source: IslandSource, val model: JournalScrapsModel) {
        val menu get() = model.menu
        val search get() = model.search
        val state get() = model.state

        suspend fun toggle(id: String) = model.toggle(id)

        fun resolve(empty: ListEmptyState) = model.resolve(empty)
    }

    private fun model(player: ChecklistPlayer = ChecklistPlayer.HOST): Scraps {
        val source = IslandSource(
            IslandFixtures.tables, store, player, room.scope(Dispatchers.Default), IslandFixtures.names::get,
        )
        return Scraps(source, JournalScrapsModel(source, displayOptions, room.scope()))
    }

    private fun completed(farm: Long, domain: String): List<String> =
        room.db.getTrackerProgressDao().allRows(farm).filter { it.domain == domain && it.completed }.map { it.entityId }.sorted()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** Waits (bounded, idling the main looper) until the loaded state's [actual] equals [expected], then asserts it. */
    private fun <T> Scraps.await(message: String, expected: T, actual: (JournalScrapsState) -> T) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val value = state.value
            if ((value.isLoaded && actual(value) == expected) || System.currentTimeMillis() >= end) break
            Thread.sleep(10)
        }
        assertTrue("$message: not loaded", state.value.isLoaded)
        assertEquals(message, expected, actual(state.value))
    }

    private fun awaitTrue(message: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (!condition() && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue(message, condition())
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
