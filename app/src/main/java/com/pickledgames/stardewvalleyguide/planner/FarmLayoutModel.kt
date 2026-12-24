package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.l10n.L10n
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One placed tool as TalkBack reads it: one row per placed tool, never one per tile. */
data class FarmLayoutItemRow(
    val point: GridPoint,
    val tool: CoverageTool,
    /** "Iridium Sprinkler, waters 24 tiles". */
    val title: String,
    /** "Column 8, row 8". */
    val subtitle: String,
) {
    val id: String get() = "${point.x}.${point.y}"
}

/**
 * The layout screen as drawn. [placements] follow each edit at once; [watered], [protected] and [rows] are the recount,
 * which for a large layout arrives a moment later.
 */
data class FarmLayoutState(
    /** False until the current farm's layout has been read: edits are ignored until then. */
    val isLoaded: Boolean = false,
    /** The farm shown; null with no farm. */
    val farmId: Long? = null,
    val width: Int = FarmLayoutModel.DEFAULT_SIDE,
    val height: Int = FarmLayoutModel.DEFAULT_SIDE,
    /** The tool a tap on an empty tile places. Not stored. */
    val tool: CoverageTool = CoverageTool.IRIDIUM_SPRINKLER,
    val placements: Map<GridPoint, CoverageTool> = emptyMap(),
    val watered: Set<GridPoint> = emptySet(),
    val protected: Set<GridPoint> = emptySet(),
    /** One per placed tool, in reading order (top row first, then left to right). */
    val rows: List<FarmLayoutItemRow> = emptyList(),
    /** True while a large layout's recount is still running: [watered], [protected] and [rows] are the old ones. */
    val isCounting: Boolean = false,
) {
    val size: GridSize get() = GridSize(width, height)
    val summaryText: String get() = LayoutText.summary(watered.size, protected.size)
    val sizeText: String get() = LayoutText.size(width, height)
}

/**
 * The layout grid screen's model (iOS `FarmLayoutViewModel`, `FarmLayoutViewModel.swift` at `034ccf35`), held by the
 * screen's `ViewModel` holder (DECISIONS A14), [scope] its `viewModelScope`. Call it from [scope]'s thread.
 *
 * Follows [farm]: each farm's layout is read when it becomes current (none: an empty 15 × 15), clamped, without what
 * falls outside and with the first of two tools on one tile; reading writes nothing. Every edit saves the whole layout.
 * Reads and writes run one at a time in the order asked, so a later edit is never overwritten by an earlier one and a
 * farm read again sees its last edit; writes already asked for still land after [scope] is cancelled.
 */
