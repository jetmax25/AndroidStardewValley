package com.pickledgames.stardewvalleyguide.reminders

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// The Pro settings screen's state, with no drawing (ASV-623). iOS source (`034ccf35`):
// `Packages/MoreFeature/Sources/MoreFeature/ProSettingsView.swift` (`ProSettingsModel`; its iCloud section is not
// ported, decision D5) and `AppShellCoordinator.swift` (`setRemindersEnabled`, `reminderRows`).

/** Whether this device lets the app post reminders. */
interface NotificationAccess {
    /** True when asking for the permission can change the answer: API 33+ without `POST_NOTIFICATIONS`. */
    fun needsRequest(): Boolean

    /** True when a reminder posted now would show: notifications on and the reminders channel not blocked. */
    fun allowed(): Boolean
}

/** The device's [NotificationAccess]. It only reads: the screen does the asking. */
class SystemNotificationAccess(context: Context, private val sdk: Int = Build.VERSION.SDK_INT) : NotificationAccess {
    private val context = context.applicationContext

    override fun needsRequest(): Boolean = sdk >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    override fun allowed(): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val channel = context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(ReminderScheduler.CHANNEL_ID)
        return channel?.importance != NotificationManager.IMPORTANCE_NONE
    }
}

/**
 * The reminders' saved choices as the screen shows them. [showsDeniedNote]: notifications are not allowed, and either
 * the reminders are saved on (a restored backup, or revoked in Settings) or the player has just been refused.
 */
data class ProSettingsState(val settings: ReminderSettings, val showsDeniedNote: Boolean)

/**
 * The Pro settings screen's logic. Every write saves through [preferences] and calls [refresh], which must not be tied
 * to the screen ([ReminderRefreshes]). The permission is asked for only after [turnOn] says so.
 */
class ProSettingsModel(
        private val preferences: ReminderPreferences,
        /** Read live: a purchase unlocks the open screen. */
        val isPro: StateFlow<Boolean>,
        private val access: NotificationAccess,
        private val refresh: () -> Unit,
) {
    /** The player was refused the last time they turned reminders on. */
    private var refused = false
    private val shown = MutableStateFlow(read())

    val state: StateFlow<ProSettingsState> = shown.asStateFlow()

    /** The screen opened or came back: the permission may have changed in Settings. Writes nothing and asks nothing. */
    fun resume() {
        if (access.allowed()) refused = false
        shown.value = read()
    }

    /**
     * The "Reminders" switch turned on. True: the screen must ask for the permission and pass the answer to
     * [onPermissionResult]; nothing is written until then. False: the device has already decided.
     */
    fun turnOn(): Boolean {
        if (access.needsRequest()) return true
        enable(access.allowed())
        return false
    }

    fun onPermissionResult(granted: Boolean) = enable(granted && access.allowed())

    fun turnOff() {
        refused = false
        write(preferences.load().copy(isEnabled = false))
    }

    fun setCategory(category: ReminderCategory, isOn: Boolean) {
        val settings = preferences.load()
        write(settings.copy(disabled = if (isOn) settings.disabled - category else settings.disabled + category))
    }

    /** Moves the time by [steps] of [TIME_STEP] minutes, wrapping past midnight both ways. */
    fun stepTime(steps: Int) {
        val settings = preferences.load()
        val minutes = Math.floorMod(settings.minutesAfterMidnight + steps * TIME_STEP, MINUTES_PER_DAY)
        write(settings.copy(minutesAfterMidnight = minutes))
    }

    private fun enable(allowed: Boolean) {
        refused = !allowed
        write(preferences.load().copy(isEnabled = allowed))
    }

    private fun write(settings: ReminderSettings) {
        preferences.save(settings)
        shown.value = read()
        refresh()
    }

    private fun read(): ProSettingsState {
        val settings = preferences.load()
        return ProSettingsState(settings, !access.allowed() && (settings.isEnabled || refused))
    }

    companion object {
        const val TIME_STEP = 15
        private const val MINUTES_PER_DAY = 24 * 60
    }
}

/**
 * Runs works one at a time on [scope], skipping one that a newer request has overtaken while it waited, as iOS's
 * `reminderGeneration` (`AppShellCoordinator.swift:1703-1712`) and the farm day hook do. The newest always runs.
 */
internal class LatestOnly(private val scope: CoroutineScope) {
    private val turn = Mutex()
    private val newest = AtomicInteger()

    fun run(work: suspend () -> Unit): Job {
        val generation = newest.incrementAndGet()
        return scope.launch { turn.withLock { if (generation == newest.get()) work() } }
    }
}

/**
 * The refreshes the screen asks for, on a process scope: on the screen's scope, Back could cancel a queued refresh and
 * leave "off" unapplied. A refresh overtaken by a newer tap is skipped; the newest reads the settings in its turn.
 */
object ReminderRefreshes {
    private const val TAG = "ReminderRefreshes"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var cached: Triple<Context, FarmStore, ReminderRefresher>? = null
    private val latest = LatestOnly(scope)

    /** The job of the refresh asked for, for a test to wait on. */
    fun run(context: Context, store: FarmStore): Job {
        val refresher = refresher(context.applicationContext, store)
        return latest.run {
            try {
                refresher.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "The reminders could not be refreshed", e)
            }
        }
    }

    @Synchronized
    private fun refresher(application: Context, store: FarmStore): ReminderRefresher {
        cached?.let { (owner, farms, refresher) -> if (owner === application && farms === store) return refresher }
        return ReminderRefresher.create(application, store).also { cached = Triple(application, store, it) }
    }
}
