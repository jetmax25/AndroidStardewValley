package com.pickledgames.stardewvalleyguide.machines

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.MachineFixture
import com.pickledgames.stardewvalleyguide.farmcalc.MachineValue
import com.pickledgames.stardewvalleyguide.farmcalc.ProcessingTime
import com.pickledgames.stardewvalleyguide.farmcalc.QualityRule
import com.pickledgames.stardewvalleyguide.farmcalc.QualityStep
import com.pickledgames.stardewvalleyguide.farmcalc.MachineQuality
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Small tables, as iOS `ArtisanFixtures` (`Packages/ArtisanFeature/Tests/ArtisanFeatureTests/ArtisanFixtures.swift` at
 * `034ccf35`): a fruit two machines take (and whose wine a third ages), and a machine whose id the pipeline marks
 * `(UNSOURCED)` (R12).
 */
internal object ArtisanFixtures {
    const val BERRY = "(O)fx-berry"
    const val WINE = "(O)fx-wine"
    const val JELLY = "(O)fx-jelly"
    const val STONE = "(O)fx-stone"
    const val KEG = "(BC)12"
    const val JAR = "(BC)15"
    const val CASK = "(BC)163"
    const val ODD = "(UNSOURCED)odd-machine"

    private fun item(id: String, name: String, category: String?, base: Int?): ItemRow =
        MachineFixture.item(id, category, base).copy(name = name)

    val catalog = FarmCalcCatalog(
        items = listOf(
            item(BERRY, "Berry", "Fruit", 100), item(WINE, "Wine", "Artisan Goods", null),
            item(JELLY, "Jelly", "Artisan Goods", null), item(STONE, "Stone", "Mineral", 20),
            item(KEG, "Keg", null, null), item(JAR, "Preserves Jar", null, null), item(CASK, "Cask", null, null),
        ),
        machineRecipes = listOf(
            MachineFixture.recipe("cask:wine", CASK, itemId = WINE, output = WINE, value = MachineValue.Formula(1.0, 0),
                time = ProcessingTime.Days(56), rule = QualityRule.AGED,
                steps = listOf(QualityStep(MachineQuality.SILVER, 14, 1.25), QualityStep(MachineQuality.GOLD, 28, 1.5),
                    QualityStep(MachineQuality.IRIDIUM, 56, 2.0))),
            MachineFixture.recipe("jar:jelly", JAR, category = "Fruit", output = JELLY,
                value = MachineValue.Formula(2.0, 50), time = ProcessingTime.Minutes(4000)),
            MachineFixture.recipe("keg:wine", KEG, category = "Fruit", output = WINE, value = MachineValue.Formula(3.0, 0),
                time = ProcessingTime.Minutes(10000)),
        ),
        professionModifiers = emptyList(),
        growthModifierRows = emptyList(),
    )

    val machines: List<MachineRow> = listOf(
        MachineRow(KEG, "Keg", MachineSource(MachineSourceKind.CRAFTING, "Crafting recipe learned at Farming level 8"), 2),
        MachineRow(JAR, "Preserves Jar",
            MachineSource(MachineSourceKind.CRAFTING, "Crafting recipe learned at Farming level 4"), 1),
        MachineRow(CASK, "Cask", MachineSource(MachineSourceKind.OTHER, "Cellar upgrade"), 3),
        MachineRow(ODD, "Anvil", MachineSource(MachineSourceKind.SHOP, "Volcano Dwarf"), 4),
    )

    val tables = ArtisanTables(machines, catalog)
}

