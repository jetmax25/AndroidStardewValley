package com.pickledgames.stardewvalleyguide.ui.shell

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdHost
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.pro.LaunchCounter
import kotlinx.coroutines.launch

/**
 * What runs beside the shell for as long as its activity does, and the one place a later service is added.
 *
 * Contract for the activity that hosts the shell (the debug build's, and the release activity of the cut-over):
 * - Construct one in `onCreate`, one per activity instance, and call [Provide] around the shell.
 * - The first one in a process counts the launch ([session]).
 * - [FarmStore.writes] is collected while the activity is at least `STARTED`. It has no replay, so a write reported
 *   while the activity is stopped, or before it starts, is not seen; a collector added here must return quickly, or
 *   the flow drops the oldest reports.
 * - Nothing here outlives the activity: work runs in its `lifecycleScope` and resources are freed on `ON_DESTROY`.
 *   Services added here must hold no `Activity` or navigator past that (DECISIONS A22); what [Provide] is given is
 *   used only while it is composed.
 */
class ShellServices(
    activity: ComponentActivity,
    store: FarmStore,
    checkSound: CheckSoundPlayer = CheckSoundPlayer.create(activity),
    launches: LaunchCounter = LaunchCounter.process,
    /** The activity's ads; null where the application has none. */
    val ads: AdHost? = AdHost.create(activity),
) {
    /** This launch's number, from 1 on a fresh install ([LaunchCounter]). */
    val session: Int = launches.session(
        activity.applicationContext.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE),
    )

    init {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                store.writes.collect { checkSound.onWrite(it) }
            }
        }
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = checkSound.release()
        })
    }

    /** Draws [content], the shell that [navController] drives. A service that draws or reads the route wraps it here. */
    @Composable
    fun Provide(navController: NavHostController, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalShellBanner provides banner, content = content)
    }

    /** ASV-605: the ad banner the shell draws above its tab strip; [AdHost] has already started what leads to it. */
    private val banner: (@Composable () -> Unit)? = ads?.let { host -> { host.Banner() } }
}
