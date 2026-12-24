package com.pickledgames.stardewvalleyguide.saveimport

import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

// The Import from Save screen's model: pick → reading → preview, "Already up to date" or why the save can't be read
// (ASV-491), then apply, create a farm, cancel and done (ASV-492). iOS `SaveImportViewModel.swift` and
// `SaveImportFeature.swift` (`SaveImportFeatureDependencies`) in `Packages/SaveImportFeature/Sources/SaveImportFeature/`
// at `034ccf35`. The co-op farmhands (their diffs, one switch each, the farmhands handed to the one write) are
// ASV-487's; the screen, the help sheet and the two pickers are ASV-486's. Nothing here is a check-off: no ad, no
// `onCheckOff` (R21).

/** The farm an import diffs against: its name and its state as the import sees it. */
data class SaveImportCurrentFarm(
    /** The farm's name as stored ("Elm"). */
    val storedName: String,
    val state: CurrentFarmState,
) {
    /** The farm's display name ("Elm Farm"), for "Apply to …", in the language now installed. iOS `displayName`. */
    val name: String get() = farmDisplayName(storedName)
}

/**
 * What the import screen reads and where its writes go. iOS `SaveImportFeatureDependencies` (`SaveImportFeature.swift`
 * 14-60). Every read but [read] is a suspend function the model calls off the main thread; [read] blocks (the save
 * reader), and the model calls it on its IO dispatcher behind [SaveReadLimit]. [forFarm] is the app's wiring.
 */
