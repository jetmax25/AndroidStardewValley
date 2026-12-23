package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-603: what [FarmStore.writes] reports. Ports the store half of iOS `TrackerCheckOffTests` and
 * `NotesTodosCheckOffTests`. The collector runs unconfined on the writer's thread, so a report is in [reports] by the
 * time the write returns.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmWriteTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData by lazy { GuideDataTestFiles.guideData() }
    private val store by lazy {
        FarmStore(
                room.db.getFarmDao(), room.db.getTrackerProgressDao(),
                context.getSharedPreferences("farm-write-test", Context.MODE_PRIVATE), room.io
        )
    }
    private val reports = mutableListOf<FarmWrite>()

    /** A farm, with every report of [store] from now on kept. */
    private fun farm(): Long {
        val id = room.db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
        CoroutineScope(room.scope().coroutineContext).launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) {
            store.writes.collect { reports += it }
        }
        return id
    }

    private fun taken(): List<FarmWrite> = reports.toList().also { reports.clear() }

    private fun checkOff(
            farm: Long, domain: String, id: String, checked: Boolean, changed: Boolean = true,
            milestone: Boolean = false, player: String = ProgressScope.HOST
    ) = FarmWrite.CheckOff(farm, domain, id, player, checked, changed, milestone)

    @Test
    fun aTrackerToggleReportsBothDirections() = runBlocking {
        val farm = farm()
        store.toggleCompleted(farm, "walnuts", "w1")
        store.toggleCompleted(farm, "walnuts", "w1")
        assertEquals(
                listOf(checkOff(farm, "walnuts", "w1", true), checkOff(farm, "walnuts", "w1", false)),
                taken()
        )
    }

    @Test
    fun aReportNamesTheRowsPlayer() = runBlocking {
        val farm = farm()
        store.setCompleted(farm, TrackerDomains.FISH, "(O)128", true, "p2")
        store.setCompleted(farm, TrackerDomains.MUSEUM, "m", true, "p2")
        assertEquals(
                listOf(
                        checkOff(farm, TrackerDomains.FISH, "(O)128", true, player = "p2"),
                        checkOff(farm, TrackerDomains.MUSEUM, "m", true)
                ),
                taken()
        )
    }

    @Test
    fun theReportIsSentAfterTheCommit() = runBlocking {
        val farm = farm()
        val seen = mutableListOf<Boolean>()
        room.scope().launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) {
            store.writes.collect {
                seen += room.db.openHelper.readableDatabase.inTransaction()
                seen += room.db.getTrackerProgressDao().find(farm, "walnuts", "w1", "")?.completed == true
            }
        }
        store.toggleCompleted(farm, "walnuts", "w1")
        assertEquals(listOf(false, true), seen)
    }

    @Test
    fun setCompletedToTheStoredStateReportsUnchanged() = runBlocking {
        val farm = farm()
        store.setCompleted(farm, "walnuts", "w1", false)
        store.setCompleted(farm, "walnuts", "w1", true)
        store.setCompleted(farm, "walnuts", "w1", true)
        assertEquals(
                listOf(
                        checkOff(farm, "walnuts", "w1", false, changed = false),
                        checkOff(farm, "walnuts", "w1", true),
                        checkOff(farm, "walnuts", "w1", true, changed = false)
                ),
                taken()
        )
    }

    @Test
    fun aToDoTickOverASetFlagReportsChanged() = runBlocking {
        val farm = farm()
        store.setCompleted(farm, TodoStore.DOMAIN, "t", true)
        store.setCompleted(farm, TodoStore.DOMAIN, "t", true)
        store.setCompleted(farm, TodoStore.DOMAIN, "t", false)
        store.setCompleted(farm, TodoStore.DOMAIN, "t", false)
        assertEquals(listOf(true, true, true, false), taken().map { (it as FarmWrite.CheckOff).changed })
    }

    @Test
    fun aRefusedConditionalToggleReportsNothing() = runBlocking {
        val farm = farm()
        assertNull(store.toggleCompletedIf(farm, "walnuts", "w1") { false })
        assertEquals(emptyList<FarmWrite>(), taken())
        assertEquals(true, store.toggleCompletedIf(farm, "walnuts", "w1") { true })
        assertEquals(listOf(checkOff(farm, "walnuts", "w1", true)), taken())
    }

    @Test
    fun valuesTextsAndTheDailyResetReportNothing() = runBlocking {
        val farm = farm()
        store.setValue(farm, "walnuts", "w1", 3)
        store.updateValue(farm, "walnuts", "w1") { 4 }
        store.setText(farm, "walnuts", "w1", "x")
        store.advanceDay(farm)
        assertEquals(emptyList<FarmWrite>(), taken())
    }

    @Test
    fun anEditReportsNoCheckOffAndStillWrites() = runBlocking {
        val farm = farm()
        store.setCompleted(farm, "walnuts", "w1", true, checkOff = false)
        store.toggleCompleted(farm, "walnuts", "w2", checkOff = false)
        store.toggleCompletedIf(farm, "walnuts", "w3", checkOff = false) { true }
        assertEquals(emptyList<FarmWrite>(), taken())
        assertEquals(setOf("w1", "w2", "w3"), store.rows(farm, "walnuts").filterValues { it.completed }.keys)
    }

    @Test
    fun anImportReportsImportedAndNoCheckOff() = runBlocking {
        val farm = farm()
        store.applyImport(farm) { setCompleted("walnuts", "w1", true) }
        assertEquals(listOf(FarmWrite.Imported(farm)), taken())
    }

    @Test
    fun aRolledBackImportReportsNothing() = runBlocking {
        val farm = farm()
        runCatching { store.applyImport(farm) { setCompleted("walnuts", "w1", true); error("rolled back") } }
        assertEquals(emptyList<FarmWrite>(), taken())
    }

    @Test
    fun aGiftReportsQuietOnly_andARefusedOneNothing() = runBlocking {
        val farm = farm()
        val villager: VillagerRow = guideData.villagers().rows.first { it.id == "Abigail" }
        val friendship = FriendshipProgress(store, farm) { ProgressScope.HOST }
        assertTrue(friendship.logGift(villager, 1))
        assertEquals(listOf<FarmWrite>(FarmWrite.QuietOnly), taken())
        assertEquals(false, friendship.logGift(villager, 1))
        assertEquals(emptyList<FarmWrite>(), taken())
    }

    @Test
    fun theBundlesCompletingSlotSetsTheMilestoneAndAnExtraSlotDoesNot() = runBlocking {
        val farm = farm()
        // A bundle that needs fewer rows than it lists, so it has an extra slot.
        val bundle: BundleRow = guideData.bundles().rows.first {
            it.variant == GuideData.STANDARD_BUNDLE_VARIANT && it.needed in 2 until it.items.size &&
                    it.items.all { item -> item.alternativeGroup == null }
        }
        val keys = CommunityCenterSlots.recordKeys(bundle).map { CcKey(TrackerDomains.CC_STANDARD, it) }
        for (key in keys.take(bundle.needed + 1)) store.toggleCommunityCenter(guideData, farm, key)
        assertEquals(
                List(bundle.needed + 1) { it == bundle.needed - 1 },
                taken().map { (it as FarmWrite.CheckOff).completedMilestone }
        )
        // Unticking and ticking the completing slot again does not count: the extra slot keeps the bundle complete.
        store.toggleCommunityCenter(guideData, farm, keys[0])
        store.toggleCommunityCenter(guideData, farm, keys[0])
        assertEquals(listOf(false, false), taken().map { (it as FarmWrite.CheckOff).completedMilestone })
    }

    @Test
    fun aMilestoneIsReportedOnlyOnACheckOnThatChangedTheFlag() = runBlocking {
        val farm = farm()
        store.setCompleted(farm, "walnuts", "w1", true, completedMilestone = true)
        store.setCompleted(farm, "walnuts", "w1", true, completedMilestone = true)
        store.setCompleted(farm, "walnuts", "w1", false, completedMilestone = true)
        assertEquals(listOf(true, false, false), taken().map { (it as FarmWrite.CheckOff).completedMilestone })
    }

    @Test
    fun aCommunityCenterTickIsWrittenWhenTheGuideTablesCannotBeRead() = runBlocking {
        val farm = farm()
        val broken = GuideData(FileGuideDataSource(java.io.File("no-such-guidedata")))
        store.toggleCommunityCenter(broken, farm, CcKey(TrackerDomains.CC_STANDARD, "x"))
        assertEquals(listOf(checkOff(farm, TrackerDomains.CC_STANDARD, "x", true)), taken())
    }
}
