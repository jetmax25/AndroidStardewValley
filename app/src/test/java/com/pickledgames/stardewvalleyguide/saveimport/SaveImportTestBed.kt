package com.pickledgames.stardewvalleyguide.saveimport

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * A small farm, mapping and save for the import model's tests: two fish, two museum pieces, one dish, three villagers.
 * The save catches Sunfish (new) and Pufferfish, donates Emerald, and drops the farm's Chipped Amphora. iOS
 * `SaveImportTestBed.swift` at `034ccf35`, with its co-op lines added by ASV-487 ([known], [knownReads]; the farmhands
 * each write got are in [applied] / [created]). Shared by ASV-491 (reading), ASV-492 (applying) and ASV-487 (players):
 * add fields, do not change the defaults (the farm knows no co-op player).
 *
 * Threads: the model's scope runs on [main], one named thread standing in for Android's main thread; [onMain] runs a
 * test body there, bounded by a timeout, so a body's suspension lets the model's continuations run. Call [close] after
 * each test (it releases any held read and stops the thread).
 */
class SaveImportTestBed {
    /** Read and written off the main thread (the model reads and writes on its IO dispatcher). */
    @Volatile var farm: CurrentFarmState
    /** The fake reader runs off the main thread, so what it reads and records sits behind a lock. */
    val reader = ReadStub()
    var snapshot: SaveSnapshot
        get() = reader.locked { it.snapshot!! }
        set(value) = reader.locked { it.snapshot = value }
    var readError: Exception?
        get() = reader.locked { it.error }
        set(value) = reader.locked { it.error = value }
    /** Thrown by both write seams (apply and create): nothing is recorded and the farm is unchanged. */
    @Volatile var applyError: Exception? = null
    val reads: List<List<SaveImportItem>> get() = reader.locked { it.reads.toList() }

    /** Whether each read ran on [main]. */
    val readsOnMain: List<Boolean> get() = reader.locked { it.onMain.toList() }

    /** Every apply and create (ASV-492), in order. Written off the main thread; read them after the write's job ends. */
    val applied: MutableList<Applied> = java.util.Collections.synchronizedList(mutableListOf())
    val created: MutableList<Created> = java.util.Collections.synchronizedList(mutableListOf())
    var finished = 0
        private set

    /**
     * ASV-492: when set, each apply and create, once counted in [writesStarted], waits for it before it writes. The
     * wait is an ordinary, cancellable suspension, as the real seams have before they write (ASV-478's applier reads
     * the mapping and the empty farm; `FarmStore.applyImport` switches with `withContext(io)`): nothing in a seam
     * guarantees a cancelled caller still writes. The model guarantees it, by launching every write with `launchEdit`
     * (DECISIONS A13); the bed must not hide a gap there.
     */
    @Volatile var writeGate: CompletableDeferred<Unit>? = null

    /** How many applies and creates have started, as a flow a test can wait on. */
    val writesStarted = MutableStateFlow(0)

    /** How many times the farm's state was read. */
    var farmReads = 0
        private set

    /** ASV-487: the farm's co-op players, as `knownPlayers` answers (iOS `known`). Read off the main thread. */
    @Volatile var known: KnownCoopPlayers = KnownCoopPlayers()

    /** ASV-487: every co-op player read's ids, and whether it ran on [main], in order. iOS `knownReads`. */
    val knownReads: MutableList<Set<String>> = java.util.Collections.synchronizedList(mutableListOf())
    val knownReadsOnMain: MutableList<Boolean> = java.util.Collections.synchronizedList(mutableListOf())
    var farmName = "Elm Farm"

    /** Null: the farm is gone. */
    var farmExists = true
    var pickedItems: List<SaveImportItem>? = null

    var mapping =
        SaveImportMapping(
            fish = mapOf("(O)145" to "Sunfish", "(O)128" to "Pufferfish"),
            dishes = mapOf("(O)194" to "28"),
            museum = mapOf("(O)60" to "mineral|Emerald", "(O)100" to "artifact|Chipped Amphora"),
            villagers = mapOf("Penny" to "Penny", "Haley" to "Haley", "Krobus" to "Krobus"),
            roommates = setOf("Krobus"),
        )

