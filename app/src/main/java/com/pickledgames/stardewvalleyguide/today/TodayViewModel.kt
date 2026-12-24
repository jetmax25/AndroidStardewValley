package com.pickledgames.stardewvalleyguide.today

import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A forage row (iOS `TodayViewModel.ForageRow`). [isDone] is the item's Community Center record; null draws no box. */
data class TodayForageRow(val id: String, val name: String, val isDone: Boolean? = null)

/** One forage item's box: whether it is done, and how to flip it (iOS `TodayCheckOff`). */
class TodayCheckOff(val isDone: Boolean, val toggle: suspend () -> Unit)

/**
 * What the host gives the Today screen (iOS `TodayFeatureDependencies`, `TodayFeature.swift:9-80` at `034ccf35`).
 * ASV-136 binds the real ones: [farm] is `FarmStore.currentFarm()`, [advanceDay] `FarmStore.advanceDay`, [loadDay]
 * the farm data source (ASV-125) through [TodayAggregator.inputs], [forageCheckOff] ASV-123's `forageRecord` and
 * `toggle`. Every `open` callback pushes on the Today tab's own stack.
 */
class TodayDependencies(
        /** The current farm; every emission (a new day, a date edit, a switch, a rename) reloads Today. */
        val farm: Flow<StoredFarm?>,
        val guideData: GuideData,
        /** "Next day" on the farm with this id. The repaint comes through [farm], never from here. */
        val advanceDay: suspend (farmId: Long) -> Unit,
        /**
         * The farm day the aggregator's sections are read from, its per-player rows as the given `playerId` sees them
         * (the viewed player, [viewedPlayer]); the host picks its own dispatcher.
         */
        val loadDay: suspend (date: FarmDate, playerId: String) -> TodayDay,
        /** Where the slider's last time is kept ([TodayViewModel.SLIDER_TIME_KEY]), device-wide. */
        val sliderPreferences: SharedPreferences,
        /** A forage row's box on [StoredFarm]: the item's Community Center record. Null draws no box. */
        val forageCheckOff: suspend (StoredFarm, String) -> TodayCheckOff? = { _, _ -> null },
        /**
         * Every forage row's box on [StoredFarm] at once (item id -> box), so a reload reads the records once. The
         * default asks [forageCheckOff] per item; a host with one batched read passes it here (ASV-136).
         */
        val forageCheckOffs: suspend (StoredFarm, List<String>) -> Map<String, TodayCheckOff?> =
                { farm, ids -> ids.associateWith { forageCheckOff(farm, it) } },
        /** A to-do's box: the Notes & To-dos screen's write. */
        val toggleTodo: suspend (String) -> Unit,
        /**
         * Whether to-do [id] is stored as done now. Today draws only open to-dos, so a tap on one done elsewhere since
         * (ASV-671) writes nothing.
         */
        val isTodoDone: suspend (String) -> Boolean = { false },
        /** A "Goal: today" item's box (goal kind raw value, requirement id): the write to the item's own tracker. */
        val toggleGoalItem: suspend (goalKind: String, id: String) -> Unit,
        val openVillager: (String) -> Unit,
        val openCrops: () -> Unit,
        val openFishing: () -> Unit,
        val openItem: (String) -> Unit,
        /** A to-do row's body with no linked item: the to-do's editor. Never a check-off. */
        val openTodo: (String) -> Unit = {},
        /** A festival row: the festival's detail (`TodayFestival.id`). */
        val openFestival: (String) -> Unit,
        /** A "where is everyone" row: the villager's schedule (villager id, name). */
        val openSchedule: (villagerId: String, name: String) -> Unit,
        /**
         * The current farm's viewed player as a progress `playerId` (ASV-411; ASV-496: the viewed-player helper's
         * `ChecklistPlayer.viewed`, the farm's own `CoopPlayers.viewedPlayer(farmId)`, never the shell's flow, which
         * stops with its activity while this view model lives on): Today re-reads the day on each distinct one, as
         * iOS's `reloadForPlayerSwitch` rebuilds Today's root. The host by default. No write goes through it: a goal
         * item's box asks for the viewed player itself, at write time (A20).
         */
        val viewedPlayer: Flow<String> = flowOf(ProgressScope.HOST),
        /** Whether the user has Pro (ASV-600): a change re-reads the day, so a purchase shows "Goal: today" at once. */
        val isPro: Flow<Boolean> = flowOf(false),
        /**
         * One element after each stored write that is not a [farm] change (ASV-671: a detail page beside Today writes
         * while Today stays resumed): each reads the day again, keeping what is shown until the new read lands.
         */
        val changes: Flow<Unit> = emptyFlow(),
)

