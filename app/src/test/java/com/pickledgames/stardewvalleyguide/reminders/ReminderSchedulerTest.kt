package com.pickledgames.stardewvalleyguide.reminders

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.today.TodayFestival
import com.pickledgames.stardewvalleyguide.today.TodayItemRef
import java.io.File
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReminderSchedulerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val newYork = ZoneId.of("America/New_York")
    private var now = Instant.parse("2026-11-17T01:00:00Z")
    private var zone = newYork
    private val scheduler = ReminderScheduler(context, { now }, { zone })
    private val planFile = File(context.noBackupFilesDir, "reminders/plan.json")

    private fun alarms() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    private fun alarmAt(): Instant {
        val alarm = alarms().single()
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.type)
        assertTrue("allow while idle", alarm.isAllowWhileIdle)
        assertEquals("inexact", -1L, alarm.windowLengthMs)
        assertEquals("never repeating", 0L, alarm.intervalMs)
        return Instant.ofEpochMilli(alarm.triggerAtMs)
    }

    private val everyFact = listOf(
            ReminderFacts.Birthdays(listOf(
                    ReminderBirthday("Abigail", "Abigail", TodayItemRef("(O)66", "Amethyst")),
                    ReminderBirthday("Krobus", "Krobus", null),
            )),
            ReminderFacts.Festivals(listOf(TodayFestival("egg", "Egg Festival"))),
            ReminderFacts.TravelingCart(2),
            ReminderFacts.QueenOfSauce(null, isRerun = true),
            ReminderFacts.Todos(3, "t1", "Feed \"the\" chickens"),
    ).map(::ReminderRequest)

    private val seven = LocalDateTime.of(2026, 11, 17, 19, 0)

    @Test
    fun theStoredPlanHoldsFactsAndNoWords() {
        scheduler.replace(everyFact, seven)

        val stored = planFile.readText()
        assertEquals("2026-11-17T19:00", JSONObject(stored).getString("delivery"))
        listOf("Tomorrow", "title\":\"Birthday", "body", "you still need").forEach {
            assertFalse("rendered text on disk: $it", it in stored)
        }
        now = Instant.parse("2026-11-18T00:00:00Z")
        var delivered = emptyList<ReminderRequest>()
        scheduler.deliver { delivered = it }
        assertEquals(everyFact, delivered)
        assertFalse(planFile.exists())
    }

    @Test
    fun replaceSetsOneInexactAlarmAndAnEmptyPlanRemovesBoth() {
        scheduler.replace(everyFact, seven)
        scheduler.replace(everyFact.take(1), seven)
        assertEquals(Instant.parse("2026-11-18T00:00:00Z"), alarmAt())
        assertEquals("Reminders", context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel("reminders").name.toString())

        scheduler.replace(emptyList(), seven)
        assertTrue(alarms().isEmpty())
        assertFalse(planFile.exists())
        scheduler.rearm()
        assertTrue("no plan, nothing", alarms().isEmpty())
    }

    @Test
    fun aPlanNotYetDueIsNotDelivered() {
        scheduler.replace(everyFact, seven)
        var delivered = false
        scheduler.deliver { delivered = true }
        assertFalse(delivered)
        assertTrue(planFile.exists())
    }

    @Test
    fun anUnreadablePlanIsDeleted() {
        planFile.parentFile!!.mkdirs()
        planFile.writeText("{\"delivery\":")
        scheduler.rearm()
        assertTrue(alarms().isEmpty())
        assertFalse(planFile.exists())
    }

    @Test
    fun aDeliveryMissedByLessThanADayFiresAtOnce() {
        scheduler.replace(everyFact, seven)
        now = Instant.parse("2026-11-18T23:00:00Z")
        scheduler.rearm()
        assertEquals("never in the past", now, alarmAt())
    }

    /** New York's clocks go back on 2026-11-01: 01:30 happens at 05:30Z and again at 06:30Z. */
    @Test
    fun aTimeAskedForAgainInTheRepeatedHourStartsTomorrow() {
        now = Instant.parse("2026-11-01T06:10:00Z") // 01:10, the second time
        val delivery = ReminderPlanner.deliveryTime(now, newYork, 90)
        assertEquals(LocalDateTime.of(2026, 11, 2, 1, 30), delivery)

        scheduler.replace(everyFact, delivery)

        assertEquals(Instant.parse("2026-11-02T06:30:00Z"), alarmAt())
    }

    @Test
    fun beforeTheRepeatedHourTheFirstOccurrenceIsUsed() {
        now = Instant.parse("2026-11-01T04:50:00Z") // 00:50
        scheduler.replace(everyFact, LocalDateTime.of(2026, 11, 1, 1, 30))
        assertEquals(Instant.parse("2026-11-01T05:30:00Z"), alarmAt())
    }

    /** New York's clocks skip 02:00–03:00 on 2027-03-14: 02:30 becomes 03:30 EDT. */
    @Test
    fun aTimeTheClocksSkipMovesForwardByTheGap() {
        now = Instant.parse("2027-03-14T06:59:00Z") // 01:59
        val delivery = ReminderPlanner.deliveryTime(now, newYork, 150)

        scheduler.replace(everyFact, delivery)

        assertEquals(Instant.parse("2027-03-14T07:30:00Z"), alarmAt())
    }

    @Test
    fun aDeliveryAlreadyPastIsNeverScheduledBeforeNow() {
        scheduler.replace(everyFact, LocalDateTime.of(2026, 11, 16, 9, 0))
        assertEquals(now, alarmAt())
    }

    /** An alarm that fires while a refresh replaces the plan waits, and finds only the new one. */
    @Test
    fun anAlarmCannotLandBetweenDeliveringAndReplacing() {
        scheduler.replace(everyFact, seven)
        val newer = everyFact.take(1)
        val posted = java.util.Collections.synchronizedList(mutableListOf<List<ReminderRequest>>())
        val sevenLocal = Instant.parse("2026-11-18T00:00:00Z")
        val alarm = Thread { ReminderScheduler(context, { sevenLocal }, { zone }).deliver { posted += it } }
        var waited = false
        scheduler.betweenDeliverAndReplace = {
            alarm.start()
            alarm.join(500)
            waited = alarm.isAlive
        }

        scheduler.deliverThenReplace({ posted += it }, newer, 19 * 60)
        alarm.join(10_000)

        assertTrue("the alarm did not wait", waited)
        assertEquals(listOf(newer), posted.toList())
    }

    /** An alarm that posts while a refresh waits for the lock: the refresh reads the clock only after it. */
    @Test
    fun theClockIsReadInsideTheStep() {
        scheduler.replace(everyFact, seven)
        val due = Instant.parse("2026-11-18T00:00:00Z")
        val clock = java.util.concurrent.atomic.AtomicReference(due.minusSeconds(1))
        val posting = CountDownLatch(1)
        val release = CountDownLatch(1)
        val posted = java.util.Collections.synchronizedList(mutableListOf<List<ReminderRequest>>())
        val alarm = Thread {
            ReminderScheduler(context, { due }, { zone }).deliver {
                posted += it
                posting.countDown()
                check(release.await(10, TimeUnit.SECONDS)) { "never released" }
            }
        }
        val refresh = Thread {
            ReminderScheduler(context, { clock.get() }, { zone })
                    .deliverThenReplace({ posted += it }, everyFact.take(1), 19 * 60)
        }
        try {
            alarm.start()
            assertTrue(posting.await(10, TimeUnit.SECONDS))
            refresh.start()
            val limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            while (refresh.state != Thread.State.BLOCKED && System.nanoTime() < limit) Thread.sleep(1)
            assertEquals(Thread.State.BLOCKED, refresh.state)

            clock.set(due)
        } finally {
            release.countDown()
        }
        alarm.join(10_000)
        refresh.join(10_000)

        assertEquals("tomorrow's, not the time just posted", due.plus(Duration.ofDays(1)), alarmAt())
        assertEquals(1, posted.size)
    }

    private fun schedulerOn(sdk: Int) = ReminderScheduler(context, { now }, { zone }, sdk)

    /** Below API 31 an exact alarm needs no permission, and an inexact one may be hours late. */
    @Test
    fun belowApi31TheAlarmIsExactAndFromItInexact() {
        for (sdk in listOf(29, 30)) {
            schedulerOn(sdk).replace(everyFact, seven)
            val alarm = alarms().single()
            assertEquals("exact on $sdk", 0L, alarm.windowLengthMs)
            assertTrue(alarm.isAllowWhileIdle)
            assertEquals(Instant.parse("2026-11-18T00:00:00Z").toEpochMilli(), alarm.triggerAtMs)
        }
        schedulerOn(31).replace(everyFact, seven)
        assertEquals(Instant.parse("2026-11-18T00:00:00Z"), alarmAt())
    }

    @Test
    fun aPlanNotYetDueIsArmedAgain() {
        scheduler.replace(everyFact, seven)
        context.getSystemService(AlarmManager::class.java).cancel(alarms().single().operation!!)
        scheduler.deliver { throw AssertionError("posted early") }
        assertEquals(Instant.parse("2026-11-18T00:00:00Z"), alarmAt())
    }

    @Test
    fun deliveryDropsAPlanMoreThanADayOld() {
        scheduler.replace(everyFact, seven)
        now = Instant.parse("2026-11-19T01:00:00Z")
        scheduler.deliver { throw AssertionError("posted 25 h late") }
        assertFalse(planFile.exists())
    }

    @Test
    fun aNamedRecipeSurvivesTheStore() {
        val plan = listOf(ReminderRequest(
                ReminderFacts.QueenOfSauce(TodayItemRef("(O)606", "Stir Fry"), isRerun = false)))
        scheduler.replace(plan, seven)
        now = Instant.parse("2026-11-18T00:00:00Z")
        var delivered = emptyList<ReminderRequest>()
        scheduler.deliver { delivered = it }
        assertEquals(plan, delivered)
    }
}
