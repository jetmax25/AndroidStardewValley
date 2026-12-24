package com.pickledgames.stardewvalleyguide.achievements

import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.checklists.currentWhileActive
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import com.pickledgames.stardewvalleyguide.ui.design.TrackerSection
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
import com.pickledgames.stardewvalleyguide.ui.design.trackerResolve
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/*
 * The Achievements list and page models (ASV-310): iOS `AchievementsRows.swift:32-77` (status, rows, "Computed") and
 * `AchievementsViewModels.swift:12-152` (list and page) at `034ccf35`, over one [AchievementsSource] per screen group
 * (DECISIONS A14). The screens are ASV-311's.
 */

/** One read of the current farm: the hand flags and the app's counts. What iOS's `reload()` re-reads. */
data class AchievementsSnapshot(
    /** Hand-ticked achievement ids. */
    val manualIds: Set<String> = emptySet(),
    /** The counts the app makes, by kind; a kind it does not count is absent. */
    val counts: Map<AchievementMetricKind, Int> = emptyMap(),
)

/** Where one achievement stands on the current farm (iOS `AchievementStatus`). */
data class AchievementStatus(
    /** The farm's count, when the goal has a threshold the app counts. */
    val count: Int?,
    /** The goal's threshold, only with a [count]. */
    val threshold: Int?,
    /** The box's flag ([AchievementsDomains.ACHIEVEMENT]). */
    val isManual: Boolean,
) {
    /** The count reached the threshold. */
    val isComputed: Boolean get() = count != null && threshold != null && count >= threshold

    /** Completed = computed OR ticked by hand (iOS gate G2). */
    val isCompleted: Boolean get() = isComputed || isManual

    /** "24 / 30", the count not capped ("30 / 24" past it, as the game's counters do); null with no count. */
    val progressText: String? get() = if (count != null && threshold != null) "$count / $threshold" else null

    companion object {
        /** iOS `AchievementsCatalog.status(of:)`. */
        fun of(achievement: AchievementRow, snapshot: AchievementsSnapshot): AchievementStatus {
            val count = achievement.metric?.let { snapshot.counts[it.kind] }
            return AchievementStatus(
                count = count,
                threshold = if (count == null) null else achievement.metric?.threshold,
                isManual = achievement.id in snapshot.manualIds,
            )
        }
    }
}

/** One checklist row (iOS `AchievementRow`): the name, the requirement under it, "24 / 30", "Computed". */
data class AchievementTrackerRow(
    /** [AchievementRow.id]. */
    override val id: String,
    override val title: String,
    /** The requirement. */
    override val subtitle: String?,
    /** Computed or ticked by hand. */
    override val isCompleted: Boolean,
    override val inGameOrder: Int,
    /** "24 / 30" when the app counts the goal; null otherwise. */
    override val trailingText: String?,
    /** [AchievementsListModel.COMPUTED_BADGE] once the count reached the threshold. */
    override val badge: String?,
) : TrackerRow {
    /** Always: a computed row's box toggles the hand flag, so a list that differs from the game never deadlocks. */
    override val isToggleable: Boolean get() = true
}

