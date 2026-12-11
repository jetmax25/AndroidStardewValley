package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorModel
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorState
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-533 (BACKLOG 12.1, the `FriendshipEditorEdits` part): the villager page's tap-order lock is process-wide, one per
 * farm and villager ([FriendshipEditorEdits.editLockFor]), so a page open on two tabs (two [FriendshipEditorEdits],
 * DECISIONS A18) writes in tap order across both.
 *
 * Its own database and a [FarmStore] on `Dispatchers.IO` (never `RoomTestDb.io`, one thread, which would queue the
 * writes whatever the lock); nothing collects from it, so it is closed after both writes have returned (A15's
 * no-live-collector case).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FriendshipEditsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /**
     * Two editors of Abigail on one farm, each on its own scope over `Dispatchers.IO`. The first tap (+1, to 5) is
     * held by a gate in its write player, inside the edit lock; the second editor then taps (-1, to 3). Under one
     * lock the second write waits for the first, so the store ends on the second (last) tap's 3. With a lock per
     * editor the second write lands while the first is held, and the first then overwrites it with 5.
     */
    @Test
    fun twoEditorsOfOneVillager_writeInTapOrder() {
        val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
        val preferences = context.getSharedPreferences("friendship-edits-test", Context.MODE_PRIVATE)
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.IO)
        val scopes = List(2) { CoroutineScope(Dispatchers.IO + Job()) }
        val gate = CompletableDeferred<Unit>()
        try {
            val farm = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            runBlocking { FriendshipProgress(store, farm) { ProgressScope.HOST }.setHearts(4, ABIGAIL.id) }
            val held = FriendshipProgress(store, farm, writePlayer = { gate.await(); ProgressScope.HOST })
            val first = FriendshipEditorEdits(FriendshipEditorModel(ABIGAIL, held), scopes[0])
            val second = FriendshipEditorEdits(FriendshipEditorModel(ABIGAIL, FriendshipProgress(store, farm) { ProgressScope.HOST }), scopes[1])
            listOf(first, second).forEach { it.onStore(FriendshipEditorState(4, 10, false, true, ABIGAIL.name)) }

            assertTrue(first.stepHearts(+1))
            assertTrue(second.stepHearts(-1))
            // With one lock the second write cannot land while the first is held: wait for it a bounded time, so a
            // lock per editor (the second landing at once) is caught, then release the first.
            runBlocking { withTimeoutOrNull(1_000) { while (hearts(store, farm) != 3) delay(10) } }
            gate.complete(Unit)
            runBlocking { withTimeout(10_000) { scopes.flatMap { it.coroutineContext[Job]!!.children.toList() }.joinAll() } }

            assertEquals("the last tap's hearts", 3, hearts(store, farm))
        } finally {
            // Never leave the first write parked inside editLockFor(farm, "Abigail"): the lock is process-wide.
            gate.complete(Unit)
            scopes.forEach { it.cancel() }
            db.close()
        }
    }

    private fun hearts(store: FarmStore, farm: Long): Int? =
        runBlocking { store.slots(farm, TrackerDomains.FRIENDSHIP_HEARTS, ABIGAIL.id).intValue }

    private companion object {
        val ABIGAIL = VillagerRow("Abigail", "Abigail", Birthday("fall", 13), true, true, emptyList())
    }
}
