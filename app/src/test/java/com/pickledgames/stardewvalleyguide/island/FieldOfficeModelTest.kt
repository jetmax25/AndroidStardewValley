package com.pickledgames.stardewvalleyguide.island

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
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
 * ASV-583: [FieldOfficeModel] over [IslandFixtures] (and the bundled table) and a Room `FarmStore`, iOS
 * `IslandChecklistTests.swift` (Field Office half, `:19`, `:34`, `:55`, `:70`, `:101`, `:109` at `034ccf35`) and the
 * reward card on the bundled tables (iOS `IslandWiringTests`' "Earned 0 of 11 walnuts").
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FieldOfficeModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences: SharedPreferences =
        context.getSharedPreferences("field-office-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val optionsPreferences: SharedPreferences =
        context.getSharedPreferences("field-office-options", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farmA = timed { store.createFarm("A", FarmType.Standard) }

    @After
    fun clear() {
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }

    private fun source(tables: IslandTables = IslandFixtures.tables) =
        IslandSource(tables, store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default), IslandFixtures.names::get)

    private fun model(source: IslandSource = source()) =
        FieldOfficeModel(source, ListDisplayOptionsStore(optionsPreferences), room.scope(Dispatchers.Default))

    /** Persisted names: changing one loses every farm's progress or saved list choices. */
    @Test
    fun theSavedKeysAndListIDsAreFrozenLiterals() {
        assertEquals("fieldOffice", IslandDomains.FIELD_OFFICE)
        assertEquals("island.fieldOffice", FieldOfficeModel.LIST_ID)
        assertEquals("Search fossils", FieldOfficeModel.PLACEHOLDER)
        val large = IslandFixtures.collections[1]
        assertEquals("large.(O)823", FieldOfficeProgress.slotId(large, large.slots[1]))
    }

    /**
     * The reward is earned only when every slot is donated: one of two is not, both is, and un-donating one takes it
     * back.
     */
    @Test
    fun aCollectionIsEarnedOnlyWhenEverySlotIsDonated() {
        val source = source()
        val model = model(source)
        val large = IslandFixtures.collections[1]
        assertEquals(
            listOf("Large Animal: 6 walnuts · 0 of 2 donated", "Bat: 1 walnut · 0 of 1 donated"),
            model.await { true }.rewardLines,
        )
        timed { model.toggle("large.(O)824") }
        var state = model.await { it.rewardLines.first() == "Large Animal: 6 walnuts · 1 of 2 donated" }
        assertFalse(FieldOfficeProgress.isEarned(large, donated(source)))
        assertEquals("Earned 0 of 7 walnuts", state.rewardTotal)
        timed { model.toggle("large.(O)823") }
        state = model.await { it.rewardLines.first() == "Large Animal: 6 walnuts · Earned" }
        assertTrue(FieldOfficeProgress.isEarned(large, donated(source)))
        assertEquals("Earned 6 of 7 walnuts", state.rewardTotal)
        assertEquals("another collection was marked", "Bat: 1 walnut · 0 of 1 donated", state.rewardLines.last())
        timed { model.toggle("large.(O)824") }
        model.await { it.rewardLines.first() == "Large Animal: 6 walnuts · 1 of 2 donated" }
        assertFalse(FieldOfficeProgress.isEarned(large, donated(source)))
        val empty = FieldOfficeCollection("none", "None", 9, emptyList(), 1, "x")
        assertFalse("a slotless collection counted as earned", FieldOfficeProgress.isEarned(empty, donated(source)))
    }

    /** Donations are per farm: set on A, B clean, back on A intact. */
    @Test
    fun donatedSlotsPersistPerFarm() {
        val farmB = timed { store.createFarm("B", FarmType.Standard) }
        val source = source()
        val model = model(source)
        model.await { true }
        timed { model.toggle("bat.(O)827") }
        assertTrue(
            "the box did not reach the store",
            "bat.(O)827" in timed { store.completedIds(farmA, IslandDomains.FIELD_OFFICE).first() },
        )
        model.await { it.rewardLines.last() == "Bat: 1 walnut · Earned" }
        timed { store.selectFarm(farmB) }
        // Farm B's snapshot, and the model drawn from it (B has no donation, so its reward line moves off "Earned").
        val onB = model.await { s -> source.snapshots.value?.farmId == farmB && !s.rewardLines.last().endsWith("Earned") }
        assertFalse("farm B sees farm A's slot", onB.rows.first { it.id == "bat.(O)827" }.isDonated)
        assertEquals("Bat: 1 walnut · 0 of 1 donated", onB.rewardLines.last())
        timed { store.selectFarm(farmA) }
        val onA = model.await { s -> s.rows.firstOrNull { it.id == "bat.(O)827" }?.isDonated == true }
        assertEquals("Bat: 1 walnut · Earned", onA.rewardLines.last())
    }

    /**
     * Rows: the item's name and quantity; hide-completed drops donated slots (and an emptied collection); in-game and
     * A–Z orders differ; search matches the item or the collection.
     */
    @Test
    fun fieldOfficeRowsSortHideAndSearch() {
        val model = model()
        var state = model.await { true }
        assertEquals(listOf("Large Animal", "Bat"), state.sections.map { it.title })
        assertEquals(listOf("Fossilized Ribs", "Fossilized Leg", "Mummified Bat"), state.rows.map { it.name })
        assertEquals(listOf(null, "×2", null), state.rows.map { it.quantityText })
        assertEquals("Fossilized Leg, 2 to donate", state.rows[1].accessibilityLabel)
        assertEquals("Fossilized Ribs", state.rows[0].accessibilityLabel)
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        state = model.await { it.options.sort == ListSort.ALPHABETICAL }
        assertEquals(listOf("Bat", "Large Animal"), state.sections.map { it.title })
        assertEquals(listOf("Mummified Bat", "Fossilized Leg", "Fossilized Ribs"), state.rows.map { it.name })
        model.menu.update { it.copy(sort = ListSort.IN_GAME) }
        timed { model.toggle("bat.(O)827") }
        timed { model.toggle("large.(O)824") }
        model.await { s -> s.rows.count { it.isDonated } == 2 }
        model.menu.update { it.copy(showCompleted = false) }
        state = model.await { !it.options.showCompleted }
        assertEquals("an all-donated collection stayed", listOf("Large Animal"), state.sections.map { it.title })
        assertEquals(listOf("Fossilized Leg"), state.rows.map { it.name })
        assertEquals("1/2", state.sections.first().let { "${it.donated}/${it.total}" })
        assertEquals("1 of 2 donated", state.sections.first().progressText)
        assertEquals("the hidden collection's reward left the card", "Bat: 1 walnut · Earned", state.rewardLines.last())
        model.menu.update { it.copy(showCompleted = true) }
        model.search.value = "bat"
        state = model.await { it.options.showCompleted && it.search == "bat" }
        assertEquals(listOf("Mummified Bat"), state.rows.map { it.name })
        model.search.value = "large"
        state = model.await { it.search == "large" }
        assertEquals(
            "the collection name did not match",
            listOf("Fossilized Ribs", "Fossilized Leg"),
            state.rows.map { it.name },
        )
        model.search.value = "zzz"
        state = model.await { it.search == "zzz" }
        assertEquals(ListEmptyState.NoMatches, state.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        state = model.await { it.search == "" }
        assertNull(state.emptyState)
    }

    /** A slot's chip opens its item through the host. */
    @Test
    fun aSlotsChipOpensItsItem() {
        val model = model()
        val opened = mutableListOf<String>()
        model.openItem = { opened += it }
        val state = model.await { true }
        model.open(state.rows[1].itemId)
        assertEquals(listOf(IslandFixtures.LEG), opened)
        assertEquals("Open Fossilized Leg", state.rows[1].actionName)
    }

    /** The bundled table: four collections, each slot id unique. */
    @Test
    fun theBundledSlotIDsAreUnique() {
        val collections = timed { IslandTables.of(GuideDataTestFiles.guideData()) }.fieldOfficeCollections
        assertEquals(4, collections.size)
        val ids = collections.flatMap { c -> c.slots.map { FieldOfficeProgress.slotId(c, it) } }
        assertEquals(9, ids.size)
        assertEquals(ids.size, ids.toSet().size)
    }

    /**
     * The rewards card on the bundled tables: every collection in in-game order, "Earned 0 of 11 walnuts" on a new farm
     * (iOS `IslandWiringTests`); donating the Bat's one slot earns its walnut.
     */
    @Test
    fun theRewardLinesAndTotalReadTheDonations() {
        val source = timed {
            IslandSource.load(GuideDataTestFiles.guideData(), store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default))
        }
        val model = model(source)
        val fresh = model.await { true }
        assertEquals("Earned 0 of 11 walnuts", fresh.rewardTotal)
        assertEquals(
            listOf(
                "Large Animal: 6 walnuts · 0 of 5 donated", "Frog: 1 walnut · 0 of 1 donated",
                "Bat: 1 walnut · 0 of 1 donated", "Snake: 3 walnuts · 0 of 2 donated",
            ),
            fresh.rewardLines,
        )
        timed { model.toggle("bat.(O)827") }
        val earned = model.await { it.rewardTotal == "Earned 1 of 11 walnuts" }
        assertTrue(earned.rewardLines.toString(), "Bat: 1 walnut · Earned" in earned.rewardLines)
    }

    private fun donated(source: IslandSource): Set<String> = source.snapshots.value?.fieldOffice.orEmpty()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** Waits (bounded, idling the main looper) for a loaded state that satisfies [predicate]; fails with the last one. */
    private fun FieldOfficeModel.await(predicate: (FieldOfficeState) -> Boolean): FieldOfficeState {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val now = state.value
            if (now.isLoaded && predicate(now)) return now
            if (System.currentTimeMillis() >= end) throw AssertionError("state never matched; last: $now")
            Thread.sleep(10)
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
