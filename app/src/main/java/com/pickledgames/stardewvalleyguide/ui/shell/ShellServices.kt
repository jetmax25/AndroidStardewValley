package com.pickledgames.stardewvalleyguide.ui.shell

import com.pickledgames.stardewvalleyguide.feedback.FeedbackHost
import com.pickledgames.stardewvalleyguide.ui.saveimport.LocalSaveImportHold
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdHost
import com.pickledgames.stardewvalleyguide.ads.DetailDwellTracker
import com.pickledgames.stardewvalleyguide.ads.InterstitialAds
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.pro.LaunchCounter
import com.pickledgames.stardewvalleyguide.review.ReviewPrompter
import com.pickledgames.stardewvalleyguide.ui.pro.ProRoutes
import com.pickledgames.stardewvalleyguide.ui.pro.openPro
import com.pickledgames.stardewvalleyguide.ui.saveimport.SaveImportRoutes
import com.pickledgames.stardewvalleyguide.usage.LocalUsageLog
import com.pickledgames.stardewvalleyguide.usage.UsageLog
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * What runs beside the shell for as long as its activity does, and the one place a later service is added.
 *
 * Contract for the activity that hosts the shell (`ShellActivity`):
 * - Construct one in `onCreate`, one per activity instance, and call [Provide] around the shell.
 * - The first one in a process counts the launch ([session]).
 * - [FarmStore.writes] is collected while the activity is at least `STARTED`. It has no replay, so a write reported
 *   while the activity is stopped, or before it starts, is not seen; a collector added here must return quickly, or
 *   the flow drops the oldest reports.
 * - Work runs in the activity's `lifecycleScope` and resources are freed on `ON_DESTROY`. What outlives the activity is
 *   process-wide and holds no `Activity` or navigator (DECISIONS A22): the interstitials ([InterstitialAds], what they
 *   loaded and showed) and the review prompt ([ReviewPrompter]), which keeps hearing the store, so that an import
 *   finishing in the background still reaches it (ASV-607).
 * - Services added here must hold no `Activity` or navigator past that; what [Provide] is given is used only while it
 *   is composed.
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
    /** The process's review prompt (ASV-607). */
    private val review: ReviewPrompter = ReviewPrompter.get(activity),
    /** The features used in this process (ASV-712); null records nothing. */
    private val usageLog: UsageLog? = (activity.application as? FeedbackHost)?.usageLog,
    /** A purchase or restore is in flight; null where the application has no billing. */
    purchasing: StateFlow<Boolean>? = (activity.application as? StardewApp)?.component?.purchasesManager()?.busy,
) {
    /** This launch's number, from 1 on a fresh install ([LaunchCounter]). */
    val session: Int = launches.session(
        activity.applicationContext.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE),
    )

    init {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                store.writes.collect {
                    usageLog?.onWrite(it)
                    // First: the sound suspends, and leaving meanwhile must not lose the quiet period.
                    interstitials.onWrite(it)
                    checkSound.onWrite(it)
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
        startReview(activity, store, purchasing)
    }

    /** ASV-607: hands the prompt the launch number and the store, and launches its reviews while [activity] is resumed. */
    private fun startReview(activity: ComponentActivity, store: FarmStore, purchasing: StateFlow<Boolean>?) {
        review.session = session
        review.follow(store)
        purchasing?.let(review::followPurchases)
        // Added before the collector below, so this screen counts as resumed by the time a review reaches it.
        val screen = Any()
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) = review.resumed(screen)

            override fun onPause(owner: LifecycleOwner) =
                review.paused(screen, leaving = !activity.isChangingConfigurations)
        })
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                review.ready.collect { if (it != null) review.launch(activity) }
            }
        }
    }

    /** [Provide] for a shell with no detail columns. */
    @Composable
    fun Provide(navController: NavHostController, content: @Composable () -> Unit) = Provide(navController, null, content)

    /**
     * Draws [content], the shell that [navController] drives, with its detail [columns]. A service that draws or reads
     * the route wraps it here.
     */
    @Composable
    fun Provide(navController: NavHostController, columns: DetailColumns?, content: @Composable () -> Unit) {
        ReviewRoute(navController)
        val openPro: () -> Unit = { if (columns != null) columns.openPro() else navController.openPro() }
        if (ads != null) {
            // Attached and detached with the shell, so nothing process-wide keeps the activity or navigator (A22).
            DisposableEffect(navController) {
                val dwell = DetailDwellTracker(navController) { kind, millis ->
                    interstitials.onDetailLeft(kind, millis, session, activity, openPro)
                }
                dwell.attach()
                columns?.contentTracker = dwell
                onDispose {
                    dwell.detach()
                    columns?.contentTracker = null
                }
            }
        }
        // ASV-671: the same timing for the pages in the detail columns, over the content column's top screen.
        val columnDwell: DetailDwellFactory? = remember(navController) {
            ads?.let {
                { controller, under ->
                    DetailDwellTracker(controller, under = under) { kind, millis ->
                        interstitials.onDetailLeft(kind, millis, session, activity, openPro)
                    }
                }
            }
        }
        CompositionLocalProvider(
            LocalUsageLog provides usageLog,
            LocalShellBanner provides banner,
            LocalShellDwell provides columnDwell,
            LocalSaveImportHold provides saveImportHold,
            content = content,
        )
    }

    /** ASV-607: the review prompt keeps away from the Pro page and Import from Save on screen. Its own scope recomposes. */
    @Composable
    private fun ReviewRoute(navController: NavHostController) {
        val entry by navController.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        LaunchedEffect(route) {
            // Null until the graph is set: says nothing, so a rotation does not read as leaving the page.
            if (route != null) {
                review.screen(
                    isProPage = ShellTab.entries.any { route == ProRoutes.pro(it) },
                    isSaveImport = ShellTab.entries.any { route == SaveImportRoutes.saveImport(it) },
                )
            }
        }
    }

    /** ASV-607: an import left open on a tab holds the prompt back. */
    private val saveImportHold: () -> AutoCloseable = { review.openImport() }

    /** ASV-605: the ad banner the shell draws above its tab strip; [AdHost] has already started what leads to it. */
    private val banner: (@Composable () -> Unit)? = ads?.let { host -> { host.Banner() } }
}
