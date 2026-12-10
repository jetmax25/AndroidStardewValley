package com.pickledgames.stardewvalleyguide.checklists

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.achievements.AchievementsSource
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCollection
import com.pickledgames.stardewvalleyguide.equipment.EquipmentScreenSource
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.MonstersSource
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListModels
import com.pickledgames.stardewvalleyguide.perfection.PerfectionSource
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.skills.SkillsSource
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-537 (BACKLOG 13.4.2): a write on a co-op group's source whose scope was cancelled before the source's first
 * emission (a player switch or a pop just after the tap: `sourcePerPlayer` cancels the old player's source scope)
 * returns instead of waiting for ever on the shared farm flow that will never replay. Each source is built on a scope
 * already cancelled, over a store whose current farm exists, so the only thing the write could wait on is the source's
 * own shared flow. On the old code (`farm.first()` / `progress.first()`) each case times out (recorded in the PR).
 *
 * The Perfection cases run the write as `PerfectionSourceListTrackers` does, under [PerfectionListModels.toggleLock],
 * on its own thread, and check a later tick gets the lock: on the old code the hung write held it and blocked every
 * later Perfection tick.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CancelledSourceWriteTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("cancelled-source-write-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farmId = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        .also { preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, it).commit() }
    private val guideData = GuideDataTestFiles.guideData()

    /** A scope cancelled before anything is built on it: a source's `shareIn` there never emits. */
    private val cancelled: CoroutineScope = CoroutineScope(Job()).also { it.cancel() }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    /** Runs [write] as a tap's write; fails if it has not returned within [TIMEOUT] ms. */
    private fun returns(write: suspend () -> Unit) = runBlocking { withTimeout(TIMEOUT) { write() } }

    /**
     * A Perfection box's tap as `PerfectionSourceListTrackers` runs it: [write] under [PerfectionListModels.toggleLock],
     * on a thread of its own with no timeout of its own. A later tick must then get the lock within [TIMEOUT] ms (on
     * the old code the hung write held it for ever, so this fails first), and the tap must have returned.
     */
    private fun tapUnderToggleLock(write: suspend () -> Unit) = runBlocking {
        val tap = launch(Dispatchers.Default) { PerfectionListModels.toggleLock.withLock { write() } }
        try {
            val later = withTimeoutOrNull(TIMEOUT) { PerfectionListModels.toggleLock.withLock { true } }
            assertEquals("a later Perfection tick never got the toggle lock", true, later)
            assertEquals("the tap's write never returned", true, withTimeoutOrNull(TIMEOUT) { tap.join(); true })
        } finally {
            tap.cancel()
        }
    }

    /** Every stored progress row of the farm, after Room's one thread ran everything it was handed. */
    private fun rows(): List<String> = runBlocking {
        withContext(room.io) {}
        room.db.getTrackerProgressDao().allRows(farmId).map { "${it.domain}/${it.entityId}/${it.playerId}" }
    }

    private fun assertNoRow() = assertEquals("the write landed a row", emptyList<String>(), rows())

    @Test
    fun aWriteOnASourceCancelledBeforeItsFirstEmission_returns_monsters() {
        val source = runBlocking { MonstersSource.load(guideData, store, cancelled) }
        returns { source.write { it.step(source.goals.first().id, 1) } }
        assertNoRow()
    }

    @Test
    fun aWriteOnASourceCancelledBeforeItsFirstEmission_returns_skills() {
        val source = runBlocking { SkillsSource.load(guideData, store, cancelled) }
        returns { source.write { progress, _ -> progress.setLevel(source.data.skills.first().id, 3) } }
        assertNoRow()
    }

    @Test
    fun aWriteOnASourceCancelledBeforeItsFirstEmission_returns_equipment() {
        val source = runBlocking { EquipmentScreenSource.load(guideData, store, cancelled) }
        val row = source.catalog.entries(EquipmentCollection.entries.first()).first()
        returns { source.toggle(row.id) }
        assertNoRow()
    }

    @Test
    fun aWriteOnASourceCancelledBeforeItsFirstEmission_returns_achievements() {
        val source = runBlocking { AchievementsSource.load(guideData, store, cancelled) }
        returns { source.write { it.toggle(source.achievements.first().id) } }
        assertNoRow()
    }

    @Test
    fun aWriteOnASourceCancelledBeforeItsFirstEmission_returns_perfectionToggleStardrop() {
        val source = runBlocking { PerfectionSource.load(guideData, store, cancelled) }
        tapUnderToggleLock { source.toggleStardrop(source.data.stardrops.first().id) }
        assertNoRow()
    }

    @Test
    fun aWriteOnASourceCancelledBeforeItsFirstEmission_returns_perfectionToggleShipped() {
        val source = runBlocking { PerfectionSource.load(guideData, store, cancelled) }
        tapUnderToggleLock { source.toggleShipped(source.data.shipping.first().id) }
        assertNoRow()
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
