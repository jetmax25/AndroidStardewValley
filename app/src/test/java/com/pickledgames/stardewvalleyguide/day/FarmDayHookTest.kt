package com.pickledgames.stardewvalleyguide.day

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import java.lang.ref.WeakReference
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.day.FarmDayHook.Reason
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.reminders.ReminderAlarmReceiver
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.reminders.ReminderPreferences
import com.pickledgames.stardewvalleyguide.reminders.ReminderSettings
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmDayHookTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private val isPro = MutableStateFlow(false)
    private val heard = Channel<Reason>(Channel.UNLIMITED)
    private val alsoHeard = Channel<Reason>(Channel.UNLIMITED)
    private lateinit var store: FarmStore
    private lateinit var coop: CoopPlayers
    private var farmId = 0L
    private var activity = room.scope()

    @Before
    fun setUp() {
        store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), prefs, room.io)
        farmId = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        prefs.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmId).commit()
        coop = CoopPlayers(store, ActivePlayerPreference(prefs), room.scope())
        FarmDayHook.create = { FarmDayHook(CoroutineScope(Dispatchers.Unconfined)) }
        FarmDayHook.get(context).subscribe { heard.send(it) }
        FarmDayHook.get(context).subscribe { alsoHeard.send(it) }
    }

    @After
    fun restore() {
        FarmDayHook.create = { FarmDayHook() }
    }

    private fun follow() = FarmDayFollow.start(activity, store, coop, isPro, context)

    private fun next(channel: Channel<Reason> = heard): Reason = runBlocking { withTimeout(10_000) { channel.receive() } }

    private fun drained(): List<Reason> = generateSequence { heard.tryReceive().getOrNull() }.toList()

    /** Lets every collector see the current values: a marker write that must be the next thing heard. */
    private fun nothingBeforeADayAdvance() {
        runBlocking { store.advanceDay(farmId) }
        assertEquals(Reason.FARM_CHANGED, next())
        assertEquals(emptyList<Reason>(), drained())
    }

    /**
     * Both subscribers hear [reason]. Each firing is awaited by both before the next: a run a newer firing overtakes is
     * skipped by design, and the collectors fire from other threads.
     */
    private fun bothHear(reason: Reason) {
        assertEquals(reason, next(heard))
        assertEquals(reason, next(alsoHeard))
    }

    @Test
    fun theHookFiresForADayAdvanceTheBackgroundAndProAndEverySubscriberHearsIt() {
        follow()
        bothHear(Reason.LAUNCHED)
        runBlocking { store.advanceDay(farmId) }
        bothHear(Reason.FARM_CHANGED)
        FarmDayFollow.stopped(isChangingConfigurations = false)
        bothHear(Reason.BACKGROUNDED)
        isPro.value = true
        bothHear(Reason.PRO_CHANGED)
        assertEquals(emptyList<Reason>(), drained())
    }

    @Test
    fun aPlayerSwitchFiresFarmChanged() {
        follow()
        assertEquals(Reason.LAUNCHED, next())
        val farmhand = runBlocking { coop.addPlayer(farmId, "Robin") }
        assertEquals("the add moves the farm's player count", Reason.FARM_CHANGED, next())
        runBlocking { coop.setViewedPlayer(farmId, farmhand.id) }
        assertEquals(Reason.FARM_CHANGED, next())
    }

    @Test
    fun aConfigurationChangeFiresNothingAndLaunchFiresOncePerProcess() {
        follow()
        assertEquals(Reason.LAUNCHED, next())

        FarmDayFollow.stopped(isChangingConfigurations = true)
        activity.cancel()
        activity = room.scope()
        follow()

        nothingBeforeADayAdvance()
    }

    /** iOS `testBackgroundingReschedules`, and `testLaunchRefreshesTheReminders`: the reminder subscriber runs. */
    @Test
    fun backgroundingReschedules() {
        // Reminders on but not Pro: a refresh cancels, which shows it ran, without reading the database.
        ReminderPreferences.create(context).save(ReminderSettings(isEnabled = true))
        val alarms = context.getSystemService(AlarmManager::class.java)
        fun stale() = alarms.set(AlarmManager.RTC_WAKEUP, Long.MAX_VALUE, reminderAlarm())
        // The reminder run may start on another thread than the one the test hears the reason on: wait for its cancel.
        fun awaitCancelled() = runBlocking {
            withTimeout(10_000) { while (shadowOf(alarms).scheduledAlarms.isNotEmpty()) delay(1) }
        }

        stale()
        follow()
        assertEquals(Reason.LAUNCHED, next())
        awaitCancelled()

        stale()
        FarmDayFollow.stopped(isChangingConfigurations = false)
        assertEquals(Reason.BACKGROUNDED, next())
        awaitCancelled()
    }

    private fun reminderAlarm() = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderAlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)

    /** The follow lives as long as the process: it must not keep the first activity's co-op service (DECISIONS A22). */
    @Test
    fun theProcessKeepsNothingOfTheFirstActivity() {
        val coopOfTheActivity = followWithItsOwnCoop()
        var passes = 0
        while (coopOfTheActivity.get() != null && passes++ < 50) {
            runBlocking(room.io) {}
            System.gc()
        }
        assertNull(coopOfTheActivity.get())
    }

    private fun followWithItsOwnCoop(): WeakReference<CoopPlayers> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val own = CoopPlayers(store, ActivePlayerPreference(prefs), scope)
        FarmDayFollow.start(scope, store, own, isPro, context)
        assertEquals(Reason.LAUNCHED, next())
        scope.cancel()
        return WeakReference(own)
    }

    @Test
    fun aRunQueuedBehindANewerOneIsSkipped() {
        val hook = FarmDayHook(CoroutineScope(Dispatchers.Unconfined))
        val gate = CompletableDeferred<Unit>()
        val ran = mutableListOf<Reason>()
        hook.subscribe {
            ran += it
            if (it == Reason.LAUNCHED) gate.await()
        }
        hook.fire(Reason.LAUNCHED)
        hook.fire(Reason.FARM_CHANGED)
        hook.fire(Reason.BACKGROUNDED)
        assertEquals("one at a time", listOf(Reason.LAUNCHED), ran)
        gate.complete(Unit)
        assertEquals(listOf(Reason.LAUNCHED, Reason.BACKGROUNDED), ran)
    }
}