class FarmLayoutModel(
    farm: Flow<StoredFarm?>,
    val isPro: StateFlow<Boolean>,
    private val onShowPaywall: () -> Unit,
    private val store: CropGridStore,
    private val scope: CoroutineScope,
    private val compute: CoroutineDispatcher = Dispatchers.Default,
) {
    private sealed class Command {
        class Load(val farmId: Long, val generation: Int) : Command()
        class Save(val farmId: Long, val record: CropGridRecord) : Command()
        class Flush(val done: CompletableDeferred<Unit>) : Command()
    }

    private val mutableState = MutableStateFlow(FarmLayoutState())
    val state: StateFlow<FarmLayoutState> = mutableState.asStateFlow()

    private val commands = Channel<Command>(Channel.UNLIMITED)

    /** Which farm load and which recount are the latest; an older one's result is dropped. */
    private var loadGeneration = 0
    private var countGeneration = 0

    init {
        // The one writer. Not cancelled with the scope: closing the channel ends it once the asked writes are done.
        scope.launch(NonCancellable, CoroutineStart.UNDISPATCHED) {
            for (command in commands) {
                when (command) {
                    is Command.Load -> {
                        if (command.generation != loadGeneration) continue
                        val record = store.load(command.farmId)
                        if (command.generation == loadGeneration) show(record)
                    }
                    is Command.Save -> store.save(command.farmId, command.record)
                    is Command.Flush -> command.done.complete(Unit)
                }
            }
        }
        checkNotNull(scope.coroutineContext[Job]).invokeOnCompletion { commands.close() }
        scope.launch {
            farm.map { it?.id }.distinctUntilChanged().collect(::follow)
        }
    }

    fun showPaywall() = onShowPaywall()

    /** [L10n.wording] as the rows' words were last made. */
    private var countedWording: Any? = null

    /**
     * Makes the rows' words again after a language change (the model outlives the screen); writes nothing. The same
     * language again does nothing: a large layout's recount takes a moment, shown as counting.
     */
    fun retranslate() {
        if (mutableState.value.isLoaded && countedWording != L10n.wording) apply(mutableState.value)
    }

    /** Returns once every read and write already asked for has run; at once after [scope] is cancelled. */
    internal suspend fun awaitWrites() {
        val done = CompletableDeferred<Unit>()
        if (commands.trySend(Command.Flush(done)).isSuccess) done.await()
    }

    fun selectTool(tool: CoverageTool) {
        mutableState.value = mutableState.value.copy(tool = tool)
    }

    /** Places the chosen tool on an empty tile, or removes the tool on a placed one. Outside the grid: nothing. */
    fun tap(x: Int, y: Int) {
        val point = GridPoint(x, y)
        val now = mutableState.value
        if (!now.size.contains(point)) return
        edit(now.size, if (point in now.placements) now.placements - point else now.placements + (point to now.tool))
    }

    fun remove(item: FarmLayoutItemRow) {
        val now = mutableState.value
        edit(now.size, now.placements - item.point)
    }

    fun setWidth(value: Int) = resize(value, mutableState.value.height)

    fun setHeight(value: Int) = resize(mutableState.value.width, value)

    /** Removes every tool; the size stays. */
    fun clear() = edit(mutableState.value.size, emptyMap())

    private fun resize(width: Int, height: Int) {
        val size = GridSize(clamp(width), clamp(height))
        edit(size, mutableState.value.placements.filterKeys(size::contains))
    }

    private fun edit(size: GridSize, placements: Map<GridPoint, CoverageTool>) {
        val now = mutableState.value
        val farmId = now.farmId ?: return
        if (!now.isLoaded) return
        apply(now.copy(width = size.width, height = size.height, placements = placements))
        val items = readingOrder(placements).map { (point, tool) -> CropGridItem(tool.kind, point.x, point.y) }
        commands.trySend(Command.Save(farmId, CropGridRecord(size.width, size.height, items)))
    }

    private fun follow(farmId: Long?) {
        loadGeneration++
        countGeneration++
        mutableState.value = FarmLayoutState(farmId = farmId, tool = mutableState.value.tool)
        if (farmId != null) commands.trySend(Command.Load(farmId, loadGeneration))
    }

    private fun show(record: CropGridRecord?) {
        val size = GridSize(clamp(record?.width ?: DEFAULT_SIDE), clamp(record?.height ?: DEFAULT_SIDE))
        val placements = LinkedHashMap<GridPoint, CoverageTool>()
        for (item in record?.items.orEmpty()) {
            val tool = CoverageTool.ofKind(item.kind) ?: continue
            val point = GridPoint(item.x, item.y)
            if (size.contains(point) && point !in placements) placements[point] = tool
        }
        apply(mutableState.value.copy(isLoaded = true, width = size.width, height = size.height, placements = placements))
    }

    /** Publishes [next] with its recount: at once for a small layout, else first without and then from [compute]. */
    private fun apply(next: FarmLayoutState) {
        val generation = ++countGeneration
        countedWording = L10n.wording
        val work = next.placements.values.sumOf { it.offsets.size / 2 }
        if (work <= INLINE_WORK) {
            mutableState.value = next.counted(count(next.size, next.placements))
            return
        }
        mutableState.value = next.copy(isCounting = true)
        scope.launch {
            val counts = withContext(compute) { count(next.size, next.placements) }
            if (generation == countGeneration) mutableState.value = mutableState.value.counted(counts)
        }
    }

    private class Counts(val tiles: CropTiles, val rows: List<FarmLayoutItemRow>)

    private fun FarmLayoutState.counted(counts: Counts): FarmLayoutState =
        copy(
            watered = counts.tiles.watered,
            protected = counts.tiles.protected,
            rows = counts.rows,
            isCounting = false,
        )

    private fun count(size: GridSize, placements: Map<GridPoint, CoverageTool>): Counts {
        val ordered = readingOrder(placements)
        val tiles = FarmCoverage.cropTiles(FarmLayout(size, ordered.map { (point, tool) -> Placement(tool, point) }))
        val occupied = FarmCoverage.occupied(size, placements.keys)
        // A row counts what its own tool covers, other tools' tiles excluded.
        val rows = ordered.map { (point, tool) ->
            val covered = FarmCoverage.coveredCount(tool, point, size, occupied)
            FarmLayoutItemRow(point, tool, LayoutText.rowTitle(tool, covered), LayoutText.rowSubtitle(point))
        }
        return Counts(tiles, rows)
    }

    private fun readingOrder(placements: Map<GridPoint, CoverageTool>): List<Pair<GridPoint, CoverageTool>> =
        placements.entries.map { it.key to it.value }.sortedWith(compareBy({ it.first.y }, { it.first.x }))

    companion object {
        const val MIN_SIDE = 5
        const val MAX_SIDE = 30
        const val DEFAULT_SIDE = 15

        /** Covered-tile checks a recount may do on the caller's thread; a bigger layout is counted on `compute`. */
        const val INLINE_WORK = 20_000

        private fun clamp(side: Int): Int = side.coerceIn(MIN_SIDE, MAX_SIDE)
    }
}
