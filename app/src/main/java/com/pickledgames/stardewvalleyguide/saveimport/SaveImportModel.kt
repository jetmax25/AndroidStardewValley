package com.pickledgames.stardewvalleyguide.saveimport

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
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

// The Import from Save screen's model, reading half (ASV-491): pick → reading → preview, "Already up to date" or why
// the save can't be read. iOS `SaveImportViewModel.swift` and `SaveImportFeature.swift` (`SaveImportFeatureDependencies`)
// in `Packages/SaveImportFeature/Sources/SaveImportFeature/` at `034ccf35`. The applying half (apply, create a farm,
// cancel, done, the `Applied` phase's words) is ASV-492's; the co-op farmhands and the Players card are ASV-487's; the
// screen, the help sheet and the two pickers are ASV-486's. Nothing here is a check-off: no ad, no `onCheckOff` (R21).

/** The farm an import diffs against: its name and its state as the import sees it. */
data class SaveImportCurrentFarm(
    /** The farm's display name ("Elm Farm" for a farm stored as "Elm"), for "Apply to …". iOS `displayName`. */
    val name: String,
    val state: CurrentFarmState,
)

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
         * player), ASV-477's empty farm and mapping, and the item names through [saveItemName] over the item graph.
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
                    val name = store.farms().first().firstOrNull { it.id == farmId }?.displayName
                    val state = farmState.currentState(farmId)
                    if (name == null || state == null) null else SaveImportCurrentFarm(name, state)
                },
                emptyFarm = { SaveImportMappingBuilder.emptyFarm(guideData) },
                mapping = { SaveImportMappingBuilder.mapping(guideData) },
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

    /** A save that could not be read: a title ("Unsupported game version") and what to do. */
    data class Failed(
        val title: String,
        val message: String,
    ) : SaveImportPhase

    data object Preview : SaveImportPhase

    /** The save changes nothing on the current farm. */
    data object UpToDate : SaveImportPhase

    /** After an apply or a new farm: the summary lines (ASV-492 sets it). */
    data class Applied(
        val title: String,
        val lines: List<String>,
    ) : SaveImportPhase
}