    data class Applied(
        val diff: FarmImportDiff,
        val categories: Set<ImportCategory>,
        val id: String,
        val farmhands: List<FarmhandImport>,
    )

    data class Created(
        val header: SaveHeader,
        val diff: FarmImportDiff,
        val categories: Set<ImportCategory>,
        val farmhands: List<FarmhandImport>,
    )

    private val executor = Executors.newSingleThreadExecutor { Thread(it, MAIN_THREAD_NAME) }
    val main: ExecutorCoroutineDispatcher = executor.asCoroutineDispatcher()
    val scope = CoroutineScope(SupervisorJob() + main)

    init {
        farm =
            emptyFarm().let {
                it.copy(
                    fish = it.fish.copy(done = setOf("Pufferfish")),
                    museum = it.museum.copy(done = setOf("artifact|Chipped Amphora")),
                )
            }
        reader.locked {
            it.snapshot =
                SaveSnapshot(
                    header = header(),
                    fishCaught = mapOf("(O)145" to 3, "(O)128" to 1),
                    museumDonations = setOf("(O)60"),
                    cooked = mapOf("(O)194" to 2),
                    friendship = mapOf("Penny" to SaveFriendship(points = 1500, status = SaveFriendshipStatus.Friendly)),
                )
        }
    }

    /** A save the farm already matches: the farm after applying everything. */
    fun makeFarmMatchSave() {
        farm = farm.applying(FarmImportDiff.make(farm, snapshot, mapping))
    }

    fun dependencies(): SaveImportDependencies =
        SaveImportDependencies(
            read = reader::read,
            currentFarm = {
                synchronized(this) { farmReads += 1 }
                if (farmExists) SaveImportCurrentFarm(farmName, farm) else null
            },
            emptyFarm = { emptyFarm() },
            mapping = { mapping },
            knownPlayers = { ids ->
                knownReadsOnMain += isOnMain()
                knownReads += ids
                known
            },
            itemNames = { { id -> if (id == "(O)Goby") "Goby" else null } },
            applyToCurrent = { diff, categories, id, farmhands ->
                writesStarted.update { it + 1 }
                writeGate?.await()
                applyError?.let { throw it }
                applied += Applied(diff, categories, id, farmhands)
                farm = farm.applying(diff, categories)
            },
            createFarm = { header, diff, categories, farmhands ->
                writesStarted.update { it + 1 }
                writeGate?.await()
                applyError?.let { throw it }
                created += Created(header, diff, categories, farmhands)
            },
            pickedItemsSeam = pickedItems?.let { items -> { items } },
            onFinished = { finished += 1 },
        )

    fun model(
        dependencies: SaveImportDependencies = dependencies(),
        readLimit: SaveReadLimit = SaveImportModel.READ_LIMIT,
        scope: CoroutineScope = this.scope,
    ): SaveImportModel = SaveImportModel(dependencies, scope, readLimit = readLimit)

    /** Suspends until [count] reads have started (no polling, no sleep). */
    suspend fun awaitStarted(count: Int) {
        reader.started.first { it >= count }
    }

    /** Runs [block] on [main], as the screen calls the model; bounded by [TIMEOUT_MS]. */
    fun <T> onMain(block: suspend CoroutineScope.() -> T): T = runBlocking(main) { withTimeout(TIMEOUT_MS) { block() } }

    fun close() {
        reader.releaseAll()
        writeGate?.complete(Unit)
        scope.cancel()
        executor.shutdown()
        executor.awaitTermination(TIMEOUT_MS, TimeUnit.MILLISECONDS)
    }

