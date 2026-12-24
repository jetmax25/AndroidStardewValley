package com.pickledgames.stardewvalleyguide.day

import android.content.Context
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.day.FarmDayHook.Reason
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.reminders.ReminderRefresher
import com.pickledgames.stardewvalleyguide.review.PerfectionMilestoneWatch
import com.pickledgames.stardewvalleyguide.review.ReviewPrompter
import com.pickledgames.stardewvalleyguide.widgets.WidgetRefresher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Feeds the [FarmDayHook] from an activity: the current farm, its viewed player, Pro, and leaving the app.
 *
 * What was last seen is kept for the process, not the activity, so a re-created activity (a rotation) that reads the
 * same farm fires nothing, and [Reason.LAUNCHED] fires once per process.
 */
object FarmDayFollow {

    /** One process's hook, its subscribers (added once, when this is made) and what was last seen. */
    private class Followed(val hook: FarmDayHook) {
        private var farmSeen = false
        private var farm: StoredFarm? = null
        private var viewed: ChecklistPlayer.Key? = null
        private var pro: Boolean? = null

        @Synchronized
        fun onFarm(current: StoredFarm?) {
            if (!farmSeen) {
                farmSeen = true
                farm = current
                hook.fire(Reason.LAUNCHED)
            } else if (farm != current) {
                farm = current
                hook.fire(Reason.FARM_CHANGED)
            }
        }

        /** A player switch on the same farm; a farm switch is [onFarm]'s. */
        @Synchronized
        fun onViewed(current: ChecklistPlayer.Key?) {
            if (current == null) return
            val last = viewed
            viewed = current
            if (last != null && last.farmId == current.farmId && last.playerId != current.playerId) {
                hook.fire(Reason.FARM_CHANGED)
            }
        }

        @Synchronized
        fun onPro(isPro: Boolean) {
            val last = pro
            pro = isPro
            if (last != null && last != isPro) hook.fire(Reason.PRO_CHANGED)
        }
    }

    private var followed: Followed? = null

    /** Follows [store] in [activityScope] until it is cancelled. */
    fun start(
            activityScope: CoroutineScope,
            store: FarmStore,
            coop: CoopPlayers,
            isPro: StateFlow<Boolean>,
            context: Context,
    ) {
        val state = followed(context.applicationContext, store)
        activityScope.launch { store.currentFarm().collect(state::onFarm) }
        activityScope.launch { ChecklistPlayer(coop).keys(store).collect(state::onViewed) }
        activityScope.launch { isPro.collect(state::onPro) }
    }

    /** The activity stopped: unless it is only being re-created, the app went to the background. */
    fun stopped(isChangingConfigurations: Boolean) {
        if (isChangingConfigurations) return
        synchronized(this) { followed }?.hook?.fire(Reason.BACKGROUNDED)
    }

    @Synchronized
    private fun followed(application: Context, store: FarmStore): Followed {
        val hook = FarmDayHook.get(application)
        followed?.let { if (it.hook === hook) return it }
        // Nothing of the activity is kept: the refresher reads the viewed player through its own co-op service.
        val reminders by lazy { ReminderRefresher.create(application, store) }
        hook.subscribe { reminders.refresh() }
        // Every reason: the refresh itself does nothing while no widget is placed.
        val widgets by lazy { WidgetRefresher.create(application, store) }
        hook.subscribe { widgets.refresh() }
        // ASV-607: the review prompt's Perfection milestones, with or without a widget.
        val review by lazy {
            PerfectionMilestoneWatch.create(application, store, ReviewPrompter.get(application).milestones)
        }
        hook.subscribe { review.refresh() }
        return Followed(hook).also { followed = it }
    }
}
