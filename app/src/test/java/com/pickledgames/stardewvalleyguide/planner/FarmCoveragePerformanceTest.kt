package com.pickledgames.stardewvalleyguide.planner

import android.app.Application
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The worst layout: a 30 × 30 grid full of Deluxe Scarecrows (iOS measured 256 ms for one recount, Debug simulator).
 * Measured on the development Mac: under 1 ms for the coverage, 4 ms for a tap; the 50 ms budget is over ten times that,
 * for a slower or loaded machine.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmCoveragePerformanceTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val points = (0 until 30).flatMap { y -> (0 until 30).map { x -> GridPoint(x, y) } }

    /** The median of five runs, after three to warm up. */
    private fun median(run: () -> Unit): Long {
        repeat(3) { run() }
        return List(5) {
            val start = System.nanoTime()
            run()
            (System.nanoTime() - start) / 1_000_000
        }.sorted()[2]
    }

    @Test
    fun coverageOfAFullGridOfDeluxeScarecrows() {
        val layout = FarmLayout(GridSize(30, 30), points.map { Placement(CoverageTool.DELUXE_SCARECROW, it) })
        val millis = median { assertEquals(0, FarmCoverage.cropTiles(layout).protected.size) }
        println("FarmCoveragePerformanceTest coverage: $millis ms")
        assertTrue("$millis ms", millis <= BUDGET_MILLIS)
    }

    @Test
    fun oneTapRecountOfAFullGrid() {
        val fixture = PlannerFixture(room)
        val farm = fixture.farm()
        fixture.timed {
            fixture.grid.save(farm.id, CropGridRecord(30, 30, points.map { CropGridItem("deluxeScarecrow", it.x, it.y) }))
        }
        // Unconfined compute: the recount happens inside the tap.
        val model = fixture.model(MutableStateFlow(farm))
        fixture.loaded(model, farm.id)
        // The load's recount lands after the layout does, on Room's thread: wait for it before timing.
        fixture.timed { model.state.first { it.rows.size == 900 } }
        model.selectTool(CoverageTool.DELUXE_SCARECROW)
        var removed = false
        val millis = median {
            model.tap(0, 0)
            removed = !removed
            assertEquals(if (removed) 899 else 900, model.state.value.rows.size)
        }
        println("FarmCoveragePerformanceTest tap: $millis ms")
        assertTrue("$millis ms", millis <= BUDGET_MILLIS)
        fixture.stored(farm.id, model)
    }

    private companion object {
        const val BUDGET_MILLIS = 50L
    }
}
