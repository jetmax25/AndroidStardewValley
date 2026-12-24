package com.pickledgames.stardewvalleyguide.ui.shell

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdHost
import com.pickledgames.stardewvalleyguide.ads.DetailDwellTracker
import com.pickledgames.stardewvalleyguide.ads.InterstitialAds
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.pro.LaunchCounter
import com.pickledgames.stardewvalleyguide.ui.pro.openPro
import kotlinx.coroutines.flow.first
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
    private val activity: ComponentActivity,
    store: FarmStore,
    checkSound: CheckSoundPlayer = CheckSoundPlayer.create(activity),
    launches: LaunchCounter = LaunchCounter.process,
    /** The activity's ads; null where the application has none. */
    val ads: AdHost? = AdHost.create(activity),
    /** The process's interstitials (ASV-606): what they loaded and showed outlives the activity. */
    val interstitials: InterstitialAds = InterstitialAds.process,
) {
    /** This launch's number, from 1 on a fresh install ([LaunchCounter]). */
    val session: Int = launches.session(
        activity.applicationContext.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE),
    )

    init {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                store.writes.collect {
                    checkSound.onWrite(it)
                    interstitials.onWrite(it)
                }
            }
        }
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = checkSound.release()
        })
        ads?.let { host ->
            // The signal comes again with every activity, and preloading loads only what is missing.
            activity.lifecycleScope.launch {
                host.mayRequestAds.collect { if (it) interstitials.preload(host.sdk, host.isPro) }
            }
            activity.lifecycleScope.launch {
                host.isPro.first { it }
                interstitials.discard()
            }
        }
    }

    /** Draws [content], the shell that [navController] drives. A service that draws or reads the route wraps it here. */
    @Composable
    fun Provide(navController: NavHostController, content: @Composable () -> Unit) {
        if (ads != null) {
            // Attached and detached with the shell, so nothing process-wide keeps the activity or navigator (A22).
            DisposableEffect(navController) {
                val dwell = DetailDwellTracker(navController) { kind, millis ->
                    interstitials.onDetailLeft(kind, millis, session, activity, navController::openPro)
                }
                dwell.attach()
                onDispose { dwell.detach() }
            }
        }
        CompositionLocalProvider(LocalShellBanner provides banner, content = content)
    }

    /** ASV-605: the ad banner the shell draws above its tab strip; [AdHost] has already started what leads to it. */
    private val banner: (@Composable () -> Unit)? = ads?.let { host -> { host.Banner() } }
}
