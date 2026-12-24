package com.pickledgames.stardewvalleyguide.planner

import android.app.Application
import android.os.Looper
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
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

/** iOS `FarmLayoutViewModelTests` (`PlannerScreenModelTests.swift`, `034ccf35`), and the model's ordering and loading. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmLayoutModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val fixture by lazy { PlannerFixture(room) }
    private val farm by lazy { fixture.farm() }
    private val current by lazy { MutableStateFlow<StoredFarm?>(farm) }

    private fun model(isPro: MutableStateFlow<Boolean> = MutableStateFlow(true)): FarmLayoutModel =
        fixture.model(current, isPro).also { fixture.loaded(it, farm.id) }

    private val FarmLayoutModel.now get() = state.value

    private fun items(vararg items: CropGridItem, width: Int = 15, height: Int = 15) =
        CropGridRecord(width, height, items.toList())

    @Test
    fun oneIridiumSprinklerOnAnEmptyGridReads24TilesWatered() {
        val model = model()
        assertEquals("15 by 15", model.now.sizeText)
        assertEquals("0 tiles watered, 0 protected", model.now.summaryText)
        model.selectTool(CoverageTool.IRIDIUM_SPRINKLER)
        model.tap(7, 7)
        assertEquals("24 tiles watered, 0 protected", model.now.summaryText)
        assertEquals(24, model.now.watered.size)
    }

    @Test
    fun tapPlacesAndTapAgainRemoves() {
        val model = model()
        model.selectTool(CoverageTool.SCARECROW)
        model.tap(0, 0)
        assertEquals(mapOf(GridPoint(0, 0) to CoverageTool.SCARECROW), model.now.placements)
        assertTrue(model.now.protected.isNotEmpty())
        model.tap(0, 0)
        assertEquals(emptyMap<GridPoint, CoverageTool>(), model.now.placements)
        assertEquals("0 tiles watered, 0 protected", model.now.summaryText)
        fixture.stored(farm.id, model)
        val writes = fixture.writes.get()
        model.tap(15, 0)
        model.tap(-1, 0)
        assertEquals("outside the grid", emptyMap<GridPoint, CoverageTool>(), model.now.placements)
        fixture.stored(farm.id, model)
        assertEquals(writes, fixture.writes.get())
    }

    @Test
    fun shrinkingDropsOutsidePlacementsAndSizeIsClamped() {
        val model = model()
        model.tap(14, 14)
        model.tap(2, 2)
        model.setWidth(10)
        assertEquals(setOf(GridPoint(2, 2)), model.now.placements.keys)
        model.setHeight(99)
        assertEquals(30, model.now.height)
        model.setWidth(1)
        assertEquals(5, model.now.width)
    }

    @Test
    fun everyEditSavesTheLayoutAndAReloadReadsIt() {
        val model = model()
        val before = fixture.writes.get()
        model.tap(7, 7)
        model.setWidth(20)
        model.clear()
        model.tap(1, 1)
        assertEquals(
            items(CropGridItem("iridiumSprinkler", 1, 1), width = 20),
            fixture.stored(farm.id, model),
        )
        assertEquals(4, fixture.writes.get() - before)

        fixture.timed { fixture.grid.save(farm.id, items(CropGridItem("qualitySprinkler", 3, 4), width = 30, height = 30)) }
        val writes = fixture.writes.get()
        val again = model()
        assertEquals("30 by 30", again.now.sizeText)
        assertEquals(mapOf(GridPoint(3, 4) to CoverageTool.QUALITY_SPRINKLER), again.now.placements)
        assertEquals("8 tiles watered, 0 protected", again.now.summaryText)
        fixture.stored(farm.id, again)
        assertEquals("a load stores nothing", writes, fixture.writes.get())
    }

    @Test
    fun noStoredLayoutIsAnEmpty15By15() {
        val model = model()
        assertEquals(GridSize(15, 15), model.now.size)
        assertEquals(emptyList<FarmLayoutItemRow>(), model.now.rows)
        assertEquals(CoverageTool.IRIDIUM_SPRINKLER, model.now.tool)
    }

    @Test
    fun oneAccessibilitySummaryPerPlacedItemNotPerTile() {
        val model = model()
        model.setWidth(30)
        model.setHeight(30)
        model.tap(7, 7)
        model.selectTool(CoverageTool.SCARECROW)
        model.tap(15, 15)
        val rows = model.now.rows
        assertEquals("one row per placed item", 2, rows.size)
        assertEquals("Iridium Sprinkler, waters 24 tiles", rows[0].title)
        assertEquals("Column 8, row 8", rows[0].subtitle)
        assertEquals("Scarecrow, protects 248 tiles", rows[1].title)
        assertEquals("24 tiles watered, 248 protected", model.now.summaryText)
        model.remove(rows[0])
        assertEquals(listOf("Scarecrow, protects 248 tiles"), model.now.rows.map { it.title })
    }

    @Test
    fun everyToolHasADistinctMarkAndName() {
        val tools = CoverageTool.values()
        assertEquals(tools.size, tools.map(LayoutText::mark).toSet().size)
        assertEquals(tools.size, tools.map(LayoutText::name).toSet().size)
    }

    @Test
    fun unlockWithoutRelaunch() {
        var paywalls = 0
        val isPro = MutableStateFlow(false)
        val model = fixture.model(current, isPro, onShowPaywall = { paywalls++ })
        assertFalse(model.isPro.value)
        model.showPaywall()
        isPro.value = true
        assertTrue(model.isPro.value)
        assertEquals(1, paywalls)
    }

    @Test
    fun rapidTapsEndWithTheLastLayoutStored() {
        val held = HeldDispatcher()
        val grid = CropGridStore(fixture.farmStore(held))
        val model = fixture.model(current, grid = grid)
        held.runAll()
        assertTrue(model.now.isLoaded)
        // The writes are held until every tap is in, then run newest first: only one writer keeps them in order.
        for (x in 0 until 10) model.tap(x, 0)
        for (x in 0 until 5) model.tap(x, 0)
        assertTrue(held.size > 0)
        held.runAll()
        assertEquals(
            items(*(5 until 10).map { CropGridItem("iridiumSprinkler", it, 0) }.toTypedArray()),
            fixture.stored(farm.id),
        )
    }

    @Test
    fun writesAlreadyAskedForLandAfterTheScopeIsCancelled() {
        val held = HeldDispatcher()
        val scope = room.scope()
        val model = fixture.model(current, scope = scope, grid = CropGridStore(fixture.farmStore(held)))
        held.runAll()
        model.tap(1, 1)
        model.tap(2, 2)
        scope.cancel()
        held.runAll()
        assertEquals(
            items(CropGridItem("iridiumSprinkler", 1, 1), CropGridItem("iridiumSprinkler", 2, 2)),
            fixture.stored(farm.id),
        )
    }

    @Test
    fun aLoadClampsDropsOutsideAndKeepsTheFirstDuplicateWritingNothing() {
        fixture.timed {
            fixture.grid.save(
                farm.id,
                items(
                    CropGridItem("sprinkler", 2, 2), CropGridItem("scarecrow", 2, 2),
                    CropGridItem("sprinkler", 30, 0), CropGridItem("sprinkler", 4, 0), width = 99, height = 1,
                ),
            )
        }
        val writes = fixture.writes.get()
        val model = model()
        assertEquals(GridSize(30, 5), model.now.size)
        assertEquals(
            mapOf(GridPoint(4, 0) to CoverageTool.SPRINKLER, GridPoint(2, 2) to CoverageTool.SPRINKLER),
            model.now.placements,
        )
        assertEquals("reading order", listOf("4.0", "2.2"), model.now.rows.map { it.id })
        fixture.stored(farm.id, model)
        assertEquals(writes, fixture.writes.get())
    }

    @Test
    fun eachFarmShowsItsOwnLayoutAndAnEditBeforeItIsReadIsIgnored() {
        val other = fixture.farm("Other")
        val held = HeldDispatcher()
        val model = fixture.model(current, grid = CropGridStore(fixture.farmStore(held)))
        model.tap(0, 0)
        assertFalse(model.now.isLoaded)
        held.runAll()
        model.tap(1, 1)
        current.value = other
        model.tap(3, 3)
        assertEquals(emptyMap<GridPoint, CoverageTool>(), model.now.placements)
        held.runAll()
        assertEquals(emptyMap<GridPoint, CoverageTool>(), model.now.placements)
        assertNull(fixture.stored(other.id))
        current.value = farm
        held.runAll()
        assertEquals(setOf(GridPoint(1, 1)), model.now.placements.keys)
        current.value = null
        assertFalse(model.now.isLoaded)
        assertEquals(emptyMap<GridPoint, CoverageTool>(), model.now.placements)
    }

    @Test
    fun itFollowsTheStoresCurrentFarm() {
        val model = fixture.model(fixture.store.currentFarm())
        assertEquals(farm.id, fixture.loaded(model, farm.id).farmId)
    }

    @Test
    fun aLargeLayoutIsCountedOffThreadAndAStaleCountIsDropped() {
        val full = (0 until 30).flatMap { y -> (0 until 30).map { x -> CropGridItem("deluxeScarecrow", x, y) } }
            .drop(2)
        fixture.timed { fixture.grid.save(farm.id, items(*full.toTypedArray(), width = 30, height = 30)) }
        val compute = HeldDispatcher()
        // The store is held too: the load then runs here, so its recount is queued by the time runAll returns.
        val held = HeldDispatcher()
        val model = fixture.model(current, compute = compute, grid = CropGridStore(fixture.farmStore(held)))
        held.runAll()
        assertTrue(model.now.isLoaded)
        assertEquals("not counted on this thread", 0, model.now.rows.size)
        assertTrue("the screen is told the totals are not in yet", model.now.isCounting)
        model.tap(0, 0)
        model.tap(1, 0)
        assertEquals(900, model.now.placements.size)
        assertEquals(3, compute.size)
        // Newest first: the two older counts finish last and must not replace it.
        compute.runAll()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(900, model.now.rows.size)
        assertFalse(model.now.isCounting)
    }
}
