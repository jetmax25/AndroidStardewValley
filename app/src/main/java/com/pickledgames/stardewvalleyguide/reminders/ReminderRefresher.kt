package com.pickledgames.stardewvalleyguide.reminders

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.AssetGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.today.TodayAggregator
import com.pickledgames.stardewvalleyguide.today.TodayDay
import com.pickledgames.stardewvalleyguide.ui.shell.ContentPackApplier
import com.pickledgames.stardewvalleyguide.ui.today.loadTodayDay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Replaces the scheduled reminders with tomorrow's on the current farm (iOS `refreshReminders`,
 * `AppShellCoordinator.swift` at `034ccf35`). Not Pro, reminders off or no farm: the pending ones are removed, and the
 * database is not read for the first two. Writes no farm or progress data.
 *
 * An alarm may be late, so a plan that is due but not yet posted is posted before it is replaced. Refreshes run one at a
 * time across instances, each reading the settings in its turn, so an older one never undoes "off".
 */
class ReminderRefresher(
        private val store: FarmStore,
        /** Its own instance: the packs it applies never touch the screens' tables. */
        private val guideData: GuideData,
        /** For the viewed player, read at each refresh; null reads the host's rows. */
        coop: CoopPlayers?,
        private val preferences: ReminderPreferences,
        private val isPro: () -> Boolean,
        private val scheduler: ReminderScheduler,
        /** Posts a due plan ([ReminderAlarmReceiver.post]). */
        private val post: (List<ReminderRequest>) -> Unit,
        private val now: () -> Instant = Instant::now,
        private val zone: () -> ZoneId = ZoneId::systemDefault,
        /** Test seam: no reminder reads a per-player row yet, so only this shows whose day was read. */
        private val loadDay: suspend (FarmStore, GuideData, FarmDate, String) -> TodayDay = ::loadTodayDay,
) {
    private val player = ChecklistPlayer(coop)

    suspend fun refresh() = lock.withLock {
        val settings = preferences.load()
        if (!settings.isEnabled || !isPro()) return@withLock clear()
        val farm = store.currentFarm().first() ?: return@withLock clear()
        ContentPackApplier(store, guideData).applyCurrent()
        val day = loadDay(store, guideData, FarmDate.of(farm.context).adding(1), viewedPlayer(farm.id))
        val plan = ReminderPlanner.plan(day.snapshot(TodayAggregator.EARLIEST_TIME), settings)
        // One reading of the clock: a plan not due at it is due no later than the delivery computed from it.
        val time = now()
        val delivery = ReminderPlanner.deliveryTime(time, zone(), settings.minutesAfterMidnight)
        scheduler.deliverThenReplace(time, post, plan, delivery)
    }

    /** Whose rows a refresh of farm [farmId] reads, looked up now. */
    @VisibleForTesting
    internal suspend fun viewedPlayer(farmId: Long): String = player.forWrite(farmId)

    private fun clear() = scheduler.replace(emptyList(), LocalDateTime.ofInstant(now(), zone()))

    companion object {
        /** One refresh at a time in the process: the day hook's and the settings screen's (ASV-623). */
        internal val lock = Mutex()

        /** For the refresher's own [CoopPlayers], which outlives any activity. */
        private val processScope = CoroutineScope(SupervisorJob())

        /** A refresher that holds nothing of an activity: [store] is the app's. */
        fun create(context: Context, store: FarmStore): ReminderRefresher {
            val application = context.applicationContext
            val entitlement = ProEntitlement.get(application)
            val preference = ActivePlayerPreference(
                    application.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE))
            return ReminderRefresher(
                    store = store,
                    guideData = GuideData(AssetGuideDataSource(application.assets)),
                    coop = CoopPlayers(store, preference, processScope),
                    preferences = ReminderPreferences.create(application),
                    isPro = { entitlement.isPro.value },
                    scheduler = ReminderScheduler(application),
                    post = { ReminderAlarmReceiver.post(application, it) },
            )
        }
    }
}
