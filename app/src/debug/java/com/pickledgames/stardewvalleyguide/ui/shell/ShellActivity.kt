package com.pickledgames.stardewvalleyguide.ui.shell

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.displayName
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
 * [FarmStore] (the old screens' `SELECTED_FARM_ID`, ASV-006).
 */
class ShellActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        spriteWarmUp(applicationContext)
        enableEdgeToEdge()
        val store = farmStoreProvider(applicationContext)
        setContent {
            val farmNames = remember(store) { store.currentFarm().map { it?.displayName } }
            val farmName by farmNames.collectAsState(initial = null)
            StardewTheme {
                StardewShell(farmName = farmName)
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
    }
}
