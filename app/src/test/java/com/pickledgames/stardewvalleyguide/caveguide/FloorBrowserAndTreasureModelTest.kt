package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.monsters.MonsterRow
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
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
 * ASV-565: [FloorBrowserModel] and [TreasureListModel] over a Room [FarmStore] and [MinesFixtures] (or the bundled
 * tables where a figure is the shipped content's). Ports iOS `MinesScreenTests` (`Packages/CaveGuideFeature/Tests/
 * CaveGuideFeatureTests/MinesScreenTests.swift` at `034ccf35`) by name: `:196`, `:215`, `:228`, `:249`, `:347`, and the
 * model halves of `:418` and `:457` (`theFloorBrowserEmptyStates`, `theTreasureEmptyStates`; the rendered rows and their
 * taps are ASV-570's). iOS switches the store's farm and reloads; the models are keyed on their farm id, so farm 2 is a
 * model of its own. The loading state (LANES rule 6) and a collected chest in the floor browser are Android's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FloorBrowserAndTreasureModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("floor-browser-treasure-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm: Long = timed { store.createFarm("A", FarmType.Standard) }

    /** The items the rows asked the host to open, in order (iOS `opened`). */
    private val opened = mutableListOf<String>()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** iOS `freshDisplayOptions()`: a store of its own, nothing saved. */
    private fun freshDisplayOptions(): ListDisplayOptionsStore = ListDisplayOptionsStore(
        context.getSharedPreferences("display-options-${System.nanoTime()}", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() },
    )

    private fun browser(
        tables: CaveGuideTables = fixtureTables(),
        options: ListDisplayOptionsStore = freshDisplayOptions(),
    ) = FloorBrowserModel(
        tables = tables, store = store, farmId = farm, displayOptions = options, scope = room.scope(Dispatchers.Default),
        openItem = { opened += it }, showMonster = {},
    )

    private fun treasure(
        tables: CaveGuideTables = fixtureTables(items = emptyList()),
        farmId: Long = farm,
        options: ListDisplayOptionsStore = freshDisplayOptions(),
    ) = TreasureListModel(
        tables = tables, store = store, farmId = farmId, displayOptions = options,
        scope = room.scope(Dispatchers.Default), openItem = { opened += it },
    )

    /** Waits (bounded) until [actual] of the loaded state equals [expected], then asserts it. */
    private fun <S, T> StateFlow<S>.assertEventually(
        loaded: (S) -> Boolean,
        expected: T,
        message: String,
        actual: (S) -> T,
    ) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val now = value
            if ((loaded(now) && actual(now) == expected) || System.currentTimeMillis() >= end) break
            Thread.sleep(10)
        }
        assertTrue("$message: never loaded", loaded(value))
        assertEquals(message, expected, actual(value))
    }

    private fun <T> FloorBrowserModel.assertEventually(expected: T, message: String = "", actual: (FloorBrowserState) -> T) =
        state.assertEventually({ it.isLoaded }, expected, message, actual)

    private fun <T> TreasureListModel.assertEventually(expected: T, message: String = "", actual: (TreasureListState) -> T) =
        state.assertEventually({ it.isLoaded }, expected, message, actual)

    private fun setDeepest(floor: Int) = timed { MinesProgress(store, farm).setDeepestFloor(floor) }

    /** iOS `menu.sections.first { … }?.choices.first { … }.select()`. */
    private fun ListDisplayOptionsMenu.select(section: String, choice: String) =
        checkNotNull(sections.firstOrNull { it.title == section }?.choices?.firstOrNull { it.title == choice }) {
            "no $section / $choice"
        }.select()

    // AC2: floor browser hide-completed

    @Test
    fun theFloorBrowserHidesReachedFloorsOnlyWhenHideCompletedIsOn() {
        val options = freshDisplayOptions()
        setDeepest(37)
        val browser = browser(options = options)
        browser.assertEventually((1..120).toList(), "show completed is the default") { it.shownFloors }
        assertEquals(listOf("Earth", "Frozen", "Lava", "Bottom"), browser.state.value.sections.map { it.title })
        assertEquals("floors offer no A–Z", listOf("Completed"), browser.menu.sections.map { it.title })

        browser.menu.select("Completed", "Hide completed")

        browser.assertEventually((38..120).toList()) { it.shownFloors }
        assertEquals(
            "the choice was not saved under the list ID",
            false,
            options.options("caveGuide.floors").showCompleted,
        )
        val again = browser(options = options)
        again.assertEventually(38, "the saved choice did not reach a new screen") { it.shownFloors.first() }

        browser.menu.select("Completed", "Show completed")
        browser.assertEventually((1..120).toList()) { it.shownFloors }
    }

    @Test
    fun theFloorBrowserSearchesAndExpandsARow() {
        val browser = browser()
        browser.search.value = "Iron"
        browser.assertEventually(41, "iron is on floors 40+ (rewards excluded)") { it.shownFloors.first() }
        assertFalse(browser.isExpanded(41))
        browser.toggleExpanded(41)
        assertTrue(browser.isExpanded(41))
        browser.toggleExpanded(41)
        assertFalse(browser.isExpanded(41))
        // Android's: monster names are searched too (the frozen band's monster starts at 41; 40 is a reward floor).
        browser.search.value = "Normal Frozen"
        browser.assertEventually("Normal Frozen" to 41, "monster names are not searched") {
            it.search to it.shownFloors.firstOrNull()
        }
    }

    /** The focused floor stays listed while hide-reached hides the floors above the deepest. */
    @Test
    fun theFocusedFloorIsShownEvenWhenReachedFloorsAreHidden() {
        setDeepest(50)
        val model = browser(tables = REAL)
        model.menu.select("Completed", "Hide completed")
        model.assertEventually(false, "hide-reached is off") { 31 in it.shownFloors }
        model.focus(31)
        model.assertEventually(true, "the focused floor is hidden") { 31 in it.shownFloors }
        assertFalse("only the focused floor is exempt", 30 in model.state.value.shownFloors)
        assertEquals(31, model.state.value.focusFloor)
        assertEquals(setOf(31), model.expanded.value)
        assertTrue("the floor is not open under its row", model.isExpanded(31))
        assertEquals("the screen does not scroll to the floor", 31, model.scrollTarget.value)
        // iOS SVG-217's decision: the focused floor is exempt from hide completed only; the search still applies.
        model.search.value = "zzz"
        model.assertEventually(false, "the focused floor skipped the search") { 31 in it.shownFloors }
    }

    /** Android's: a collected chest drops from its floor's row (the planner's detail), and the row opens its items. */
    @Test
    fun aCollectedChestDropsFromItsFloorsRow() {
        val browser = browser()
        browser.assertEventually(listOf("(T)10")) { state -> state.row(10).icons.map { it.name } }
        browser.perform(browser.state.value.row(10).actions.single())
        assertEquals(listOf("(T)10"), opened.toList())
        timed { MinesProgress(store, farm).toggleTreasure(10) }
        browser.assertEventually(emptyList<String>(), "a collected chest still shows") { state ->
            state.row(10).icons.map { it.name }
        }
        assertEquals("the other chests stay", listOf("(T)20"), browser.state.value.row(20).icons.map { it.name })
    }

    // AC3 + gate AC: treasure

    @Test
    fun treasureListsEveryTreasureFloorAndChecksPersistPerFarm() {
        setDeepest(37)
        val model = treasure()
        model.assertEventually((10..120 step 10).toList(), "every treasure floor of the table, reached or not") {
            it.rows.map { row -> row.floor }
        }
        val rows = model.state.value.rows
        assertEquals("Floor 30", rows.first { it.floor == 30 }.subtitle)
        assertEquals("Floor 40 · Not reached yet", rows.first { it.floor == 40 }.subtitle)
        assertEquals("(T)40", rows.first { it.floor == 40 }.name)

        timed { model.toggle(10) }
        assertTrue(
            "the box did not write the store",
            timed { store.slots(farm, CaveGuideDomains.MINES, "treasure.10").completed },
        )
        treasure().assertEventually(true) { it.rows.first().isCollected }
        val farm2 = timed { store.createFarm("B", FarmType.Standard) }
        val model2 = treasure(farmId = farm2)
        model2.assertEventually(emptyList<TreasureListModel.Row>(), "farm 1's chest leaked to farm 2") {
            it.rows.filter { row -> row.isCollected }
        }
        assertEquals("Floor 10 · Not reached yet", model2.state.value.rows.first { it.floor == 10 }.subtitle)
        model.assertEventually(listOf(10), "farm 1 lost its chest") {
            it.rows.filter { row -> row.isCollected }.map { row -> row.floor }
        }
    }

    /** Android's: the deepest floor's own chest is reached, and a search for "Floor 20" finds that floor's chest only. */
    @Test
    fun treasureAtTheDeepestFloorIsReachedAndSearchesByFloor() {
        setDeepest(40)
        val model = treasure()
        model.assertEventually("Floor 40", "the deepest floor's chest is not reached") {
            it.rows.first { row -> row.floor == 40 }.subtitle
        }
        assertEquals("Floor 50 · Not reached yet", model.state.value.rows.first { it.floor == 50 }.subtitle)
        model.search.value = "Floor 20"
        model.assertEventually(listOf(20), "the floor words are not searched") { it.rows.map { row -> row.floor } }
    }

    @Test
    fun treasureOnTheRealTableIsAllElevenChestsHideCompletedAndAToZ() {
        val options = freshDisplayOptions()
        val model = treasure(tables = REAL, options = options)
        model.assertEventually(listOf(10, 20, 40, 50, 60, 70, 80, 90, 100, 110, 120)) { it.rows.map { row -> row.floor } }
        assertTrue(
            "deepest 0 reaches none",
            model.state.value.rows.all { it.subtitle.endsWith("Not reached yet") },
        )
        assertEquals("Skull Key", model.state.value.rows.last().name)

        timed { model.toggle(10) }
        model.assertEventually(true) { it.rows.first { row -> row.floor == 10 }.isCollected }
        model.menu.select("Completed", "Hide completed")
        model.assertEventually(false) { it.rows.any { row -> row.floor == 10 } }
        model.menu.select("Sort", "A–Z")
        model.assertEventually("alphabetical") { it.options.sort.raw }
        val names = model.state.value.rows.map { it.name }
        assertEquals(names.sorted(), names)
        assertFalse("A–Z kept the in-game order", names == model.state.value.rows.sortedBy { it.floor }.map { it.name })
    }

    // SVG-498 (F3): the empty states, model halves (the rendered rows and their taps are ASV-570's)

    /**
     * A search matching no floor gives "Nothing matches", whose way out clears the search; with every floor reached and
     * hide completed on, "All done", whose way out shows the reached floors again, saved under the list id.
     */
    @Test
    fun theFloorBrowserEmptyStates() {
        val options = freshDisplayOptions()
        val model = browser(options = options)
        model.assertEventually(null) { it.emptyState }

        model.search.value = "zzz"
        model.assertEventually(ListEmptyState.NoMatches) { it.emptyState }
        assertEquals("a band is still drawn", emptyList<FloorBrowserModel.Section>(), model.state.value.sections)
        model.resolve(ListEmptyState.NoMatches)
        model.assertEventually("", "the no-matches way out did not clear the search") { it.search }
        model.assertEventually((1..120).toList()) { it.shownFloors }
        assertNull(model.state.value.emptyState)

        setDeepest(120)
        model.menu.select("Completed", "Hide completed")
        model.assertEventually(emptyList<Int>(), "every floor is reached") { it.shownFloors }
        assertEquals(ListEmptyState.AllDone, model.state.value.emptyState)
        model.resolve(ListEmptyState.AllDone)
        model.assertEventually((1..120).toList()) { it.shownFloors }
        assertEquals(
            "the all-done way out did not show completed",
            true,
            options.options("caveGuide.floors").showCompleted,
        )
        assertEquals("Earth", model.state.value.sections.first().title)
        assertNull(model.state.value.emptyState)
    }

    /** The same two empty states over the chests, saved under the treasure list's id. */
    @Test
    fun theTreasureEmptyStates() {
        val options = freshDisplayOptions()
        val model = treasure(options = options)
        model.assertEventually(null) { it.emptyState }

        model.search.value = "zzz"
        model.assertEventually(ListEmptyState.NoMatches) { it.emptyState }
        model.resolve(ListEmptyState.NoMatches)
        model.assertEventually("") { it.search }
        model.assertEventually(12) { it.rows.size }

        for (floor in model.state.value.rows.map { it.floor }) timed { model.toggle(floor) }
        model.assertEventually(12) { it.rows.count { row -> row.isCollected } }
        model.menu.select("Completed", "Hide completed")
        model.assertEventually(emptyList<TreasureListModel.Row>(), "every chest is collected") { it.rows }
        assertEquals(ListEmptyState.AllDone, model.state.value.emptyState)
        model.resolve(ListEmptyState.AllDone)
        model.assertEventually(12) { it.rows.size }
        assertEquals(true, options.options("caveGuide.treasure").showCompleted)
        assertNull(model.state.value.emptyState)
    }

    // LANES rule 6, and the persisted names

    /** Until the first read has answered, neither list is loaded and neither draws a row or an empty state. */
    @Test
    fun neitherListIsLoadedUntilTheFirstReadAnswers() {
        val dispatcher = StandardTestDispatcher()
        val scope = room.scope(dispatcher)
        val browser = FloorBrowserModel(
            fixtureTables(), store, farm, freshDisplayOptions(), scope, openItem = {},
        )
        val treasure = TreasureListModel(fixtureTables(), store, farm, freshDisplayOptions(), scope, openItem = {})
        assertFalse(browser.state.value.isLoaded)
        assertEquals(emptyList<FloorBrowserModel.Section>(), browser.state.value.sections)
        assertNull(browser.state.value.emptyState)
        assertFalse(treasure.state.value.isLoaded)
        assertEquals(emptyList<TreasureListModel.Row>(), treasure.state.value.rows)
        assertNull(treasure.state.value.emptyState)

        val end = System.currentTimeMillis() + TIMEOUT
        while (!(browser.state.value.isLoaded && treasure.state.value.isLoaded) && System.currentTimeMillis() < end) {
            dispatcher.scheduler.advanceUntilIdle()
            Thread.sleep(10)
        }
        assertEquals((1..120).toList(), browser.state.value.shownFloors)
        assertEquals(12, treasure.state.value.rows.size)
    }

    @Test
    fun theListIdsAndWordsAreIoss() {
        assertEquals("caveGuide.floors", FloorBrowserModel.LIST_ID)
        assertEquals("Search floors", FloorBrowserModel.PLACEHOLDER)
        assertEquals("Floor browser", FloorBrowserModel.SCREEN_NAME)
        assertEquals("caveGuide.treasure", TreasureListModel.LIST_ID)
        assertEquals("Search treasure", TreasureListModel.PLACEHOLDER)
        assertEquals("Treasure", TreasureListModel.SCREEN_NAME)
        assertEquals("treasure.10", MinesProgress.treasureId(10))
    }

    private fun FloorBrowserState.row(floor: Int): MinesFloorRow =
        sections.flatMap { it.rows }.first { it.floor == floor }

    private companion object {
        const val TIMEOUT = 10_000L

        val REAL: CaveGuideTables by lazy { runBlocking { CaveGuideTables.of(GuideDataTestFiles.guideData()) } }

        /** iOS `MinesScreenTests.names`. */
        val NAMES: List<Pair<String, String>> = listOf(
            MinesFixtures.COPPER to "Copper Ore", MinesFixtures.IRON to "Iron Ore", MinesFixtures.QUARTZ to "Quartz",
        )

        /** iOS `MinesScreenTests.monsters`: a normal and a dangerous monster per band. */
        val MONSTERS: List<MonsterRow> = listOf("earth", "frozen", "lava").flatMap { band ->
            val name = band.replaceFirstChar { it.uppercaseChar() }
            listOf("normal-$band" to "Normal $name", "dangerous-$band" to "Dangerous $name").map { (id, monster) ->
                MonsterRow(
                    id = id, name = monster, inGameOrder = 0, hp = 1, damage = 1, xp = 1, description = "",
                    eradicationGroupId = null, locations = emptyList(), drops = emptyList(),
                )
            }
        }

        /** [MinesFixtures]' tables; [items] empty is iOS `names: { $0.rawValue }` (every name is the raw id). */
        fun fixtureTables(items: List<Pair<String, String>> = NAMES): CaveGuideTables = CaveGuideTables(
            mines = MinesTables(MinesFixtures.floors, MinesFixtures.guild, prep = emptyList(), rules = MinesFixtures.rules),
            caveAreas = CaveAreaTables(
                skullCavernRules = null, qiFloorTargets = emptyList(), skullCavernPlannerConstants = null,
                volcanoFloors = emptyList(), volcanoDwarfShop = emptyList(), forgeEnchantments = emptyList(),
                caveSecretAreas = emptyList(),
            ),
            monsters = MONSTERS,
            items = ItemGraph(
                items.map { (id, name) ->
                    ItemRow(id, name, null, null, QualityPrices(null, null, null, null), emptyList(), emptyList())
                },
                giftTastes = emptyList(), bundles = emptyList(), recipes = emptyList(), museum = emptyList(),
            ),
        )
    }
}
