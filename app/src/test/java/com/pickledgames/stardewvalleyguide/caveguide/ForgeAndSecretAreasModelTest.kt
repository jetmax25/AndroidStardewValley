package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.text.Collator
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ASV-577: [ForgeModel] and [SecretAreasModel] over a Room [FarmStore] and the bundled tables (iOS
 * `PipelineGuideDataLoader`). Ports the Forge and secret-area cases of iOS `CaveAreasScreenTests`
 * (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreasScreenTests.swift` at `034ccf35`) by name, with iOS's
 * strings. iOS switches the store's farm and reloads; the secret-areas model is keyed on its farm id, so farm B is a model
 * of its own. The Volcano half of `testTappingACostItemCallsOpenItemWithItsID` ("Open Copper Ore") is repeated here
 * beside [VolcanoModelTest]'s own. The cases after "Android's" are not iOS's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ForgeAndSecretAreasModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("forge-areas-model-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val displayOptions = ListDisplayOptionsStore(
        context.getSharedPreferences("forge-areas-model-test-options", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() },
    )
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farmA: Long = timed { store.createFarm("A", FarmType.Standard) }
    private val farmB: Long = timed { store.createFarm("B", FarmType.Standard) }
    private val tables: CaveGuideTables by lazy { timed { CaveGuideTables.of(GuideDataTestFiles.guideData()) } }

    /** The items the rows asked the host to open, in order (iOS `opened`). */
    private val opened: MutableList<String> = CopyOnWriteArrayList()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun forge(tables: CaveGuideTables = this.tables) = ForgeModel(
        tables = tables,
        displayOptions = displayOptions,
        scope = room.scope(Dispatchers.Default),
        openItem = { opened += it },
    )

    private fun areas(
        farmId: Long = farmA,
        tables: CaveGuideTables = this.tables,
        player: ChecklistPlayer = ChecklistPlayer.HOST,
    ) = SecretAreasModel(
        tables = tables,
        store = store,
        farmId = farmId,
        displayOptions = displayOptions,
        scope = room.scope(Dispatchers.Default),
        player = player,
        openItem = { opened += it },
    )

    /** The shipped tables with the four fixture areas (iOS `dependencies(areas: CaveAreaFixtures.areas)`). */
    private fun fixtureTables(areas: List<CaveSecretArea> = CaveAreaFixtures.areas): CaveGuideTables =
        tables.copy(caveAreas = tables.caveAreas.copy(caveSecretAreas = areas))

    /** Waits (bounded) until [actual] of [state] equals [expected], then asserts it. */
    private fun <S, T> StateFlow<S>.assertEventually(expected: T, message: String = "", actual: (S) -> T) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            if (actual(value) == expected || System.currentTimeMillis() >= end) break
            Thread.sleep(10)
        }
        assertEquals(message, expected, actual(value))
    }

    private fun ForgeModel.names(expected: List<String>, message: String = "") =
        state.assertEventually(expected, message) { it.shownNames }

    private fun SecretAreasModel.names(expected: List<String>, message: String = "") =
        state.assertEventually(expected, message) { it.shownNames }

    private fun SecretAreasModel.loaded(): SecretAreasState {
        state.assertEventually(true, "loaded") { it.isLoaded }
        return state.value
    }

    private fun SecretAreasModel.toggleNow(id: String) = timed { toggle(id) }

    private fun choose(title: String, section: String, menu: ListDisplayOptionsMenu) {
        val found = menu.sections.firstOrNull { it.title == section }
        assertNotNull("no $section section", found)
        val choice = found!!.choices.firstOrNull { it.title == title }
        assertNotNull("no $title in $section", choice)
        choice!!.select()
    }

    private fun stored(farmId: Long): Set<String> = timed { store.completedIds(farmId, CaveGuideDomains.CAVE_AREAS).first() }

    private fun storedForge(): ListDisplayOptions = displayOptions.options("caveGuide.forge")

    // AC2: Forge pills restrict the list, search by name

    @Test
    fun forgePillsRestrictTheListAndAreSaved() {
        val model = forge()
        assertEquals(26, model.state.value.rows.size)
        assertNull(model.state.value.appliesTo)
        val pills = model.menu.layout(listOf(ForgeModel.APPLIES_TO_SECTION_KEY)).pills.first()
        assertEquals("Applies to", pills.title)
        assertEquals(
            listOf("All", "Weapons", "Innate", "Rings", "Axe", "Fishing rod", "Hoe", "Pickaxe", "Watering can", "Pan"),
            pills.choices.map { it.title },
        )
        assertEquals(listOf("All"), pills.choices.filter { it.isOn }.map { it.title })
        pills.choices.first { it.title == "Axe" }.select()
        model.state.assertEventually(ForgeTarget.AXE) { it.appliesTo }
        model.names(listOf("Efficient", "Powerful", "Shaving", "Swift"), "the axe's four, in-game order (by target, then name)")
        assertTrue(model.state.value.rows.all { it.appliesToText.contains("Axe") })
        assertEquals("axe", storedForge().extras["appliesTo"])
        assertEquals(
            listOf("Axe"),
            model.menu.sections.first { it.title == "Applies to" }.choices.filter { it.isOn }.map { it.title },
        )
        model.setAppliesTo(ForgeTarget.RING_COMBINE)
        model.names(listOf("Combined Rings"))
        assertEquals("ring-combine", storedForge().extras["appliesTo"])
        // A second copy of the list takes the saved pill.
        forge().names(listOf("Combined Rings"))
        model.menu.layout(listOf("Applies to")).pills.first().choices.first().select()
        model.state.assertEventually(26) { it.rows.size }
        assertFalse("All saves no pill", "appliesTo" in storedForge().extras)
        // The filter sheet still holds the sort, so it is never empty.
        assertEquals(
            listOf(ListDisplayOptionsMenu.SORT_TITLE),
            model.menu.layout(listOf("Applies to")).sheet.map { it.title },
        )
    }

    @Test
    fun forgeSearchMatchesByNameOnly() {
        val model = forge()
        model.search.value = "slime"
        model.names(listOf("Slime Gatherer", "Slime Slayer"))
        model.search.value = "Critical"
        model.names(emptyList(), "the effect text is not searched")
        assertEquals(ListEmptyState.NoMatches, model.state.value.emptyState)
        model.search.value = "  master "
        model.names(listOf("Master"))
        // Pill and search together; the no-matches row clears both.
        model.setAppliesTo(ForgeTarget.WEAPON)
        model.names(emptyList())
        assertEquals(ListEmptyState.NoMatches, model.state.value.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        model.state.assertEventually(26) { it.rows.size }
        assertNull(model.state.value.appliesTo)
    }

    @Test
    fun forgeSortsInGameByTargetAndAToZByName() {
        val model = forge()
        model.state.assertEventually(26) { it.rows.size }
        assertEquals(
            "in-game: weapons first",
            listOf("Artful", "Bug Killer", "Crusader", "Haymaker", "Vampiric"),
            model.state.value.shownNames.take(5),
        )
        assertEquals("then the eight innate, then rings", "Combined Rings", model.state.value.shownNames[13])
        choose("A–Z", ListDisplayOptionsMenu.SORT_TITLE, model.menu)
        model.state.assertEventually(listOf("+1-2 Defense", "+1-3 Crit. Chance", "+1-5 Attack")) { it.shownNames.take(3) }
        val collator = Collator.getInstance(Locale.US).apply { strength = Collator.SECONDARY }
        val names = model.state.value.shownNames
        assertEquals("A–Z is by name alone", names.sortedWith { a, b -> collator.compare(a, b) }, names)
        // The in-game sort reads "By item" (SVG-216 review N2); choosing it stores `.inGame` as before.
        val sorts = model.menu.sections.first { it.title == ListDisplayOptionsMenu.SORT_TITLE }
        assertEquals(listOf("By item", "A–Z"), sorts.choices.map { it.title })
        choose("By item", ListDisplayOptionsMenu.SORT_TITLE, model.menu)
        assertEquals(ListSort.IN_GAME, displayOptions.options("caveGuide.forge").sort)
        model.state.assertEventually(listOf("Artful", "Bug Killer", "Crusader", "Haymaker", "Vampiric")) {
            it.shownNames.take(5)
        }
    }

    @Test
    fun aForgeRowShowsEffectTargetsAndCostChips() {
        val model = forge()
        model.state.assertEventually(26) { it.rows.size }
        val efficient = model.state.value.rows.first { it.name == "Efficient" }
        assertEquals("Using the tool costs no energy.", efficient.effect)
        assertEquals("For: Axe, Fishing rod, Hoe, Pickaxe, Watering can", efficient.appliesToText)
        assertEquals(listOf("Prismatic Shard ×1", "Cinder Shard ×20"), efficient.costs.map { it.chipTitle })
        assertEquals(listOf("Open Prismatic Shard", "Open Cinder Shard"), efficient.actions.map { it.name })
        assertEquals(
            "Efficient, Using the tool costs no energy., For: Axe, Fishing rod, Hoe, Pickaxe, Watering can, " +
                "Cost: Prismatic Shard ×1, Cinder Shard ×20",
            efficient.accessibilityLabel,
        )
    }

    // AC3: secret areas hide completed and sort

    @Test
    fun secretAreasHideCompletedAndSort() {
        val model = areas(tables = fixtureTables())
        model.names(listOf("Quarry Mine", "The Sewers", "Mutant Bug Lair", "Volcano Dungeon"), "in-game order")
        choose("A–Z", ListDisplayOptionsMenu.SORT_TITLE, model.menu)
        model.names(listOf("Mutant Bug Lair", "Quarry Mine", "The Sewers", "Volcano Dungeon"))
        assertEquals(ListSort.ALPHABETICAL, displayOptions.options("caveGuide.secretAreas").sort)
        model.toggleNow("quarry-mine")
        model.state.assertEventually("Done") { state -> state.rows.first { it.id == "quarry-mine" }.stateText }
        choose(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE, ListDisplayOptionsMenu.COMPLETED_TITLE, model.menu)
        model.names(listOf("Mutant Bug Lair", "The Sewers", "Volcano Dungeon"))
        choose("In-game order", ListDisplayOptionsMenu.SORT_TITLE, model.menu)
        model.names(listOf("The Sewers", "Mutant Bug Lair", "Volcano Dungeon"))
        // Per farm: B has nothing open, so all four show; the choices are device-wide.
        val onB = areas(farmId = farmB, tables = fixtureTables())
        onB.names(listOf("Quarry Mine", "The Sewers", "Mutant Bug Lair", "Volcano Dungeon"), "farm B read farm A's flag")
        assertFalse(onB.menu.options.value.showCompleted)
        assertEquals(emptySet<String>(), stored(farmB))
        model.names(listOf("The Sewers", "Mutant Bug Lair", "Volcano Dungeon"))
        // Everything open and hidden: "all done", whose tap shows them.
        for (id in listOf("sewers", "mutant-bug-lair", "volcano-dungeon")) model.toggleNow(id)
        model.state.assertEventually(ListEmptyState.AllDone) { it.emptyState }
        model.resolve(ListEmptyState.AllDone)
        model.state.assertEventually(4) { it.shownNames.size }
        // The search: name or unlock text; nothing, the shared no-matches row.
        model.search.value = "zzz"
        model.state.assertEventually(ListEmptyState.NoMatches) { it.emptyState }
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        model.state.assertEventually(null) { it.emptyState }
    }

    @Test
    fun secretAreasOverTheShippedTable() {
        val model = areas()
        model.names(
            listOf(
                "Quarry Mine", "The Sewers", "Skull Cavern", "Mutant Bug Lair", "Volcano Dungeon", "Dangerous Mines",
                "Dangerous Skull Cavern",
            ),
        )
        val sewers = model.state.value.rows.first { it.id == "sewers" }
        assertEquals(listOf("Rusty Key"), sewers.unlockItems.map { it.name })
        assertEquals(listOf("Open Rusty Key"), sewers.actions.map { it.name })
        assertTrue(sewers.unlockText.startsWith("After your 60th Museum donation"))
        model.search.value = "Krobus"
        model.names(listOf("Mutant Bug Lair"), "the unlock text is searched")
    }

    // AC4: a cost item (and every item chip) calls openItem with its id

    @Test
    fun tappingACostItemCallsOpenItemWithItsId() {
        val forge = forge()
        forge.state.assertEventually(26) { it.rows.size }
        val artful = forge.state.value.rows.first { it.name == "Artful" }
        forge.perform(artful.actions.first { it.name == "Open Cinder Shard" })
        forge.perform(artful.actions.first { it.name == "Open Prismatic Shard" })
        assertEquals(listOf("(O)848", "(O)74"), opened.toList())

        val volcano = VolcanoModel(
            tables = tables, store = store, farmId = farmA, displayOptions = displayOptions,
            scope = room.scope(Dispatchers.Default), openItem = { opened += it },
        )
        volcano.state.assertEventually(true) { it.isLoaded }
        volcano.perform(volcano.state.value.rows.first().actions.first { it.name == "Open Copper Ore" })
        val areas = areas()
        val skullCavern = areas.loaded().rows.first { it.id == "skull-cavern" }
        areas.perform(skullCavern.actions.first())
        assertEquals(listOf("(O)848", "(O)74", "(O)378", "(UNSOURCED)SkullKey"), opened.toList())
    }

    // Android's

    /** Every target kind: only an item opens anything; the others are the Volcano screen's and do nothing here. */
    @Test
    fun onlyAnItemTargetOpensAnythingOnTheForgeAndTheAreas() {
        val forge = forge()
        val areas = areas()
        for (action in listOf(
            CaveAreaAction("Show Magma Sprite", CaveAreaAction.Target.Monster("magma-sprite")),
            CaveAreaAction("Open Forge", CaveAreaAction.Target.Forge),
            CaveAreaAction("Show Dwarf shop", CaveAreaAction.Target.DwarfShop),
        )) {
            forge.perform(action)
            areas.perform(action)
        }
        assertEquals(emptyList<String>(), opened.toList())
        val item = CaveAreaAction("Open Cinder Shard", CaveAreaAction.Target.Item("(O)848"))
        forge.perform(item)
        areas.perform(item)
        assertEquals(listOf("(O)848", "(O)848"), opened.toList())
    }

    /** A write is a check-off (rule 17): the `caveAreas` completion flag, per farm. */
    @Test
    fun anAreasBoxWritesItsFlagOnItsOwnFarmOnly() {
        val model = areas()
        model.loaded()
        model.toggleNow("sewers")
        model.state.assertEventually(listOf("sewers")) { state -> state.rows.filter { it.isOpened }.map { it.id } }
        assertEquals(setOf("sewers"), stored(farmA))
        assertEquals("farm B stays clean", emptySet<String>(), stored(farmB))
        val onB = areas(farmId = farmB)
        onB.loaded()
        assertEquals(emptyList<String>(), onB.state.value.rows.filter { it.isOpened }.map { it.id })
        // A fresh model (a relaunch) reads the same, and the box unchecks.
        areas().state.assertEventually(listOf("sewers")) { state -> state.rows.filter { it.isOpened }.map { it.id } }
        model.toggleNow("sewers")
        model.state.assertEventually(emptyList<String>(), "the box unchecks") { state ->
            state.rows.filter { it.isOpened }.map { it.id }
        }
        assertEquals(emptySet<String>(), stored(farmA))
    }

    /** iOS `toggle`'s `guard`: an id the table lacks writes nothing. */
    @Test
    fun toggleOfAnUnknownAreaStoresNothing() {
        val model = areas()
        model.loaded()
        model.toggleNow("no-such-area")
        assertEquals(emptySet<String>(), stored(farmA))
        assertEquals(emptyList<String>(), model.state.value.rows.filter { it.isOpened }.map { it.id })
    }

    /** DECISIONS A20: `caveAreas` is shared, so a write while the farmhand is viewed lands on the host. */
    @Test
    fun aWriteAfterASwitchToAFarmhandLandsOnTheHost() {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val sam = timed { coop.addPlayer(farmA, "Sam") }
        val model = areas(player = ChecklistPlayer(coop))
        model.loaded()
        assertTrue(timed { coop.setViewedPlayer(farmA, sam.id) })
        model.toggleNow("sewers")
        val rows = timed { room.db.getTrackerProgressDao().allRows(farmA) }
            .filter { it.domain == CaveGuideDomains.CAVE_AREAS && it.completed }
        assertEquals(listOf("sewers" to ProgressScope.HOST), rows.map { it.entityId to it.playerId })
        model.state.assertEventually(listOf("sewers")) { state -> state.rows.filter { it.isOpened }.map { it.id } }
    }

    /** iOS `StardewListSearch` trims: padded text finds the same rows on both lists. */
    @Test
    fun searchComparesTrimmedText() {
        val model = areas()
        model.loaded()
        model.search.value = "  Krobus  "
        model.names(listOf("Mutant Bug Lair"))
        model.search.value = "   "
        model.state.assertEventually(7) { it.shownNames.size }
        assertNull("blank is no search", model.state.value.emptyState)
        val forge = forge()
        forge.search.value = "  slime "
        forge.names(listOf("Slime Gatherer", "Slime Slayer"))
        forge.search.value = "  "
        forge.state.assertEventually(26) { it.rows.size }
    }

    /** An item the graph does not hold keeps its raw id, on a cost chip and an unlock chip. */
    @Test
    fun anUnknownItemKeepsItsRawIdAsItsName() {
        val enchantment = CaveAreaFixtures.enchantment("swift", listOf(ForgeTarget.AXE)).copy(
            cost = listOf(ForgeEnchantment.Cost("(O)no-such-item", 3)),
        )
        val forgeTables = tables.copy(caveAreas = tables.caveAreas.copy(forgeEnchantments = listOf(enchantment)))
        val forge = forge(forgeTables)
        assertEquals(listOf("(O)no-such-item ×3"), forge.state.value.rows.single().costs.map { it.chipTitle })
        assertEquals(listOf("Open (O)no-such-item"), forge.state.value.rows.single().actions.map { it.name })
        val area = CaveSecretArea(
            id = "x", name = "X", unlockText = "t", unlockItemIds = listOf("(O)no-such-item"), inGameOrder = 1,
        )
        val model = areas(tables = fixtureTables(listOf(area)))
        assertEquals(listOf("(O)no-such-item"), model.loaded().rows.single().unlockItems.map { it.name })
        assertEquals("X, t, Needs: (O)no-such-item", model.state.value.rows.single().accessibilityLabel)
    }

    /** A pill value this build does not know shows "All" and the list unfiltered. */
    @Test
    fun anUnknownSavedPillShowsAll() {
        displayOptions.save(ListDisplayOptions(extras = mapOf("appliesTo" to "no-such-target")), "caveGuide.forge")
        val model = forge()
        assertNull(model.state.value.appliesTo)
        assertEquals(26, model.state.value.rows.size)
        assertEquals(
            listOf("All"),
            model.menu.sections.first { it.key == "Applies to" }.choices.filter { it.isOn }.map { it.title },
        )
    }

    /** The empty row's other way out does nothing on the Forge (iOS `guard state == .noMatches`). */
    @Test
    fun resolveAllDoneChangesNothingOnTheForge() {
        val model = forge()
        model.setAppliesTo(ForgeTarget.PAN)
        model.search.value = "zzz"
        model.state.assertEventually(ListEmptyState.NoMatches) { it.emptyState }
        model.resolve(ListEmptyState.AllDone)
        assertEquals("zzz", model.search.value)
        assertEquals("pan", storedForge().extras["appliesTo"])
    }

    /** The Forge has nothing to load: its first state already holds the rows (LANES rule 6 needs a frame to wait for). */
    @Test
    fun theForgeHasItsRowsFromConstruction() {
        val idle = CoroutineScope(StandardTestDispatcher())
        try {
            val model = ForgeModel(tables, displayOptions, idle) { }
            assertEquals(26, model.state.value.rows.size)
        } finally {
            idle.cancel()
        }
    }

    /** LANES rule 6: before the first read the state is not loaded and holds no rows, so the screen draws its header. */
    @Test
    fun beforeTheFirstReadTheAreasStateIsNotLoaded() {
        val idle = CoroutineScope(StandardTestDispatcher())
        try {
            val model = SecretAreasModel(
                tables = tables, store = store, farmId = farmA, displayOptions = displayOptions, scope = idle,
                openItem = {},
            )
            val state = model.state.value
            assertFalse(state.isLoaded)
            assertEquals(emptyList<SecretAreaRow>(), state.rows)
            assertNull(state.emptyState)
        } finally {
            idle.cancel()
        }
    }

    /** The "forge reached" read on a table with no forge floor is false, even with every floor reached. */
    @Test
    fun forgeReachedWithNoForgeFloorIsFalse() {
        val floors = CaveAreaFixtures.volcanoFloors(forge = 0)
        val progress = VolcanoProgress(floors, emptyList(), store, farmA)
        assertNull(progress.forgeFloor)
        assertFalse(progress.forgeReached(emptySet()))
        assertFalse(progress.forgeReached(floors.map { it.id }.toSet()))
    }

    /** The pill alone is a filter: a pill that matches nothing is the no-matches row, and its way out clears the pill. */
    @Test
    fun aPillThatMatchesNothingIsNoMatchesAndResolveClearsIt() {
        val fixtureForge = tables.copy(
            caveAreas = tables.caveAreas.copy(forgeEnchantments = CaveAreaFixtures.enchantments),
        )
        val model = forge(fixtureForge)
        model.state.assertEventually(6) { it.rows.size }
        model.setAppliesTo(ForgeTarget.PAN)
        model.state.assertEventually(ListEmptyState.NoMatches) { it.emptyState }
        assertEquals("", model.search.value)
        model.resolve(ListEmptyState.NoMatches)
        model.state.assertEventually(null) { it.appliesTo }
        model.state.assertEventually(6) { it.rows.size }
        assertFalse("appliesTo" in storedForge().extras)
    }

    /** The words and ids the screens draw and the lists save under. */
    @Test
    fun theScreenWordsAndSavedIds() {
        assertEquals("Search enchantments", ForgeModel.PLACEHOLDER)
        assertEquals("Forge", ForgeModel.SCREEN_NAME)
        assertEquals("caveGuide.forge", ForgeModel.LIST_ID)
        assertEquals("Search areas", SecretAreasModel.PLACEHOLDER)
        assertEquals("Secret areas", SecretAreasModel.SCREEN_NAME)
        assertEquals("caveGuide.secretAreas", SecretAreasModel.LIST_ID)
        val closed = SecretAreaRow("x", "X", "t", isOpened = false, unlockItems = emptyList())
        assertEquals("Not done", closed.stateText)
        assertEquals("Done", closed.copy(isOpened = true).stateText)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