/** Everything the Today screen shows, as text and counts. */
data class TodayUiState(
        /** The farm's display name ([farmDisplayName]). */
        val farmName: String = "",
        /** "Summer 12, Year 2 · Friday". */
        val dateText: String = "",
        /** The day's birthday villagers' names, A–Z. */
        val birthdays: List<String> = emptyList(),
        /** The aggregator's birthdays, with loved gifts. [birthdays] is their names. */
        val birthdayRows: List<TodayBirthday> = emptyList(),
        val cropCount: Int = 0,
        val fishCount: Int = 0,
        /** Items with a `forage` source in the season, A–Z. */
        val forage: List<TodayForageRow> = emptyList(),
        /** Starts collapsed and stays as the user left it across days. */
        val isForageExpanded: Boolean = false,
        /** The day's sections at [sliderTime]; null until the first load of a day lands. */
        val snapshot: TodaySnapshot? = null,
        /** A day load is running: the screen shows [TodayStrings.LOADING]. */
        val isLoading: Boolean = false,
        /** "Where is everyone"'s game time, 600…2600 in 10-minute steps. */
        val sliderTime: Int = TodayViewModel.DEFAULT_SLIDER_TIME,
        /** Next day is running: the screen disables the button; a second tap is ignored. */
        val isAdvancing: Boolean = false,
        /** The tables behind the counts and the forage list could not be read: they show empty. */
        val inSeasonFailed: Boolean = false,
        /**
         * [cropCount], [fishCount] and [forage] are a finished read of the tables: false until the first one lands and
         * after a failed one, so the screen never shows a count it has not read (ASV-135).
         */
        val inSeasonLoaded: Boolean = false,
        /** The day could not be loaded: no load runs, and [snapshot] is the last one of this day, if any. */
        val dayFailed: Boolean = false,
)

/**
 * The Today screen's state: a port of iOS `TodayViewModel` (`TodayViewModel.swift:8-220` at `034ccf35`). Reloads on
 * every [TodayDependencies.farm] emission (a new day, a date edit, a farm switch, a rename), on every distinct
 * [TodayDependencies.viewedPlayer] (a co-op player switch, ASV-411), on every change of
 * [GuideData.packGeneration] (the farm's content packs, ASV-409) and on [reload], which the screen calls when it resumes.
 * ASV-544: a pack change loads the day once, as on iOS (where the pack applier is the day hook's first subscriber):
 * each load keeps its key (farm id, date, viewed player, pack generation), a generation change whose key the last load
 * already read is dropped, and a farm emission that changes only `enabledPacks` from the last loaded farm loads
 * nothing (the generation's load follows when the active set really changed).
 *
 * - [nextDay] only calls the host; the repaint comes through the farm flow, the path every other change takes. A
 *   second Next day while one runs is ignored ([TodayUiState.isAdvancing]), so two overlapping advances never read the
 *   same day and lose one.
 * - Forage lists the items with a `forage` source in the season ("Foraging bundle items only").
 * - The day's sections come from the host's [TodayDependencies.loadDay]. While it runs [TodayUiState.isLoading] is
 *   true; a load the farm has moved past (another day, another farm) is dropped; a reload of the same day on the same
 *   farm keeps the cards it has until the new ones land.
 * - The slider's time is a device-wide preference under [SLIDER_TIME_KEY], snapped to a game time; [DEFAULT_SLIDER_TIME]
 *   when nothing is stored. A move re-reads the loaded day, never the stores.
 * - A failing read never crashes the screen: it shows empty, with [TodayUiState.inSeasonFailed] or
 *   [TodayUiState.dayFailed] set. Cancellation is rethrown.
 */
class TodayViewModel(private val dependencies: TodayDependencies) : ViewModel() {

    private val mutableState = MutableStateFlow(TodayUiState(sliderTime = storedSliderTime(dependencies.sliderPreferences)))
    val state: StateFlow<TodayUiState> = mutableState.asStateFlow()

