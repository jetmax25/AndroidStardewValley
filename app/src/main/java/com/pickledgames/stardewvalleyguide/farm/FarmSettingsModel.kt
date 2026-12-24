package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.guidedata.ContentPack
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * One edit of the Farm Settings form (iOS `FarmSettingsViewModel.set(_:to:)` and `setPack`): [applyTo] changes **its
 * one field** of the context it is handed and clamps it to the form's range. [FarmSettingsModel] hands it the context
 * read fresh inside the farm-row transaction (`FarmStore.updateContext(farmId) { ctx -> … }`, LANES rule 13), never the
 * context the screen drew, so two quick taps, or a tap racing another writer of the farm row (the co-op player count,
 * Next day), keep every value. A stepper's tap is a step ([DayStep], [YearStep], [PlayerCountStep]): `ctx.day + 1`, not
 * the drawn day + 1.
 */
sealed interface FarmSettingsChange {
    fun applyTo(ctx: FarmContext): FarmContext

    data class Day(val value: Int) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = ctx.copy(day = value.coerceIn(FarmSettingsModel.DAY_RANGE))
    }

    /** The Day stepper's − ([up] false) or + ([up] true). */
    data class DayStep(val up: Boolean) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = Day(ctx.day + step(up)).applyTo(ctx)
    }

    data class SeasonChange(val season: Season) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = ctx.copy(season = season)
    }

    data class Year(val value: Int) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = ctx.copy(year = value.coerceIn(FarmSettingsModel.YEAR_RANGE))
    }

    data class YearStep(val up: Boolean) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = Year(ctx.year + step(up)).applyTo(ctx)
    }

    data class FarmTypeChange(val farmType: FarmType) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = ctx.copy(farmType = farmType)
    }

    data class RouteChange(val route: FarmRoute) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = ctx.copy(route = route)
    }

    data class RemixedBundles(val on: Boolean) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = ctx.copy(remixedBundles = on)
    }

    data class GingerIslandUnlocked(val on: Boolean) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = ctx.copy(gingerIslandUnlocked = on)
    }

    data class PlayerCount(val value: Int) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) =
            ctx.copy(playerCount = value.coerceIn(FarmSettingsModel.PLAYER_COUNT_RANGE))
    }

    data class PlayerCountStep(val up: Boolean) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext) = PlayerCount(ctx.playerCount + step(up)).applyTo(ctx)
    }

    /**
     * Pack [id] on or off for this farm (iOS `setPack`): the farm's stored list with [id] added or removed, without
     * repeats and sorted.
     */
    data class Pack(val id: String, val on: Boolean) : FarmSettingsChange {
        override fun applyTo(ctx: FarmContext): FarmContext {
            val ids = ctx.enabledPacks.toMutableSet()
            if (on) ids += id else ids -= id
            return ctx.copy(enabledPacks = ids.sorted())
        }
    }

    private companion object {
        fun step(up: Boolean): Int = if (up) 1 else -1
    }
}

/** The Farm plank's rows, in order (iOS `FarmSettingsViewModel.FarmRow`). */
enum class FarmSettingsRow { FARM_TYPE, ROUTE, REMIXED_BUNDLES, GINGER_ISLAND_UNLOCKED, PLAYER_COUNT }

/**
 * What the Farm Settings screen draws: the current farm ([farmId], its display name [farmName], its [context]), the
 * packs it may turn on ([packs], installed and visible, ASV-408), the Farm plank's rows ([farmRows]) and the farm's
 * co-op roster ([players], host first, ASV-406). [players] is empty only when the model has no co-op service (iOS
 * `showsCoopSection == false`); in the app the roster always holds at least the host, so the Co-op plank always shows
 * (`AppShellCoordinator.swift:2031`).
 */
data class FarmSettingsState(
    val farmId: Long,
    val farmName: String,
    val context: FarmContext,
    val packs: List<ContentPack>,
    val players: List<PlayerRecord> = emptyList(),
) {
    val farmRows: List<FarmSettingsRow> get() = FarmSettingsModel.farmRows(players.size)

    /** iOS `showsCoopSection`: the Co-op plank shows (the model has a roster). */
    val showsCoop: Boolean get() = players.isNotEmpty()

    /** iOS `canAddPlayer`: "Add Player" is offered below the game's 8-player limit. */
    val canAddPlayer: Boolean get() = showsCoop && CoopPlayerCount.canAdd(players.size)

    /** iOS `duplicateWarning`: a hand-added player named like an imported one, with what to do; null when none. */
    val duplicateWarning: String? get() = FarmSettingsModel.duplicateWarning(players)

    /** iOS `isPackOn`: [id] is in the farm's stored list. */
    fun isPackOn(id: String): Boolean = id in context.enabledPacks
}