/**
 * ASV-461: [MachineListModel] over a Room [FarmStore] and [ArtisanFixtures]. Ports iOS `MachineListViewModelTests`
 * (`Packages/ArtisanFeature/Tests/ArtisanFeatureTests/MachineListViewModelTests.swift` at `034ccf35`) by name. Every
 * `runBlocking` is under [withTimeout]; a write is awaited to its drawn state before the next step.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MachineListModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("machine-list-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences("machine-list-test-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val displayOptions = ListDisplayOptionsStore(listPreferences)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)

    /** Farm A (the current one) and farm B. */
    private val farmA = timed { store.createFarm("A", FarmType.Standard) }
    private val farmB = timed { store.createFarm("B", FarmType.Standard) }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun model() = MachineListModel(ArtisanFixtures.tables, store, displayOptions, room.scope(Dispatchers.Default))

    private fun MachineListModel.until(check: (MachineListState) -> Boolean): MachineListState =
        state.await { it.isLoaded && check(it) }

    private fun MachineListModel.owned(id: String, farmId: Long = farmA): Boolean? =
        until { it.farmId == farmId }.rows.firstOrNull { it.id == id }?.isOwned

    private fun stored(id: String, farmId: Long = farmA): Boolean =
        timed { store.slots(farmId, MachinesProgress.MACHINES, id).completed }

    private fun ownedIds(farmId: Long): Set<String> =
        timed { store.completedIds(farmId, MachinesProgress.MACHINES).first() }

    @Test
    fun theListIdAndPlaceholderAreFixed() {
        assertEquals("artisan.machines", MachineListModel.LIST_ID)
        assertEquals("Search machines", ArtisanText.PLACEHOLDER)
        assertEquals("machines", MachinesProgress.MACHINES)
        val model = model()
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        assertEquals("the list saves under another id", ListSort.ALPHABETICAL,
            displayOptions.options("artisan.machines", ListDisplayOptions()).sort)
    }

    @Test
    fun ownedPersistsPerFarmUnderTheMachinesItemId() {
        val model = model()
        timed { model.toggleOwned(ArtisanFixtures.KEG) }
        assertTrue("Owned did not reach the store under the item id", stored("(BC)12"))
        assertEquals(true, model.until { s -> s.rows.any { it.id == ArtisanFixtures.KEG && it.isOwned } }
            .rows.first { it.id == ArtisanFixtures.KEG }.isOwned)
        timed { store.selectFarm(farmB) }
        assertEquals("farm B shows farm A's machine", false, model.owned(ArtisanFixtures.KEG, farmB))
        assertEquals(emptySet<String>(), ownedIds(farmB))
        timed { store.selectFarm(farmA) }
        assertEquals("farm A lost its machine", true, model.owned(ArtisanFixtures.KEG, farmA))
        timed { model.toggleOwned(ArtisanFixtures.KEG) }
        assertFalse("unticking did not reach the store", stored("(BC)12"))
    }

    @Test
    fun hideCompletedHidesOwnedMachines() {
        val model = model()
        timed { model.toggleOwned(ArtisanFixtures.KEG) }
        assertTrue("shown while showing completed",
            model.until { s -> s.rows.any { it.id == ArtisanFixtures.KEG && it.isOwned } }.rows.any { it.id == ArtisanFixtures.KEG })
        model.menu.update { it.copy(showCompleted = false) }
        val hidden = model.until { !it.options.showCompleted }
        assertFalse("an owned machine is still shown", hidden.rows.any { it.id == ArtisanFixtures.KEG })
        assertTrue("an unowned machine was hidden", hidden.rows.any { it.id == ArtisanFixtures.JAR })
        // Every machine owned: the shared "All done" row, whose way out shows them.
        timed { model.toggleOwned(ArtisanFixtures.JAR) }
        timed { model.toggleOwned(ArtisanFixtures.CASK) }
        timed { model.toggleOwned(ArtisanFixtures.ODD) }
        assertEquals("the unsourced machine cannot be owned, so it stays", listOf("Anvil"),
            model.until { it.names == listOf("Anvil") }.names)
        model.search.value = "keg"
        val empty = model.until { it.search == "keg" }
        assertEquals(emptyList<MachineListRow>(), empty.rows)
        assertEquals(ListEmptyState.AllDone, empty.emptyState)
        model.resolve(ListEmptyState.AllDone)
        assertTrue(model.menu.options.value.showCompleted)
        assertEquals(listOf(ArtisanFixtures.KEG), model.until { it.options.showCompleted }.rows.map { it.id })
    }

    @Test
    fun anUnsourcedIdIsNeverStored() {
        val model = model()
        timed { model.toggleOwned(ArtisanFixtures.ODD) }
        assertEquals("an (UNSOURCED) id was persisted (R12)", emptySet<String>(), ownedIds(farmA))
        assertEquals(0, timed { room.db.getTrackerProgressDao().observeDomain(farmA, MachinesProgress.MACHINES, ProgressScope.HOST).first() }.size)
        assertFalse(MachinesProgress.isPersistable(ArtisanFixtures.ODD))
        assertTrue(MachinesProgress.isPersistable(ArtisanFixtures.KEG))
    }

    @Test
    fun inGameOrAlphabeticalAndTheRowsWords() {
        val model = model()
        assertEquals(listOf("Preserves Jar", "Keg", "Cask", "Anvil"), model.until { true }.names)
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        val alphabetical = model.until { it.options.sort == ListSort.ALPHABETICAL }
        assertEquals(listOf("Anvil", "Cask", "Keg", "Preserves Jar"), alphabetical.names)
        assertEquals("Crafting recipe learned at Farming level 8 · 1 recipe",
            alphabetical.rows.first { it.id == ArtisanFixtures.KEG }.subtitle)
        assertEquals("Volcano Dwarf", alphabetical.rows.first { it.id == ArtisanFixtures.ODD }.subtitle)
    }

    @Test
    fun searchMatchesANameOrWhatTheMachineMakes() {
        val model = model()
        model.search.value = "wine"
        assertEquals(listOf("Keg", "Cask"), model.until { it.search == "wine" }.names)
        model.search.value = "jar"
        assertEquals(listOf("Preserves Jar"), model.until { it.search == "jar" }.names)
        model.search.value = "zzz"
        assertEquals(ListEmptyState.NoMatches, model.until { it.search == "zzz" }.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        assertEquals(4, model.until { it.search == "" }.rows.size)
    }

    /**
     * The box writes on the farm current **when the write runs**, never the farm the list last drew. Farm B is selected
     * while the main looper is paused, so the list still draws farm A ([MachineListState.farmId]) when the box is
     * ticked: a write keyed on `state.value.farmId` would land on A and fail here. Then the list catches up to B.
     */
    @Test
    fun theBoxWritesOnTheFarmCurrentWhenTheWriteRuns() {
        val model = model()
        model.until { it.farmId == farmA }
        timed { store.selectFarm(farmB) }
        assertEquals("the list already drew farm B: the test would not tell the two reads apart", farmA,
            model.state.value.farmId)
        timed { model.toggleOwned(ArtisanFixtures.KEG) }
        assertTrue("Owned did not land on the farm current at write time", stored(ArtisanFixtures.KEG, farmB))
        assertFalse("Owned landed on the farm the list last drew", stored(ArtisanFixtures.KEG, farmA))
        assertEquals(true, model.owned(ArtisanFixtures.KEG, farmB))
    }

    @Test
    fun aRowOpensItsMachine() {
        val model = model()
        val opened = mutableListOf<String>()
        model.openMachine = { opened += it }
        model.open(ArtisanFixtures.CASK)
        assertEquals(listOf(ArtisanFixtures.CASK), opened)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}

/**
 * Waits for a value matching [predicate], idling the main looper meanwhile: a farm switch reaches `currentFarm()`
 * through a `SharedPreferences` listener, which Robolectric delivers on the (paused) main looper (as
 * `TodosListModelTest`).
 */
internal fun <S> StateFlow<S>.await(predicate: (S) -> Boolean): S {
    val end = System.currentTimeMillis() + 10_000
    while (true) {
        shadowOf(Looper.getMainLooper()).idle()
        val current = value
        if (predicate(current)) return current
        check(System.currentTimeMillis() < end) { "timed out; last state: $current" }
        Thread.sleep(10)
    }
}
