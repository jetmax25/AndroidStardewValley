package com.pickledgames.stardewvalleyguide.ui.shell

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Parcel
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.day.FarmDayFollow
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.feedback.rememberFeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.feedback.FeedbackFormHost
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.widgets.WidgetDeepLink
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The app (ASV-007, the launcher in every build since ASV-683): the manifest's `.activities.SplashActivity` alias, the
 * old launcher's name, starts it, so a shortcut made for an earlier version still opens the app.
 *
 * On start it warms the sprite manifest off the main thread ([SpriteResolver.warmUp]), so the
 * hubs' first icons do not parse it on the main thread, starts the Stardew backdrop for the window
 * ([StardewBackdropBlur.prewarm], ASV-136), so Today, the first screen, finds it made, makes the first farm on a
 * farmless database ([FarmStore.ensureFirstFarm], ASV-333), and binds the current farm from [FarmStore] (the old
 * screens' `SELECTED_FARM_ID`, ASV-006). It provides the shell's
 * [ShellEnvironment] (ASV-131): the app's [GuideData], the [FarmStore], the feedback
 * form (ASV-714) and the shell's farm name (ASV-346), read once before the first frame ([firstFarmName]) and then
 * followed, so Today and every pushed screen that reads [rememberShellFarmName] draws the farm line in its first frame.
 */
class ShellActivity : ComponentActivity() {

    /** The shell's navigator, once the content is set. For tests: opens the shared destinations. */
    @VisibleForTesting
    var navigator: ShellNavigator? = null
        private set

    /** The shell's detail columns, once the content is set (ASV-671). For tests: their routes. */
    @VisibleForTesting
    var detailColumns: DetailColumns? = null
        private set

    /** The shell's farm name as [ShellEnvironment.farmName] carries it, set in `onCreate` before `setContent`. For tests. */
    @VisibleForTesting
    var shellFarmName: StateFlow<String?>? = null
        private set

    /** The shell's viewed player as [ShellEnvironment] carries it (seeded by the start step), set before `setContent`. For tests. */
    @VisibleForTesting
    var shellViewedPlayer: StateFlow<String>? = null
        private set

    /** The shell's co-op service, set in `onCreate` before `setContent`. For tests. */
    @VisibleForTesting
    var coopPlayers: CoopPlayers? = null
        private set

    /** A widget or notification tap not yet opened (ASV-625): set by the intent, cleared once the shell has opened it. */
    private var pendingLink by mutableStateOf<WidgetDeepLink.Host?>(null)

    /** The language this activity drew in (ASV-660): [L10n.language] may have moved on by the time it saves. */
    private var drawnLanguage: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // ASV-660: before anything draws text. A screen model kept over a language change holds old-language text.
        L10n.install(this)
        drawnLanguage = L10n.language
        val drawnIn = savedInstanceState?.getString(LANGUAGE_STATE)
        val languageChanged = drawnIn != null && drawnIn != drawnLanguage
        // Clearing the models makes Navigation remove its saveable state from the maps in the bundle the old screens
        // saved into. The new screens restore from a copy of their own, or what was typed in a form is lost.
        super.onCreate(if (languageChanged) savedInstanceState?.parcelCopy() else savedInstanceState)
        if (languageChanged) viewModelStore.clear()
        // ASV-683: nothing below runs for a second shell the launcher put over the first one.
        if (isLauncherDuplicate()) {
            finish()
            return
        }
        // A re-created activity (rotation, process death) has already opened its intent's link.
        if (savedInstanceState == null) pendingLink = deepLinkOf(intent)
        spriteWarmUp(applicationContext)
        // Best effort: a failed warm-up only means the first backdrop is made when first drawn.
        runCatching { backdropPrewarm(applicationContext, windowSizePx(), isDarkAppearance()) }
        enableEdgeToEdge()
        val store = farmStoreProvider(applicationContext)
        // ASV-515: the saved font choice themes the whole shell and follows a change made on More.
        val settings = settingsProvider(applicationContext)
        // ASV-333: a farmless database gets its first farm before the shell reads the current farm (iOS
        // AppLaunchCoordinator calls ensureDefaultFarm at launch). It runs on every create, a re-created activity too: an
        // activity destroyed before its step finished may have left the database farmless, and with a farm it is one count.
        // ASV-346: both run in one step off the main thread, which waits for its name at most [firstFarmTimeoutMillis]
        // before setContent; past that the step finishes in the background and the collection below brings the name.
        // ASV-405: the co-op service over the same store and the app's preferences (where FarmStore's selected farm
        // lives). Its viewed player is read in the same step as the farm name, so the first frame (a re-creation's
        // too) views the farmhand the device views, not a host placeholder.
        val coop = CoopPlayers(
            store,
            ActivePlayerPreference(applicationContext.getSharedPreferences(StardewApp.PREFS, MODE_PRIVATE)) {
                store.unsavedPlayers
            },
            lifecycleScope,
        )
        // ASV-409: the farm's content packs are merged in the same step, after the name and the viewed player (ASV-544:
        // within the bound the first frame's reads have them; past it only the packs land late), then followed on every
        // change of the current farm's packs (iOS `subscribeContentPacks`).
        val guideData = guideDataProvider(applicationContext)
        val packs = ContentPackApplier(store, guideData)
        val first = firstFarmName(store, coop, packs)
        packs.start(lifecycleScope)
        val farmNames = MutableStateFlow(first?.name)
        shellFarmName = farmNames
        lifecycleScope.launch { store.currentFarm().map { it?.displayName }.collect { farmNames.value = it } }
        coopPlayers = coop
        val viewedPlayer = coop.viewedPlayer(first?.viewed)
        shellViewedPlayer = viewedPlayer
        // ASV-622: reminders follow the farm day, after the start step so a new database's first farm exists.
        farmDayStart(lifecycleScope, store, coop, ProEntitlement.get(applicationContext).isPro, applicationContext)
        // ASV-604: the check-off sounds and the launch count.
        val services = shellServicesProvider(this, store)
        setContent {
            val farmName by farmNames.collectAsState()
            val feedback = rememberFeedbackComposer()
            val environment = remember(feedback) {
                ShellEnvironment(guideData, store, feedback, farmNames, coop, viewedPlayer)
            }
            val navController = rememberNavController()
            val columns = rememberDetailColumns(navController)
            val shellNavigator = remember(navController, columns) { ShellNavigator(navController, columns) }
            SideEffect {
                navigator = shellNavigator
                detailColumns = columns
            }
            ShellTheme(settings) {
                themeProbe?.invoke()
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    services.Provide(navController, columns) {
                        StardewShell(farmName = farmName, navController = navController, detailColumns = columns)
                        // After the shell, which sets the graph.
                        LaunchedEffect(pendingLink) {
                            pendingLink?.let {
                                navController.openDeepLink(it, columns, feedback)
                                pendingLink = null
                            }
                        }
                    }
                    // ASV-714: over the shell, whichever page opened it.
                    FeedbackFormHost(feedback, store)
                    // ASV-700: over the shell, which runs on a throwaway database meanwhile.
                    LoadFailureAlert(store.loadFailed, store.loadFailureClosed, store::closeLoadFailure)
                }
            }
        }
    }

    /**
     * A cold start by a widget or notification link roots the task on that intent, not the launcher's. A tap on the icon
     * then, with the file picker or Play's sheet over the shell, does not only bring the task forward: singleTop is not
     * on top, so Android adds a second shell. It leaves at once, and what stood over the first one is there again.
     * Without `NEW_TASK` (never a launcher) it stays: there is no shell below in a task of another app.
     */
    private fun isLauncherDuplicate(): Boolean = !isTaskRoot &&
        intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER) &&
        intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deepLinkOf(intent)?.let { pendingLink = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(LANGUAGE_STATE, drawnLanguage)
    }

    /** This bundle written out and read back, so that nothing in it is shared with the original. */
    private fun Bundle.parcelCopy(): Bundle? {
        val parcel = Parcel.obtain()
        return try {
            parcel.writeBundle(this)
            parcel.setDataPosition(0)
            parcel.readBundle(ShellActivity::class.java.classLoader)
        } finally {
            parcel.recycle()
        }
    }

    override fun onStop() {
        super.onStop()
        farmDayStopped(isChangingConfigurations)
    }

    /**
     * ASV-346: the current farm's display name for the shell's first frame. One step on [Dispatchers.IO] in
     * [lifecycleScope] makes the first farm ([FarmStore.ensureFirstFarm], run [NonCancellable] so an insert that started
     * commits even when the activity is destroyed first; the next create runs it again anyway) and reads the name;
     * the main thread waits for its result at most [firstFarmTimeoutMillis]. The wait gives up at the bound even when
     * the step cannot be interrupted (a slow first database open or migration): the step goes on in the background,
     * and the farm and its name still land. Nothing in the step resumes on the main thread, so waiting for it there
     * cannot deadlock (unlike `runBlocking { job.join() }` on a job that finishes on the main thread, ASV-333 review).
     * A failure (caught, like the prewarm) or a miss of the bound gives null: no farm line until the collection lands.
     *
     * ASV-405: the same step reads the current farm's viewed player ([CoopPlayers.currentViewed]), the seed of
     * [CoopPlayers.viewedPlayer]; a failed read leaves it null (the host until the first read).
     *
     * ASV-409: the same step then merges the current farm's content packs ([ContentPackApplier.applyCurrent]), so within
     * the bound Today's first load and every first read of the villagers have them. ASV-544: the merge runs after the
     * name and the viewed player are set aside for the first frame ([FirstFrame]), so a slow pack discovery never costs
     * the first frame its farm line or its viewed player: at the bound the wait returns what was read, the step finishes
     * the merge in the background, and the readers reload on the generation (as they do for the follower's later
     * changes, [ContentPackApplier.start]). Only the packs land late.
     */
    private fun firstFarmName(store: FarmStore, coop: CoopPlayers, packs: ContentPackApplier): FirstFrame? {
        val first = AtomicReference<FirstFrame?>()
        val step = lifecycleScope.launch(Dispatchers.IO) {
            try {
                withContext(NonCancellable) { store.ensureFirstFarm() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best effort: the shell starts anyway, and the name is still read.
            }
            val name = try {
                store.currentFarm().first()?.displayName
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            val viewed = try {
                coop.currentViewed()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            first.set(FirstFrame(name, viewed))
            // ASV-544: after the first frame's reads. Never throws but on cancellation: a failed farm read or apply
            // returns false (logged) and changes nothing; the follower tries again on the next change.
            packs.applyCurrent()
        }
        runCatching { runBlocking { withTimeoutOrNull(firstFarmTimeoutMillis) { step.join() } } }
        return first.get()
    }

    /** What [firstFarmName]'s step reads for the first frame: the farm's display name and its viewed player. */
    private data class FirstFrame(val name: String?, val viewed: CoopPlayers.Viewed?)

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
        /** The instance-state key of the language the activity drew (ASV-660). */
        private const val LANGUAGE_STATE = "l10n.language"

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

        /** Seam for tests: where the activity gets its [AppSettings] (ASV-515), read once in `onCreate`. */
        @VisibleForTesting
        var settingsProvider: (Context) -> AppSettings = AppSettings::create

        /** Seam for tests: a composable drawn inside the shell's theme, beside the shell, to read the theme in scope. */
        @VisibleForTesting
        var themeProbe: (@Composable () -> Unit)? = null

        /** Seam for tests: what start-up calls to follow the farm day (ASV-622). */
        @VisibleForTesting
        var farmDayStart: (CoroutineScope, FarmStore, CoopPlayers, StateFlow<Boolean>, Context) -> Unit =
            FarmDayFollow::start

        /** Seam for tests: what `onStop` calls, with `isChangingConfigurations` (ASV-622). */
        @VisibleForTesting
        var farmDayStopped: (Boolean) -> Unit = FarmDayFollow::stopped

        /** Seam for tests: what builds the activity's [ShellServices] (ASV-604). */
        @VisibleForTesting
        var shellServicesProvider: (ComponentActivity, FarmStore) -> ShellServices = { activity, store ->
            ShellServices(activity, store)
        }

        /**
         * How long start-up waits for [firstFarmName]'s step (ASV-346): far below Android's 5 s input-dispatch ANR; a
         * warm local Room read takes milliseconds. Past it the main thread stops waiting (the step finishes in the
         * background) and the first frame has no farm line, which is the pre-ASV-346 behaviour. A seam for tests
         * (ASV-632): a slow runner misses the bound. The app never writes it.
         */
        @VisibleForTesting
        var firstFarmTimeoutMillis = 1_000L

        /** Seam for tests: where the activity gets its [GuideData]. */
        @VisibleForTesting
        var guideDataProvider: (Context) -> GuideData = { context ->
            (context.applicationContext as StardewApp).component.guideData()
        }
    }
}
