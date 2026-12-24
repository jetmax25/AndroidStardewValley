package com.pickledgames.stardewvalleyguide.widgets

import com.pickledgames.stardewvalleyguide.l10n.L10n
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.glance.appwidget.updateAll
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.AssetGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCalculator
import com.pickledgames.stardewvalleyguide.perfection.PerfectionData
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.today.todayPreferences
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Writes the widget snapshot for the current farm and redraws the widgets (iOS `AppShellWidgets.swift` at `034ccf35`).
 * With no widget placed it reads and writes nothing. All of it runs on [dispatcher]; a failure is logged, never thrown,
 * and leaves the last snapshot. Writes no farm or progress data.
 */
class WidgetRefresher(
    private val store: FarmStore,
    /** Its own instance, never given content packs: the widgets stay vanilla, as on iOS. */
    private val guideData: GuideData,
    /** For the viewed player, read at each refresh; null reads the host's rows. */
    coop: CoopPlayers?,
    private val sliderPreferences: () -> SharedPreferences,
    private val isPro: () -> Boolean,
    private val snapshots: WidgetSnapshotStore,
    private val isPlaced: () -> Boolean,
    private val redraw: suspend () -> Unit,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val player = ChecklistPlayer(coop)

    suspend fun refresh() = withContext(dispatcher) {
        // One refresh at a time, process-wide: an older read never lands after a newer one.
        lock.withLock {
            try {
                if (isPlaced()) {
                    val farm = store.currentFarm().first()
                    if (farm != null) {
                        snapshots.write(WidgetSnapshotWriter.make(input(farm)))
                        redraw()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "The widget snapshot could not be refreshed", e)
            }
        }
    }

    /** The writer's input for [farm]'s day, its places the ones Today shows at the slider time. */
    private suspend fun input(farm: StoredFarm): WidgetSnapshotWriter.Input {
        val playerId = player.forWrite(farm.id)
        val date = FarmDate.of(farm.context)
        val time = TodayViewModel.storedSliderTime(sliderPreferences())
        // Today's source answers a failed read with an empty section: read the villagers here first, so unreadable
        // tables throw and the last snapshot stays.
        guideData.villagers()
        guideData.itemGraph()
        guideData.schedules()
        val source = FarmTodayDataSource(store, guideData, farm, playerId = playerId)
        val gathered = source.gather(date)
        val day = FarmTodayDataSource.build(gathered, date)
        // English is stored, never [TodayVillagerLocation.locationText]'s translation.
        val places = day.snapshot(time).locations?.villagers.orEmpty()
            .associate { it.villagerId to (it.location ?: WidgetText.STORED_NOT_OUT_YET) }
        val placeIds = gathered.scheduled.associate { scheduled ->
            scheduled.id to scheduled.variant?.let { ScheduleResolver.entry(it, time) }?.locationId
        }
        val friendship = FriendshipProgress.readOnly(store, farm.id, playerId)
        val villagers = day.inputs.villagers.map { villager ->
            val gift = (villager.lovedGifts.firstOrNull { date.season in it.seasons } ?: villager.lovedGifts.firstOrNull())
                ?.item
            WidgetSnapshotWriter.Villager(
                id = villager.id,
                name = villager.name,
                birthday = villager.birthday,
                lovedGift = gift?.name,
                lovedGiftId = gift?.id,
                hearts = friendship.storedHearts(villager.id).first(),
                location = places[villager.id],
                locationId = placeIds[villager.id],
            )
        }
        val percent = perfectionPercent(farm, playerId)
        return WidgetSnapshotWriter.Input(
            absoluteDay = date.absoluteDay,
            dateLabel = WidgetText.storedDateLabel(date.season, date.day, date.year),
            gingerIslandUnlocked = day.inputs.gingerIslandUnlocked,
            sliderTime = time,
            sliderTimeLabel = TodayStrings.timeText(time),
            villagers = villagers,
            perfectionPercent = percent,
            // Read last, so a purchase made during the reads is carried.
            isPro = isPro(),
        )
    }

    /** The Perfection screen's header figure; null when nothing is tracked, or the read failed. */
    private suspend fun perfectionPercent(farm: StoredFarm, playerId: String): Int? = try {
        PerfectionCalculator(store, guideData, PerfectionData.load(guideData), playerId)
            .summary(farm).first().overallTrackedWholePercent
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Perfection could not be read for the widgets", e)
        null
    }

    companion object {
        private const val TAG = "WidgetRefresher"

        /** Process-wide: `RoomTestDb.processLocks` checks it at teardown. */
        @VisibleForTesting
        internal val lock = Mutex()

        /** The three widgets' receivers: a placed widget is one of theirs. */
        private val RECEIVERS = listOf(
            BirthdaysWidgetReceiver::class.java, LocatorWidgetReceiver::class.java, PerfectionWidgetReceiver::class.java,
        )

        /** Seam for tests: whether any of the three widgets is on a home screen. */
        @VisibleForTesting
        var placed: (Context) -> Boolean = ::anyPlaced

        /** Seam for tests: asks the placed widgets to redraw. */
        @VisibleForTesting
        var redrawWidgets: suspend (Context) -> Unit = ::redrawAll

        /** Seam for tests: what a widget's update broadcast runs. */
        @VisibleForTesting
        var onWidgetAdded: suspend (Context) -> Unit = {
            // A broadcast may arrive in a process with no activity: the app's own store.
            create(it, (it.applicationContext as StardewApp).component.farmStore()).refresh()
        }

        /**
         * A language change (ASV-668): the snapshot is refreshed and then every widget redrawn, also one the refresh
         * wrote nothing for (no farm, or a failed read). With no widget placed it does nothing.
         */
        suspend fun onLanguageChanged(context: Context) {
            if (!placed(context)) return
            onWidgetAdded(context)
            SnapshotWidget.language.value = L10n.language
            redrawWidgets(context)
        }

        /** [onLanguageChanged] off the caller's thread; a failure is logged. */
        fun languageChanged(context: Context): Job {
            val application = context.applicationContext
            return languageScope.launch {
                try {
                    onLanguageChanged(application)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "The widgets could not be redrawn in the new language", e)
                }
            }
        }

        private val languageScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        /**
         * The framework's ids, not Glance's `getGlanceIds`: Glance records a new widget in the background, so it could
         * still answer "none" for the widget that was just added.
         */
        internal fun anyPlaced(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context) ?: return false
            return RECEIVERS.any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
        }

        private suspend fun redrawAll(context: Context) {
            for (widget in listOf(BirthdaysWidget(), LocatorWidget(), PerfectionWidget())) {
                try {
                    widget.updateAll(context)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "A widget could not be redrawn", e)
                }
            }
        }

        /**
         * The app's refresher over [store]. It builds its own co-op service: a caller's may hold an Activity's scope,
         * and this object lives as long as the process (DECISIONS A22).
         */
        fun create(context: Context, store: FarmStore): WidgetRefresher {
            val application = context.applicationContext
            val entitlement = ProEntitlement.get(application)
            val preferences = application.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
            return WidgetRefresher(
                store = store,
                guideData = GuideData(AssetGuideDataSource(application.assets)),
                // Only the viewed player is read here, which never uses the service's scope.
                coop = CoopPlayers(store, ActivePlayerPreference(preferences), CoroutineScope(SupervisorJob())),
                sliderPreferences = { todayPreferences(application) },
                isPro = { entitlement.isPro.value },
                snapshots = WidgetSnapshotStore.create(application),
                isPlaced = { placed(application) },
                redraw = { redrawWidgets(application) },
            )
        }
    }
}
