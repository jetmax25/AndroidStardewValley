package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.os.Looper
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.search.CoreSearchEntities
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import com.pickledgames.stardewvalleyguide.villagers.BirthdaysModel
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * ASV-409: [ContentPackApplier] over a real [FarmStore] and the bundled tables with the `test` fixture pack (iOS
 * `AppShellTests/ContentPackWiringTests.swift` at `034ccf35`, ported by name; the widget and initials-avatar cases are
 * S8's and ASV-410's). `testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution` (`ContentPackWiringTests.swift:151`)
 * is ported in two halves elsewhere: its Farm Settings half in `FarmSettingsScreenTest` (see its header), its About half
 * in the S7 More screen. One [GuideData] serves the loader, Today's data source, Birthdays and search, as the app wires
 * it. The fixture's villager is "Pack Fixture" (`Packs/test/Villagers.json`).
 *
 * ASV-544: a farm read that fails returns false, and the start apply and the follower land in the farm's order (one
 * lock per applier), on two real threads over a plain farm flow (no Room).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ContentPackApplierTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("content-pack-applier-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)

    private val vanillaCount = runBlocking { GuideDataTestFiles.guideData().villagers().rows.size }

    private fun loader(fixtures: Boolean = true) =
        GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), includeFixturePacks = fixtures)

    private fun farm(name: String, packs: List<String>): Long =
        db.getFarmDao().insertFarm(Farm(name, FarmType.Standard, enabledPacks = packs))

    /**
     * Polls, idling the main looper between reads: a farm switch reaches `currentFarm()` through a preference listener,
     * which Robolectric calls on the main looper, and this test's thread is that looper.
     */
    private suspend fun awaitPacks(guideData: GuideData, packs: List<String>) = withTimeout(TIMEOUT_MS) {
        while (guideData.activePacks != packs) idleThenWait()
    }

    private suspend fun awaitFarm(predicate: (StoredFarm) -> Boolean): StoredFarm = withTimeout(TIMEOUT_MS) {
        var farm = store.currentFarm().first()
        while (farm == null || !predicate(farm)) {
            idleThenWait()
            farm = store.currentFarm().first()
        }
        farm
    }

    private suspend fun idleThenWait() {
        shadowOf(Looper.getMainLooper()).idle()
        delay(5)
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    // AC2: per farm, reloaded on a switch

    /**
     * Farm A has the pack on, farm B off. After each of A → B → A every reader has the current farm's set: the loader,
     * Birthdays, Today's villagers (its data source is built per load, so it is also the FarmCalc catalog's and the
     * calendar engine's drop) and search; the generation moves once per switch.
     */
    @Test
    fun testFarmsWithAndWithoutThePackLoadDifferentCountsAndASwitchReloadsEachTime() = runBlocking {
        assertTrue("the bundled villagers", vanillaCount > 30)
        val guideData = loader()
        val a = farm("A", listOf("test"))
        val b = farm("B", emptyList())
        store.selectFarm(a)
        ContentPackApplier(store, guideData).start(room.scope(), Dispatchers.IO)

        val steps = listOf(
            Triple(a, listOf("test"), vanillaCount + 1), Triple(b, emptyList(), vanillaCount),
            Triple(a, listOf("test"), vanillaCount + 1),
        )
        for ((index, step) in steps.withIndex()) {
            val (id, packs, count) = step
            if (index > 0) store.selectFarm(id)
            awaitPacks(guideData, packs)
            assertEquals("generation, step $index", index + 1, guideData.packGeneration.value)
            val hasPack = packs.isNotEmpty()
            assertEquals("step $index", count, guideData.villagers().rows.size)
            val current = awaitFarm { it.id == id }
            val today = FarmTodayDataSource(store, guideData, current).villagers()
            assertEquals("Today, step $index", count, today.size)
            assertEquals("Today, step $index", hasPack, today.any { it.name == PACK_VILLAGER })
            val birthdays = BirthdaysModel.load(guideData).birthdays(Season.SUMMER)
            assertEquals("Birthdays, step $index", hasPack, birthdays.any { it.name == PACK_VILLAGER })
            val search = CoreSearchEntities(guideData).searchEntities().filter { it.kind == SearchKind.VILLAGER }
            assertEquals("search, step $index", hasPack, search.any { it.title == PACK_VILLAGER })
        }
    }

    /**
     * The Farm Settings switch writes the farm row (`updateContext`): the loader follows at once, with one generation;
     * Next day leaves the (id, packs) pair unchanged, so the applier emits nothing and the generation stays.
     */
    @Test
    fun testTurningThePackOnForTheFarmMergesItAtOnceAndADayAdvanceKeepsIt() = runBlocking {
        val guideData = loader()
        val id = farm("A", emptyList())
        store.selectFarm(id)
        assertFalse("already empty", ContentPackApplier(store, guideData).applyCurrent())
        assertEquals(emptyList<String>(), guideData.activePacks)
        val sets = Channel<ContentPackApplier.FarmPacks>(Channel.UNLIMITED)
        room.scope(Dispatchers.IO).launch { ContentPackApplier.packSets(store.currentFarm()).collect { sets.send(it) } }
        ContentPackApplier(store, guideData).start(room.scope(), Dispatchers.IO)
        suspend fun nextSet() = withTimeout(TIMEOUT_MS) { sets.receive() }
        assertEquals(ContentPackApplier.FarmPacks(id, emptyList()), nextSet())

        store.updateContext(id) { it.copy(enabledPacks = listOf("test")) }
        awaitPacks(guideData, listOf("test"))
        assertEquals(1, guideData.packGeneration.value)
        assertEquals(ContentPackApplier.FarmPacks(id, listOf("test")), nextSet())
        assertTrue(guideData.villagers().rows.any { it.name == PACK_VILLAGER })

        store.advanceDay(id)
        awaitFarm { it.context.day == 2 }
        // The next pair the applier sees is the turn-off below: the day advance was dropped as a repeat.
        store.updateContext(id) { it.copy(enabledPacks = emptyList()) }
        assertEquals(ContentPackApplier.FarmPacks(id, emptyList()), nextSet())
        awaitPacks(guideData, emptyList())
        assertEquals("a day advance changes no pack", 2, guideData.packGeneration.value)
        assertFalse(guideData.villagers().rows.any { it.name == PACK_VILLAGER })
    }

    // Fixture visibility (iOS gate D2)

    @Test
    fun testWithFixturesHiddenThePackIsNotOfferedListedOrMerged() = runBlocking {
        val guideData = loader(fixtures = false)
        val id = farm("A", listOf("test"))
        store.selectFarm(id)
        val applier = ContentPackApplier(store, guideData)
        assertFalse(applier.applyCurrent())
        assertEquals(emptyList<String>(), guideData.activePacks)
        assertEquals(0, guideData.packGeneration.value)
        assertEquals(vanillaCount, guideData.villagers().rows.size)
        assertTrue(guideData.installedPacks().isEmpty())
        assertFalse(guideData.villagers().rows.any { it.name == PACK_VILLAGER })
    }

    // ASV-544: a failed farm read, and one ordered applier

    /** A farm flow that throws: [ContentPackApplier.applyCurrent] returns false (logged) and the active set stays. */
    @Test
    fun applyCurrent_aFarmReadThatThrows_returnsFalse() = runBlocking {
        val guideData = loader()
        assertTrue(guideData.setActivePacks(listOf("test")))
        val generation = guideData.packGeneration.value
        val broken = flow<StoredFarm?> { throw IOException("database closed") }

        assertFalse(ContentPackApplier(broken, guideData).applyCurrent())

        assertEquals(listOf("test"), guideData.activePacks)
        assertEquals(generation, guideData.packGeneration.value)
    }

    /**
     * The start apply reads the farm's set (the pack on) and is held at its `setActivePacks` (the gate) until the follower,
     * started after the farm turned the pack off, has read that newer set. Both run on [Dispatchers.IO] threads. With
     * the lock, the follower waits for the start apply, then applies the off set, which is still the current farm's:
     * the active packs end as the farm's last set. Without it, the follower's off set lands first and the start apply's
     * older on set lands over it.
     *
     * The gate opens once the follower has read the newer set and either its own apply has returned (no lock: it is
     * not held) or [FOLLOWER_GRACE_MS] has passed (the lock holds it behind the start apply, so it cannot return).
     */
    @Test
    fun theStartApplyAndTheFollower_landInTheFarmsOrder() = runBlocking {
        val guideData = loader()
        val on = StoredFarm(1, "A", FarmContext(enabledPacks = listOf("test")))
        val current = MutableStateFlow<StoredFarm?>(on)
        val followerReadOff = CompletableDeferred<Unit>()
        val followerAppliedOff = CompletableDeferred<Unit>()
        val startHeld = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        val startThread = AtomicReference<String>()
        val setPacks: suspend (List<String>) -> Boolean = { packs ->
            if (calls.getAndIncrement() == 0) {
                startThread.set(Thread.currentThread().name)
                startHeld.complete(Unit)
                gate.await()
                guideData.setActivePacks(packs)
            } else {
                guideData.setActivePacks(packs).also { if (packs.isEmpty()) followerAppliedOff.complete(Unit) }
            }
        }
        // What the applier reads: the follower's reads are the ones on the follower's thread, after the start apply's.
        val farm = current.onEach { farm ->
            if (startHeld.isCompleted && farm?.context?.enabledPacks?.isEmpty() == true) followerReadOff.complete(Unit)
        }
        val applier = ContentPackApplier(farm, guideData, setPacks)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val start = scope.async { applier.applyCurrent() }
            withTimeout(TIMEOUT_MS) { startHeld.await() }
            current.value = on.copy(context = on.context.copy(enabledPacks = emptyList()))
            applier.start(scope, Dispatchers.IO)
            withTimeout(TIMEOUT_MS) { followerReadOff.await() }
            withTimeoutOrNull(FOLLOWER_GRACE_MS) { followerAppliedOff.await() }
            gate.complete(Unit)

            assertTrue("the start apply changed the set", withTimeout(TIMEOUT_MS) { start.await() })
            val deadline = System.nanoTime() + TIMEOUT_MS * 1_000_000
            while (!(followerAppliedOff.isCompleted && guideData.activePacks == emptyList<String>()) &&
                System.nanoTime() < deadline
            ) {
                delay(5)
            }
            assertTrue("the follower applied the off set", followerAppliedOff.isCompleted)
            assertEquals("the current farm's last set", emptyList<String>(), guideData.activePacks)
            assertTrue("a real IO thread: ${startThread.get()}", startThread.get().startsWith("DefaultDispatcher-worker"))
        } finally {
            gate.complete(Unit)
            scope.cancel()
        }
    }

    private companion object {
        const val PACK_VILLAGER = "Pack Fixture"
        const val TIMEOUT_MS = 10_000L

        /** How long the gate waits for an unlocked follower's apply to return before it opens anyway. */
        const val FOLLOWER_GRACE_MS = 1_000L
    }
}