/** What the screen draws. One value, so a phase and its preview never show apart (LANES rule 6: no empty flash). */
data class SaveImportUiState(
    val phase: SaveImportPhase = SaveImportPhase.Intro,
    val preview: SaveImportPreview? = null,
    /**
     * The current farm's display name as the last read found it ("Apply to …", "… already matches this save."); empty
     * until the first read (the bar's farm line is the screen's, not this).
     */
    val farmName: String = "",
    /** Categories turned off. Everything else is written. iOS `turnedOff`. */
    val turnedOff: Set<ImportCategory> = emptySet(),
    /** Categories whose item names are shown. iOS `expanded`. */
    val expanded: Set<ImportCategory> = emptySet(),
)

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
    val preview: SaveImportPreview,
)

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
 * The import screen's state: pick → reading → preview (or "Already up to date", or a message). iOS
 * `SaveImportViewModel` (reading half). A page model owned by the screen's `rememberCoroutineScope` ([scope], whose
 * dispatcher is the main thread); every public function is called on that thread.
 *
 * - Every way in (both pickers, and [SaveImportDependencies.pickedItemsSeam]) goes through [handlePicked].
 * - The read and the diffs never run on the main thread: [handlePicked] shows [SaveImportPhase.Reading] at once and
 *   reads on [ioDispatcher], behind the process-wide [readLimit]. A newer pick replaces an older read by a generation
 *   counter: the older read's result is dropped, and a read still waiting for a permit never starts.
 * - The preview diffs the save against the current farm (the host's rows, whoever is viewed) and, for "Create New
 *   Farm from Save", against an empty farm. Each category it would change is one toggle, on by default.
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

    /** The last read shown, or null (ASV-492 applies from it). iOS `snapshot`, `diff`, `freshDiff`. */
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

    /** Whether "Apply" writes anything: a category of the preview left on (ASV-487 adds the farmhands). */
    val canApply: Boolean
        get() = state.value.preview?.categories.orEmpty().any { it.id in selectedCategories }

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

    /** "Choose Save Folder": asks the screen for the picker, or hands the seam's items to the same result path. */
    fun choose() {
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
     */
    fun handlePicked(result: Result<List<SaveImportItem>>): Job? {
        val items =
            result.getOrElse {
                generation.incrementAndGet()
                read = null
                mutableState.update {
                    SaveImportUiState(phase = SaveImportPhase.Failed(COULDNT_OPEN_TITLE, COULDNT_OPEN_MESSAGE), farmName = it.farmName)
                }
                return null
            }
        if (items.isEmpty()) return null
        val ticket = generation.incrementAndGet()
        read = null
        mutableState.update { SaveImportUiState(phase = SaveImportPhase.Reading, farmName = it.farmName) }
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

        data class Failed(val title: String, val message: String) : Outcome
    }

    private fun stale(ticket: Int): Boolean = ticket != generation.get()

    /** Read, then diff; on [ioDispatcher]. Null when a newer pick replaced this one. iOS `parseOffMain`, `diffOffMain`. */
    private suspend fun readAndDiff(
        items: List<SaveImportItem>,
        ticket: Int,
    ): Outcome? {
        if (stale(ticket)) return null
        return try {
            val snapshot =
                readLimit.withPermit { if (stale(ticket)) null else dependencies.read(items) } ?: return null
            if (stale(ticket)) return null
            val farm = dependencies.currentFarm() ?: return Outcome.Failed(FARM_GONE_TITLE, FARM_GONE_MESSAGE)
            val mapping = dependencies.mapping()
            val diff = FarmImportDiff.make(farm.state, snapshot, mapping)
            val fresh = FarmImportDiff.make(dependencies.emptyFarm(), snapshot, mapping)
            val preview = SaveImportPreview.make(snapshot, diff, farm.state, dependencies.itemNames())
            Outcome.Read(SaveImportRead(snapshot, farm, diff, fresh, preview))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val (title, text) = message(error)
            Outcome.Failed(title, text)
        }
    }

    /** iOS `show` (211-226), on the main thread. */
    private fun show(outcome: Outcome) {
        when (outcome) {
            is Outcome.Failed -> {
                read = null
                mutableState.value =
                    SaveImportUiState(phase = SaveImportPhase.Failed(outcome.title, outcome.message), farmName = state.value.farmName)
            }
            is Outcome.Read -> {
                read = outcome.read
                mutableState.value =
                    SaveImportUiState(
                        phase = if (outcome.read.diff.isEmpty) SaveImportPhase.UpToDate else SaveImportPhase.Preview,
                        preview = outcome.read.preview,
                        farmName = outcome.read.farm.name,
                    )
            }
        }
    }

    // ASV-492: applyToCurrentFarm(), createNewFarm(), cancel() and done() go here, over [read] and [selectedCategories].

    companion object {
        /** At most two save reads at once, process-wide (ASV-498: two runs fit ART's JNI global table with room). */
        val READ_LIMIT: SaveReadLimit = SaveReadLimit(2)

        const val UP_TO_DATE_TITLE: String = "Already up to date"
        const val READING_TITLE: String = "Reading your save…"
        const val INTRO_TEXT: String =
            "Bring your progress in from a Stardew Valley save: the date and farm type, Community Center bundles, " +
                "museum donations, fish caught, dishes cooked, friendship, crafting, shipped items, secret notes, " +
                "monster goals and mastery. You'll see every change before anything is written."
        const val CHOOSE_TITLE: String = "Choose Save Folder"
        const val CREATE_TITLE: String = "Create New Farm from Save"
        const val CANCEL_TITLE: String = "Cancel"
        const val DONE_TITLE: String = "Done"

        const val COULDNT_OPEN_TITLE: String = "Couldn't open that"
        const val COULDNT_OPEN_MESSAGE: String = "The picked items couldn't be opened. Try again."

        /** Android only: the farm the screen imports into was deleted while the save was read. */
        const val FARM_GONE_TITLE: String = "Farm not found"
        const val FARM_GONE_MESSAGE: String = "The farm to import into no longer exists. Go back, choose a farm and try again."

        fun applyTitle(farmName: String): String = "Apply to “$farmName”"

        fun upToDateMessage(farmName: String): String = "“$farmName” already matches this save. Nothing to import."

        /** The title and text for a save that can't be read. iOS `message(for:)` (228-246). */
        fun message(error: Throwable): Pair<String, String> {
            val versions = "The app reads saves from version 1.5 and 1.6."
            return when (error) {
                is SaveParseError.UnsupportedVersion -> {
                    val found = error.found
                    "Unsupported game version" to
                        if (found != null) {
                            "This save is from game version $found. $versions"
                        } else {
                            "This save has no game version, so it's older than 1.5. $versions"
                        }
                }
                SaveParseError.NotASaveFolder ->
                    "Not a save" to
                        "That isn't a Stardew Valley save. Choose the save's folder (named like Farmer_123456789), or " +
                        "its farm file and SaveGameInfo."
                is SaveParseError.MalformedXml ->
                    "Damaged save" to "This save file is damaged near line ${error.line}, so it can't be read."
                else -> "Couldn't read the save" to "Those files couldn't be read. Try choosing the save folder again."
            }
        }
    }
}
