package com.pickledgames.stardewvalleyguide.machines

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.MachineFixture
import com.pickledgames.stardewvalleyguide.farmcalc.MachineRecipeFuel
import com.pickledgames.stardewvalleyguide.farmcalc.MachineValue
import com.pickledgames.stardewvalleyguide.farmcalc.ProcessingTime
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.Dispatchers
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
import org.robolectric.annotation.Config

/**
 * ASV-461: [MachineDetailModel] over a Room [FarmStore] and [ArtisanFixtures]. Ports iOS `MachineDetailAndSearchTests`'
 * `testTheDetailShowsTheMachinesRecipesAndOpensTheirOutputs` and `testOwnedOnTheDetailIsTheListsFlagPerFarm`
 * (`Packages/ArtisanFeature/Tests/ArtisanFeatureTests/MachineDetailAndSearchTests.swift` at `034ccf35`); the search
 * entity tests are not this ticket's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MachineDetailModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("machine-detail-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences("machine-detail-test-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farmA = timed { store.createFarm("A", FarmType.Standard) }
    private val farmB = timed { store.createFarm("B", FarmType.Standard) }
    private val opened = mutableListOf<String>()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun detail(id: String, tables: ArtisanTables = ArtisanFixtures.tables): MachineDetailModel? =
        MachineDetailModel.of(id, tables, store, room.scope(Dispatchers.Default)) { opened += it }

    private fun MachineDetailModel.owned(farmId: Long): Boolean =
        state.await { it.isLoaded && it.farmId == farmId }.isOwned

    @Test
    fun theDetailShowsTheMachinesRecipesAndOpensTheirOutputs() {
        val model = detail(ArtisanFixtures.KEG)!!
        assertEquals("Keg", model.machine.name)
        assertEquals(listOf("Any Fruit → Wine"), model.recipeRows.map { it.title })
        assertEquals("${ArtisanText.days(6.25)} · 3 × the input's price", model.recipeRows.first().detail)
        assertEquals("6.3 days · 3 × the input's price", model.recipeRows.first().detail)
        val cask = detail(ArtisanFixtures.CASK)!!
        assertEquals(listOf("Wine → Wine"), cask.recipeRows.map { it.title })
        assertEquals("56 days · 1 × the input's price", cask.recipeRows.first().detail)
        model.open(model.recipeRows[0])
        model.openMachineItem()
        assertEquals(listOf(ArtisanFixtures.WINE, ArtisanFixtures.KEG), opened)
        assertEquals("Open Keg", model.openTitle)
        assertEquals("Owned", ArtisanText.OWNED_TITLE)
        assertEquals("Recipes", ArtisanText.RECIPES_TITLE)
        assertNull("an unknown machine gives no page", detail("(BC)nope"))
    }

    /** The rest of a row's words: a fixed price, an addend, a fuel, a quantity, a run under a day; recipe-id order. */
    @Test
    fun aRecipeRowSaysItsInputCountPriceAndFuel() {
        val smoker = "(BC)FishSmoker"
        val recipes = listOf(
            MachineFixture.recipe(
                "smoker:b", smoker, itemId = ArtisanFixtures.BERRY, quantity = 5, output = ArtisanFixtures.JELLY,
                value = MachineValue.Fixed(550), time = ProcessingTime.Minutes(50),
            ).copy(fuel = MachineRecipeFuel(ArtisanFixtures.STONE, 1)),
            MachineFixture.recipe(
                "smoker:a", smoker, category = "Fruit", output = ArtisanFixtures.WINE,
                value = MachineValue.Formula(2.25, 50), time = ProcessingTime.Minutes(200),
            ),
        )
        val tables = ArtisanTables(
            ArtisanFixtures.machines + MachineRow(smoker, "Fish Smoker", MachineSource(MachineSourceKind.CRAFTING, "x"), 5),
            FarmCalcCatalog(
                ArtisanFixtures.catalog.items.values.toList(),
                (ArtisanFixtures.catalog.machineRecipes + recipes).sortedBy { it.id },
                emptyList(),
                emptyList(),
            ),
        )
        val rows = detail(smoker, tables)!!.recipeRows
        assertEquals(listOf("smoker:a", "smoker:b"), rows.map { it.id })
        assertEquals("Any Fruit → Wine", rows[0].title)
        assertEquals("3 hours 20 minutes · 2.25 × the input's price + 50g", rows[0].detail)
        assertEquals("5 × Berry → Jelly", rows[1].title)
        assertEquals("50 minutes · 550g each · uses 1 Stone", rows[1].detail)
        assertEquals(ArtisanFixtures.JELLY, rows[1].outputItemId)
    }

    /**
     * "Owned" writes on the farm current **when the write runs**: farm B is selected while the main looper is paused,
     * so the page still shows farm A's flag when the box is ticked; a write keyed on `state.value.farmId` would land on
     * A and fail here.
     */
    @Test
    fun theBoxWritesOnTheFarmCurrentWhenTheWriteRuns() {
        val model = detail(ArtisanFixtures.KEG)!!
        assertFalse(model.owned(farmA))
        timed { store.selectFarm(farmB) }
        assertEquals("the page already showed farm B: the test would not tell the two reads apart", farmA,
            model.state.value.farmId)
        timed { model.toggleOwned() }
        assertTrue("Owned did not land on the farm current at write time",
            timed { store.slots(farmB, MachinesProgress.MACHINES, ArtisanFixtures.KEG).completed })
        assertFalse("Owned landed on the farm the page last showed",
            timed { store.slots(farmA, MachinesProgress.MACHINES, ArtisanFixtures.KEG).completed })
        assertTrue(model.owned(farmB))
    }

    @Test
    fun ownedOnTheDetailIsTheListsFlagPerFarm() {
        val model = detail(ArtisanFixtures.JAR)!!
        assertFalse(model.owned(farmA))
        timed { model.toggleOwned() }
        assertTrue(model.state.await { it.isOwned }.isOwned)
        assertTrue(timed { store.slots(farmA, MachinesProgress.MACHINES, "(BC)15").completed })
        val list = MachineListModel(
            ArtisanFixtures.tables, store, ListDisplayOptionsStore(listPreferences), room.scope(Dispatchers.Default),
        )
        assertEquals(
            true,
            list.state.await { it.isLoaded }.rows.first { it.id == ArtisanFixtures.JAR }.isOwned,
        )
        timed { store.selectFarm(farmB) }
        assertFalse("farm B shows farm A's machine", model.owned(farmB))
        timed { store.selectFarm(farmA) }
        assertTrue(model.owned(farmA))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