/**
 * The one source of the Achievements screen group (DECISIONS A14): the list and the pages pushed over it read
 * [snapshots] and write through [write], over one [AchievementsProgress] per current farm id. Each hand flag is one row,
 * so the source adds no lock.
 *
 * [counts] is asked once per farm for each metric kind the table holds, never for a row with no metric (iOS asks the
 * provider only for `metric.kind`).
 *
 * Co-op (ASV-413): the reads (flags and counts) show [playerId], the player viewed when the group's holder built the
 * source (the holder builds a new one, with that player's [counts], when the viewed player changes). A write never
 * takes that player: [write] asks [playerAt] at write time which player is viewed now (`CoopPlayers.viewedPlayerId`;
 * iOS resolves `farmhandID()` in each `SDTrackerProgressService.update`) and writes that player's row.
 *
 * Lifecycle: [scope] belongs to the screen group (its holder's `viewModelScope`), not to one screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AchievementsSource(
    /** In-game order. */
    val achievements: List<AchievementRow>,
    /** The current farm's id (null with no farm). */
    farmId: Flow<Long?>,
    /** Farm [Long]'s progress as player [String] sees it: once per farm id for the reads, and once per write. */
    private val progressFor: (farmId: Long, playerId: String) -> AchievementsProgress,
    /** [playerId]'s counts. */
    private val counts: AchievementCounts,
    private val scope: CoroutineScope,
    /** An item's display name from the item graph; null when the graph lacks it. */
    private val itemNames: (String) -> String? = { null },
    /** Whose rows the reads show: the viewed player when the source was built. */
    private val playerId: String = ProgressScope.HOST,
    /** The viewed player of a farm, asked at write time (`CoopPlayers.viewedPlayerId`); the host with no co-op. */
    private val playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
) {
    /** The current farm's progress (null with no farm) as [playerId] sees it: one instance per farm id. */
    val progress: SharedFlow<AchievementsProgress?> =
        farmId.distinctUntilChanged()
            .map { id -> id?.let { progressFor(it, playerId) } }
            .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The kinds the table's goals count, each asked once per farm. */
    private val kinds: List<AchievementMetricKind> = achievements.mapNotNull { it.metric?.kind }.distinct()

    fun achievement(id: String): AchievementRow? = achievements.firstOrNull { it.id == id }

    /** The item graph's name, or null when the graph lacks the id (iOS `itemName(_:)`). */
    fun itemName(itemId: String): String? = itemNames(itemId)

    private val readers = MutableStateFlow(0)

    /**
     * For tests only: how many collectors read [snapshots] now (ASV-537, BACKLOG 13.4.1). A root builds one model per source
     * on a keyed scope, so after a co-op player switch the old source has none and the new one has the root's one
     * (`CoopRootModelsTest`). Nothing in the app reads it.
     */
    @VisibleForTesting
    internal val collectors: StateFlow<Int> = readers.asStateFlow()

    /** The farm's flags and counts as they change; with no farm, nothing ticked and nothing counted. */
    fun snapshots(): Flow<AchievementsSnapshot> =
        progress.flatMapLatest { it?.let(::snapshots) ?: flowOf(AchievementsSnapshot()) }.distinctUntilChanged()
            .onStart { readers.update { it + 1 } }.onCompletion { readers.update { it - 1 } }

    /**
     * One write on the current farm, through the progress of the player viewed **now** ([playerAt], asked at write
     * time, never [playerId]); nothing with no farm.
     *
     * The farm comes from [progress] through [currentWhileActive] (ASV-537, BACKLOG 13.4.2): its replay, or its first
     * emission waited for only while the source's [scope] is active. A source whose scope was cancelled before its
     * first emission (a player switch or a pop just after the tap) never replays, and waiting for it hung the write
     * for ever; now the write does nothing there, as with no farm.
     */
    suspend fun write(action: suspend (AchievementsProgress) -> Unit) {
        val id = progress.currentWhileActive(scope)?.farmId ?: return
        action(progressFor(id, playerAt(id)))
    }

    private fun snapshots(progress: AchievementsProgress): Flow<AchievementsSnapshot> {
        val counted: Flow<Map<AchievementMetricKind, Int>> = if (kinds.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(kinds.map { kind -> counts.count(progress.farmId, kind).map { kind to it } }) { pairs ->
                pairs.mapNotNull { (kind, count) -> count?.let { kind to it } }.toMap()
            }
        }
        return combine(progress.manualIds(), counted, ::AchievementsSnapshot)
    }

    companion object {
        /**
         * Over [store]'s current farm as [playerId] sees it: a farm switch reads the other farm's flags and counts.
         * Writes go to the player [playerAt] names at write time.
         */
        fun forCurrentFarm(
            achievements: List<AchievementRow>,
            store: FarmStore,
            counts: AchievementCounts,
            scope: CoroutineScope,
            itemNames: (String) -> String? = { null },
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): AchievementsSource = AchievementsSource(
            achievements = achievements,
            farmId = store.currentFarm().map { it?.id },
            progressFor = { id, player -> AchievementsProgress(store, id, player) },
            counts = counts,
            scope = scope,
            itemNames = itemNames,
            playerId = playerId,
            playerAt = playerAt,
        )

        /** [forCurrentFarm] with the bundled table, the item graph and [AchievementCounter]. Throws when one fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): AchievementsSource {
            val items = guideData.itemGraph()
            return forCurrentFarm(
                achievements = AchievementsTables(guideData).achievements(),
                store = store,
                counts = AchievementCounter(store, guideData, playerId),
                scope = scope,
                itemNames = { id -> items.item(id)?.name },
                playerId = playerId,
                playerAt = playerAt,
            )
        }
    }
}

/** One snapshot of the Achievements list: iOS `AchievementsListViewModel` after `reload()`, plus `visibleRows`. */
data class AchievementsListState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    /** Every achievement, in-game order. */
    val rows: List<AchievementTrackerRow> = emptyList(),
    /** [rows] as the search and the saved choices leave them. */
    val visibleRows: List<AchievementTrackerRow> = emptyList(),
    val sections: List<TrackerSection<AchievementTrackerRow>> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Achievements, 3 of 39": computed and hand completions. */
    val progress: StardewPlankForm.Progress? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    fun row(id: String): AchievementTrackerRow? = rows.firstOrNull { it.id == id }
}

/**
 * The Achievements checklist (iOS `AchievementsListViewModel`, `AchievementsViewModels.swift:23-77`): one row per
 * achievement in the in-game order. Saved under [LIST_ID]: sort and show-completed only (no row has a farm context, so
 * no "Relevant now"). The only write is the box ([toggle]), the hand flag: a check-off. A row's own tap opens its page
 * through [openAchievement].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AchievementsListModel(
    private val source: AchievementsSource,
    displayOptions: ListDisplayOptionsStore,
    /** The scope the state is collected in: the list screen's own (ASV-311), not the source's. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]); never saved. */
    val search = MutableStateFlow("")

    /** Bumped after each write: the list then makes a fresh read, as iOS `reload()`. */
    private val reads = MutableStateFlow(0)

    /** Sort and Completed (saved under [LIST_ID]). */
    val menu: ListDisplayOptionsMenu = trackerMenu(listId = LIST_ID, store = displayOptions, rows = { state.value.rows })

    /** Where the host pushes the achievement's page (`achievement/{id}`). */
    var openAchievement: ((String) -> Unit)? = null

    val state: StateFlow<AchievementsListState> =
        combine(reads.flatMapLatest { source.snapshots() }, menu.options, search) { snapshot, options, text ->
            state(source.achievements, snapshot, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, AchievementsListState())

    /** The row's box: the hand flag, a check-off. Nothing for an id the table does not hold. Then re-read. */
    suspend fun toggle(id: String) {
        if (source.achievement(id) == null) return
        source.write { it.toggle(id) }
        reads.value += 1
    }

    /** The row's own tap: the achievement's page. Writes nothing. */
    fun open(id: String) {
        openAchievement?.invoke(id)
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R17). */
        const val LIST_ID: String = "achievements"

        val PLACEHOLDER: String get() = tr("Search achievements")

        /** The progress plank: "Achievements, 3 of 39". */
        val PROGRESS_TITLE: String get() = tr("Achievements")

        /** The row's and the page's word once the count reached the threshold (iOS `computedBadge`). */
        val COMPUTED_BADGE: String get() = tr("Computed")

        /** iOS `AchievementsCatalog.rows`: in the in-game order. */
        fun rows(achievements: List<AchievementRow>, snapshot: AchievementsSnapshot): List<AchievementTrackerRow> =
            achievements.sortedBy { it.inGameOrder }.map { achievement ->
                val status = AchievementStatus.of(achievement, snapshot)
                AchievementTrackerRow(
                    id = achievement.id,
                    title = achievement.name,
                    subtitle = achievement.requirement,
                    isCompleted = status.isCompleted,
                    inGameOrder = achievement.inGameOrder,
                    trailingText = status.progressText,
                    badge = if (status.isComputed) COMPUTED_BADGE else null,
                )
            }

        fun state(
            achievements: List<AchievementRow>,
            snapshot: AchievementsSnapshot,
            options: ListDisplayOptions,
            searchText: String,
        ): AchievementsListState {
            val rows = rows(achievements, snapshot)
            val rules = TrackerListRules(options)
            return AchievementsListState(
                isLoaded = true,
                rows = rows,
                visibleRows = rules.visibleRows(rows, searchText),
                sections = rules.sections(rows, searchText),
                emptyState = rules.emptyState(rows, searchText),
                progress = TrackerListRules.progress(rows, PROGRESS_TITLE),
                options = options,
                search = searchText,
            )
        }
    }
}

