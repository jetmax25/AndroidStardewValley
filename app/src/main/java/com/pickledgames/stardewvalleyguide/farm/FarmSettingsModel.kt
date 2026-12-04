package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.guidedata.ContentPack
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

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
 * packs it may turn on ([packs], installed and visible, ASV-408), and the Farm plank's rows ([farmRows]).
 * [players] is the farm's roster size: the host alone until ASV-406 reads the co-op roster.
 */
data class FarmSettingsState(
    val farmId: Long,
    val farmName: String,
    val context: FarmContext,
    val packs: List<ContentPack>,
    val players: Int = 1,
) {
    val farmRows: List<FarmSettingsRow> get() = FarmSettingsModel.farmRows(players)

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
 */
class FarmSettingsModel(
    private val store: FarmStore,
    installedPacks: suspend () -> List<ContentPack>,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    val state: StateFlow<FarmSettingsState?> =
        combine(store.currentFarm(), flow { emit(installedPacks()) }) { farm, packs ->
            farm?.let { FarmSettingsState(it.id, it.displayName, it.context, packs) }
        }.stateIn(scope, SharingStarted.Lazily, null)

    /** Saves [change] on the current farm. The returned job ends when it is stored (or found to change nothing). */
    fun set(change: FarmSettingsChange): Job = scope.launchEdit { write(change) }

    /** Turns pack [id] on or off for the current farm (iOS `setPack`): the stored list stays sorted, without repeats. */
    fun setPack(id: String, on: Boolean): Job = set(FarmSettingsChange.Pack(id, on))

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
    }
}
