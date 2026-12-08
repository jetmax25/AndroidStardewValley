package com.pickledgames.stardewvalleyguide.machines

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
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
import org.robolectric.annotation.Config

/**
 * ASV-461: [MachinesProgress]'s persisted names (LANES "Persisted names": domain `machines`, id `(BC)12`, completed =
 * owned, shared) and its writes, over a Room [FarmStore]. iOS `MachinesProgress.swift:10-36` and the Owned half of
 * `MachinesWiringTests.testOwnedIsACheckOffAndTheCalculatorsControlsAreNot` (the ad hook is S8's: a check-off is the
 * completion slot, ASV-305).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MachinesProgressTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("machines-progress-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val progress = MachinesProgress(store)

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    @Test
    fun theDomainIsMachinesAndShared() {
        assertEquals("machines", MachinesProgress.MACHINES)
        assertEquals(ProgressScope.SHARED, ProgressScope.of(MachinesProgress.MACHINES))
    }

    @Test
    fun ownedIsACheckOffInTheCompletionSlotUnderTheItemId() {
        val farm = timed { store.createFarm("A", FarmType.Standard) }
        timed { progress.toggleOwned(farm, "(BC)12") }
        assertEquals(
            "Owned is a check-off: the completion slot alone",
            TrackerSlots(completed = true),
            timed { store.slots(farm, "machines", "(BC)12") },
        )
        assertTrue(timed { progress.isOwned(farm, "(BC)12") })
        assertEquals(setOf("(BC)12"), timed { progress.ownedIds(farm).first() })
        timed { progress.toggleOwned(farm, "(BC)12") }
        assertFalse("unticking is the same box", timed { store.slots(farm, "machines", "(BC)12") }.completed)
    }

    @Test
    fun aFarmhandWritesTheHostsRow() {
        val farm = timed { store.createFarm("A", FarmType.Standard) }
        timed { store.toggleCompleted(farm, MachinesProgress.MACHINES, "(BC)12", playerId = "farmhand-1") }
        assertTrue("a shared domain stores under the host", timed { progress.isOwned(farm, "(BC)12") })
    }

    @Test
    fun anUnsourcedIdIsNeverWritten() {
        val farm = timed { store.createFarm("A", FarmType.Standard) }
        timed { progress.toggleOwned(farm, "(UNSOURCED)odd-machine") }
        timed { progress.setOwned(farm, "(UNSOURCED)odd-machine", true) }
        assertEquals(emptyMap<String, TrackerSlots>(), timed { store.progress(farm, MachinesProgress.MACHINES).first() })
        timed { progress.setOwned(farm, "(BC)15", true) }
        assertEquals(setOf("(BC)15"), timed { progress.ownedIds(farm).first() })
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
