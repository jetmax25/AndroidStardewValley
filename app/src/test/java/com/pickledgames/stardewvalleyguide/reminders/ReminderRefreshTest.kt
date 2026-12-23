package com.pickledgames.stardewvalleyguide.reminders

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.StardewApp
import android.content.Intent
import android.app.NotificationManager
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoRepeat
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
 * The refresh over real Room stores and the bundled tables: a port of iOS `RemindersWiringTests` at `034ccf35`. Game
 * facts cite their wiki page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReminderRefreshTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val newYork = ZoneId.of("America/New_York")

    /** 2026-11-16 20:00 New York: after 19:00, so the next delivery is the 17th. */
    private var now = at(16, 20, 0)
    private var pro = true
    private val prefs = context.getSharedPreferences("reminder-refresh-test", Context.MODE_PRIVATE)
    private val preferences = ReminderPreferences(prefs)
    private val planFile = File(context.noBackupFilesDir, "reminders/plan.json")
    private lateinit var store: FarmStore
    private var farmId = 0L

    private fun at(day: Int, hour: Int, minute: Int): Instant =
            LocalDateTime.of(2026, 11, day, hour, minute).atZone(ZoneId.of("America/New_York")).toInstant()

    private val posted = mutableListOf<List<ReminderRequest>>()
    private val refresher by lazy { newRefresher() }

    private fun newRefresher() = ReminderRefresher(
            store = store,
            guideData = GuideDataTestFiles.guideData(),
            coop = null,
            preferences = preferences,
            isPro = { pro },
            scheduler = ReminderScheduler(context, { now }, { newYork }),
            post = { posted += it },
            now = { now },
            zone = { newYork },
    )

    @Before
    fun setUp() {
        store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), prefs, room.io)
        farmId = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        prefs.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmId).commit()
    }

    private fun turnOn(disabled: Set<ReminderCategory> = emptySet(), minutes: Int = 19 * 60) =
            preferences.save(ReminderSettings(isEnabled = true, disabled = disabled, minutesAfterMidnight = minutes))

    private fun setFarm(season: Season, day: Int, year: Int = 1) = runBlocking {
        store.updateContext(farmId, FarmContext(day = day, season = season, year = year))
    }

    private fun refresh() = runBlocking { refresher.refresh() }

    private fun advanceAndRefresh() {
        runBlocking { store.advanceDay(farmId) }
        refresh()
    }

    private fun alarms() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    private fun alarmAt(): Instant {
        val alarm = alarms().single()
        assertTrue("allow while idle", alarm.isAllowWhileIdle)
        assertEquals("inexact", -1L, alarm.windowLengthMs)
        return Instant.ofEpochMilli(alarm.triggerAtMs)
    }

    /** The stored plan, read by delivering it at its delivery time (which removes it). */
    private fun takePlan(): List<ReminderRequest> {
        var plan = emptyList<ReminderRequest>()
        if (!planFile.exists()) return plan
        val due = LocalDateTime.parse(JSONObject(planFile.readText()).getString("delivery")).atZone(newYork).toInstant()
        ReminderScheduler(context, { due }, { newYork }).deliver { plan = it }
        return plan
    }

    private fun List<ReminderRequest>.of(category: ReminderCategory) = firstOrNull { it.category == category }

    /** Abigail's birthday is Fall 13 and she loves Amethyst among others (wiki page "Abigail"). */
    @Test
    fun advancingToFall12BuildsTheAbigailRequestAtTheChosenTime() {
        turnOn()
        setFarm(Season.FALL, 11)
        advanceAndRefresh()

        assertEquals(at(17, 19, 0), alarmAt())
        val body = takePlan().of(ReminderCategory.BIRTHDAYS)!!.body
        assertTrue(body, body.startsWith("Tomorrow: Abigail's birthday — loves "))
        assertTrue("a gift is named", body.length > "Tomorrow: Abigail's birthday — loves ".length)

        turnOn(minutes = 20 * 60 + 1)
        refresh()
        assertEquals("one minute ahead is tonight", at(16, 20, 1), alarmAt())
    }

    /** The cart comes Fridays and Sundays (wiki page "Traveling Cart"); Spring 1 is a Monday. */
    @Test
    fun advancingTheDayTwiceLeavesOneRequestPerCategory() {
        turnOn()
        setFarm(Season.SPRING, 3)
        advanceAndRefresh()
        assertTrue("Friday's cart", takePlan().of(ReminderCategory.TRAVELING_CART) != null)
        advanceAndRefresh()
        advanceAndRefresh()
        assertEquals(1, alarms().size)
        val plan = takePlan()
        assertEquals("a category twice: $plan", plan.size, plan.map { it.category }.distinct().size)
        assertTrue("Sunday's cart again", plan.of(ReminderCategory.TRAVELING_CART) != null)

        advanceAndRefresh()
        assertNull("Monday: the cart is gone", takePlan().of(ReminderCategory.TRAVELING_CART))
    }

    @Test
    fun withoutProEveryReminderIsRemovedAndNoneAdded() {
        turnOn()
        setFarm(Season.FALL, 12)
        refresh()
        assertEquals(1, alarms().size)

        pro = false
        refresh()
        assertTrue(alarms().isEmpty())
        assertFalse(planFile.exists())
        advanceAndRefresh()
        assertTrue(alarms().isEmpty())
    }

    @Test
    fun remindersOffOrACategoryOffSchedulesNothingForIt() {
        turnOn(disabled = setOf(ReminderCategory.BIRTHDAYS))
        setFarm(Season.FALL, 12)
        refresh()
        assertNull(takePlan().of(ReminderCategory.BIRTHDAYS))

        turnOn()
        refresh()
        preferences.save(ReminderSettings(isEnabled = false))
        refresh()
        assertTrue(alarms().isEmpty())
        assertFalse(planFile.exists())
    }

    /** With reminders off or without Pro a refresh never reaches Room: its thread is held for the whole test. */
    @Test
    fun offOrNotProReadsNoDatabase() {
        refresher // built before Room is held
        val held = CountDownLatch(1)
        room.io.dispatch(EmptyCoroutineContext) { held.await() }
        try {
            runBlocking {
                withTimeout(10_000) {
                    preferences.save(ReminderSettings(isEnabled = false))
                    refresher.refresh()
                    turnOn()
                    pro = false
                    refresher.refresh()
                }
            }
        } finally {
            held.countDown()
        }
        assertTrue(alarms().isEmpty())
    }

    /** Kent's birthday is Spring 4 and he is away all of Year 1 (wiki page "Kent"). */
    @Test
    fun kentIsNeverRemindedOfInYear1() {
        turnOn()
        setFarm(Season.SPRING, 3, year = 1)
        refresh()
        assertFalse("Kent" in (takePlan().of(ReminderCategory.BIRTHDAYS)?.body ?: ""))
        setFarm(Season.SPRING, 3, year = 2)
        refresh()
        val body = takePlan().of(ReminderCategory.BIRTHDAYS)?.body
        assertTrue("$body", "Kent's birthday" in body.orEmpty())
    }

    @Test
    fun aNeverTickedRepeatingToDoWithNoDueDayIsDueTomorrow() {
        turnOn()
        setFarm(Season.SUMMER, 2)
        runBlocking {
            val today = FarmDate(day = 2, season = Season.SUMMER, year = 1).absoluteDay
            TodoStore(store, farmId, today = { today }).add("Feed the chickens", repeat = TodoRepeat.DAILY)
        }
        refresh()
        assertEquals("To-do due tomorrow: Feed the chickens", takePlan().of(ReminderCategory.TODOS)?.body)
    }

    /** iOS `testSchedulingFiresNoCheckOff`: scheduling writes no progress. */
    @Test
    fun schedulingWritesNoProgress() {
        turnOn()
        setFarm(Season.FALL, 11)
        runBlocking { store.advanceDay(farmId) }
        fun rows() = listOf("tracker_progress", "Farm").map { table ->
            room.db.openHelper.readableDatabase.query("SELECT * FROM $table").use { cursor ->
                generateSequence { if (cursor.moveToNext()) (0 until cursor.columnCount).map(cursor::getString) else null }
                        .toList()
            }
        }
        val before = rows()

        refresh()

        assertEquals(1, alarms().size)
        assertEquals(before, rows())
        assertEquals(farmId, runBlocking { store.currentFarm().first()!!.id })
    }

    /** The alarm is inexact: a refresh after 19:00 finds today's plan unposted and must not drop it. */
    @Test
    fun aDuePlanIsPostedOnceBeforeItIsReplaced() {
        turnOn()
        setFarm(Season.FALL, 12)
        now = at(16, 18, 0)
        refresh()
        refresh()
        assertTrue("not due yet", posted.isEmpty())
        assertEquals(at(16, 19, 0), alarmAt())

        now = at(16, 19, 10)
        refresh()

        assertEquals(1, posted.size)
        assertTrue(posted.single().any { it.category == ReminderCategory.BIRTHDAYS })
        assertEquals(at(17, 19, 0), alarmAt())

        // The alarm firing at the same moment finds tomorrow's plan, not due.
        ReminderAlarmReceiver.scheduler = { ReminderScheduler(it, { now }, { newYork }) }
        try {
            ReminderAlarmReceiver().onReceive(context, Intent(context, ReminderAlarmReceiver::class.java))
        } finally {
            ReminderAlarmReceiver.scheduler = { ReminderScheduler(it) }
        }
        assertEquals(0, shadowOf(context.getSystemService(NotificationManager::class.java)).size())
        refresh()
        assertEquals(1, posted.size)
    }

    @Test
    fun turningRemindersOffDropsADuePlan() {
        turnOn()
        setFarm(Season.FALL, 12)
        now = at(16, 18, 0)
        refresh()
        now = at(16, 19, 10)
        preferences.save(ReminderSettings(isEnabled = false))
        refresh()
        assertTrue(posted.isEmpty())
        assertFalse(planFile.exists())
    }

    /** A refresh under way when reminders are turned off must not set the alarm after the one that saw "off". */
    @Test
    fun anOlderRefreshCannotReArmAfterRemindersAreTurnedOff() {
        turnOn()
        setFarm(Season.FALL, 12)
        refresher
        val settingsScreens = newRefresher()
        val held = CountDownLatch(1)
        room.io.dispatch(EmptyCoroutineContext) { held.await() }
        val scope = room.scope()
        val older: Job
        val newer: Job
        try {
            older = scope.launch { refresher.refresh() }
            preferences.save(ReminderSettings(isEnabled = false))
            newer = scope.launch { settingsScreens.refresh() }
        } finally {
            held.countDown()
        }
        runBlocking { withTimeout(30_000) { older.join(); newer.join() } }
        assertTrue(alarms().isEmpty())
        assertFalse(planFile.exists())
    }

    /** The real wiring: the bundled assets, the app's preferences and the Pro flag. */
    @Test
    fun theCreatedRefresherSchedulesForAProFarm() {
        context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE).edit().putBoolean(ProEntitlement.KEY, true).commit()
        ReminderPreferences.create(context).save(ReminderSettings(isEnabled = true))
        setFarm(Season.SPRING, 4)

        runBlocking { ReminderRefresher.create(context, store).refresh() }

        assertEquals(1, alarms().size)
        assertTrue(takePlan().any { it.category == ReminderCategory.TRAVELING_CART })
    }

    /** The created refresher has its own co-op service and still follows a switch made through another. */
    @Test
    fun theCreatedRefresherSeesAPlayerSwitch() = runBlocking {
        val appPreferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
        val screens = CoopPlayers(store, ActivePlayerPreference(appPreferences), room.scope())
        val created = ReminderRefresher.create(context, store)
        assertEquals(ProgressScope.HOST, created.viewedPlayer(farmId))

        val farmhand = screens.addPlayer(farmId, "Robin")
        screens.setViewedPlayer(farmId, farmhand.id)

        assertEquals(farmhand.id, created.viewedPlayer(farmId))
    }
}
