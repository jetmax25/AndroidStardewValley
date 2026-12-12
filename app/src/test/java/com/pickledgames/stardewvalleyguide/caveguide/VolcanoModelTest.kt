package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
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
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ASV-576: [VolcanoModel] over a Room [FarmStore] and the bundled tables (iOS `PipelineGuideDataLoader`). Ports the
 * Volcano cases of iOS `CaveAreasScreenTests` (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/
 * CaveAreasScreenTests.swift` at `034ccf35`) by name, with iOS's strings; the push half of
 * `testTheFeatureChipsOpenTheForgeAndShowTheDwarfShop` is ASV-578's. iOS switches the store's farm and reloads; the model
 * is keyed on its farm id, so farm B is a model of its own. The locale, loading and no-forge-floor cases are Android's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class VolcanoModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("volcano-model-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val displayOptions = ListDisplayOptionsStore(
        context.getSharedPreferences("volcano-model-test-options", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() },
    )
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farmA: Long = timed { store.createFarm("A", FarmType.Standard) }
    private val farmB: Long = timed { store.createFarm("B", FarmType.Standard) }
    private val tables: CaveGuideTables by lazy { timed { CaveGuideTables.of(GuideDataTestFiles.guideData()) } }

    /** The items the rows asked the host to open, in order (iOS `opened`). */
    private val opened: MutableList<String> = CopyOnWriteArrayList()

    /** The monsters the rows asked the host to show, in order (iOS `shown`). */
    private val shown: MutableList<String> = CopyOnWriteArrayList()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun model(
        farmId: Long = farmA,
        monstersOpen: Boolean = false,
        tables: CaveGuideTables = this.tables,
    ) = VolcanoModel(
        tables = tables,
        store = store,
        farmId = farmId,
        displayOptions = displayOptions,
        scope = room.scope(Dispatchers.Default),
        openItem = { opened += it },
        showMonster = if (monstersOpen) ({ shown += it }) else null,
    )

    /** Waits (bounded) until [actual] of the loaded state equals [expected], then asserts it. */
    private fun <T> VolcanoModel.assertEventually(expected: T, message: String = "", actual: (VolcanoState) -> T) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val value = state.value
            if ((value.isLoaded && actual(value) == expected) || System.currentTimeMillis() >= end) break
            Thread.sleep(10)
        }
        assertTrue("$message: never loaded", state.value.isLoaded)
        assertEquals(message, expected, actual(state.value))
    }

    private fun VolcanoModel.loaded(): VolcanoState {
        assertEventually(true, "loaded") { it.isLoaded }
        return state.value
    }

    private fun VolcanoModel.reachedFloors(expected: List<Int>, message: String = "") =
        assertEventually(expected, message) { state -> state.rows.filter { it.isReached }.map { it.floor } }

    private fun VolcanoModel.toggleNow(floor: Int) = timed { toggle(floor) }

    private fun choose(title: String, section: String, menu: ListDisplayOptionsMenu) {
        val found = menu.sections.firstOrNull { it.title == section }
        assertNotNull("no $section section", found)
        val choice = found!!.choices.firstOrNull { it.title == title }
        assertNotNull("no $title in $section", choice)
        choice!!.select()
    }

    private fun stored(farmId: Long): Set<String> = timed { store.completedIds(farmId, CaveGuideDomains.VOLCANO).first() }

    // AC1: Volcano reached flags per farm; the Ginger Island banner

    @Test
    fun volcanoReachedFlagsPersistPerFarm() {
        val model = model()
        model.assertEventually((1..10).toList()) { it.shownFloors }
        assertEquals(List(10) { "Not reached" }, model.state.value.rows.map { it.stateText })
        model.toggleNow(3)
        model.assertEventually("Reached") { state -> state.rows.first { it.floor == 3 }.stateText }
        // A check-off (rule 17): the completion flag written.
        assertTrue("the box did not reach the store", "volcano-3" in stored(farmA))

        // Farm B: clean; its own floor 5.
        val onB = model(farmId = farmB)
        onB.reachedFloors(emptyList(), "farm A's floor shows on farm B")
        onB.toggleNow(5)
        onB.reachedFloors(listOf(5))

        // Back on A: 3 only. A fresh model (a relaunch) reads the same.
        model.reachedFloors(listOf(3))
        model().reachedFloors(listOf(3))
        model.toggleNow(3)
        model.reachedFloors(emptyList(), "the box does not uncheck")
    }

    @Test
    fun theForgeLineFollowsTheForgeFloorsFlag() {
        val model = model()
        model.assertEventually("Forge: not reached yet (floor 10)") { it.forgeText }
        model.toggleNow(9)
        model.reachedFloors(listOf(9))
        assertEquals("floor 9 is not the forge", "Forge: not reached yet (floor 10)", model.state.value.forgeText)
        model.toggleNow(10)
        model.assertEventually("Forge reached") { it.forgeText }
        model(farmId = farmB).assertEventually("Forge: not reached yet (floor 10)", "the forge line is per farm") {
            it.forgeText
        }
    }

    @Test
    fun theGingerIslandBannerFollowsTheFarmsFlagBothWays() {
        timed { store.updateContext(farmA) { it.copy(gingerIslandUnlocked = false) } }
        val model = model()
        model.assertEventually(
            "The Volcano Dungeon is on Ginger Island, which this farm has not unlocked yet (Farm Settings)",
            "the banner names the way out",
        ) { it.lockedBanner }
        timed { store.updateContext(farmA) { it.copy(gingerIslandUnlocked = true) } }
        model.assertEventually(null, "the banner stayed after the flag went on") { it.lockedBanner }
        model().assertEventually(null, "a fresh screen reads the flag") { it.lockedBanner }
        model(farmId = farmB).assertEventually(
            VolcanoModel.LOCKED_BANNER_TEXT,
            "farm B read another farm's Ginger Island flag",
        ) { it.lockedBanner }
        timed { store.updateContext(farmA) { it.copy(gingerIslandUnlocked = false) } }
        model.assertEventually(VolcanoModel.LOCKED_BANNER_TEXT, "the banner did not come back") { it.lockedBanner }
        // The checklist stays usable under the banner.
        model.toggleNow(1)
        model.assertEventually(true) { it.rows.first().isReached }
    }

    @Test
    fun volcanoHideCompletedHidesReachedFloorsDeviceWide() {
        val model = model()
        assertFalse(
            "floors have one order: no sort section",
            model.menu.sections.any { it.title == ListDisplayOptionsMenu.SORT_TITLE },
        )
        model.toggleNow(2)
        model.toggleNow(4)
        model.reachedFloors(listOf(2, 4))
        choose(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE, ListDisplayOptionsMenu.COMPLETED_TITLE, model.menu)
        model.assertEventually(listOf(1, 3, 5, 6, 7, 8, 9, 10)) { it.shownFloors }
        assertFalse("not saved under the list's ID", displayOptions.options("caveGuide.volcano").showCompleted)
        val onB = model(farmId = farmB)
        assertFalse("the choice is device-wide", onB.menu.options.value.showCompleted)
        onB.assertEventually((1..10).toList(), "farm B has nothing reached") { it.shownFloors }
        // All reached and hidden: the shared "all done" row; its way out shows them.
        for (floor in 1..10) onB.toggleNow(floor)
        onB.assertEventually(emptyList<Int>()) { it.shownFloors }
        assertEquals(ListEmptyState.AllDone, onB.state.value.emptyState)
        onB.resolve(ListEmptyState.AllDone)
        onB.assertEventually((1..10).toList()) { it.shownFloors }
        assertNull(onB.state.value.emptyState)
    }

    @Test
    fun volcanoSearchNarrowsTheFloorsAndNoMatchesClearsIt() {
        val model = model()
        model.loaded()
        model.search.value = "floor 5"
        model.assertEventually(listOf(5)) { it.shownFloors }
        model.search.value = "forge"
        model.assertEventually(listOf(10), "by feature") { it.shownFloors }
        model.search.value = "parrot"
        model.assertEventually(listOf(5), "by a feature that is words, not a chip") { it.shownFloors }
        model.search.value = "Magma Sprite"
        model.assertEventually(listOf(1, 2, 3, 4, 6, 7, 8, 9), "by monster") { it.shownFloors }
        model.search.value = "Cinder Shard"
        model.assertEventually(listOf(1, 2, 3, 4, 6, 7, 8, 9), "by resource") { it.shownFloors }
        assertEquals("the shop is not part of the list", 10, model.state.value.shopRows.size)
        model.search.value = "zzz"
        model.assertEventually(emptyList<Int>()) { it.shownFloors }
        assertEquals(ListEmptyState.NoMatches, model.state.value.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        model.assertEventually((1..10).toList()) { it.shownFloors }
    }

    @Test
    fun theFloorRowsCarryTheirFeaturesResourcesAndMonsters() {
        val model = model()
        val rows = model.loaded().rows
        val five = rows.first { it.floor == 5 }
        assertEquals(listOf(VolcanoFeature.DWARF_SHOP), five.chipFeatures)
        assertEquals("Parrot exit", five.subtitle)
        assertEquals(listOf("Show Dwarf shop"), five.actions.map { it.name })
        assertEquals("Floor 5, Dwarf shop, Parrot exit", five.accessibilityLabel)
        val ten = rows.first { it.floor == 10 }
        assertEquals(listOf("Open Forge"), ten.actions.map { it.name })
        assertEquals("Caldera", ten.subtitle)
        val nine = rows.first { it.floor == 9 }
        assertEquals("Chest", nine.subtitle)
        val one = rows.first()
        assertEquals(15, one.resources.size)
        assertEquals("Copper Ore", one.resources.first().name)
        assertEquals(
            listOf(
                "Dwarvish Sentry", "False Magma Cap", "Hot Head", "Lava Lurk",
                "Magma Sprite", "Magma Sparker", "Magma Duggy", "Tiger Slime",
            ),
            one.monsters.map { it.name },
        )
        assertEquals("monsters are not actions until showMonster is wired", 15, one.actions.size)
        assertEquals(
            "Monsters: Dwarvish Sentry, False Magma Cap, Hot Head, Lava Lurk, Magma Sprite, Magma Sparker, Magma Duggy, " +
                "Tiger Slime",
            one.monstersText,
        )
        assertTrue(one.accessibilityLabel, one.accessibilityLabel.contains("Resources: Copper Ore,"))
        model.perform(one.actions.first { it.name == "Open Copper Ore" })
        assertEquals(listOf("(O)378"), opened.toList())

        // With `showMonster`: one "Show <monster>" each, after the resources.
        val open = model(monstersOpen = true)
        val openOne = open.loaded().rows.first()
        assertEquals(23, openOne.actions.size)
        assertEquals("Show Tiger Slime", openOne.actions.last().name)
        open.perform(openOne.actions.first { it.name == "Show Magma Sprite" })
        assertEquals(listOf("magma-sprite"), shown.toList())
    }

    /** The model half: the push is the screen's (ASV-578). */
    @Test
    fun theFeatureChipsOpenTheForgeAndShowTheDwarfShop() {
        val model = model()
        var forgeOpens = 0
        model.openForge = { forgeOpens += 1 }
        val rows = model.loaded().rows
        model.perform(rows.first { it.floor == 10 }.actions.first())
        assertEquals("Open Forge called openForge once", 1, forgeOpens)
        assertNull(model.state.value.scrollTarget)
        model.perform(rows.first { it.floor == 5 }.actions.first())
        model.assertEventually(VolcanoModel.DWARF_SHOP_ANCHOR) { it.scrollTarget }
        assertEquals("Show Dwarf shop opened the Forge", 1, forgeOpens)
        assertEquals("Show Dwarf shop opened an item", emptyList<String>(), opened.toList())
        model.clearScrollTarget()
        model.assertEventually(null) { it.scrollTarget }
    }

    @Test
    fun theDwarfShopShowsItemPriceAndCurrency() {
        val model = model()
        val shop = model.loaded().shopRows
        fun row(id: String): VolcanoShopRow {
            val found = shop.firstOrNull { it.id == id }
            assertNotNull(id, found)
            return found!!
        }
        assertEquals("Bomb", row("bomb").title)
        assertEquals("1,000g · Always in stock", row("bomb").subtitle)
        assertEquals("Cinder Shard ×100 · Always in stock", row("cinderclown-shoes").subtitle)
        assertEquals("Diamond ×10 · Always in stock", row("the-diamond-hunter").subtitle)
        assertEquals("Ginger Ale recipe", row("ginger-ale-recipe").title)
        assertEquals("1,000g · Until bought · Limit 1", row("ginger-ale-recipe").subtitle)
        assertEquals("1,200g · 50% chance each day", row("roots-platter").subtitle)
        assertEquals("10,000g · Always in stock", row("pink-bow").subtitle)
        model.openItem(row("cinderclown-shoes").itemId)
        assertEquals(listOf("(O)853"), opened.toList())
    }

    // Android's

    /** iOS `toggle`'s `guard`: a floor the table lacks writes nothing. */
    @Test
    fun toggleOfAnUnknownFloorStoresNothing() {
        val model = model()
        model.loaded()
        model.toggleNow(99)
        assertEquals(emptySet<String>(), stored(farmA))
    }

    /** iOS formats with `en_US_POSIX`: "10,000" whatever the default locale's separator. */
    @Test
    fun numberGroupsInEveryLocale() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("10,000", CaveAreasText.number(10000))
            assertEquals("1,000", CaveAreasText.number(1000))
            assertEquals("999", CaveAreasText.number(999))
        } finally {
            Locale.setDefault(saved)
        }
    }

    /** LANES rule 6: before the first read the state is not loaded and holds no rows, so the screen draws its header. */
    @Test
    fun beforeTheFirstReadTheStateIsNotLoaded() {
        val idle = CoroutineScope(StandardTestDispatcher())
        try {
            val model = VolcanoModel(
                tables = tables, store = store, farmId = farmA, displayOptions = displayOptions, scope = idle,
                openItem = {},
            )
            val state = model.state.value
            assertFalse(state.isLoaded)
            assertEquals(emptyList<VolcanoFloorRow>(), state.rows)
            assertNull(state.emptyState)
            assertNull(state.lockedBanner)
            assertNull(state.forgeText)
        } finally {
            idle.cancel()
        }
    }

    /** A table with no forge floor: no Forge line, and reaching the last floor never makes one. */
    @Test
    fun withNoForgeFloorTheForgeLineIsAbsent() {
        val noForge = tables.copy(caveAreas = tables.caveAreas.copy(volcanoFloors = CaveAreaFixtures.volcanoFloors(forge = 0)))
        val model = model(tables = noForge)
        assertNull(model.loaded().forgeText)
        model.toggleNow(10)
        model.reachedFloors(listOf(10))
        assertNull("a floor with no forge made a Forge line", model.state.value.forgeText)
        assertEquals(emptyList<String>(), model.state.value.rows.first { it.floor == 10 }.actions.map { it.name })
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