/**
 * Farm Settings' model (ASV-403; iOS `FarmSettingsViewModel`, `Packages/FarmCreationFeature/Sources/
 * FarmCreationFeature/FarmSettingsViewModel.swift` at `034ccf35`).
 *
 * [state] follows the current farm ([FarmStore.currentFarm]): a write's own context change only moves the state (no
 * source is rebuilt, LANES rule 3), and a farm switch or another screen's edit shows at once (iOS `reload()` on
 * appear). It starts with its first collector ([SharingStarted.Lazily]); null until the farm and the packs are read.
 *
 * Every write ([set], [setPack]) is a [launchEdit] write on [scope] (A13), saved at once (iOS `set`). It goes to the
 * current farm, read fresh when the tap lands, and only through `FarmStore.updateContext(farmId) { ctx -> … }` (LANES
 * rule 13): the change is applied to the `ctx` that transaction hands it, never to the context the screen drew. A
 * change that leaves the current farm's context as it is writes nothing (iOS `guard updated != context`).
 *
 * ASV-406, the Co-op section (iOS SVG-542): [state]'s [FarmSettingsState.players] follow [coop]'s roster of the current
 * farm, keyed on the farm id (`distinctUntilChanged`, LANES rule 3). [addPlayer], [renamePlayer] and [removePlayer] are
 * [launchEdit] writes through [CoopPlayers] (ASV-405), which decides from the roster read inside its process-wide lock
 * and stores the farm's `playerCount` through `FarmStore.updateContext` (rule 13). A refused write sets [rosterError]
 * to iOS's message; a write that goes through clears it. No roster write sets a progress completion flag (no check-off).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FarmSettingsModel(
    private val store: FarmStore,
    installedPacks: suspend () -> List<ContentPack>,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** The co-op players service; null = no Co-op section (iOS `coop: nil`). The app always passes one. */
    private val coop: CoopPlayers? = null,
) {
    /** The current farm's roster, tagged with the farm it was read for, so a switch never shows another farm's. */
    private val roster: Flow<Pair<Long?, List<PlayerRecord>>> =
        store.currentFarm().map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
            if (id == null || coop == null) flowOf(id to emptyList()) else coop.players(id).map { id to it }
        }

    val state: StateFlow<FarmSettingsState?> =
        combine(store.currentFarm(), roster, flow { emit(installedPacks()) }) { farm, (rosterFarm, players), packs ->
            farm?.takeIf { it.id == rosterFarm }
                ?.let { FarmSettingsState(it.id, it.displayName, it.context, packs, players) }
        }.stateIn(scope, SharingStarted.Lazily, null)

    private val rosterErrorState = MutableStateFlow<String?>(null)

    /** iOS `rosterError`: why the last roster write was refused, for the "Couldn't change the players" alert. */
    val rosterError: StateFlow<String?> = rosterErrorState.asStateFlow()

    /** The error alert's OK: clears [rosterError]. */
    fun dismissRosterError() {
        rosterErrorState.value = null
    }

    /** Saves [change] on the current farm. The returned job ends when it is stored (or found to change nothing). */
    fun set(change: FarmSettingsChange): Job = scope.launchEdit { write(change) }

    /** Turns pack [id] on or off for the current farm (iOS `setPack`): the stored list stays sorted, without repeats. */
    fun setPack(id: String, on: Boolean): Job = set(FarmSettingsChange.Pack(id, on))

    /**
     * iOS `addPlayer(named:)`: a farmhand named [name] (trimmed) on the current farm, unless the roster is already at
     * the game's limit ([CoopPlayerCount.canAdd]; nothing written, no error, as iOS's `guard canAddPlayer`). The
     * limit is checked on a roster read inside farm [addLockFor]'s lock, held across the add, so two adds at 7 players
     * from two screens stop at 8 ([CoopPlayers]' own lock checks only its 64-row cap).
     */
    fun addPlayer(name: String): Job = rosterEdit { farmId, coop ->
        addLockFor(farmId).withLock {
            val players = CoopRoster.players(farmId, store.rows(farmId, CoopRoster.DOMAIN)).size
            if (CoopPlayerCount.canAdd(players)) coop.addPlayer(farmId, name)
        }
    }

    /** iOS `renamePlayer(id:to:)`: player [id] (the host too) renamed to [name], trimmed; the count is unchanged. */
    fun renamePlayer(id: String, name: String): Job = rosterEdit { farmId, coop -> coop.renamePlayer(farmId, id, name) }

    /** iOS `removePlayer(id:)`: farmhand [id] and their progress on this farm deleted; the host is refused. */
    fun removePlayer(id: String): Job = rosterEdit { farmId, coop -> coop.removePlayer(farmId, id) }

    /**
     * iOS `reload()`'s count rule, run when the page appears: players a save import or another device wrote straight
     * into the roster rows are counted ([CoopPlayerCount.playerCount] with no `before`: with more than one player the
     * count is the roster's size, clamped to 8; a single-player farm keeps its own). Decided inside the farm-row
     * transaction from the `ctx` it hands over and the roster rows read on its connection (LANES rule 13); a count
     * already right writes nothing, so loading a single-player farm never writes.
     */
    fun reload(): Job = scope.launchEdit {
        if (coop == null) return@launchEdit
        withContext(io) {
            val farm = store.currentFarm().first() ?: return@withContext
            val players = CoopRoster.players(farm.id, store.rows(farm.id, CoopRoster.DOMAIN)).size
            if (CoopPlayerCount.playerCount(players, null, farm.context.playerCount) == farm.context.playerCount) {
                return@withContext
            }
            store.updateContext(farm.id) { ctx ->
                // Blocking, on the transaction's connection: the roster as committed, the count from this ctx.
                val now = CoopRoster.players(farm.id, store.rowsNow(farm.id, CoopRoster.DOMAIN)).size
                ctx.copy(playerCount = CoopPlayerCount.playerCount(now, null, ctx.playerCount))
            }
        }
    }

    /**
     * One roster write on the current farm, read fresh when the tap lands, through [coop] on [io]: a refusal
     * ([CoopWriteException]) sets [rosterError] to iOS's message, any other failure to iOS's default
     * ([UNSAVED_MESSAGE]); a write that goes through clears it.
     */
    private fun rosterEdit(write: suspend (farmId: Long, coop: CoopPlayers) -> Unit): Job = scope.launchEdit {
        val coop = coop ?: return@launchEdit
        withContext(io) {
            try {
                val farm = store.currentFarm().first() ?: return@withContext
                write(farm.id, coop)
                rosterErrorState.value = null
            } catch (e: CoopWriteException) {
                rosterErrorState.value = message(e.error)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Any other failure (a database error): iOS's default message, never a crash.
                rosterErrorState.value = UNSAVED_MESSAGE
            }
        }
    }

    /** The read and the write run on [io], start to end: nothing waits on the main thread between them. */
    private suspend fun write(change: FarmSettingsChange) = withContext(io) {
        val farm = store.currentFarm().first() ?: return@withContext
        // iOS `guard updated != context`: a no-op on the farm as stored now writes nothing.
        if (change.applyTo(farm.context) == farm.context) return@withContext
        store.updateContext(farm.id) { ctx -> change.applyTo(ctx) }
    }

    companion object {
        /** iOS `dayRange`. */
        val DAY_RANGE: IntRange = 1..28

        /** iOS `yearRange`: the stepper's cap; `FarmContext.clamped()` keeps only `year ≥ 1`, as iOS's does. */
        val YEAR_RANGE: IntRange = 1..99_999

        /** iOS `playerCountRange`. */
        val PLAYER_COUNT_RANGE: IntRange = 1..8

        private val addLocks = ConcurrentHashMap<Long, Mutex>()

        /**
         * Farm [farmId]'s hand-add lock: process-wide (two Farm Settings pages on two tabs share it), taken before
         * [CoopPlayers]' roster lock and never inside it.
         */
        internal fun addLockFor(farmId: Long): Mutex = addLocks.computeIfAbsent(farmId) { Mutex() }

        /** iOS `farmRows`: the Players stepper only while the farm has at most one player (`CoopPlayerCount`). */
        fun farmRows(players: Int): List<FarmSettingsRow> {
            val rows = listOf(
                FarmSettingsRow.FARM_TYPE,
                FarmSettingsRow.ROUTE,
                FarmSettingsRow.REMIXED_BUNDLES,
                FarmSettingsRow.GINGER_ISLAND_UNLOCKED,
            )
            return if (CoopPlayerCount.showsStepper(players)) rows + FarmSettingsRow.PLAYER_COUNT else rows
        }

        /**
         * iOS `duplicateWarning` (466 gate N2(a), a warning, not a merge): each hand-added player whose name
         * (case-insensitive, as displayed) is also an imported farmhand's, listed with what to do; null when none.
         */
        fun duplicateWarning(players: List<PlayerRecord>): String? {
            val imported = players.filter { !it.isHost && !it.isHandAdded }.map { it.displayName.lowercase() }.toSet()
            val names = players.filter { it.isHandAdded && it.displayName.lowercase() in imported }.map { it.displayName }
            if (names.isEmpty()) return null
            return tr(
                "%@ is listed twice: once added here and once from a save import. Players added here are never matched to a save, so keep the one from the save and remove the other.",
                names.joinToString(", "),
            )
        }

        /** iOS `message(for:)`: the error alert's text for a refused roster write. */
        fun message(error: CoopRoster.WriteError): String = when (error) {
            CoopRoster.WriteError.FULL -> tr("This farm can't take another player.")
            CoopRoster.WriteError.REMOVING_HOST -> tr("The host can't be removed.")
            CoopRoster.WriteError.UNKNOWN_ID -> tr("That player is no longer on this farm.")
            else -> UNSAVED_MESSAGE
        }

        /** iOS `message(for:)`'s default: a roster write that failed for any other reason. */
        val UNSAVED_MESSAGE: String get() = tr("That change couldn't be saved.")
    }
}
