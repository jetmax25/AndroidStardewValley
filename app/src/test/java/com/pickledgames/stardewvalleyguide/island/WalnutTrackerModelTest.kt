package com.pickledgames.stardewvalleyguide.island

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesListModel
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import kotlinx.coroutines.Dispatchers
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
 * ASV-581: [WalnutTrackerModel] over a Room `FarmStore`, ASV-580's [IslandSource] and [IslandFixtures], asserting what
 * the screen shows. Ports by name the walnut cases of iOS `WalnutTrackerViewModelTests` and two of
 * `IslandChecklistTests` (`Packages/IslandFeature/Tests/IslandFeatureTests/` at `034ccf35`; fixture total 106). The
 * other screens' rows (unlocks, Field Office slots, scraps) are written straight to the store, not through their
 * models (ASV-582, 583).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class WalnutTrackerModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val farmPreferences: SharedPreferences =
        context.getSharedPreferences("walnut-tracker-farm", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val listPreferences: SharedPreferences =
        context.getSharedPreferences("walnut-tracker-lists", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val displayOptions = ListDisplayOptionsStore(listPreferences)

    private lateinit var store: FarmStore
    private lateinit var source: IslandSource
    private var farmA = 0L

    /** What the screens asked the host to open (iOS `IslandTestBed.opened`). */
    private val opened = mutableListOf<String>()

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

    // AC2: counter

    /** Saved keys and list ids are frozen once shipped: pinned with literals (the parrot half is ASV-582's). */
    @Test
    fun theSavedKeysAndListIDsAreFrozenLiterals() {
        assertEquals("walnuts", IslandDomains.WALNUTS)
        assertEquals("island.walnuts", WalnutTrackerModel.LIST_ID)
        assertEquals("group", WalnutTrackerModel.GROUP_KEY)
        assertEquals("method", WalnutTrackerModel.GROUP_METHOD)
        assertEquals("spoilers.showAll", WalnutTrackerModel.SHOW_ALL_EXTRA)
        assertEquals("on", WalnutTrackerModel.SHOW_ALL_ON)
        assertEquals("reachableFirst", WalnutTrackerModel.REACHABLE_FIRST_KEY)
        assertEquals("off", WalnutTrackerModel.REACHABLE_FIRST_OFF)
        assertEquals("Search walnuts", WalnutTrackerModel.PLACEHOLDER)
    }

    @Test
    fun togglingACountThreeRowRaisesAndLowersFoundByThree() {
        val model = model()
        model.await("on open", "Found 0 of 106 walnuts") { it.counter.foundText }
        toggle(model, "shrine")
        model.await("ticked", 3) { it.counter.found }
        assertEquals("Found 3 of 106 walnuts", model.state.value.counter.foundText)
        assertTrue(row(model, "shrine").isFound)
        assertEquals("the box did not reach the store", listOf("shrine"), completed(IslandDomains.WALNUTS))
        toggle(model, "shrine")
        model.await("unticked", 0) { it.counter.found }
        assertEquals(emptyList<String>(), completed(IslandDomains.WALNUTS))
    }

    /** Qi's Walnut Room: 99 is not unlocked, 100 is. */
    @Test
    fun qisWalnutRoomUnlocksAtOneHundredNotNinetyNine() {
        val model = model()
        toggle(model, "big")
        toggle(model, "shrine")
        model.await("big + shrine", 99) { it.counter.found }
        val counter = model.state.value.counter
        assertFalse(counter.qiUnlocked)
        assertEquals("Qi's Walnut Room: 99 / 100", counter.qiText)
        assertEquals(0.99, counter.qiFraction, 0.0001)
        toggle(model, "dig")
        model.await("100", true) { it.counter.qiUnlocked }
        assertEquals("Qi's Walnut Room: Unlocked", model.state.value.counter.qiText)
        toggle(model, "frog") // 102: the bar stays full
        model.await("102", 102) { it.counter.found }
        assertEquals(1.0, model.state.value.counter.qiFraction, 0.0)
    }

    // AC3: hint first, reveal, "Show solutions" device-wide

    @Test
    fun solutionsAreHiddenByDefaultAndRevealedPerRow() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        assertTrue("a solution shows by default", model.state.value.rows.none { it.isRevealed })
        assertEquals(
            "Altar wants fruit., Puzzles · 3 walnuts, Solution hidden, Items: Banana, Mango",
            row(model, "shrine").accessibilityLabel,
        )
        model.perform(WalnutAction.Reveal, "shrine")
        model.await("revealed", true) { s -> s.rows.first { it.id == "shrine" }.isRevealed }
        assertTrue(row(model, "shrine").accessibilityLabel.contains("Solution: Set a Banana on the altar."))
        assertFalse("revealing one row revealed another", row(model, "dig").isRevealed)
        // Session-only: a new model starts hidden; nothing was stored.
        val other = model()
        other.await("new model", false) { s -> s.rows.first { it.id == "shrine" }.isRevealed }
        assertNull(savedExtras()[WalnutTrackerModel.SHOW_ALL_EXTRA])
    }

    @Test
    fun showSolutionsIsReadFromTheListsExtrasSurvivesANewModelAndIgnoresTheFarm() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        select("Show solutions", model.menu)
        model.await("Show solutions left a row hidden", true) { s -> s.rows.all { it.isRevealed } }
        assertEquals("on", savedExtras()["spoilers.showAll"])
        assertTrue(
            "the saved JSON lacks the iOS bytes",
            listPreferences.getString("island.walnuts", null).orEmpty().contains("\"spoilers.showAll\":\"on\""),
        )
        // Read from the store: a new model reads it.
        val other = model()
        other.await("a new model", true) { it.showsAllSolutions }
        assertTrue(other.state.value.rows.all { it.isRevealed })
        // Device-wide: unchanged after a farm switch.
        val farmB = switchToNewFarm("B")
        model.await("farm B", true) { it.isLoaded && source.snapshots.value?.farmId == farmB }
        assertTrue("the farm switch hid the solutions", model.state.value.rows.all { it.isRevealed })
        model().await("a new model on farm B", true) { it.showsAllSolutions }
        select("Hide solutions", model.menu)
        assertNull(savedExtras()["spoilers.showAll"])
        model.await("hidden", true) { s -> s.rows.none { it.isRevealed } }
        // Written straight to the store, as another screen would: read on reload.
        displayOptions.save(
            displayOptions.options("island.walnuts").withExtra("spoilers.showAll", "on"), "island.walnuts",
        )
        model.menu.reload()
        model.await("read on reload", true) { s -> s.rows.all { it.isRevealed } }
    }

    // AC4 (model half): the row's actions

    @Test
    fun aRowsActionsAreRevealThenOneOpenPerChipAndTheyAct() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        val shrine = row(model, "shrine")
        assertEquals(listOf("Reveal solution", "Open Banana", "Open Mango"), shrine.actions.map { it.name })
        assertEquals(listOf("Reveal solution"), row(model, "dig").actions.map { it.name })
        for (item in shrine.actions) model.perform(item.action, "shrine")
        assertEquals(listOf(IslandFixtures.BANANA, IslandFixtures.MANGO), opened)
        model.await("Reveal solution stays once revealed", listOf("Open Banana", "Open Mango")) { s ->
            s.rows.first { it.id == "shrine" }.actions.map { it.name }
        }
    }

    // AC5: hide-completed, sorts

    @Test
    fun hideCompletedRemovesFoundRowsAndTheSortsDiffer() {
        val model = model()
        model.setReachableFirst(false)
        val west = { s: WalnutTrackerState -> s.sections.firstOrNull { it.title == "Island West" }?.rows?.map { it.title } }
        model.await(
            "in-game", listOf("A lion plays a memory game.", "Follow the cliff edge.", "Dig by the beach rocks."), west,
        )
        select("A–Z", model.menu)
        model.await("A–Z", listOf("A lion plays a memory game.", "Dig by the beach rocks.", "Follow the cliff edge."), west)
        toggle(model, "dig")
        model.await("dig found", true) { s -> s.rows.first { it.id == "dig" }.isFound }
        select("Hide completed", model.menu)
        model.await("hidden", listOf("A lion plays a memory game.", "Follow the cliff edge."), west)
        assertNull(model.state.value.rows.firstOrNull { it.id == "dig" })
        select("Show completed", model.menu)
        model.await("shown", true) { s -> s.rows.any { it.id == "dig" } }
    }

    @Test
    fun hidingEveryFoundRowShowsAllDoneAndItsTapShowsThem() {
        val model = model()
        for (walnut in IslandFixtures.walnuts) toggle(model, walnut.id)
        model.await("every row found", 106) { it.counter.found }
        model.menu.update { it.copy(showCompleted = false) }
        model.await("all done", ListEmptyState.AllDone) { it.emptyState }
        model.resolve(ListEmptyState.AllDone)
        model.await("shown again", null) { it.emptyState }
        assertEquals(IslandFixtures.walnuts.size, model.state.value.rows.size)
    }

    // AC6: "Needs" badge, Reachable first

    @Test
    fun rowsNeedingAnUnboughtUnlockCarryTheBadgeAndSortAfterReachableOnes() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        assertTrue("Reachable first is on by default", model.state.value.reachableFirst)
        assertEquals("Needs: Island West", row(model, "crystals").needs)
        assertEquals("Needs: Island West", row(model, "cliff").needs)
        assertNull("a row needing nothing has a badge", row(model, "dig").needs)
        assertNull(row(model, "shrine").needs)
        assertTrue(row(model, "crystals").accessibilityLabel.contains("Needs: Island West"))
        val westIds = { s: WalnutTrackerState -> s.sections.firstOrNull { it.title == "Island West" }?.rows?.map { it.id } }
        assertEquals(listOf("dig", "crystals", "cliff"), westIds(model.state.value))
        // Off: the sort alone.
        select("Island order", model.menu)
        assertEquals("off", savedExtras()["reachableFirst"])
        model.await("island order", listOf("crystals", "cliff", "dig"), westIds)
        select("Reachable first", model.menu)
        assertNull(savedExtras()["reachableFirst"])
        model.await("reachable first", listOf("dig", "crystals", "cliff"), westIds)
        // Bought (on the unlocks' own rows): no badge, and the rows are reachable again.
        timed { store.setCompleted(farmA, IslandDomains.PARROT_UNLOCKS, "west", true) }
        model.await("bought", null) { s -> s.rows.first { it.id == "crystals" }.needs }
        assertEquals(listOf("crystals", "cliff", "dig"), westIds(model.state.value))
    }

    // AC7: item chips

    @Test
    fun tappingAnItemChipOpensThatChipsItem() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        val shrine = row(model, "shrine")
        assertEquals(listOf("Banana", "Mango"), shrine.chips.map { it.name })
        model.perform(WalnutAction.Open(shrine.chips[1].itemId), "shrine")
        assertEquals(listOf(IslandFixtures.MANGO), opened)
    }

    // Area | Method pills

    @Test
    fun theGroupPillsWriteTheListsGroupExtraAndRegroup() {
        val model = model()
        model.await("by area", listOf("Anywhere", "Island East", "Island West")) { s -> s.sections.map { it.title } }
        assertEquals("a count-1 row's detail", "Bushes · 1 walnut", row(model, "cliff").detail)
        val layout = model.menu.layout(listOf(WalnutTrackerModel.GROUP_SECTION_KEY))
        val pills = layout.pills.first()
        assertEquals(listOf("Area", "Method"), pills.choices.map { it.title })
        assertEquals(listOf("Area"), pills.choices.filter { it.isOn }.map { it.title })
        assertEquals(listOf("Sort", "Completed", "Solutions", "Locked areas"), layout.sheet.map { it.title })
        pills.choices.last().select()
        assertEquals("method", savedExtras()["group"])
        model.await("by method", listOf("Digging", "Bushes", "Puzzles", "Minigames", "Other")) { s ->
            s.sections.map { it.title }
        }
        assertEquals("Island East · 3 walnuts", row(model, "shrine").detail)
        model().await("the choice is not kept", WalnutTrackerModel.Grouping.METHOD) { it.grouping }
        val farmB = switchToNewFarm("B")
        model.await("farm B", farmB) { source.snapshots.value?.farmId }
        assertEquals("the grouping is device-wide", WalnutTrackerModel.Grouping.METHOD, model.state.value.grouping)
        model.menu.layout(listOf("Group by")).pills.first().choices.first().select()
        assertNull(savedExtras()["group"])
        model.await("by area again", "Puzzles · 3 walnuts") { s -> s.rows.first { it.id == "shrine" }.detail }
    }

    // Per farm

    @Test
    fun checksArePerFarm() {
        val model = model()
        for (id in listOf("shrine", "dig", "frog")) toggle(model, id)
        timed { store.setCompleted(farmA, IslandDomains.PARROT_UNLOCKS, "north", true) }
        model.await("farm A", "Spent 1 · Available 5") { it.counter.balanceText }
        val farmB = switchToNewFarm("B")
        model.await("farm B", farmB) { source.snapshots.value?.farmId }
        model.await("farm B sees farm A's walnuts", true) { s -> s.rows.none { it.isFound } }
        assertEquals(0, model.state.value.counter.found)
        assertEquals("farm B sees farm A's unlocks", "0 of 3 bought", model.state.value.parrotSummary)
        timed { store.selectFarm(farmA) }
        model.await("back on farm A", listOf("dig", "frog", "shrine")) { s -> s.rows.filter { it.isFound }.map { it.id }.sorted() }
        assertEquals("Spent 1 · Available 5", model.state.value.counter.balanceText)
        assertEquals("1 of 3 bought", model.state.value.parrotSummary)
    }

    // Locked banner (shown and absent)

    @Test
    fun theLockedBannerFollowsTheFarmsGingerIslandFlag() {
        val model = model()
        model.await("locked", IslandText.LOCKED_BANNER) { it.lockedBanner }
        assertTrue("the locked island hides the walnuts", model.state.value.rows.isNotEmpty())
        setGingerIsland(true)
        model.await("the banner stays on an unlocked island", null) { it.lockedBanner }
        setGingerIsland(false)
        model.await("locked again", IslandText.LOCKED_BANNER) { it.lockedBanner }
    }

    // Search

    @Test
    fun searchMatchesHintAreaAndMethodNotTheSolutionAndNoMatchesClears() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        model.search.value = "frog"
        model.await("hint", listOf("frog")) { s -> s.rows.map { it.id } }
        model.search.value = "west"
        model.await("area", setOf("crystals", "cliff", "dig")) { s -> s.rows.map { it.id }.toSet() }
        model.search.value = "puzzles"
        model.await("method", setOf("shrine", "crystals")) { s -> s.rows.map { it.id }.toSet() }
        model.search.value = "tones" // only in a solution
        model.await("solution", emptyList<WalnutRow>()) { it.rows }
        assertEquals(ListEmptyState.NoMatches, model.state.value.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        model.await("cleared", IslandFixtures.walnuts.size) { it.rows.size }
    }

    // The parrot row's summary

    @Test
    fun theWalnutScreensParrotSummaryCountsBoughtUnlocks() {
        val model = model()
        model.await("none bought", "0 of 3 bought") { it.parrotSummary }
        timed { store.setCompleted(farmA, IslandDomains.PARROT_UNLOCKS, "north", true) }
        model.await("north bought", "1 of 3 bought") { it.parrotSummary }
    }

    // IslandChecklistTests: the counter's Field Office hint and the root's header rows

    /** The hint names the earned rewards' walnuts, and only once one is earned. */
    @Test
    fun theWalnutCounterHintAppearsOnlyWithAnEarnedReward() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        assertNull("a hint with nothing earned", model.state.value.fieldOfficeHint)
        donate("large.(O)824")
        assertNull("a hint for a partly donated collection", model.settled().fieldOfficeHint)
        donate("bat.(O)827")
        model.await(
            "bat", "Field Office rewards earned: 1 walnut — check the matching walnut rows",
        ) { it.fieldOfficeHint }
        donate("large.(O)823")
        model.await(
            "bat + large", "Field Office rewards earned: 7 walnuts — check the matching walnut rows",
        ) { it.fieldOfficeHint }
        assertEquals("the hint ticked walnut rows (out of scope)", 0, model.state.value.counter.found)
        val farmB = switchToNewFarm("B")
        model.await("farm B", farmB) { source.snapshots.value?.farmId }
        assertNull("farm B shows farm A's rewards", model.settled().fieldOfficeHint)
    }

    @Test
    fun theRootsHeaderRowsAndTheirSubtitles() {
        assertEquals(
            listOf("Parrot unlocks", "Island Trader", "Field Office", "Journal Scraps"),
            WalnutTrackerModel.browseRows.map { it.title },
        )
        assertEquals(
            listOf(
                WalnutTrackerModel.Destination.PARROT_UNLOCKS, WalnutTrackerModel.Destination.TRADER,
                WalnutTrackerModel.Destination.FIELD_OFFICE, WalnutTrackerModel.Destination.JOURNAL_SCRAPS,
            ),
            WalnutTrackerModel.browseRows.map { it.destination },
        )
        val model = model()
        model.await(
            "on open",
            mapOf(
                WalnutTrackerModel.Destination.PARROT_UNLOCKS to "0 of 3 bought",
                WalnutTrackerModel.Destination.TRADER to "5 trades",
                WalnutTrackerModel.Destination.FIELD_OFFICE to "0 of 2 collections complete",
                WalnutTrackerModel.Destination.JOURNAL_SCRAPS to "0 of 3 found",
            ),
        ) { it.browseSubtitles }
        timed {
            store.setCompleted(farmA, IslandDomains.FIELD_OFFICE, "bat.(O)827", true)
            store.setCompleted(farmA, IslandDomains.JOURNAL_SCRAPS, "scrap-1", true)
        }
        model.await("bat donated", "1 of 2 collections complete") {
            it.browseSubtitles[WalnutTrackerModel.Destination.FIELD_OFFICE]
        }
        model.await("scrap 1 found", "1 of 3 found") { it.browseSubtitles[WalnutTrackerModel.Destination.JOURNAL_SCRAPS] }
        val destinations = mutableListOf<WalnutTrackerModel.Destination>()
        model.onOpen = { destinations += it }
        WalnutTrackerModel.browseRows.forEach { model.open(it.destination) }
        assertEquals(WalnutTrackerModel.browseRows.map { it.destination }, destinations)
    }

    // Persisted state

    /** "Reveal" is model memory: no saved list choice and no tracker row after it. */
    @Test
    fun aRevealIsNeverSaved() {
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        model.reveal("shrine")
        model.await("revealed", true) { s -> s.rows.first { it.id == "shrine" }.isRevealed }
        assertEquals("a list_display_options write", emptyMap<String, Any?>(), listPreferences.all)
        assertEquals("a tracker write", emptyList<Any>(), room.db.getTrackerProgressDao().allRows(farmA))
    }

    /** One extra key and value under two list ids: choosing on one list never shows the other's solutions. */
    @Test
    fun aSecretNotesShowAllAndTheWalnutsShowAllAreSeparateLists() {
        assertEquals(SecretNotesListModel.SHOW_ALL_EXTRA, WalnutTrackerModel.SHOW_ALL_EXTRA)
        assertEquals(SecretNotesListModel.SHOW_ALL_ON, WalnutTrackerModel.SHOW_ALL_ON)
        val model = model()
        model.await("loaded", true) { it.isLoaded }
        model.setShowsAllSolutions(true)
        assertEquals("on", savedExtras()["spoilers.showAll"])
        assertNull(displayOptions.options(SecretNotesListModel.LIST_ID).extras["spoilers.showAll"])

        model.setShowsAllSolutions(false)
        displayOptions.save(
            displayOptions.options(SecretNotesListModel.LIST_ID).withExtra("spoilers.showAll", "on"),
            SecretNotesListModel.LIST_ID,
        )
        model.menu.reload()
        val fresh = model()
        fresh.await("a new model", false) { it.showsAllSolutions }
        assertTrue("the notes' choice showed the walnuts", fresh.state.value.rows.none { it.isRevealed })
        assertFalse(model.settled().showsAllSolutions)
    }

    // Helpers

    private fun model(): WalnutTrackerModel =
        WalnutTrackerModel(source, displayOptions, room.scope()).also { it.openItem = { id -> opened += id } }

    private fun toggle(model: WalnutTrackerModel, id: String) {
        val before = completed(IslandDomains.WALNUTS).contains(id)
        timed { model.toggle(id) }
        model.await("$id toggled", !before) { s -> s.rows.firstOrNull { it.id == id }?.isFound ?: !before }
    }

    private fun donate(slotId: String) {
        timed { store.setCompleted(farmA, IslandDomains.FIELD_OFFICE, slotId, true) }
        awaitTrue("$slotId read") { source.snapshots.value?.fieldOffice?.contains(slotId) == true }
    }

    private fun row(model: WalnutTrackerModel, id: String): WalnutRow =
        checkNotNull(model.state.value.rows.firstOrNull { it.id == id }) { "no $id row" }

    private fun completed(domain: String): List<String> =
        room.db.getTrackerProgressDao().allRows(farmA).filter { it.domain == domain && it.completed }.map { it.entityId }.sorted()

    private fun savedExtras(): Map<String, String> = displayOptions.options(WalnutTrackerModel.LIST_ID).extras

    /** Adds a farm and makes it current (iOS `bed.switchFarm`). */
    private fun switchToNewFarm(name: String): Long = timed {
        val id = store.createFarm(name, FarmType.Standard)
        store.selectFarm(id)
        id
    }

    private fun setGingerIsland(on: Boolean) {
        timed {
            val farm = checkNotNull(store.currentFarm().first()).id
            store.updateContext(farm) { it.copy(gingerIslandUnlocked = on) }
        }
    }

    private fun select(title: String, menu: ListDisplayOptionsMenu) {
        checkNotNull(menu.sections.flatMap { it.choices }.firstOrNull { it.title == title }) { "no $title choice" }.select()
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /**
     * The model's state once it has caught up with the source's latest snapshot (nothing revealed): for a check that a
     * write changed nothing drawn.
     */
    private fun WalnutTrackerModel.settled(): WalnutTrackerState {
        val model = this
        awaitTrue("the model caught up with the source") {
            val snapshot = source.snapshots.value ?: return@awaitTrue false
            model.state.value == WalnutTrackerModel.state(
                source.tables, snapshot, model.menu.options.value, model.search.value, emptySet(), source::itemName,
            )
        }
        return state.value
    }

    /** Waits (bounded, idling the main looper) until [actual] of the loaded state equals [expected], then asserts it. */
    private fun <T> WalnutTrackerModel.await(message: String, expected: T, actual: (WalnutTrackerState) -> T) {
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