/** A reward hat on an achievement's page (iOS `AchievementDetailViewModel.HatRow`). */
data class AchievementHatRow(
    val itemId: String,
    /** The item graph's name, else the raw id. */
    val name: String,
    /** The graph holds the item, so the row opens it; otherwise the row is text. */
    val opens: Boolean,
)

/** One snapshot of an achievement's page: iOS `AchievementDetailViewModel.status` after `reload()`. */
data class AchievementPageState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    val status: AchievementStatus = AchievementStatus(count = null, threshold = null, isManual = false),
) {
    /** The Done row's second line: "24 / 30 · Computed", "24 / 30", or null with no count (iOS `boxSubtitle`). */
    val doneSubtitle: String?
        get() = listOfNotNull(status.progressText, AchievementsListModel.COMPUTED_BADGE.takeIf { status.isComputed })
            .takeIf { it.isNotEmpty() }?.joinToString(" · ")

    /** "Progress: 24 / 30", or null when the goal is not counted (iOS `progressLine`). */
    val progressLine: String? get() = status.progressText?.let { tr("Progress: %@", it) }

    /**
     * The progress card's text: [progressLine], then ". Computed from your checklists." once the count reached the
     * threshold (iOS `AchievementDetailContent`); null when the goal is not counted.
     */
    val progressCardText: String?
        get() = progressLine?.let { if (status.isComputed) "$it. ${AchievementPageModel.COMPUTED_NOTE}." else it }
}