    companion object {
        const val TIMEOUT_MS = 30_000L
        const val MAIN_THREAD_NAME = "save-import-test-main"

        val springOne = SaveFarmDate(day = 1, season = SaveSeason.SPRING, year = 1)

        /**
         * Whether the caller runs on the bed's main thread. startsWith: with coroutine debugging on (tests), a thread's
         * name carries " @coroutine#N" while it runs one.
         */
        fun isOnMain(): Boolean = Thread.currentThread().name.startsWith(MAIN_THREAD_NAME)

        /** A picked save folder (the reader is a fake: nothing is opened). */
        val folder: List<SaveImportItem> = listOf(SaveImportItem.Folder("Mira_1", emptyList()))

        fun emptyFarm(): CurrentFarmState =
            CurrentFarmState(
                date = springOne,
                farmType = SaveFarmType.STANDARD,
                museum =
                    CategoryState(
                        known = mapOf("mineral|Emerald" to "Emerald", "artifact|Chipped Amphora" to "Chipped Amphora"),
                    ),
                fish = CategoryState(known = mapOf("Sunfish" to "Sunfish", "Pufferfish" to "Pufferfish")),
                cooking = CategoryState(known = mapOf("28" to "Fried Egg")),
                friendship = FriendshipState(known = mapOf("Penny" to "Penny", "Haley" to "Haley", "Krobus" to "Krobus")),
            )

        fun header(
            farmType: SaveFarmType? = SaveFarmType.WILDERNESS,
            warnings: List<SaveParseWarning> = emptyList(),
        ): SaveHeader =
            SaveHeader(
                gameVersion = "1.6.15",
                farmerName = "Mira",
                farmName = "Willow",
                day = 17,
                season = SaveSeason.SUMMER,
                year = 3,
                farmType = farmType,
                money = 0,
                totalMoneyEarned = 0,
                uniqueMultiplayerId = "-571",
                warnings = warnings,
            )
    }
}

class TestError : Exception("test")

/**
 * The fake reader: what it returns or throws, every read, whether it ran on the bed's main thread, and gates that
 * hold reads. iOS `ReadStub`, with a gate per read instead of one semaphore, so a test can hold the first read, let a
 * second through, then release the first.
 */
class ReadStub {
    class State {
        var snapshot: SaveSnapshot? = null
        var error: Exception? = null
        val reads = mutableListOf<List<SaveImportItem>>()
        val onMain = mutableListOf<Boolean>()

        /** Gates for the next reads, in the order the reads start: each read waits for its gate. */
        val holds = ArrayDeque<CountDownLatch>()

        /** How many reads have started, how many are running, and the most that ran at once. */
        var started = 0
        var running = 0
        var mostAtOnce = 0
    }

    private val state = State()
    private val startedCount = MutableStateFlow(0)

    /** How many reads have started, as a flow a test can wait on. */
    val started: StateFlow<Int> = startedCount.asStateFlow()
    private val allGates = mutableListOf<CountDownLatch>()

    fun <T> locked(body: (State) -> T): T = synchronized(state) { body(state) }

    /** Holds the next read that starts until the returned gate is opened (`countDown`). */
    fun holdNext(): CountDownLatch =
        CountDownLatch(1).also { gate ->
            locked {
                it.holds.addLast(gate)
                allGates += gate
            }
        }

    /** Opens every gate (a test's teardown, so no read stays blocked). */
    fun releaseAll() = locked { allGates.toList() }.forEach { it.countDown() }

    fun read(items: List<SaveImportItem>): SaveSnapshot {
        // startsWith: with coroutine debugging on (tests), a thread's name carries " @coroutine#N" while it runs one.
        val onMain = Thread.currentThread().name.startsWith(SaveImportTestBed.MAIN_THREAD_NAME)
        // What this read returns is fixed when it starts, so a test can change it for the next read while this one
        // is held.
        val (gate, outcome) =
            locked {
                it.started += 1
                it.running += 1
                it.mostAtOnce = maxOf(it.mostAtOnce, it.running)
                it.holds.removeFirstOrNull() to (it.error ?: it.snapshot!!)
            }
        startedCount.update { it + 1 }
        try {
            gate?.let { check(it.await(SaveImportTestBed.TIMEOUT_MS, TimeUnit.MILLISECONDS)) { "a held read was never released" } }
            locked {
                it.reads += items
                it.onMain += onMain
            }
            if (outcome is Exception) throw outcome
            return outcome as SaveSnapshot
        } finally {
            locked { it.running -= 1 }
        }
    }
}
