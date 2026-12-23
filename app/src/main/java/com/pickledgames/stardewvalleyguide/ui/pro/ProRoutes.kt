package com.pickledgames.stardewvalleyguide.ui.pro

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.pro.ProModel
import com.pickledgames.stardewvalleyguide.pro.ProPurchases
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.StateFlow

/** What the Pro page is built over: the store calls and the entitlement. */
class ProServices(val purchases: ProPurchases, val isPro: StateFlow<Boolean>)

/** A test's [ProServices]; null (the app) reads them from the app component and [ProEntitlement]. */
val LocalProServices = staticCompositionLocalOf<ProServices?> { null }

/** The Pro page's route, built with the tab it is pushed on. */
object ProRoutes {
    fun pro(tab: ShellTab): String = "${tab.route}/pro"
}

/**
 * Opens the Pro page on the Explore tab over its hub (ASV-602; iOS `AppShellCoordinator.openPurchases`): selects
 * Explore (the tab left keeps its screens) and, unless the page is already on top there, pops Explore to its root and
 * pushes it, so there is never a second copy of it. Call it through `ShellNavigator.openPro()` where there is a
 * navigator.
 */
fun NavHostController.openPro() {
    val onExplore = currentDestination?.hierarchy?.any { it.route == ShellTab.Explore.route } == true
    if (!onExplore) {
        // As the tab strip selects a tab.
        navigate(ShellTab.Explore.route) {
            popUpTo(graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    // iOS returns early here too: rebuilding the page would lose an alert not yet shown.
    if (currentDestination?.route == ProRoutes.pro(ShellTab.Explore)) return
    popBackStack(ShellTab.Explore.rootRoute, inclusive = false)
    navigate(ProRoutes.pro(ShellTab.Explore))
}

/** Holds the page's [ProModel] in its back-stack entry, so an outcome outlives a tab switch or a rotation (A22). */
private class ProModelHolder(services: ProServices) : ViewModel() {
    val model = ProModel(services.purchases, services.isPro, viewModelScope)
}

/** The Pro page's destination on [tab]. */
fun NavGraphBuilder.proDestinations(tab: ShellTab) {
    composable(ProRoutes.pro(tab)) {
        val context = LocalContext.current.applicationContext
        val provided = LocalProServices.current
        val holder = viewModel { ProModelHolder(provided ?: appProServices(context)) }
        ProPage(holder.model)
    }
}

private fun appProServices(context: Context) = ProServices(
    (context as StardewApp).component.purchasesManager(),
    ProEntitlement.get(context).isPro,
)

/**
 * The page over [model]. Every resume asks Play again: a purchase sheet Play dropped without a word leaves the buttons
 * disabled until then (ASV-601).
 */
@Composable
private fun ProPage(model: ProModel) {
    val activity = LocalActivity.current
    LifecycleResumeEffect(model) {
        model.refresh()
        onPauseOrDispose {}
    }
    ProScreen(model, onPurchase = { activity?.let(model::buy) })
}
