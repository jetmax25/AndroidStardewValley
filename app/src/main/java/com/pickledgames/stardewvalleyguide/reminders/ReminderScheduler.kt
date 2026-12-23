package com.pickledgames.stardewvalleyguide.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.pickledgames.stardewvalleyguide.today.TodayFestival
import com.pickledgames.stardewvalleyguide.today.TodayItemRef
import java.io.File
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

/**
 * The one pending reminder alarm and the plan it will post (iOS `AppShellReminderScheduler`, `AppShellReminders.swift`
 * at `034ccf35`). iOS holds one pending request per category; here one inexact alarm and a stored plan do.
 *
 * The plan is `noBackupFilesDir/reminders/plan.json`: the delivery as local `yyyy-MM-ddTHH:mm` and each request's
 * [ReminderFacts], never rendered text (the words are written at delivery, [ReminderStrings.render]).
 *
 * Every method is serialized across instances: the receivers and the refresh run on different threads.
 */
class ReminderScheduler(
        context: Context,
        private val now: () -> Instant = Instant::now,
        private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val context = context.applicationContext
    private val alarms = this.context.getSystemService(AlarmManager::class.java)
    private val planFile = File(this.context.noBackupFilesDir, "reminders/plan.json")

    /**
     * Cancels the pending alarm and deletes the stored plan, then, for a non-empty [plan], stores it and sets one alarm
     * at [delivery] in the current zone.
     */
    fun replace(plan: List<ReminderRequest>, delivery: LocalDateTime) = synchronized(LOCK) {
        drop()
        if (plan.isEmpty()) return@synchronized
        createChannel(context)
        write(delivery, plan)
        arm(delivery)
    }

    /** Sets the alarm again from the stored plan; a plan more than [STALE_AFTER] past its delivery is deleted. */
    fun rearm() = synchronized(LOCK) {
        val stored = read() ?: return@synchronized
        if (Duration.between(earliest(stored.delivery), now()) > STALE_AFTER) drop() else arm(stored.delivery)
    }

    /**
     * Hands the stored plan to [post] and deletes it. A plan not yet due is left alone: an alarm already on its way when
     * the plan was replaced, or one set in a zone west of the current one, must not post it early.
     */
    fun deliver(post: (List<ReminderRequest>) -> Unit) = synchronized(LOCK) {
        val stored = read() ?: return@synchronized
        if (earliest(stored.delivery).isAfter(now())) return@synchronized
        planFile.delete()
        post(stored.plan)
    }

    private fun drop() {
        alarms.cancel(alarmIntent())
        planFile.delete()
    }

    private fun arm(delivery: LocalDateTime) {
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt(delivery).toEpochMilli(), alarmIntent())
    }

    /** [delivery] as an instant in the current zone; in the hour the clocks repeat, the first of its two. */
    private fun earliest(delivery: LocalDateTime): Instant = delivery.atZone(zone()).toInstant()

    /**
     * When to set the alarm for [delivery], never in the past: in the repeated hour the second occurrence when the
     * first has gone by (`atZone` alone gives the first), and now for a delivery that has passed. A time the clocks skip
     * moves forward by the gap (`atZone`).
     */
    private fun triggerAt(delivery: LocalDateTime): Instant {
        val time = now()
        val zoned = delivery.atZone(zone())
        val first = zoned.toInstant()
        if (first.isAfter(time)) return first
        val second = zoned.withLaterOffsetAtOverlap().toInstant()
        return if (second.isAfter(time)) second else time
    }

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private class StoredPlan(val delivery: LocalDateTime, val plan: List<ReminderRequest>)

    private fun write(delivery: LocalDateTime, plan: List<ReminderRequest>) {
        val json = JSONObject()
                .put(DELIVERY, DELIVERY_FORMAT.format(delivery))
                .put(REQUESTS, JSONArray(plan.map { encode(it.facts) }))
        planFile.parentFile?.mkdirs()
        val temporary = File(planFile.path + ".tmp")
        temporary.writeText(json.toString())
        if (!temporary.renameTo(planFile)) throw IOException("The reminder plan could not be stored")
    }

    /** The stored plan, or null with none. An unreadable one is deleted. */
    private fun read(): StoredPlan? {
        if (!planFile.exists()) return null
        return try {
            val json = JSONObject(planFile.readText())
            val requests = json.getJSONArray(REQUESTS)
            StoredPlan(
                    LocalDateTime.parse(json.getString(DELIVERY), DELIVERY_FORMAT),
                    (0 until requests.length()).map { ReminderRequest(decode(requests.getJSONObject(it))) },
            )
        } catch (e: Exception) {
            Log.w(TAG, "The stored reminder plan could not be read", e)
            planFile.delete()
            null
        }
    }

    private fun encode(facts: ReminderFacts): JSONObject {
        val json = JSONObject().put(CATEGORY, facts.category.raw)
        return when (facts) {
            is ReminderFacts.Birthdays -> json.put("rows", JSONArray(facts.rows.map { row ->
                JSONObject().put("villagerId", row.villagerId).put("name", row.name).put("gift", row.gift?.let(::encode))
            }))
            is ReminderFacts.Festivals -> json.put("rows", JSONArray(facts.rows.map {
                JSONObject().put("id", it.id).put("name", it.name)
            }))
            is ReminderFacts.TravelingCart -> json.put("count", facts.stillNeededItemCount)
            is ReminderFacts.QueenOfSauce -> json.put("recipe", facts.recipe?.let(::encode)).put("isRerun", facts.isRerun)
            is ReminderFacts.Todos ->
                json.put("count", facts.count).put("firstTodoId", facts.firstTodoId).put("firstTitle", facts.firstTitle)
        }
    }

    private fun encode(item: TodayItemRef) = JSONObject().put("id", item.id).put("name", item.name)

    private fun decode(json: JSONObject): ReminderFacts {
        val raw = json.getString(CATEGORY)
        fun rows() = json.getJSONArray("rows").let { array -> (0 until array.length()).map(array::getJSONObject) }
        fun item(key: String) = json.optJSONObject(key)?.let(::item)
        return when (ReminderCategory.entries.first { it.raw == raw }) {
            ReminderCategory.BIRTHDAYS -> ReminderFacts.Birthdays(rows().map { row ->
                ReminderBirthday(row.getString("villagerId"), row.getString("name"), row.optJSONObject("gift")?.let(::item))
            })
            ReminderCategory.FESTIVALS ->
                ReminderFacts.Festivals(rows().map { TodayFestival(it.getString("id"), it.getString("name")) })
            ReminderCategory.TRAVELING_CART -> ReminderFacts.TravelingCart(json.getInt("count"))
            ReminderCategory.QUEEN_OF_SAUCE -> ReminderFacts.QueenOfSauce(item("recipe"), json.getBoolean("isRerun"))
            ReminderCategory.TODOS -> ReminderFacts.Todos(
                    json.getInt("count"), json.getString("firstTodoId"), json.getString("firstTitle"))
        }
    }

    private fun item(json: JSONObject) = TodayItemRef(json.getString("id"), json.getString("name"))

    companion object {
        /** The notification channel's id: the user's channel settings hang on it, never change it. */
        const val CHANNEL_ID = "reminders"

        /** A delivery missed by more than this is dropped instead of posted late. */
        val STALE_AFTER: Duration = Duration.ofHours(24)

        private const val TAG = "ReminderScheduler"
        private const val DELIVERY = "delivery"
        private const val REQUESTS = "requests"
        private const val CATEGORY = "category"
        private val DELIVERY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
        private val LOCK = Any()

        /** Creates the reminders channel; a channel that exists keeps the user's settings. */
        fun createChannel(context: Context) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}
