package com.pickledgames.stardewvalleyguide.ui.shell

import android.content.Intent
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.pro.openPro
import com.pickledgames.stardewvalleyguide.widgets.WidgetDeepLink

/**
 * Where [intent] asks the app to go (ASV-625): a widget's or a notification's `stardewguide` view intent. Anything else
 * gives null, as does an intent redelivered from Recents, which already opened once.
 */
fun deepLinkOf(intent: Intent?): WidgetDeepLink.Host? {
    if (intent == null || intent.action != Intent.ACTION_VIEW) return null
    if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    return intent.data?.let(WidgetDeepLink::parse)
}

/**
 * Opens [link] in the shell (iOS `AppShellCoordinator.open(_:)`): Today at its root, Perfection over the Checklists
 * hub, or the Pro page ([openPro]). Call it on the main thread, once the shell's graph is set.
 */
fun NavHostController.openDeepLink(
    link: WidgetDeepLink.Host,
    columns: DetailColumns? = null,
    feedback: FeedbackComposer? = null,
) {
    // ASV-682: a link closes the chat, so that its destination is what the player sees (iOS
    // `ShellHostViewController.open`, `ShellHostViewController.swift:416-421`).
    columns?.dismissChat?.invoke()
    // ASV-687: and any alert, which would otherwise be saved with its page and come up again. A page's alert closes as
    // its cancel would, now or when the page next composes it (`closedByDeepLink`). The feedback form
    // is the app's, restored before any link is taken, and closes here, unless something is written in it (ASV-714).
    columns?.deepLinks?.let { it.intValue++ }
    feedback?.closeForLink()
    // ASV-671: a link replaces its section's detail (iOS `show(on:)`, `AppShellCoordinator.swift:370-381`), and is not
    // the player leaving it, so it closes before the stack moves. The Pro page keeps it, as iOS `openPurchases` does.
    // ASV-683: nor is the content column's page the link takes off (iOS `show(on:)`'s `dwell.forget`); the Pro page
    // forgets nothing, as iOS `openPurchases`.
    if (link != WidgetDeepLink.Host.PAYWALL) columns?.forgetContent()
    when (link) {
        WidgetDeepLink.Host.TODAY -> columns?.close(ShellTab.Today, userLeft = false)
        WidgetDeepLink.Host.PERFECTION -> columns?.close(ShellTab.Checklists, userLeft = false)
        WidgetDeepLink.Host.PAYWALL -> Unit
    }
    when (link) {
        WidgetDeepLink.Host.TODAY -> openTabRoot(ShellTab.Today)
        WidgetDeepLink.Host.PERFECTION -> {
            openTabRoot(ShellTab.Checklists)
            navigate(ChecklistsHubRoute.Perfection.route)
        }
        WidgetDeepLink.Host.PAYWALL -> if (columns != null) columns.openPro() else openPro()
    }
}

/**
 * Selects [tab] as the tab strip does and pops it to its root. `restoreState` matters: it takes back the screens held
 * for the tab so that the pop drops them; without it they stay held, and after a farm switch the old farm's screen can
 * come back.
 */
internal fun NavHostController.openTabRoot(tab: ShellTab) {
    if (currentDestination?.hierarchy?.any { it.route == tab.route } != true) {
        navigate(tab.route) {
            popUpTo(graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    popBackStack(tab.rootRoute, inclusive = false)
}