/**
 * One achievement's page (iOS `AchievementDetailViewModel`, `AchievementsViewModels.swift:87-152`): the Done row (the
 * same hand flag as the list's box, enabled on a computed completion), the requirement, the count against the
 * threshold, and the reward hats, each opening its item through [openItem]; a hat the item graph lacks is its raw id as
 * text that opens nothing. Built with [of]: null for an id the table does not hold. The page's own scope collects it
 * (A14).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AchievementPageModel private constructor(
    private val achievement: AchievementRow,
    private val source: AchievementsSource,
    scope: CoroutineScope,
) {
    /** Bumped after each write: the page then makes a fresh read, as iOS `reload()`. */
    private val reads = MutableStateFlow(0)

    val achievementId: String get() = achievement.id

    /** The bar title: the achievement's name. */
    val title: String get() = achievement.name

    val requirement: String get() = achievement.requirement

    val hats: List<AchievementHatRow> = achievement.rewardHatItemIds.map { id ->
        val name = source.itemName(id)
        AchievementHatRow(itemId = id, name = name ?: id, opens = name != null)
    }

    /** Where the host opens a hat's item page. */
    var openItem: ((String) -> Unit)? = null

    val state: StateFlow<AchievementPageState> =
        reads.flatMapLatest { source.snapshots() }
            .map { AchievementPageState(isLoaded = true, status = AchievementStatus.of(achievement, it)) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, AchievementPageState())

    /** The Done row: the hand flag, a check-off. Stays enabled on a computed completion (gate G2). Then re-read. */
    suspend fun toggle() {
        source.write { it.toggle(achievement.id) }
        reads.value += 1
    }

    /** A hat the graph holds opens its item; any other does nothing. */
    fun open(hat: AchievementHatRow) {
        if (hat.opens) openItem?.invoke(hat.itemId)
    }

    companion object {
        val REQUIREMENT_TITLE: String get() = tr("Requirement")
        val PROGRESS_TITLE: String get() = tr("Progress")
        val DONE_TITLE: String get() = trc("AchievementsFeature", "Done")
        val COMPUTED_NOTE: String get() = tr("Computed from your checklists")
        val REWARDS_TITLE: String get() = tr("Reward")

        /** The page for [id] over [source]; null for an id the table does not hold. */
        fun of(id: String, source: AchievementsSource, scope: CoroutineScope): AchievementPageModel? =
            source.achievement(id)?.let { AchievementPageModel(it, source, scope) }
    }
}
