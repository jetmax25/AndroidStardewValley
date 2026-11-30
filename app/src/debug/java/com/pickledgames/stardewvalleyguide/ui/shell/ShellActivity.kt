package com.pickledgames.stardewvalleyguide.ui.shell

import android.content.Context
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
import androidx.navigation.compose.rememberNavController
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.feedback.rememberFeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.map

/**
 * The new Compose app (ASV-007), reachable only in debug builds (decision D11): this file and its
 * manifest entry live in the `debug` source set, so a release build has neither. The debug
 * launcher shows it as "Try the new app" beside the old app's own entry.
 *
 * On start it warms the sprite manifest off the main thread ([SpriteResolver.warmUp]), so the
 * hubs' first icons do not parse it on the main thread, and binds the current farm from
 * [FarmStore] (the old screens' `SELECTED_FARM_ID`, ASV-006). It provides the shell's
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
        enableEdgeToEdge()
        val store = farmStoreProvider(applicationContext)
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

    companion object {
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