data class SaveImportDependencies(
    /** Reads the picked items into a snapshot. Blocking; never called on the main thread. iOS `read`. */
    val read: (List<SaveImportItem>) -> SaveSnapshot = SaveImportReader::read,
    /**
     * The current farm's name and state (the **host's** rows, whoever is viewed: ASV-493 `currentState`), or null when
     * the farm is gone. iOS `currentFarmName` and `currentFarm`, read together.
     */
    val currentFarm: suspend () -> SaveImportCurrentFarm?,
    /** A farm with nothing done (ASV-477 `emptyFarm`): what "Create New Farm from Save" diffs against. iOS `emptyFarm`. */
    val emptyFarm: suspend () -> CurrentFarmState,
    /** Save id → tracker key (ASV-477 `mapping`). iOS `mapping`. */
    val mapping: suspend () -> SaveImportMapping,
    /**
     * The item-name lookup for the preview (iOS `itemName`): loaded once per read, off the main thread, because the
     * item table is a suspend read on Android. The returned function is iOS's `(String) -> String?`.
     */
    val itemNames: suspend () -> (String) -> String?,
    /**
     * The current farm's co-op players a save's farmhands can match, by `UniqueMultiplayerID` (ASV-480
     * [SaveImportFarmState.knownCoopPlayers]): only the ids passed are read. Called off the main thread, after the
     * read, only for a save with farmhands. iOS `knownPlayers` (`AppShellCoordinator.swift:1460-1462`). The default
     * knows no one.
     */
    val knownPlayers: suspend (Set<String>) -> KnownCoopPlayers = { KnownCoopPlayers() },
    /**
     * Writes the chosen categories of a diff to the current farm, recording the save's `UniqueMultiplayerID`, and the
     * farmhands left on. All or nothing; throws when the store refuses. iOS `applyToCurrent`. Called by ASV-492; wired
     * to ASV-478's applier by ASV-486.
     */
    val applyToCurrent: suspend (FarmImportDiff, Set<ImportCategory>, String, List<FarmhandImport>) -> Unit,
    /**
     * Adds a farm named after the save, writes the chosen categories of a diff made against [emptyFarm] to it, and
     * makes it current; the farm that was current is not touched. iOS `createFarm`. Called by ASV-492; wired to
     * ASV-485's `createFarm` by ASV-486.
     */
    val createFarm: suspend (SaveHeader, FarmImportDiff, Set<ImportCategory>, List<FarmhandImport>) -> Unit,
    /**
     * A test seam (iOS `uiTestPickedURL`, gate G1): when set, "Choose Save Folder" hands its items to [SaveImportModel.
     * handlePicked], the path the pickers use, instead of asking the screen for a picker.
     */
    val pickedItemsSeam: (() -> List<SaveImportItem>)? = null,
    /** Leaves the screen (Cancel, Done; ASV-492). iOS `onFinished`. */
    val onFinished: () -> Unit = {},
) {
    companion object {
        /**
         * The app's wiring for farm [farmId] (iOS `AppShellCoordinator.swift`, the `SaveImportFeatureDependencies` it
         * builds, 1455-1477): the host's state through ASV-493's [SaveImportFarmState.currentState] (never the viewed
         * player), ASV-477's empty farm and mapping, farm [farmId]'s co-op players through ASV-480's
         * [SaveImportFarmState.knownCoopPlayers], and the item names through [saveItemName] over the item graph.
         * `saveImportDependencies` (`ui/saveimport/SaveImportRoutes.kt`) replaces every field that reads [farmId].
         */
        fun forFarm(
            farmId: Long,
            store: FarmStore,
            guideData: GuideData,
            applyToCurrent: suspend (FarmImportDiff, Set<ImportCategory>, String, List<FarmhandImport>) -> Unit,
            createFarm: suspend (SaveHeader, FarmImportDiff, Set<ImportCategory>, List<FarmhandImport>) -> Unit,
            onFinished: () -> Unit = {},
        ): SaveImportDependencies {
            val farmState = SaveImportFarmState(store, guideData)
            return SaveImportDependencies(
                currentFarm = {
                    // iOS `currentFarmName`: `farmService.currentFarm.displayName` (`AppShellCoordinator.swift:1456`).
                    val name = store.farms().first().firstOrNull { it.id == farmId }?.name
                    val state = farmState.currentState(farmId)
                    if (name == null || state == null) null else SaveImportCurrentFarm(name, state)
                },
                emptyFarm = { SaveImportMappingBuilder.emptyFarm(guideData) },
                mapping = { SaveImportMappingBuilder.mapping(guideData) },
                knownPlayers = { ids -> farmState.knownCoopPlayers(farmId, ids) },
                itemNames = {
                    val graph = guideData.itemGraph()
                    val lookup: (String) -> String? = { id -> saveItemName(id) { graph.item(it)?.name } }
                    lookup
                },
                applyToCurrent = applyToCurrent,
                createFarm = createFarm,
                onFinished = onFinished,
            )
        }

        /**
         * A save id's name from the item table: the id itself, else, for an id starting `(`, the `(UNSOURCED)` row with
         * the word after `)` (`(O)Goby` → `(UNSOURCED)Goby` → "Goby"); null when neither exists. iOS `saveItemName`
         * (`AppShellCoordinator.swift:1549-1553`). [name] is the table's name for an item id.
         */
        fun saveItemName(
            id: String,
            name: (String) -> String?,
        ): String? {
            name(id)?.let { return it }
            val close = id.indexOf(')')
            if (!id.startsWith("(") || close < 0) return null
            return name(UNSOURCED_PREFIX + id.substring(close + 1))
        }

        private const val UNSOURCED_PREFIX = "(UNSOURCED)"
    }
}

/** The screen's phase. iOS `SaveImportViewModel.Phase` (24-33). */
sealed interface SaveImportPhase {
    data object Intro : SaveImportPhase

    /** The picked save is being read and diffed, off the main thread. */
    data object Reading : SaveImportPhase

    /**
     * A save that could not be read: a title ("Unsupported game version") and what to do. It keeps what makes the
     * words, so they are read in the language installed when they are drawn. Equal when they read equal.
     */
    class Failed(
        private val titleWords: () -> String,
        private val messageWords: () -> String,
    ) : SaveImportPhase {
        /** Fixed words. */
        @VisibleForTesting
        constructor(title: String, message: String) : this({ title }, { message })

        val title: String get() = titleWords()
        val message: String get() = messageWords()

        override fun equals(other: Any?): Boolean = other is Failed && other.title == title && other.message == message

        override fun hashCode(): Int = 31 * title.hashCode() + message.hashCode()

        override fun toString(): String = "Failed($title, $message)"
    }

