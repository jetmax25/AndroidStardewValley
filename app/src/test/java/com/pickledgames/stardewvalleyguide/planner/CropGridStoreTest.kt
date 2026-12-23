package com.pickledgames.stardewvalleyguide.planner

import android.app.Application
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * iOS `CropGridStoreTests` and the two `CropPlannerScreenWiringTests` cases (`034ccf35`): the persisted bytes, per farm,
 * unknown tools dropped, and no write is a check-off.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CropGridStoreTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val fixture by lazy { PlannerFixture(room) }
    private val grid get() = fixture.grid

    private val sample = CropGridRecord(
        15, 15,
        listOf(CropGridItem("iridiumSprinkler", 7, 7), CropGridItem("scarecrow", 0, 14)),
    )

    private fun text(farmId: Long) = fixture.timed { fixture.store.slots(farmId, "cropGrid", "layout").textValue }

    private fun put(farmId: Long, text: String) = fixture.timed { fixture.store.setText(farmId, "cropGrid", "layout", text) }

    @Test
    fun theLayoutIsStoredAsJsonUnderOneId() {
        val farm = fixture.farm().id
        assertEquals("cropGrid", CropGridStore.DOMAIN)
        assertEquals("layout", CropGridStore.LAYOUT_ID)
        assertEquals(ProgressScope.HOST, ProgressScope.storedPlayerId(CropGridStore.DOMAIN, "someone"))
        fixture.timed { grid.save(farm, sample) }
        assertEquals(
            """{"height":15,"items":[{"kind":"iridiumSprinkler","x":7,"y":7},{"kind":"scarecrow","x":0,"y":14}],"width":15}""",
            text(farm),
        )
        assertEquals(sample, fixture.stored(farm))
    }

    @Test
    fun aHandWrittenPayloadDecodes() {
        val farm = fixture.farm().id
        put(farm, """{"width":30,"height":20,"items":[{"kind":"futureTool","x":1,"y":2}]}""")
        assertEquals(CropGridRecord(30, 20, listOf(CropGridItem("futureTool", 1, 2))), fixture.stored(farm))
    }

    @Test
    fun anUndecodableTextLoadsNothingAndIsNotRewritten() {
        val farm = fixture.farm()
        for (bad in listOf("not json", """{"width":15,"items":[]}""", """{"width":"15","height":15,"items":[]}""")) {
            put(farm.id, bad)
            assertNull(bad, fixture.stored(farm.id))
            val writes = fixture.writes.get()
            val model = fixture.model(MutableStateFlow(farm))
            val state = fixture.loaded(model, farm.id)
            assertEquals(FarmLayoutModel.DEFAULT_SIDE, state.width)
            assertEquals(emptyMap<GridPoint, CoverageTool>(), state.placements)
            assertEquals(bad, text(farm.id))
            assertEquals(writes, fixture.writes.get())
        }
    }

    @Test
    fun theLayoutIsPerFarm() {
        val one = fixture.farm("One").id
        val two = fixture.farm("Two").id
        fixture.timed { grid.save(one, sample) }
        assertNull("farm 1's layout leaked to farm 2", fixture.stored(two))
        val other = CropGridRecord(5, 5, emptyList())
        fixture.timed { grid.save(two, other) }
        assertEquals(sample, fixture.stored(one))
        assertEquals(other, fixture.stored(two))
    }

    @Test
    fun clearAndWritesNeverWriteAFlag() {
        val farm = fixture.farm().id
        fixture.timed { grid.save(farm, sample) }
        fixture.timed { grid.save(farm, CropGridRecord(30, 30, emptyList())) }
        var slots = fixture.timed { fixture.store.progress(farm, "cropGrid").first() }
        assertEquals(setOf("layout"), slots.keys)
        assertEquals(false, slots.getValue("layout").completed)
        assertNull(slots.getValue("layout").intValue)
        fixture.timed { grid.clear(farm) }
        assertNull(fixture.stored(farm))
        slots = fixture.timed { fixture.store.progress(farm, "cropGrid").first() }
        assertEquals(emptyList<String>(), slots.filterValues { it.completed || it.intValue != null }.keys.toList())
    }

    @Test
    fun aStoredToolThisBuildDoesNotKnowIsDropped() {
        val farm = fixture.farm()
        put(farm.id, """{"width":15,"height":15,"items":[{"kind":"pressureNozzle","x":1,"y":1},{"kind":"sprinkler","x":2,"y":2}]}""")
        val model = fixture.model(MutableStateFlow(farm))
        assertEquals(mapOf(GridPoint(2, 2) to CoverageTool.SPRINKLER), fixture.loaded(model, farm.id).placements)
    }
}
