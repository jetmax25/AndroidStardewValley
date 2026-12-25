package com.pickledgames.stardewvalleyguide.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.R
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReminderReceiversTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var zone = ZoneId.of("America/New_York")
    private var now = Instant.parse("2026-11-17T01:00:00Z")
    private val delivery = LocalDateTime.of(2026, 11, 17, 19, 0)
    private val delivered = Instant.parse("2026-11-18T00:00:00Z")
    private val planFile = File(context.noBackupFilesDir, "reminders/plan.json")
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val plan = listOf(
            ReminderRequest(ReminderFacts.TravelingCart(0)),
            ReminderRequest(ReminderFacts.Todos(1, "t1", "Feed the chickens")),
    )

    @Before
    fun setUp() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ReminderAlarmReceiver.scheduler = { ReminderScheduler(it, { now }, { zone }) }
        ReminderRescheduleReceiver.scheduler = { ReminderScheduler(it, { now }, { zone }) }
        ReminderScheduler(context, { now }, { zone }).replace(plan, delivery)
    }

    @After
    fun restore() {
        ReminderAlarmReceiver.scheduler = { ReminderScheduler(it) }
        ReminderRescheduleReceiver.scheduler = { ReminderScheduler(it) }
    }

    private fun alarms() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    /** What a reboot does to alarms: they are gone. */
    private fun loseAlarms() = alarms().toList().forEach {
        context.getSystemService(AlarmManager::class.java).cancel(it.operation!!)
    }

    private fun alarmAt(): Instant {
        val alarm = alarms().single()
        assertTrue("allow while idle", alarm.isAllowWhileIdle)
        assertEquals("inexact", -1L, alarm.windowLengthMs)
        return Instant.ofEpochMilli(alarm.triggerAtMs)
    }

    private fun fire() {
        loseAlarms()
        ReminderAlarmReceiver().onReceive(context, Intent(context, ReminderAlarmReceiver::class.java))
    }

    private fun reschedule(action: String) = ReminderRescheduleReceiver().onReceive(context, Intent(action))

    @Test
    fun theAlarmPostsOneNotificationPerRequestAndClearsThePlan() {
        now = delivered
        fire()

        val posted = shadowOf(notifications)
        assertEquals("two reminders and their group's summary", 3, posted.size())
        val cart = posted.getNotification("reminder.travelingCart", 0)
        assertEquals("Traveling Cart", cart.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Traveling Cart tomorrow", cart.extras.getString(Notification.EXTRA_TEXT))
        val todo = posted.getNotification("reminder.todos", 0)
        assertEquals("To-dos", todo.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("To-do due tomorrow: Feed the chickens", todo.extras.getString(Notification.EXTRA_TEXT))
        assertEquals("To-do due tomorrow: Feed the chickens", todo.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString())
        assertEquals("reminders", todo.channelId)
        assertTrue(todo.flags and Notification.FLAG_AUTO_CANCEL != 0)
        assertEquals(R.drawable.ic_reminder, todo.smallIcon.resId)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT,
                notifications.getNotificationChannel("reminders").importance)
        val open = shadowOf(todo.contentIntent).savedIntent
        assertEquals(Intent.ACTION_VIEW, open.action)
        assertEquals("stardewguide://today", open.dataString)
        assertEquals(context.packageName, open.`package`)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP, open.flags)
        assertFalse(planFile.exists())
    }

    /** ASV-705: a tap on Android's bundle must open Today, so the bundle is the app's own. */
    @Test
    fun theRemindersAreOneGroupWhoseSilentSummaryOpensToday() {
        now = delivered
        fire()

        val posted = shadowOf(notifications)
        val summary = posted.getNotification("reminder.summary", 0)
        val children = listOf("reminder.travelingCart", "reminder.todos").map { posted.getNotification(it, 0) }
        assertTrue(summary.flags and Notification.FLAG_GROUP_SUMMARY != 0)
        assertTrue(summary.flags and Notification.FLAG_AUTO_CANCEL != 0)
        for (child in children) assertTrue(child.flags and Notification.FLAG_GROUP_SUMMARY == 0)
        for (notification in children + summary) {
            assertEquals(summary.group, notification.group)
            assertEquals("no second sound", Notification.GROUP_ALERT_CHILDREN, notification.groupAlertBehavior)
            assertEquals("no count of its own", 0, notification.number)
            val open = shadowOf(notification.contentIntent).savedIntent
            assertEquals("stardewguide://today", open.dataString)
        }
        assertEquals("reminders", summary.group)
        assertEquals("Reminders", summary.extras.getString(Notification.EXTRA_TITLE))
    }

    @Test
    fun withNotificationsOffNothingIsPostedAndThePlanIsCleared() {
        now = delivered
        shadowOf(notifications).setNotificationsEnabled(false)
        fire()
        assertEquals(0, shadowOf(notifications).size())
        assertFalse(planFile.exists())
    }

    @Test
    fun withoutThePermissionNothingIsPostedAndThePlanIsCleared() {
        now = delivered
        shadowOf(context as Application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        fire()
        assertEquals(0, shadowOf(notifications).size())
        assertFalse(planFile.exists())
    }

    @Test
    fun aRebootRearmsTheSameContent() {
        val stored = planFile.readText()
        for (action in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED)) {
            loseAlarms()
            reschedule(action)
            assertEquals(action, delivered, alarmAt())
            assertEquals(stored, planFile.readText())
        }
    }

    @Test
    fun afterDeliveryARebootArmsNothing() {
        now = delivered
        fire()
        reschedule(Intent.ACTION_BOOT_COMPLETED)
        assertTrue(alarms().isEmpty())
    }

    @Test
    fun aTimeZoneChangeMovesTheInstantAndKeepsSevenLocal() {
        zone = ZoneId.of("America/Los_Angeles")
        reschedule(Intent.ACTION_TIMEZONE_CHANGED)
        assertEquals(delivered.plus(Duration.ofHours(3)), alarmAt())
        assertEquals(19, alarmAt().atZone(zone).hour)
    }

    @Test
    fun aPlanMoreThanADayOldIsDropped() {
        now = delivered.plus(Duration.ofHours(25))
        loseAlarms()
        reschedule(Intent.ACTION_BOOT_COMPLETED)
        assertTrue(alarms().isEmpty())
        assertFalse(planFile.exists())
    }

    @Test
    fun anotherActionDoesNothing() {
        loseAlarms()
        reschedule("com.example.OTHER")
        assertTrue(alarms().isEmpty())
    }
}
