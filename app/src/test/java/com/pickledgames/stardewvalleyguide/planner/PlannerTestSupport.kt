package com.pickledgames.stardewvalleyguide.planner

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

/** A dispatcher that holds what it is given until [runAll], which runs the newest first: order is never luck. */
class HeldDispatcher : CoroutineDispatcher() {
    private val held = ArrayList<Runnable>()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        synchronized(held) { held += block }
    }

    val size: Int get() = synchronized(held) { held.size }

    fun runAll() {
        while (true) {
            val next = synchronized(held) { held.removeLastOrNull() } ?: break
            next.run()
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
}

/** A Room farm store with the writes counted, and models over it. */
class PlannerFixture(private val room: RoomTestDb) {
    val writes = AtomicInteger(0)
    private val preferences = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("farm-layout-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    fun farmStore(io: CoroutineDispatcher = room.io): FarmStore =
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, io) {
            writes.incrementAndGet()
            0L
        }

    val store = farmStore()
    val grid = CropGridStore(store)

    fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    fun farm(name: String = "Home"): StoredFarm = timed {
        val id = store.createFarm(name, FarmType.Standard)
        store.farms().first().first { it.id == id }
    }

    fun model(
        farm: Flow<StoredFarm?>,
        isPro: MutableStateFlow<Boolean> = MutableStateFlow(true),
        scope: CoroutineScope = room.scope(),
        grid: CropGridStore = this.grid,
        compute: CoroutineDispatcher = Dispatchers.Unconfined,
        onShowPaywall: () -> Unit = {},
    ) = FarmLayoutModel(farm, isPro, onShowPaywall, grid, scope, compute)

    /** The model's state once [farmId]'s layout is shown. */
    fun loaded(model: FarmLayoutModel, farmId: Long): FarmLayoutState =
        timed { model.state.first { it.isLoaded && it.farmId == farmId } }

    /** The stored layout of [farmId], after every write [after] was already asked for. */
    fun stored(farmId: Long, after: FarmLayoutModel? = null): CropGridRecord? = timed {
        after?.awaitWrites()
        grid.load(farmId)
    }

    companion object {
        const val TIMEOUT = 10_000L
    }
}