    private var farm: StoredFarm? = null
    /** The viewed player the day is read as ([TodayDependencies.viewedPlayer]). */
    private var player: String = ProgressScope.HOST
    /** Pro as of the last emission of [TodayDependencies.isPro]. */
    private var isPro = false
    private var farmSeen = false
    /** The season's tables, and the [GuideData.packGeneration] they were read under. */
    private var guide: Pair<Int, SeasonGuide>? = null

    /** What the last load read (ASV-544): its key, and the farm it read. */
    private var lastKey: LoadKey? = null
    private var loadedFarm: StoredFarm? = null

    private var inSeasonJob: Job? = null
    private var inSeasonGeneration = 0

    private var day: TodayDay? = null
    private var dayFarmId: Long? = null
    private var dayPlayer: String? = null
    private var dayJob: Job? = null
    private var dayGeneration = 0

    private var advancing = false
    /** One box tap at a time: each reads what is stored, then writes only if that is not what was asked. */
    private val boxTaps = Mutex()
    private val actionJobs = LinkedHashSet<Job>()

    init {
        // ASV-409: a change of the farm's content packs (iOS `dropContentSnapshots`) re-reads the day and the season's
        // lists, so a pack villager's birthday and loved gifts follow it; the calendar engine and the FarmCalc catalog
        // are built per load. A day advance moves no generation, so it costs no second load. ASV-544: dropped when the
        // last load already read this generation (its key is unchanged).
        viewModelScope.launch {
            dependencies.guideData.packGeneration.collect { reloadIfChanged() }
        }
        viewModelScope.launch {
            // ASV-411: keyed on the viewed player too (distinct), so a player switch re-reads the day as that player.
            combine(
                    dependencies.farm,
                    dependencies.viewedPlayer.distinctUntilChanged(),
                    dependencies.isPro.distinctUntilChanged(),
            ) { farm, player, pro -> Triple(farm, player, pro) }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        mutableState.update { it.copy(isLoading = false, inSeasonFailed = true, inSeasonLoaded = false, dayFailed = true) }
                    }
                    .collect { (stored, viewed, pro) ->
                        // ASV-544: a farm whose only change from the last loaded one is its content packs reloads
                        // nothing: the generation's reload follows when the active set really changed; when it did
                        // not (or the apply failed), nothing the day reads changed. iOS reloads once per pack change.
                        val onlyPacks = farmSeen && viewed == player && pro == isPro && onlyPacksChanged(loadedFarm, stored)
                        farm = stored
                        player = viewed
                        isPro = pro
                        farmSeen = true
                        if (!onlyPacks) reload()
                    }
        }
    }

    /** Reads everything again for the current farm. The screen calls it on resume; nothing happens before the farm's first emission. */
    fun reload() {
        if (!farmSeen) return
        val farm = farm
        val date = FarmDate.of(farm?.context ?: FarmContext.NEW_FARM_DEFAULT)
        val generation = dependencies.guideData.packGeneration.value
        lastKey = LoadKey(farm?.id, date, player, generation)
        loadedFarm = farm
        mutableState.update { it.copy(farmName = farmDisplayName(farm?.name.orEmpty()), dateText = TodayStrings.dateText(date)) }
        loadInSeason(farm, date.season, generation)
        loadDay(farm?.id, player, date)
    }

    /** ASV-544: [reload], unless the last load's key (farm, date, viewed player, pack generation) is still the current one. */
    private fun reloadIfChanged() {
        if (!farmSeen) return
        val date = FarmDate.of(farm?.context ?: FarmContext.NEW_FARM_DEFAULT)
        if (lastKey == LoadKey(farm?.id, date, player, dependencies.guideData.packGeneration.value)) return
        reload()
    }

    /**
     * Reads the day again on every [TodayDependencies.changes] element, until cancelled: the screen follows only while it
     * is shown, and its resume reload covers what was written while it was not. A failing watch costs the live update
     * only.
     */
    suspend fun followChanges() {
        dependencies.changes
                .catch { e -> if (e is CancellationException) throw e }
                .collect { reload() }
    }

    /** Waits until every load and action in flight has finished (tests, and the screen's first paint). */
    suspend fun waitForLoad() {
        while (true) {
            val jobs = listOfNotNull(inSeasonJob, dayJob) + actionJobs.toList()
            if (jobs.all { it.isCompleted }) return
            jobs.forEach { it.join() }
        }
    }

    // Actions

    /** Next day on the current farm. Ignored while one is running or with no farm. */
    fun nextDay() {
        if (advancing) return
        val farm = farm ?: return
        advancing = true
        mutableState.update { it.copy(isAdvancing = true) }
        launchAction {
            try {
                dependencies.advanceDay(farm.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The date stays: the farm flow carries no change.
            } finally {
                advancing = false
                mutableState.update { it.copy(isAdvancing = false) }
            }
        }
    }

    fun setForageExpanded(expanded: Boolean) {
        mutableState.update { it.copy(isForageExpanded = expanded) }
    }

    fun toggleForageExpanded() = setForageExpanded(!mutableState.value.isForageExpanded)

    /**
     * A forage row's box: sets the opposite of what the row shows (ASV-671: never a blind flip, so a box that has not
     * caught up with a write made elsewhere cannot undo it), then the rows are read again.
     */
    fun toggleForage(id: String) {
        val farm = farm ?: return
        val shown = mutableState.value.forage.firstOrNull { it.id == id }?.isDone
        writeThenReload {
            boxTaps.withLock {
                val box = dependencies.forageCheckOff(farm, id) ?: return@withLock
                if (shown == null || box.isDone == shown) box.toggle()
            }
        }
    }

    /** A to-do's box (drawn unchecked, so it asks for a tick): the host's write, then the day is read again. */
    fun toggleTodo(id: String) = writeThenReload {
        boxTaps.withLock { if (!dependencies.isTodoDone(id)) dependencies.toggleTodo(id) }
    }

    /** A goal item's box: the host's write to the item's tracker, then the day is read again, so it leaves. */
    fun toggleGoalItem(item: TodayGoalItem) = writeThenReload { dependencies.toggleGoalItem(item.goalKind, item.id) }

    /** Moves "where is everyone" to [time] (snapped) and keeps it for the next launch. Reads the loaded day only. */
    fun setSliderTime(time: Int) {
        val snapped = TodayAggregator.gameTime(time)
        dependencies.sliderPreferences.edit().putInt(SLIDER_TIME_KEY, snapped).apply()
        if (snapped == mutableState.value.sliderTime) return
        mutableState.update { it.copy(sliderTime = snapped) }
        applySnapshot()
    }

    fun openVillager(name: String) = dependencies.openVillager(name)
    fun openCrops() = dependencies.openCrops()
    fun openFishing() = dependencies.openFishing()
    fun openItem(id: String) = dependencies.openItem(id)
    fun openFestival(id: String) = dependencies.openFestival(id)
    fun openSchedule(location: TodayVillagerLocation) = dependencies.openSchedule(location.villagerId, location.name)

    /** A to-do row's body: its linked item's screen, else the to-do's editor. Never the box's write. */
    fun openTodoRow(todo: TodayTodo) {
        val item = todo.linkedItem
        if (item != null) openItem(item.id) else dependencies.openTodo(todo.id)
    }

    // Loads

    private fun loadInSeason(farm: StoredFarm?, season: Season, packGeneration: Int) {
        inSeasonJob?.cancel()
        val generation = ++inSeasonGeneration
        inSeasonJob = viewModelScope.launch {
            val result = try {
                val guide = seasonGuide(packGeneration)
                val items = guide.forage.getValue(season)
                val boxes = farm?.let { dependencies.forageCheckOffs(it, items.map { (id, _) -> id }) }.orEmpty()
                val forage = items.map { (id, name) -> TodayForageRow(id, name, boxes[id]?.isDone) }
                InSeason(guide.crops.getValue(season), guide.fish.getValue(season), forage, failed = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                InSeason(0, 0, emptyList(), failed = true)
            }
            if (generation != inSeasonGeneration) return@launch
            mutableState.update {
                it.copy(
                        cropCount = result.crops, fishCount = result.fish, forage = result.forage,
                        inSeasonFailed = result.failed, inSeasonLoaded = !result.failed,
                )
            }
        }
    }

    /**
     * Starts building [date]'s sections as [playerId] sees them (the host's `loadDay`). A newer load supersedes it. Another
     * day, farm or player drops the cards shown, so no card of the previous player stays while the new ones load.
     */
    private fun loadDay(farmId: Long?, playerId: String, date: FarmDate) {
        dayJob?.cancel()
        val generation = ++dayGeneration
        val sameDay = day?.date == date && dayFarmId == farmId && dayPlayer == playerId
        if (!sameDay) {
            day = null
            dayFarmId = null
            dayPlayer = null
        }
        mutableState.update {
            val loading = it.copy(isLoading = true, dayFailed = false)
            if (sameDay) loading else loading.copy(snapshot = null, birthdayRows = emptyList(), birthdays = emptyList())
        }
        dayJob = viewModelScope.launch {
            val loaded = try {
                dependencies.loadDay(date, playerId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (generation != dayGeneration) return@launch
            if (loaded == null) {
                mutableState.update { it.copy(isLoading = false, dayFailed = true) }
                return@launch
            }
            day = loaded
            dayFarmId = farmId
            dayPlayer = playerId
            mutableState.update { it.copy(isLoading = false) }
            applySnapshot()
        }
    }

    private fun applySnapshot() {
        val day = day ?: return
        val snapshot = day.snapshot(mutableState.value.sliderTime)
        mutableState.update {
            it.copy(snapshot = snapshot, birthdayRows = snapshot.birthdays, birthdays = snapshot.birthdays.map { b -> b.name }.sorted())
        }
    }

    private fun writeThenReload(write: suspend () -> Unit) = launchAction {
        try {
            write()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The re-read below shows what was stored.
        }
        reload()
    }

    private fun launchAction(block: suspend () -> Unit) {
        val job = viewModelScope.launch { block() }
        if (!job.isCompleted) {
            actionJobs += job
            job.invokeOnCompletion { viewModelScope.launch { actionJobs -= job } }
        }
    }

    /** The season's tables read under [packGeneration]: kept until the generation moves. */
    private suspend fun seasonGuide(packGeneration: Int): SeasonGuide =
            guide?.takeIf { it.first == packGeneration }?.second
                    ?: SeasonGuide.load(dependencies.guideData).also { guide = packGeneration to it }

    /** What one load read (ASV-544): a reload request with the same key is dropped. */
    private data class LoadKey(val farmId: Long?, val date: FarmDate, val player: String, val packGeneration: Int)

    private data class InSeason(val crops: Int, val fish: Int, val forage: List<TodayForageRow>, val failed: Boolean)

    /** The tables' per-season counts and forage items, read once. */
    private class SeasonGuide(
            val crops: Map<Season, Int>,
            val fish: Map<Season, Int>,
            /** (item id, name), A–Z. */
            val forage: Map<Season, List<Pair<String, String>>>,
    ) {
        companion object {
            suspend fun load(guideData: GuideData): SeasonGuide {
                val crops = guideData.crops().rows
                val fish = guideData.fish().rows
                val items = guideData.itemGraph().allItems
                return SeasonGuide(
                        crops = Season.entries.associateWith { s -> crops.count { s.raw in it.seasons } },
                        fish = Season.entries.associateWith { s -> fish.count { s.raw in it.seasons } },
                        forage = Season.entries.associateWith { s ->
                            items.filter { item -> item.sources.any { it.kind == FORAGE_KIND && ItemGraph.isAvailable(it, s) } }
                                    .sortedBy { it.name }
                                    .map { it.id to it.name }
                        },
                )
            }
        }
    }

    companion object {
        /** The slider's stored time. New in ASV-126 (iOS R38); persisted: never change it. */
        const val SLIDER_TIME_KEY = "today.sliderTime"
        const val DEFAULT_SLIDER_TIME = 900
        private const val FORAGE_KIND = "forage"

        /** Whether [next] differs from [loaded] (the last loaded farm) in its content packs and nothing else. */
        private fun onlyPacksChanged(loaded: StoredFarm?, next: StoredFarm?): Boolean {
            if (loaded == null || next == null) return false
            if (loaded.context.enabledPacks == next.context.enabledPacks) return false
            return loaded == next.copy(context = next.context.copy(enabledPacks = loaded.context.enabledPacks))
        }

        /** Game time as the game shows it ([TodayStrings.timeText]). */
        fun timeText(time: Int): String = TodayStrings.timeText(time)

        /** The stored slider time, snapped; [DEFAULT_SLIDER_TIME] when nothing (or not an int) is stored. */
        internal fun storedSliderTime(preferences: SharedPreferences): Int {
            val stored = try {
                if (preferences.contains(SLIDER_TIME_KEY)) preferences.getInt(SLIDER_TIME_KEY, DEFAULT_SLIDER_TIME) else null
            } catch (e: ClassCastException) {
                null
            }
            return TodayAggregator.gameTime(stored ?: DEFAULT_SLIDER_TIME)
        }
    }
}
