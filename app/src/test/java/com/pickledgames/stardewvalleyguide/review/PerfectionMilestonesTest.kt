package com.pickledgames.stardewvalleyguide.review

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.day.FarmDayFollow
import com.pickledgames.stardewvalleyguide.day.FarmDayHook
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCalculator
import com.pickledgames.stardewvalleyguide.perfection.PerfectionData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.widgets.WidgetRefresher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * iOS `PerfectionMilestoneTests`, `034ccf35`, over the app's farm store: check-ons and imports reach the prompter
 * through `FarmStore.writes`, and a day-hook pass is [PerfectionMilestoneWatch.refresh].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PerfectionMilestonesTest {
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private val harness = ReviewHarness()
    private lateinit var store: FarmStore
    private var farmId = 0L

    /** What the pass's percent is, moved by hand, and how often it was asked for. */
    private var percent: Int? = 24
    private var percentReads = 0
    private lateinit var watch: PerfectionMilestoneWatch

    private val defaultHook = FarmDayHook.create
    private val defaultPlaced = WidgetRefresher.placed

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
        store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        farmId = newFarm("Sunny")
        select(farmId)
        watch = watch(harness.milestones)
        harness.prompter.follow(store)
        pass() // launch: the farm is seen at 24 %, silently
    }

    @After
    fun restore() {
        harness.prompter.stop()
        FarmDayHook.create = defaultHook
        WidgetRefresher.placed = defaultPlaced
        preferences.edit().clear().commit()
    }

    private fun watch(milestones: PerfectionMilestones) = PerfectionMilestoneWatch(
        store, milestones, { percentReads++; percent }, Dispatchers.Unconfined,
    )

    private fun newFarm(name: String): Long = room.db.getFarmDao().insertFarm(Farm(name, FarmType.Standard))

    private fun select(farm: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
    }

    private fun pass(at: Int? = percent) = runBlocking {
        percent = at
        watch.refresh()
    }

    /**
     * A check-on through the store on [farm]; true when it carried a milestone. The version's ask is given back first,
     * and the session stays 2, so the count path never asks.
     */
    private fun checkOn(id: String, farm: Long = farmId, milestone: Boolean = false): Boolean {
        preferences.edit().remove(ReviewPromptPolicy.LAST_ASKED_VERSION).commit()
        harness.preferences.edit().remove(ReviewPromptPolicy.LAST_ASKED_VERSION).commit()
        val before = harness.requests
        runBlocking { store.setCompleted(farm, DOMAIN, id, true, completedMilestone = milestone) }
        harness.prompter.launch(Activity())
        return harness.requests > before
    }

    private fun pending(farm: Long = farmId): Int? = harness.preferences.all[PerfectionMilestones.pendingKey(farm)] as Int?

    private fun stored(farm: Long = farmId): String? = harness.preferences.getString(PerfectionMilestones.key(farm), null)

    @Test
    fun aCrossingSeenByTheHookIsAskedOnTheNextCheckOnOnce() {
        assertEquals("", stored())
        pass(at = 26)
        assertEquals("25", stored())
        assertEquals(25, pending())
        assertEquals("the hook never asks by itself", 0, harness.play.prepared)
        assertTrue("the next check-on carries it", checkOn("a"))
        assertNull("consumed", pending())
        assertEquals("exactly once", false, checkOn("b"))
    }

    @Test
    fun aHeldBackCheckOnLeavesTheCrossingForTheNextEligibleOne() {
        pass(at = 55)
        assertEquals(50, pending())
        harness.formShowing = true
        assertEquals(false, checkOn("a"))
        assertEquals(false, checkOn("b"))
        assertEquals("the crossing stays pending", 50, pending())
        assertEquals("25,50", stored())
        harness.formShowing = false
        assertTrue("the first check-on that can ask carries it", checkOn("c"))
        assertNull(pending())
        pass(at = 55)
        assertEquals("once for that threshold", false, checkOn("d"))
    }

    @Test
    fun aHeldBackBundleCheckOnNeverTouchesTheCrossing() {
        pass(at = 26)
        harness.ads.isShowing = true
        checkOn("a", milestone = true)
        assertEquals(25, pending())
    }

    @Test
    fun noNewThresholdLeavesNothingPending() {
        pass(at = 26)
        checkOn("a")
        pass(at = 27)
        assertNull(pending())
        assertEquals(false, checkOn("b"))
    }

    @Test
    fun aPendingCrossingSurvivesARelaunchAndAnAskedOneNeverReturns() {
        pass(at = 26)
        val relaunched = PerfectionMilestones(harness.preferences)
        assertTrue("persisted until asked", relaunched.consumePending(farmId))
        watch = watch(PerfectionMilestones(harness.preferences))
        pass(at = 24)
        pass(at = 26)
        assertNull("25 was reached on this farm: never again", pending())
    }

    @Test
    fun aSecondFarmFiresItsOwn() {
        pass(at = 26)
        checkOn("a")
        val second = newFarm("Second")
        select(second)
        pass(at = 24)
        pass(at = 26)
        assertTrue("the second farm's own 25", checkOn("b", second))
        assertEquals("25", stored())
    }

    @Test
    fun firstSightingSeedsSilently() {
        val other = newFarm("Other")
        select(other)
        pass(at = 60)
        assertEquals("a farm already at 60 % gets no free moment", "25,50", stored(other))
        assertNull(pending(other))
        assertEquals(false, checkOn("a", other))
        pass(at = 76)
        assertTrue(checkOn("b", other))
    }

    @Test
    fun aJumpOverTwoThresholdsOrTwoPassesAsksOnce() {
        pass(at = 49)
        checkOn("a") // 25
        pass(at = 76)
        assertEquals("25,50,75", stored())
        assertEquals(75, pending())
        pass(at = 100)
        assertEquals("two passes before a check-on: one pending, the highest", 100, pending())
        assertTrue(checkOn("b"))
        assertEquals(false, checkOn("c"))
    }

    @Test
    fun nilPercentOrNoFarmRecordsNothing() {
        pass(at = null)
        assertEquals("", stored())
        assertNull(pending())
        room.db.getFarmDao().deleteFarm(runBlocking { room.db.getFarmDao().observeFarms().first() }.single())
        percentReads = 0
        pass(at = 80)
        assertEquals(0, percentReads)
        assertEquals("", stored())
    }

    @Test
    fun theKeysAreTheDeclaredNames() {
        assertEquals("review.perfectionMilestones.7", PerfectionMilestones.key(7))
        assertEquals("review.perfectionMilestonePending.7", PerfectionMilestones.pendingKey(7))
        assertEquals(listOf(25, 50, 75, 100), PerfectionMilestones.THRESHOLDS)
    }

    @Test
    fun theDetectorReadsTheWidgetsPercent() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        PerfectionData.load(guideData).stardrops.forEach {
            store.setCompleted(farmId, PerfectionTrackers.STARDROP, it.id, true, checkOff = false)
        }
        val farm: StoredFarm = store.currentFarm().first()!!
        val widget = PerfectionCalculator(store, guideData, PerfectionData.load(guideData))
            .summary(farm).first().overallTrackedWholePercent!!
        assertTrue("progress is counted, so equality is not 0 == 0", widget > 0)
        assertEquals(widget, PerfectionMilestoneWatch.appPercent(context, store)(farm))
    }

    @Test
    fun aPassComputesThePercentOnceAndNoneWhenAllFired() {
        percentReads = 0
        pass(at = 26)
        assertEquals(1, percentReads)
        harness.preferences.edit().putString(PerfectionMilestones.key(farmId), "25,50,75,100").commit()
        percentReads = 0
        pass(at = 30)
        assertEquals("nothing left to detect: no percent", 0, percentReads)
    }

    @Test
    fun editAndRemovePathsNeverFireOrConsume() {
        pass(at = 26)
        runBlocking {
            store.setCompleted(farmId, DOMAIN, "a", false)
            store.setValue(farmId, DOMAIN, "v", 5)
            store.setText(farmId, DOMAIN, "t", "note")
            store.setText(farmId, DOMAIN, "t", null)
            store.setValue(farmId, DOMAIN, "v", null)
            store.setCompleted(farmId, DOMAIN, "edit", true, checkOff = false)
            store.noteCheckOff()
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("no edit or remove asks", 0, harness.play.prepared)
        assertEquals("and none is counted", 0, harness.policy.checkoffCount)
        assertEquals("and none consumes the pending crossing", 25, pending())
        assertTrue(checkOn("a"))
        runBlocking { store.setCompleted(farmId, DOMAIN, "a", false) }
        pass(at = 24)
        assertEquals(false, checkOn("a"))
        pass(at = 26)
        assertEquals("25 never re-fires", false, checkOn("b"))
    }

    @Test
    fun saveImportClearsPendingAndRebaselinesSilently() {
        pass(at = 26)
        assertEquals(25, pending())
        import(farmId)
        assertEquals("an import is not a check-on", 0, harness.policy.checkoffCount)
        assertEquals(false, checkOn("a"))
        pass(at = 60)
        assertEquals("what the import reached is recorded, silently", "25,50", stored())
        assertNull(pending())
        assertEquals(false, checkOn("b"))
        pass(at = 76)
        assertTrue("a later crossing still asks", checkOn("c"))
    }

    @Test
    fun aCoopImportsFarmhandProgressNeverLeavesAPendingMilestone() {
        runBlocking { store.applyImport(farmId) { setCompleted("fish", "Sunfish", true, "farmhand-111") } }
        pass(at = 55)
        assertNull("the import's crossing is not pending", pending())
        assertEquals("25,50", stored())
        assertEquals(false, checkOn("a"))
    }

    @Test
    fun creatingAFarmFromASaveRebaselinesTheNewFarm() {
        val created = newFarm("Willow")
        select(created)
        // The new farm's own first pass, at 0%, ends its silent one: only the import's re-baseline makes 80% silent.
        pass(at = 0)
        import(created)
        pass(at = 80)
        assertEquals("25,50,75", stored(created))
        assertNull(pending(created))
        assertEquals(false, checkOn("a", created))
    }

    @Test
    fun aPercentReadBeforeAnImportIsNotRecordedAfterIt() {
        watch = PerfectionMilestoneWatch(store, harness.milestones, {
            // Lands while the percent is being computed.
            store.applyImport(farmId) { setCompleted(DOMAIN, "imported", true) }
            60
        }, Dispatchers.Unconfined)
        pass()
        assertEquals("", stored())
        assertEquals("the next pass is still the silent one", 0, pending())
    }

    @Test
    fun aFarmSwitchNeverReportsTheOldFarmsPendingOnTheNewFarm() {
        pass(at = 26)
        val second = newFarm("Second")
        select(second)
        assertEquals(false, checkOn("a", second))
        pass(at = 60)
        assertEquals("the new farm is seeded silently", "25,50", stored(second))
        assertEquals(false, checkOn("b", second))
        select(farmId)
        assertTrue("the first farm's crossing, on the first farm", checkOn("c"))
    }

    @Test
    fun aCommunityCenterCheckOnCarriesAPendingCrossing() {
        pass(at = 26)
        runBlocking { store.toggleCompleted(farmId, "communityCenter", "Parsnip", completedMilestone = false) }
        harness.prompter.launch(Activity())
        assertEquals("one request: the bundle is not done, the crossing is", 1, harness.requests)
        assertNull(pending())
    }

    @Test
    fun aSaveImportOnScreenLeavesTheCrossing() {
        pass(at = 26)
        harness.prompter.screen(isProPage = false, isSaveImport = true)
        assertEquals(false, checkOn("a"))
        assertEquals(25, pending())
        harness.prompter.screen(isProPage = false, isSaveImport = false)
        harness.clock.advance(60)
        assertTrue(checkOn("b"))
    }

    /** iOS `testTheCheckOnPathComputesNoPercent`: the percent is the pass's alone. */
    @Test
    fun theCheckOnPathComputesNoPercent() {
        pass(at = 26)
        percentReads = 0
        repeat(50) { checkOn("$it") }
        assertEquals(0, percentReads)
        assertEquals(50, harness.policy.checkoffCount)
    }

    /** The real wiring: the farm day hook's subscriber records the farm while no widget is placed. */
    @Test
    fun aMilestoneIsNoticedWithNoWidgetPlaced() {
        preferences.edit().remove(PerfectionMilestones.key(farmId)).commit()
        WidgetRefresher.placed = { false }
        FarmDayHook.create = { FarmDayHook(room.scope(Dispatchers.Default)) }
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        FarmDayFollow.start(room.scope(Dispatchers.Unconfined), store, coop, MutableStateFlow(false), context)
        val deadline = System.nanoTime() + 60_000_000_000L
        while (!preferences.contains(PerfectionMilestones.key(farmId))) {
            check(System.nanoTime() < deadline) { "the day hook never recorded the farm" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun import(farm: Long) = runBlocking { store.applyImport(farm) { setCompleted(DOMAIN, "imported", true) } }

    private companion object {
        const val DOMAIN = "test.review"
    }
}