    data object Preview : SaveImportPhase

    /** The save changes nothing on the current farm. */
    data object UpToDate : SaveImportPhase

    /** After an apply or a new farm: the summary lines, read as [Failed]'s words are. */
    class Applied(
        private val titleWords: () -> String,
        private val lineWords: () -> List<String>,
    ) : SaveImportPhase {
        /** Fixed words. */
        @VisibleForTesting
        constructor(title: String, lines: List<String>) : this({ title }, { lines })

        val title: String get() = titleWords()
        val lines: List<String> get() = lineWords()

        override fun equals(other: Any?): Boolean = other is Applied && other.title == title && other.lines == lines

        override fun hashCode(): Int = 31 * title.hashCode() + lines.hashCode()

        override fun toString(): String = "Applied($title, $lines)"
    }
}

/** What the screen draws. One value, so a phase and its preview never show apart (LANES rule 6: no empty flash). */
data class SaveImportUiState(
    val phase: SaveImportPhase = SaveImportPhase.Intro,
    /** What [preview] is made from. */
    val previewSource: SaveImportPreviewSource? = null,
    /** The current farm's name as stored, as the last read found it; null until the first read. */
    val storedFarmName: String? = null,
    /** Categories turned off. Everything else is written. iOS `turnedOff`. */
    val turnedOff: Set<ImportCategory> = emptySet(),
    /** Categories whose item names are shown. iOS `expanded`. */
    val expanded: Set<ImportCategory> = emptySet(),
    /**
     * Farmhands (by `UniqueMultiplayerID`) turned off; every other farmhand that writes is written. Reset by every pick,
     * as [turnedOff]. iOS `turnedOffPlayers` (46).
     */
    val turnedOffPlayers: Set<String> = emptySet(),
    /**
     * An apply or a new farm is being written (ASV-492). The screen disables Apply, Create, Cancel, Done and Choose
     * while it is true; the model ignores them too. Android only: iOS writes synchronously on the main actor.
     */
    val applying: Boolean = false,
) {
    /** The preview, in the language now installed. */
    val preview: SaveImportPreview? get() = previewSource?.preview

    /**
     * The current farm's display name ("Apply to …", "… already matches this save."); empty until the first read (the
     * bar's farm line is the screen's, not this).
     */
    val farmName: String get() = storedFarmName?.let(::farmDisplayName).orEmpty()
}

/** One-off requests to the screen, which owns the pickers (ASV-486). */
sealed interface SaveImportEvent {
    /** Open the save picker (iOS `isPickerPresented = true`). */
    data object OpenPicker : SaveImportEvent
}

/** A save that was read: the snapshot, its diff against the current farm and against an empty farm. iOS `ReadResult`. */
data class SaveImportRead(
    val snapshot: SaveSnapshot,
    val farm: SaveImportCurrentFarm,
    val diff: FarmImportDiff,
    /** The same save diffed against an empty farm, for "Create New Farm from Save" (iOS `freshDiff`). */
    val freshDiff: FarmImportDiff,
    val previewSource: SaveImportPreviewSource,
    /** The save's farmhands against the farm's co-op players (iOS `farmhands`); empty for a single-player save. */
    val farmhands: List<FarmhandImport> = emptyList(),
    /** The same farmhands against an empty farm that knows no players, for a new farm (iOS `freshFarmhands`). */
    val freshFarmhands: List<FarmhandImport> = emptyList(),
) {
    /** The preview, in the language now installed. */
    val preview: SaveImportPreview get() = previewSource.preview
}

/**
 * The process-wide bound on save reads running at once (ASV-498 "Note for ASV-491"): Android's XML parser keeps each
 * read's interned names as JNI global references until the read ends, and a superseded read cannot be cancelled
 * mid-parse, so at most [permits] reads run at once, from every model. [waiting] and [running] count the reads
 * queued for and holding a permit.
 */
