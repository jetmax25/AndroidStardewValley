package com.pickledgames.stardewvalleyguide.ads

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/** The detail screens whose dwell is timed (iOS `AppShellDetailKind`, without the gift detail iOS cannot reach). */
enum class DetailKind { VillagerPage, VillagerSchedule, CropPage }

/**
 * Times the detail screen on top of the shell and reports it when the player leaves it for good (iOS
 * `DetailDwellTracker` and `TrackingScreen`, `034ccf35`). The clock restarts each time the screen resumes. Nothing is
 * reported when the screen is covered by a push or left on a tab, when it is popped onto or past an item page or
 * Today, or when it is popped without having been on screen (the shell's farm-switch pop).
 *
 * [report] runs once the screen popped onto has resumed; another navigation or a stopped activity before that drops
 * it. Belongs to one composition of [navController]'s shell: [attach] and [detach] it there.
 */
class DetailDwellTracker(
    private val navController: NavController,
    private val now: () -> Long = SystemClock::elapsedRealtime,
    private val report: (DetailKind, Long) -> Unit,
) : NavController.OnDestinationChangedListener {

    private var visit: Visit? = null
    private var pending: Pair<NavBackStackEntry, LifecycleEventObserver>? = null

    fun attach() = navController.addOnDestinationChangedListener(this)

    fun detach() {
        navController.removeOnDestinationChangedListener(this)
        dropPending()
        visit?.stop()
        visit = null
    }

    override fun onDestinationChanged(controller: NavController, destination: NavDestination, arguments: Bundle?) {
        val top = controller.currentBackStackEntry ?: return
        val last = visit
        if (last?.entry?.id == top.id) return
        last?.stop()
        visit = kindOf(top.destination)?.let { Visit(top, it) }
        if (last != null) left(last, top)
    }

    /**
     * [last] is no longer on top, and [shown] is. What needs the back stack waits for [shown] to resume: Navigation
     * publishes the stack only after it has told its listeners.
     */
    private fun left(last: Visit, shown: NavBackStackEntry) {
        val millis = last.millis() ?: return
        // Saved with its tab, which a screen on another tab means; or popped onto a screen where things are checked off.
        if (tabOf(last.entry.destination) != tabOf(shown.destination) || isTracking(shown.destination)) return

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                dropPending()
                // Still on the stack means covered by a push; fewer tracking screens, popped past one.
                val covered = backStack().any { it.id == last.entry.id }
                if (!covered && trackingScreens() >= last.trackingScreensBelow) report(last.kind, millis)
            } else if (event == Lifecycle.Event.ON_STOP) {
                dropPending()
            }
        }
        dropPending()
        pending = shown to observer
        shown.lifecycle.addObserver(observer)
    }

    private fun dropPending() {
        pending?.let { (entry, observer) -> entry.lifecycle.removeObserver(observer) }
        pending = null
    }

    private fun trackingScreens(): Int = backStack().count { isTracking(it.destination) }

    /**
     * Every entry on the stack. Navigation keeps this to its own libraries, but has no public way to ask what is under
     * the top, which "covered or popped" and "past an item page" need. `DetailDwellTrackerTest` fails if it changes.
     */
    @SuppressLint("RestrictedApi")
    private fun backStack(): List<NavBackStackEntry> = navController.currentBackStack.value

    /** One stay on a timed screen. */
    private inner class Visit(val entry: NavBackStackEntry, val kind: DetailKind) {
        var trackingScreensBelow = 0
            private set
        private var shownAt: Long? = null

        private val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                shownAt = now()
                trackingScreensBelow = trackingScreens()
            }
        }

        init {
            entry.lifecycle.addObserver(observer)
        }

        /** How long since the screen last resumed, asked as it is left; null if it never resumed. */
        fun millis(): Long? = shownAt?.let { now() - it }

        fun stop() = entry.lifecycle.removeObserver(observer)
    }

    private companion object {
        fun kindOf(destination: NavDestination): DetailKind? = ShellTab.entries.firstNotNullOfOrNull { tab ->
            when (destination.route) {
                ShellRoutes.villagerPattern(tab) -> DetailKind.VillagerPage
                ShellRoutes.villagerSchedulePattern(tab) -> DetailKind.VillagerSchedule
                CropsRoutes.cropPattern(tab) -> DetailKind.CropPage
                else -> null
            }
        }

        /** An item page (the fruit's too) or Today: no ad follows a pop onto one. */
        fun isTracking(destination: NavDestination): Boolean = destination.route == ShellTab.Today.rootRoute ||
            ShellTab.entries.any {
                destination.route == ShellRoutes.itemPattern(it) || destination.route == CropsRoutes.fruitItemPattern(it)
            }

        fun tabOf(destination: NavDestination): String? =
            destination.hierarchy.mapNotNull { it.route }.firstOrNull { route -> ShellTab.entries.any { it.route == route } }
    }
}
