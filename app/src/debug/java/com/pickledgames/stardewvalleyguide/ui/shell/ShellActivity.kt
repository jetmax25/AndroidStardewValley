package com.pickledgames.stardewvalleyguide.ui.shell

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.feedback.rememberFeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The new Compose app (ASV-007), reachable only in debug builds (decision D11): this file and its
 * manifest entry live in the `debug` source set, so a release build has neither. The debug
 * launcher shows it as "Try the new app" beside the old app's own entry.
 *
 * On start it warms the sprite manifest off the main thread ([SpriteResolver.warmUp]), so the
 * hubs' first icons do not parse it on the main thread, starts the Stardew backdrop for the window
 * ([StardewBackdropBlur.prewarm], ASV-136), so Today, the first screen, finds it made, makes the first farm on a
 * farmless database ([FarmStore.ensureFirstFarm], ASV-333), and binds the current farm from [FarmStore] (the old
 * screens' `SELECTED_FARM_ID`, ASV-006). It provides the shell's
 * [ShellEnvironment] (ASV-131): the app's [GuideData], the [FarmStore] and a feedback composer over
 * this activity.
 */
class ShellActivity : ComponentActivity() {

    /** The shell's navigator, once the content is set. For tests: opens the shared destinations. */
    @VisibleForTesting
    var navigator: ShellNavigator? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        spriteWarmUp(applicationContext)
        // Best effort: a failed warm-up only means the first backdrop is made when first drawn.
        runCatching { backdropPrewarm(applicationContext, windowSizePx(), isDarkAppearance()) }
        enableEdgeToEdge()
        val store = farmStoreProvider(applicationContext)
        // ASV-333: a farmless database gets its first farm before the shell reads the current farm (iOS
        // AppLaunchCoordinator calls ensureDefaultFarm at launch); the farm reads below follow it when it lands.
        lifecycleScope.launch { store.ensureFirstFarm() }
        val guideData = guideDataProvider(applicationContext)
        setContent {
            val farmNames = remember(store) { store.currentFarm().map { it?.displayName } }
            val farmName by farmNames.collectAsState(initial = null)
            val feedback = rememberFeedbackComposer()
            val environment = remember(feedback) { ShellEnvironment(guideData, store, feedback) }
            val navController = rememberNavController()
            val shellNavigator = remember(navController) { ShellNavigator(navController) }
            SideEffect { navigator = shellNavigator }
            StardewTheme {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = farmName, navController = navController)
                }
            }
        }
    }

    /** The window's size in pixels: what the backdrop fills before the tab strip takes its share. */
    private fun windowSizePx(): IntSize = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bounds = windowManager.currentWindowMetrics.bounds
        IntSize(bounds.width(), bounds.height())
    } else {
        val metrics = resources.displayMetrics
        IntSize(metrics.widthPixels, metrics.heightPixels)
    }

    private fun isDarkAppearance(): Boolean =
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    companion object {
        /** Seam for tests: what start-up calls to start the backdrop for the window (size in pixels, dark). */
        @VisibleForTesting
        var backdropPrewarm: (Context, IntSize, Boolean) -> Unit = { context, size, dark ->
            StardewBackdropBlur.prewarm(context, size, dark)
        }

        /** Seam for tests: what start-up calls to warm the sprite manifest. */
        @VisibleForTesting
        var spriteWarmUp: (Context) -> Unit = SpriteResolver::warmUp

        /** Seam for tests: where the activity gets its [FarmStore]. */
        @VisibleForTesting
        var farmStoreProvider: (Context) -> FarmStore = { context ->
            (context.applicationContext as StardewApp).component.farmStore()
        }

        /** Seam for tests: where the activity gets its [GuideData]. */
        @VisibleForTesting
        var guideDataProvider: (Context) -> GuideData = { context ->
            (context.applicationContext as StardewApp).component.guideData()
        }
    }
}
