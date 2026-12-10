package com.pickledgames.stardewvalleyguide.perfection

import com.pickledgames.stardewvalleyguide.checklists.currentWhileActive
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

/**
 * The one source of the Perfection screen group (DECISIONS A14, ASV-318): the Perfection screen reads [summary] and
 * [nextBestStep] (ASV-353). The Stardrops and Shipping lists and the pages over them read and write through
 * `PerfectionSourceListTrackers` (ASV-321, `ui/perfection/PerfectionRoutes.kt`), whose writes are this source's
 * [toggleStardrop] and [toggleShipped]: no list calls them directly. ASV-320's `PerfectionSourceHolder` keeps it;
 * [scope] is the holder's `viewModelScope`.
 *
 * It follows [FarmStore.currentFarm]: a farm switch reads the other farm. The summary is keyed on the farm id alone
 * (sprint-6a LANES rule 3), so a day change, a rename or a settings change does not rebuild it (DECISIONS A13); it
 * re-emits when any domain it reads changes. (Remixed Bundles no longer keys it: the Community Center row counts the
 * standard set on every farm, as iOS does; BACKLOG 11.0.1, ASV-448.)
 *
 * No lock: a stardrop or shipped toggle is one [FarmStore.toggleCompleted], whose read and write are one Room
 * transaction, and nothing here reads then writes (ASV-318 Decisions: "N/A — single-transaction writes").
 *
 * Co-op (ASV-413): the Stardrops, Shipping and next-step candidates show [playerId], the player viewed when the group's
 * holder built the source (the holder builds a new one when the viewed player changes); the overall counts are the
 * highest player's on a co-op farm whoever is viewed ([PerfectionCalculator], ASV-414). A write never takes [playerId]:
 * [toggleStardrop] and [toggleShipped] ask [playerAt] at write time which player is viewed now
 * (`CoopPlayers.viewedPlayerId`; iOS resolves `farmhandID()` in each `SDTrackerProgressService.update`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PerfectionSource(
    private val calculator: PerfectionCalculator,
    private val store: FarmStore,
    private val scope: CoroutineScope,
    private val nextStepFeed: NextBestStepFeed,
    private val playerId: String = ProgressScope.HOST,
    /** The viewed player of a farm, asked at write time (`CoopPlayers.viewedPlayerId`); the host with no co-op. */
    private val playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
) {
    val data: PerfectionData get() = calculator.data

    /** The current farm (null with no farm), every emission: the date and context the doable-now rule reads. */
    val farm: SharedFlow<StoredFarm?> = store.currentFarm().shareIn(scope, SharingStarted.Eagerly, replay = 1)

    private val summaryKey: Flow<StoredFarm?> = farm.distinctUntilChanged { old, new -> old?.id == new?.id }

    /** The current farm's summary with that farm's id, so [nextBestStep] never pairs one farm's summary with another's. */
    private val keyedSummary: SharedFlow<Pair<Long, PerfectionSummary>?> =
        summaryKey.flatMapLatest { farm -> farm?.let { f -> calculator.summary(f).map { f.id to it } } ?: flowOf(null) }
            .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The current farm's summary; null with no farm. */
    val summary: SharedFlow<PerfectionSummary?> =
        keyedSummary.map { it?.second }.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    private val farmId: Flow<Long?> = farm.map { it?.id }.distinctUntilChanged()

    /**
     * The current farm's next best step (ASV-353, [NextBestStep]): null with no farm or when nothing qualifies. The
     * trackers ([nextStepFeed]) it reads are keyed on the farm id; the farm's date and island come from every [farm]
     * emission, so a day change re-picks the step without reloading anything (DECISIONS A13).
     */
    val nextBestStep: SharedFlow<NextBestStepSuggestion?> =
        farmId.flatMapLatest { id ->
            if (id == null) return@flatMapLatest flowOf(null)
            combine(
                keyedSummary.filter { it?.first == id }.filterNotNull(),
                farm.filter { it?.id == id }.filterNotNull(),
                nextStepFeed.state(id),
            ) { (_, summary), current, state ->
                NextBestStep.suggest(summary, NextBestStep.candidates(calculator.data, state, current.context))
            }
        }.distinctUntilChanged().shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** Every stardrop's status on the current farm, by id; empty with no farm. */
    fun stardropStatuses(): Flow<Map<String, StardropStatus>> =
        farmId.flatMapLatest { id -> id?.let(calculator::stardropStatuses) ?: flowOf(emptyMap()) }

    /** The shipped slots of the current farm; empty with no farm. */
    fun shippedIds(): Flow<Set<String>> =
        farmId.flatMapLatest { id -> id?.let { ShippedProgress(store, it, playerId).shippedIds() } ?: flowOf(emptySet()) }

    /**
     * Flips stardrop [id]'s hand tick on the current farm for the player viewed now: a check-off. Nothing with no farm.
     *
     * The farm comes from [farm] through [currentWhileActive] (ASV-537, BACKLOG 13.4.2): its replay, or its first
     * emission waited for only while the source's [scope] is active. A source whose scope was cancelled before its
     * first emission (a player switch or a pop just after the tap) never replays, and waiting for it hung the write
     * for ever; now the write does nothing there, as with no farm.
     * The caller holds `PerfectionListModels.toggleLock`: a hung write held it, blocking every later Perfection tick.
     */
    suspend fun toggleStardrop(id: String) {
        val current = farm.currentWhileActive(scope) ?: return
        StardropProgress(store, current.id, playerAt(current.id)).toggle(id)
    }

    /**
     * Flips shipping slot [id] on the current farm for the player viewed now: a check-off. Nothing with no farm. The
     * farm is read as in [toggleStardrop] ([currentWhileActive]).
     */
    suspend fun toggleShipped(id: String) {
        val current = farm.currentWhileActive(scope) ?: return
        ShippedProgress(store, current.id, playerAt(current.id)).toggle(id)
    }

    companion object {
        /** Over [store]'s current farm as [playerId] sees it; writes go to the player [playerAt] names at write time. */
        fun forCurrentFarm(
            data: PerfectionData,
            store: FarmStore,
            guideData: GuideData,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): PerfectionSource {
            val calculator = PerfectionCalculator(store, guideData, data, playerId)
            return PerfectionSource(
                calculator, store, scope, NextBestStepFeed(store, guideData, calculator, playerId), playerId, playerAt,
            )
        }

        /** [forCurrentFarm] with the bundled tables. Throws when one fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): PerfectionSource = forCurrentFarm(PerfectionData.load(guideData), store, guideData, scope, playerId, playerAt)
    }
}
