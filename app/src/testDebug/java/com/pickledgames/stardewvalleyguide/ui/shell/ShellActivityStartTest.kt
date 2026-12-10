package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * ASV-346: what [ShellActivity.onCreate] does before its first frame, driven with `buildActivity(…).create()`, which
 * runs `onCreate` without drawing (the Compose rule in [ShellActivityTest] draws frames before a test body runs):
 * the shell's farm name is seeded before `setContent`, and the main thread's wait for it stops at the bound even when
 * the first-farm step is slow and cannot be interrupted. ASV-544: a slow pack apply, run after the first frame's reads,
 * costs the first frame neither its farm line nor its viewed player.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShellActivityStartTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("shell-activity-start-test", Context.MODE_PRIVATE)
    /** The activities still alive, destroyed after the test (before the database closes). */
    private val controllers = mutableListOf<ActivityController<ShellActivity>>()

    @Before
    fun seams() {
        preferences.edit().clear().commit()
        ShellActivity.spriteWarmUp = {}
        ShellActivity.backdropPrewarm = { _, _, _ -> }
        ShellActivity.guideDataProvider = { GuideDataTestFiles.guideData() }
    }

    @After
    fun restore() {
        controllers.forEach { it.destroy() }
        ShellActivity.spriteWarmUp = SpriteResolver::warmUp
        ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
        ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
        ShellActivity.guideDataProvider = { (it.applicationContext as StardewApp).component.guideData() }
    }

    /** The seed: right after `onCreate`, before any frame or main-looper turn, the flow already holds the farm's name. */
    @Test
    fun onCreate_seedsTheShellsFarmName_beforeTheFirstFrame() {
        val sunny = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, sunny).commit()
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        ShellActivity.farmStoreProvider = { store }

        val activity = Robolectric.buildActivity(ShellActivity::class.java).also { controllers += it }.create().get()

        assertEquals("Sunny Farm", activity.shellFarmName?.value)
    }

    /**
     * The bound: the first-farm step's store work takes [SLOW_MS] and cannot be interrupted (as a slow first database
     * open or migration), yet `onCreate` returns well before it: the 1 s bound plus the rest of a cold Robolectric
     * `onCreate` (about 0.8 s locally), under [MAX_CREATE_MS]. Waiting for the step instead takes at least [SLOW_MS].
     * The step then finishes in the background, so the farmless database still gets its first farm, selected, and the
     * shell's name follows it.
     */
    @Test
    fun aSlowFirstFarmStep_doesNotHoldOnCreatePastTheBound() {
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, SlowFirstDispatch(room.io))
        ShellActivity.farmStoreProvider = { store }

        val start = System.nanoTime()
        val activity = Robolectric.buildActivity(ShellActivity::class.java).also { controllers += it }.create().get()
        val ms = (System.nanoTime() - start) / 1_000_000

        println("ASV-346: onCreate over a ${SLOW_MS} ms first-farm step took $ms ms")
        assertTrue("onCreate blocked for $ms ms with a 1000 ms bound (a $SLOW_MS ms step)", ms < MAX_CREATE_MS)
        assertEquals(null, activity.shellFarmName?.value)
        awaitFirstFarm(activity)
        assertEquals("Unnamed Farm", activity.shellFarmName?.value)
        assertOneUnnamedFarmSelected()
    }

    /**
     * Review of #182, round 2: an activity destroyed while its slow first-farm step is still running (a quick rotation
     * or Back on first launch), then re-created with saved state, still leaves the farmless database with its first
     * farm. The started insert finishes ([kotlinx.coroutines.NonCancellable]) and the re-created activity runs the
     * step again; skipping it on re-creation ended with no farm at all.
     */
    @Test
    fun anActivityDestroyedDuringASlowStep_andRecreated_stillMakesTheFirstFarm() {
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, SlowFirstDispatch(room.io))
        ShellActivity.farmStoreProvider = { store }

        val first = Robolectric.buildActivity(ShellActivity::class.java).create()
        first.destroy()
        val activity = Robolectric.buildActivity(ShellActivity::class.java).also { controllers += it }.create(Bundle()).get()

        awaitFirstFarm(activity)
        assertOneUnnamedFarmSelected()
    }

    /**
     * ASV-544: the pack apply runs after the first frame's reads. Farm "Sunny" has the `test` fixture pack on and Ben,
     * a farmhand this device views; the [GuideData]'s pack discovery (the apply's first read) is held on a gate past the
     * bound. `onCreate` still returns within the bound with the farm name and Ben seeded before `setContent`; the packs
     * are not merged yet, and land once the gate opens. The old single step read the viewed player after the apply, so
     * the bound gave up on both.
     */
    @Test
    fun aSlowPackApply_keepsTheFarmLineAndTheViewedPlayerOnTheFirstFrame() {
        val appPreferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        val sunny = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard, enabledPacks = listOf("test")))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, sunny).commit()
        val coop = CoopPlayers(store, ActivePlayerPreference(appPreferences), room.scope())
        val ben = runBlocking { coop.addPlayer(sunny, "Ben").also { coop.setViewedPlayer(sunny, it.id) } }
        val gate = CountDownLatch(1)
        val discovering = CountDownLatch(1)
        val packsDir = FileGuideDataSource(GuideDataTestFiles.assetsDir)
        val gated = object : GuideDataSource {
            override fun open(path: String) = packsDir.open(path)

            override fun list(path: String): List<String> {
                if (path == "Packs") {
                    discovering.countDown()
                    gate.await(GATE_MS, TimeUnit.MILLISECONDS)
                }
                return packsDir.list(path)
            }
        }
        val guideData = GuideData(gated, includeFixturePacks = true)
        ShellActivity.farmStoreProvider = { store }
        ShellActivity.guideDataProvider = { guideData }
        try {
            val start = System.nanoTime()
            val activity = Robolectric.buildActivity(ShellActivity::class.java).also { controllers += it }.create().get()
            val ms = (System.nanoTime() - start) / 1_000_000

            println("ASV-544: onCreate over a held pack apply took $ms ms")
            assertTrue("onCreate blocked for $ms ms with a 1000 ms bound", ms < MAX_CREATE_MS)
            assertTrue("the apply reached the gate", discovering.await(GATE_MS, TimeUnit.MILLISECONDS))
            assertEquals("the farm line", "Sunny Farm", activity.shellFarmName?.value)
            assertEquals("the viewed-player seed", ben.id, activity.shellViewedPlayer?.value)
            assertEquals("the packs wait for the gate", emptyList<String>(), guideData.activePacks)

            gate.countDown()
            val deadline = System.nanoTime() + 20_000_000_000L
            while (guideData.activePacks != listOf("test") && System.nanoTime() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(20)
            }
            assertEquals("the packs land after the gate", listOf("test"), guideData.activePacks)
        } finally {
            gate.countDown()
            appPreferences.edit().clear().commit()
        }
    }

    /** Waits (idling the main looper) until the shell's name and the selected farm id have both landed. */
    private fun awaitFirstFarm(activity: ShellActivity) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while ((activity.shellFarmName?.value == null || preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1) == -1L) &&
            System.nanoTime() < deadline
        ) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    private fun assertOneUnnamedFarmSelected() {
        val farms = room.db.getFarmDao().getAllFarms().blockingGet()
        assertEquals(listOf("Unnamed"), farms.map { it.name })
        assertEquals(farms.single().id, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
    }

    /** Room's dispatcher, its first task held [SLOW_MS] before it runs: blocking work a timeout cannot interrupt. */
    private class SlowFirstDispatch(private val inner: CoroutineDispatcher) : CoroutineDispatcher() {
        private val first = AtomicBoolean(true)

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            val slow = first.getAndSet(false)
            inner.dispatch(context, Runnable {
                if (slow) Thread.sleep(SLOW_MS)
                block.run()
            })
        }
    }

    private companion object {
        const val SLOW_MS = 6_000L

        /** The longest the held pack discovery waits for its gate: a failing test still ends. */
        const val GATE_MS = 30_000L

        /** The 1 s bound plus a margin for a cold `onCreate` on a slow CI machine; well under [SLOW_MS]. */
        const val MAX_CREATE_MS = 4_000L
    }
}