class SaveReadLimit(
    val permits: Int,
) {
    private val semaphore = Semaphore(permits)
    private val waitingCount = MutableStateFlow(0)
    private val runningCount = MutableStateFlow(0)
    val waiting: StateFlow<Int> = waitingCount.asStateFlow()
    val running: StateFlow<Int> = runningCount.asStateFlow()

    /** Runs the blocking [block] holding a permit; suspends (never blocks a thread) while none is free. */
    suspend fun <T> withPermit(block: () -> T): T {
        waitingCount.update { it + 1 }
        try {
            semaphore.acquire()
        } finally {
            waitingCount.update { it - 1 }
        }
        runningCount.update { it + 1 }
        try {
            return block()
        } finally {
            runningCount.update { it - 1 }
            semaphore.release()
        }
    }
}

/**
 * The import screen's state: pick → reading → preview (or "Already up to date", or a message) → apply → summary. iOS
 * `SaveImportViewModel`. A page model held by the screen's `SaveImportModelHolder` (`ui/saveimport/SaveImportRoutes.kt`),
 * whose `viewModelScope` is [scope] (its dispatcher is the main thread); every public function is called on that thread.
 *
 * - Every way in (both pickers, and [SaveImportDependencies.pickedItemsSeam]) goes through [handlePicked].
 * - The read and the diffs never run on the main thread: [handlePicked] shows [SaveImportPhase.Reading] at once and
 *   reads on [ioDispatcher], behind the process-wide [readLimit]. A newer pick replaces an older read by a generation
 *   counter: the older read's result is dropped, and a read still waiting for a permit never starts.
 * - The preview diffs the save against the current farm (the host's rows, whoever is viewed) and, for "Create New
 *   Farm from Save", against an empty farm. Each category it would change is one toggle, on by default.
 * - A co-op save's farmhands are diffed in the same off-main read, against the farm's co-op players
 *   ([SaveImportDependencies.knownPlayers], asked only when the save has farmhands) and against no players. Each
 *   farmhand that writes is one switch, on by default; a removed or up-to-date one has none. The switched-on ones go
 *   to the same write as the categories, whatever the category switches say (iOS `applyFarmhands` takes no categories).
 * - Applying writes only the categories left on, off the main thread, one write at a time ([SaveImportUiState.applying]);
 *   a new farm writes them from the empty-farm diff and never touches the farm that was current (ASV-492).
 */
