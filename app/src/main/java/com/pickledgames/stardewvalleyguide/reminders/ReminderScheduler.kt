package com.pickledgames.stardewvalleyguide.reminders

import com.pickledgames.stardewvalleyguide.l10n.tr
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.annotation.VisibleForTesting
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
 * at `034ccf35`). iOS holds one pending request per category; here one alarm and a stored plan do.
 *
 * From API 31 the alarm is inexact (no exact-alarm permission is asked for). Below it, where exact alarms need no
 * permission, it is exact: an inexact one may be hours late there.
 *
 * The delivery is due at the first occurrence of a repeated time; a time the clocks skip moves forward by the gap.
 *
 * The plan is `noBackupFilesDir/reminders/plan.json`: the delivery as local `yyyy-MM-ddTHH:mm` and each request's [ReminderFacts], never rendered text (the words are written at
 * delivery, [ReminderStrings.render]).
 *
 * Every method is serialized across instances: the receivers and the refresh run on different threads.
 */
class ReminderScheduler(
        context: Context,
        private val now: () -> Instant = Instant::now,
        private val zone: () -> ZoneId = ZoneId::systemDefault,
        private val sdk: Int = Build.VERSION.SDK_INT,
) {
    private val context = context.applicationContext
    private val alarms = this.context.getSystemService(AlarmManager::class.java)
    private val planFile = File(this.context.noBackupFilesDir, "reminders/plan.json")

    /**
     * Cancels the pending alarm and deletes the stored plan, then, for a non-empty [plan], stores it and sets one alarm
     * at [delivery] in the current zone. A due plan is lost unless [deliver] is called first.
     */
    fun replace(plan: List<ReminderRequest>, delivery: LocalDateTime) = synchronized(LOCK) {
        drop()
        if (plan.isEmpty()) return@synchronized
        createChannel(context)
        val stored = StoredPlan(delivery, plan)
        write(stored)
        arm(stored)
    }

    /** Sets the alarm again from the stored plan; a plan more than [STALE_AFTER] past its delivery is deleted. */
    fun rearm() = synchronized(LOCK) {
        val stored = read() ?: return@synchronized
        if (isStale(stored, now())) drop() else arm(stored)
    }

    /**
     * Hands a plan due at [asOf] to [post] and deletes it, so it is posted once however many callers ask; a stale one
     * is deleted unposted. A plan not yet due is kept and its alarm set again: an alarm already on its way when the
     * plan was replaced, or one set in a zone east of the current one, must not post it early.
     */
    fun deliver(asOf: Instant = now(), post: (List<ReminderRequest>) -> Unit) = synchronized(LOCK) {
        val stored = read() ?: return@synchronized
        if (dueAt(stored).isAfter(asOf)) return@synchronized arm(stored)
        planFile.delete()
        if (!isStale(stored, asOf)) post(stored.plan)
    }

    /**
     * [deliver] then [replace] with the next delivery of [minutesAfterMidnight], as one step over one reading of the
     * clock taken inside it: an alarm that fired before the step has posted and the delivery is computed after it; one
     * that fires during the step waits and finds the new plan. Either way nothing is posted twice.
     */
    fun deliverThenReplace(
            post: (List<ReminderRequest>) -> Unit,
            plan: List<ReminderRequest>,
            minutesAfterMidnight: Int,
    ) = synchronized(LOCK) {
        val time = now()
        deliver(time, post)
        betweenDeliverAndReplace()
        replace(plan, ReminderPlanner.deliveryTime(time, zone(), minutesAfterMidnight))
    }

    /** Cancels the pending alarm and deletes the stored plan; a due one is not posted. */
    fun clear() = synchronized(LOCK) { drop() }

    /** Test seam: runs inside [deliverThenReplace]'s step, between its two halves. */
    @VisibleForTesting
    internal var betweenDeliverAndReplace: () -> Unit = {}

    private fun drop() {
        alarms.cancel(alarmIntent())
        planFile.delete()
    }

    /** Never in the past: a delivery that has passed is set for now. */
    @SuppressLint("MissingPermission") // The exact call runs only below API 31, where it needs none.
    private fun arm(stored: StoredPlan) {
        val at = maxOf(dueAt(stored), now()).toEpochMilli()
        if (sdk < Build.VERSION_CODES.S) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
        }
    }

    /** The instant [stored] is due in the current zone (`atZone`: the first of a repeated time, a skipped one later). */
    private fun dueAt(stored: StoredPlan): Instant = stored.delivery.atZone(zone()).toInstant()

    private fun isStale(stored: StoredPlan, at: Instant) = Duration.between(dueAt(stored), at) > STALE_AFTER

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private class StoredPlan(val delivery: LocalDateTime, val plan: List<ReminderRequest>)

    private fun write(stored: StoredPlan) {
        val json = JSONObject()
                .put(DELIVERY, DELIVERY_FORMAT.format(stored.delivery))
                .put(REQUESTS, JSONArray(stored.plan.map { encode(it.facts) }))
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

        /** Gives the channel its name in the language now; none is created where none exists. */
        @Synchronized
        fun renameChannel(context: Context) {
            val notifications = context.getSystemService(NotificationManager::class.java)
            if (notifications.getNotificationChannel(CHANNEL_ID) != null) createChannel(context)
        }

        /**
         * Creates the reminders channel; a channel that exists keeps the user's settings and takes its name in the
         * language now.
         */
        fun createChannel(context: Context) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, tr("Reminders"), NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}
