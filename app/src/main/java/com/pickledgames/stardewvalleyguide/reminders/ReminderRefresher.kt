package com.pickledgames.stardewvalleyguide.reminders

import android.content.Context
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.AssetGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.today.TodayAggregator
import com.pickledgames.stardewvalleyguide.ui.shell.ContentPackApplier
import com.pickledgames.stardewvalleyguide.ui.today.loadTodayDay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first

/**
 * Replaces the scheduled reminders with tomorrow's on the current farm (iOS `refreshReminders`,
 * `AppShellCoordinator.swift` at `034ccf35`). Not Pro, reminders off or no farm: the pending ones are removed, and the
 * database is not read for the first two. Writes no farm or progress data.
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
        private val now: () -> Instant = Instant::now,
        private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val player = ChecklistPlayer(coop)

    suspend fun refresh() {
        val settings = preferences.load()
        if (!settings.isEnabled || !isPro()) return clear()
        val farm = store.currentFarm().first() ?: return clear()
        ContentPackApplier(store, guideData).applyCurrent()
        val day = loadTodayDay(store, guideData, FarmDate.of(farm.context).adding(1), player.forWrite(farm.id))
        val plan = ReminderPlanner.plan(day.snapshot(TodayAggregator.EARLIEST_TIME), settings)
        scheduler.replace(plan, ReminderPlanner.deliveryTime(localNow(), settings.minutesAfterMidnight))
    }

    private fun clear() = scheduler.replace(emptyList(), localNow())

    private fun localNow(): LocalDateTime = LocalDateTime.ofInstant(now(), zone())

    companion object {
        fun create(context: Context, store: FarmStore, coop: CoopPlayers?): ReminderRefresher {
            val application = context.applicationContext
            val entitlement = ProEntitlement.get(application)
            return ReminderRefresher(
                    store = store,
                    guideData = GuideData(AssetGuideDataSource(application.assets)),
                    coop = coop,
                    preferences = ReminderPreferences.create(application),
                    isPro = { entitlement.isPro.value },
                    scheduler = ReminderScheduler(application),
            )
        }
    }
}