class SaveImportModel(
    val dependencies: SaveImportDependencies,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val readLimit: SaveReadLimit = READ_LIMIT,
) {
    private val mutableState = MutableStateFlow(SaveImportUiState())
    val state: StateFlow<SaveImportUiState> = mutableState.asStateFlow()

    private val eventChannel = Channel<SaveImportEvent>(Channel.BUFFERED)

    /** Requests to the screen; each is delivered once. */
    val events: Flow<SaveImportEvent> = eventChannel.receiveAsFlow()

    /** The last read shown, or null; apply and create write from it. iOS `snapshot`, `diff`, `freshDiff`. */
    var read: SaveImportRead? = null
        private set

    /** The read in flight, if any. iOS `readTask`. */
    var readJob: Job? = null
        private set

    private val generation = AtomicInteger()

    val applyTitle: String get() = applyTitle(state.value.farmName)
    val upToDateMessage: String get() = upToDateMessage(state.value.farmName)

    /** The categories an apply writes: every category but the ones turned off. */
    val selectedCategories: Set<ImportCategory> get() = ImportCategory.entries.toSet() - state.value.turnedOff

    /** Whether "Apply" writes anything: a category of the preview left on, or a farmhand left on. iOS `canApply` (96-98). */
    val canApply: Boolean
        get() =
            state.value.preview?.categories.orEmpty().any { it.id in selectedCategories } ||
                selectedFarmhands(read?.farmhands.orEmpty()).isNotEmpty()

    /** Whether the farmhand with this `UniqueMultiplayerID` is written. iOS `isPlayerOn` (89). */
    fun isPlayerOn(uniqueMultiplayerId: String): Boolean = uniqueMultiplayerId !in state.value.turnedOffPlayers

    /** iOS `setPlayer` (91-93). */
    fun setPlayer(
        uniqueMultiplayerId: String,
        on: Boolean,
    ) = mutableState.update {
        it.copy(turnedOffPlayers = if (on) it.turnedOffPlayers - uniqueMultiplayerId else it.turnedOffPlayers + uniqueMultiplayerId)
    }

    /** The farmhands of [all] an apply writes: those that write something and were not turned off. iOS 100-103. */
    fun selectedFarmhands(all: List<FarmhandImport>): List<FarmhandImport> =
        all.filter { it.writes && isPlayerOn(it.uniqueMultiplayerId) }

    fun isOn(category: ImportCategory): Boolean = category !in state.value.turnedOff

    fun setCategory(
        category: ImportCategory,
        on: Boolean,
    ) = mutableState.update { it.copy(turnedOff = if (on) it.turnedOff - category else it.turnedOff + category) }

    fun isExpanded(category: ImportCategory): Boolean = category in state.value.expanded

    fun toggleExpanded(category: ImportCategory) =
        mutableState.update {
            it.copy(expanded = if (category in it.expanded) it.expanded - category else it.expanded + category)
        }

    // Picking

    /**
     * "Choose Save Folder": asks the screen for the picker, or hands the seam's items to the same result path. Ignored
     * while an apply or a new farm is written.
     */
    fun choose() {
        if (state.value.applying) return
        val seam = dependencies.pickedItemsSeam
        if (seam != null) {
            handlePicked(Result.success(seam()))
        } else {
            eventChannel.trySend(SaveImportEvent.OpenPicker)
        }
    }

    /**
     * The one result path: what a picker handed over. A failure shows "Couldn't open that"; an empty pick (the picker
     * was dismissed) changes nothing. Otherwise shows [SaveImportPhase.Reading] at once, then reads and diffs off the
     * main thread and shows the preview, "Already up to date", or why the save can't be read. Returns the read's job,
     * or null when nothing is read. iOS `handlePickerResult` (126-177).
     *
     * A pick that arrives while an apply or a new farm is written is ignored (returns null, reads nothing): its read
     * could start before the write commits and show a preview of the farm as it was (ASV-492; iOS's buttons cannot be
     * tapped mid-apply, which is synchronous).
     */
    fun handlePicked(result: Result<List<SaveImportItem>>): Job? {
        if (state.value.applying) return null
        val items =
            result.getOrElse {
                generation.incrementAndGet()
                read = null
                mutableState.update {
                    SaveImportUiState(
                        phase = SaveImportPhase.Failed({ COULDNT_OPEN_TITLE }, { COULDNT_OPEN_MESSAGE }),
                        storedFarmName = it.storedFarmName,
                    )
                }
                return null
            }
        if (items.isEmpty()) return null
        val ticket = generation.incrementAndGet()
        read = null
        mutableState.update { SaveImportUiState(phase = SaveImportPhase.Reading, storedFarmName = it.storedFarmName) }
        val job =
            scope.launch {
                val outcome = withContext(ioDispatcher) { readAndDiff(items, ticket) } ?: return@launch
                if (ticket != generation.get()) return@launch
                show(outcome)
            }
        readJob = job
        return job
    }

    private sealed interface Outcome {
        data class Read(val read: SaveImportRead) : Outcome

        data class Failed(val phase: SaveImportPhase.Failed) : Outcome
    }

    private fun stale(ticket: Int): Boolean = ticket != generation.get()

    /**
     * Read, then diff (the host's against the farm and an empty farm, and each farmhand's against the farm's co-op
     * player with its id and against an empty farm); on [ioDispatcher]. The co-op players are asked for only after the
     * read and only for a save with farmhands, by the save's ids (iOS gate B1). Null when a newer pick replaced this
     * one. iOS `parseOffMain`, `diffOffMain` (188-209) and 158-172.
     */
    private suspend fun readAndDiff(
        items: List<SaveImportItem>,
        ticket: Int,
    ): Outcome? {
        if (stale(ticket)) return null
        return try {
            val snapshot =
                readLimit.withPermit { if (stale(ticket)) null else dependencies.read(items) } ?: return null
            if (stale(ticket)) return null
            val farm = dependencies.currentFarm()
                ?: return Outcome.Failed(SaveImportPhase.Failed({ FARM_GONE_TITLE }, { FARM_GONE_MESSAGE }))
            val ids = snapshot.farmhands.map { it.uniqueMultiplayerId }.toSet()
            val known = if (ids.isEmpty()) KnownCoopPlayers() else dependencies.knownPlayers(ids)
            val mapping = dependencies.mapping()
            val empty = dependencies.emptyFarm()
            val diff = FarmImportDiff.make(farm.state, snapshot, mapping)
            val fresh = FarmImportDiff.make(empty, snapshot, mapping)
            val farmhands = FarmhandImport.make(snapshot.farmhands, known, empty, mapping)
            val freshFarmhands = FarmhandImport.make(snapshot.farmhands, KnownCoopPlayers(), empty, mapping)
            val preview = SaveImportPreviewSource(snapshot, diff, farm.state, dependencies.itemNames(), farmhands)
            preview.preview // Made here, off the main thread, and so that a throw shows as a failed read.
            Outcome.Read(SaveImportRead(snapshot, farm, diff, fresh, preview, farmhands, freshFarmhands))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Outcome.Failed(failed(error))
        } catch (error: OutOfMemoryError) {
            // Android only (ASV-548): the read's own allocations are unreachable once it has thrown, so the app
            // carries on and says the save is too large, instead of crashing.
            Outcome.Failed(failed(SaveParseError.TooLarge))
        }
    }

    private fun failed(error: Throwable): SaveImportPhase.Failed =
        SaveImportPhase.Failed({ message(error).first }, { message(error).second })

    /**
     * iOS `show` (211-226), on the main thread: "Already up to date" only when neither the host's diff nor any
     * farmhand writes (iOS 224).
     */
    private fun show(outcome: Outcome) {
        when (outcome) {
            is Outcome.Failed -> {
                read = null
                mutableState.value =
                    SaveImportUiState(phase = outcome.phase, storedFarmName = state.value.storedFarmName)
            }
            is Outcome.Read -> {
                read = outcome.read
                val upToDate = outcome.read.diff.isEmpty && outcome.read.farmhands.none { it.writes }
                mutableState.value =
                    SaveImportUiState(
                        phase = if (upToDate) SaveImportPhase.UpToDate else SaveImportPhase.Preview,
                        previewSource = outcome.read.previewSource,
                        storedFarmName = outcome.read.farm.storedName,
                    )
            }
        }
    }

    // Actions (ASV-492)

    /** The write in flight (an apply or a new farm), if any. */
    var applyJob: Job? = null
        private set

    /**
     * "Apply to “<farm>”": writes the categories and the farmhands left on ([selectedFarmhands]) to the current farm
     * through [SaveImportDependencies.applyToCurrent], off the main thread, then shows "Imported into “<farm>”" with the
     * applied categories' rows and the players line. A failed write (the applier's farm-not-found or any write error: nothing was kept) shows
     * "Nothing was imported". Only from the preview with something to write ([canApply]; iOS disables the button
     * otherwise), and once at a time: a second tap while the first runs, or after it ended, does nothing (returns
     * null). iOS `applyToCurrentFarm` (251-264).
     *
     * Leaving the screen never cancels the write (DECISIONS A13): it runs through [launchEdit], so a Back queued behind
     * the tap, or the screen's scope ending while the seam is suspended before its write, still writes and ends in the
     * summary.
     */
    fun applyToCurrentFarm(): Job? {
        val read = read ?: return null
        val current = state.value
        if (current.applying || current.phase != SaveImportPhase.Preview || !canApply) return null
        val categories = selectedCategories
        // iOS 254: the farmhands left on, whatever the category switches say.
        val farmhands = selectedFarmhands(read.farmhands)
        return write(
            failure = SaveImportPhase.Failed({ NOTHING_IMPORTED_TITLE }, { APPLY_FAILED_MESSAGE }),
        ) {
            dependencies.applyToCurrent(read.diff, categories, read.snapshot.header.uniqueMultiplayerId, farmhands)
            SaveImportPhase.Applied({ importedTitle(read.farm.name) }, { appliedLines(read.preview, categories, farmhands) })
        }
    }

    /**
     * "Create New Farm from Save": adds a farm named after the save and writes the categories left on, diffed against
     * an empty farm ([SaveImportRead.freshDiff], never the current farm's state), through
     * [SaveImportDependencies.createFarm], then shows "Created “<save's farm name>”" with the rows of that diff. A
     * failed write shows "Nothing was imported". From the preview or "Already up to date", once at a time.
     * Never cancelled by leaving the screen, as [applyToCurrentFarm] (A13). iOS `createNewFarm` (267-282).
     */
    fun createNewFarm(): Job? {
        val read = read ?: return null
        val current = state.value
        if (current.applying || (current.phase != SaveImportPhase.Preview && current.phase != SaveImportPhase.UpToDate)) {
            return null
        }
        val categories = selectedCategories
        // iOS 270: the farmhands left on, diffed against a farm that knows no players.
        val farmhands = selectedFarmhands(read.freshFarmhands)
        return write(
            failure = SaveImportPhase.Failed({ NOTHING_IMPORTED_TITLE }, { CREATE_FAILED_MESSAGE }),
        ) {
            // iOS 277-279: the rows of a second preview, over the fresh diff and the empty farm. Made before the write,
            // so a throw here is a write that never started, never a farm made and reported as "Nothing was imported".
            val fresh = SaveImportPreviewSource(read.snapshot, read.freshDiff, dependencies.emptyFarm(), dependencies.itemNames())
            fresh.preview
            dependencies.createFarm(read.snapshot.header, read.freshDiff, categories, farmhands)
            SaveImportPhase.Applied(
                { createdTitle(read.snapshot.header.farmName) },
                { appliedLines(fresh.preview, categories, farmhands) },
            )
        }
    }

    /**
     * Runs [body] (the write, then the phase to show) on [ioDispatcher], with [SaveImportUiState.applying] set from
     * this call until it ends. Launched with [launchEdit] (undispatched, under `NonCancellable`; DECISIONS A13): the
     * screen's scope ending, before the write starts or while it is suspended, never stops it, and the phase and
     * [SaveImportUiState.applying] are always set at its end. A throw shows [failure]; a `CancellationException` the
     * seam itself throws is rethrown and never shown as "Nothing was imported" (whether it wrote is unknown, ASV-478).
     */
    private fun write(
        failure: SaveImportPhase.Failed,
        body: suspend () -> SaveImportPhase.Applied,
    ): Job {
        mutableState.update { it.copy(applying = true) }
        val job =
            scope.launchEdit {
                try {
                    val phase =
                        try {
                            withContext(ioDispatcher) { body() }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            failure
                        }
                    mutableState.update { it.copy(phase = phase) }
                } finally {
                    mutableState.update { it.copy(applying = false) }
                }
            }
        applyJob = job
        return job
    }

    /** "Cancel": leaves without writing anything (stops a read in flight). Ignored while a write runs. iOS 285-288. */
    fun cancel() {
        if (state.value.applying) return
        generation.incrementAndGet()
        readJob?.cancel()
        dependencies.onFinished()
    }

    /** "Done": leaves. Ignored while a write runs. iOS 290-292. */
    fun done() {
        if (state.value.applying) return
        dependencies.onFinished()
    }

    companion object {
        /** At most two save reads at once, process-wide (ASV-498: two runs fit ART's JNI global table with room). */
        val READ_LIMIT: SaveReadLimit = SaveReadLimit(2)

        val UP_TO_DATE_TITLE: String get() = tr("Already up to date")
        val READING_TITLE: String get() = tr("Reading your save…")
        val INTRO_TEXT: String
            get() = tr(
            "Bring your progress in from a Stardew Valley save: the date and farm type, Community Center bundles, museum donations, fish caught, dishes cooked, friendship, crafting, shipped items, secret notes, monster goals and mastery. You'll see every change before anything is written.",
            )
        val CHOOSE_TITLE: String get() = tr("Choose Save Folder")
        val CREATE_TITLE: String get() = tr("Create New Farm from Save")
        val CANCEL_TITLE: String get() = tr("Cancel")
        val DONE_TITLE: String get() = trc("SaveImportFeature", "Done")

        val COULDNT_OPEN_TITLE: String get() = tr("Couldn't open that")
        val COULDNT_OPEN_MESSAGE: String get() = tr("The picked items couldn't be opened. Try again.")

        /** Android only: the farm the screen imports into was deleted while the save was read. */
        val FARM_GONE_TITLE: String get() = tr("Farm not found")
        val FARM_GONE_MESSAGE: String get() = tr("The farm to import into no longer exists. Go back, choose a farm and try again.")

        val NOTHING_IMPORTED_TITLE: String get() = tr("Nothing was imported")
        val APPLY_FAILED_MESSAGE: String get() = tr("Your farm couldn't be saved. Try again.")
        val CREATE_FAILED_MESSAGE: String get() = tr("The new farm couldn't be saved. Try again.")

        fun applyTitle(farmName: String): String = tr("Apply to “%@”", farmName)

        /** After an apply; [farmName] is the farm's display name, as "Apply to …". iOS 263. */
        fun importedTitle(farmName: String): String = tr("Imported into “%@”", farmName)

        /** After a new farm; [farmName] is the save's farm name as written ([SaveHeader.farmName]). iOS 281. */
        fun createdTitle(farmName: String): String = tr("Created “%@”", farmName)

        /**
         * The applied rows: the titles of [preview]'s rows for [categories], in row order, then the players line for
         * the [farmhands] written ("Players: 1 new"; none without farmhands). iOS 261-262, 277-280.
         */
        fun appliedLines(
            preview: SaveImportPreview,
            categories: Set<ImportCategory>,
            farmhands: List<FarmhandImport> = emptyList(),
        ): List<String> =
            preview.categories.filter { it.id in categories }.map { it.title } + SaveImportPreview.playersSummary(farmhands)

        fun upToDateMessage(farmName: String): String = tr("“%@” already matches this save. Nothing to import.", farmName)

        /** The title and text for a save that can't be read. iOS `message(for:)` (228-246). */
        fun message(error: Throwable): Pair<String, String> {
            val versions = tr("The app reads saves from version 1.5 and 1.6.")
            return when (error) {
                is SaveParseError.UnsupportedVersion -> {
                    val found = error.found
                    tr("Unsupported game version") to
                        if (found != null) {
                            tr("This save is from game version %@. %@", found, versions)
                        } else {
                            tr("This save has no game version, so it's older than 1.5. %@", versions)
                        }
                }
                SaveParseError.NotASaveFolder ->
                    tr("Not a save") to
                        tr(
                            "That isn't a Stardew Valley save. Choose the save's folder (named like Farmer_123456789), or its farm file and SaveGameInfo.",
                        )
                is SaveParseError.MalformedXml ->
                    tr("Damaged save") to tr("This save file is damaged near line %@, so it can't be read.", error.line)
                // Android only (ASV-548).
                SaveParseError.TooLarge -> tr("Save too large") to tr("This save is too large for the app to read.")
                else ->
                    tr("Couldn't read the save") to
                        tr("Those files couldn't be read. Try choosing the save folder again.")
            }
        }
    }
}
