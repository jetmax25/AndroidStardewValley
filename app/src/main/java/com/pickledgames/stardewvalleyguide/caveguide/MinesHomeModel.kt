package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

// ASV-564: iOS `MinesViewModel` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViewModel.swift` at
// `034ccf35`) without the view, English word for word.

/** One snapshot of the Mines home: iOS `MinesViewModel`'s published values after `reload()`. */
data class MinesHomeState(
    /** False until the farm's Mines rows and its date have been read once (the screen draws its header alone). */
    val isLoaded: Boolean = false,
    val deepestFloor: Int = 0,
    val dangerousMode: Boolean = false,
    /** "The Mines open on Spring 5, Year 1"; null once they are open. */
    val closedBanner: String? = null,
    /** "Next elevator: floor 40 — 3 floors to go", or "Bottom reached". */
    val nextElevatorText: String = "",
    /** "37 / 120". */
    val progressText: String = "",
    val upcoming: List<MinesFloorRow> = emptyList(),
    /** "New area ahead: Frozen from floor 40"; null when the window stays in one band. */
    val newAreaWarning: String? = null,
    val gear: List<MinesHomeModel.GearLine> = emptyList(),
    /** The elevator picker's floors: 0 (the entrance), 5, 10 … 120. */
    val elevatorStops: List<Int> = emptyList(),
    /** The stop the picker shows: the deepest at or above [deepestFloor]. */
    val elevatorStart: Int = 0,
) {
    val maxFloor: Int get() = MinesState.MAX_FLOOR
    val progressFraction: Double get() = deepestFloor.toDouble() / MinesState.MAX_FLOOR
}

/**
 * Everything the Mines home shows, as text, read from farm [farmId]'s Mines progress and date (iOS `MinesViewModel`).
 *
 * [state] is one flow over [MinesProgress.observe] and the farm's row ([FarmStore.farms]): a write, a day advance or a
 * date edit re-emits it (iOS reloads after each write and on `farmContextDidChange`). The model is keyed on the farm id
 * (DECISIONS A13): a farm switch is a new model, as [MinesProgress] is. `mines` is shared, so the reads are the host's;
 * each write asks [player] at write time ([ChecklistPlayer.forWrite], A20). Writes are `suspend` (the screen runs them
 * through `launchEdit`) and land through the store's flow.
 *
 * Monster names are plain text when [showMonster] is null (iOS's optional `showMonster`).
 */
class MinesHomeModel(
    private val tables: CaveGuideTables,
    store: FarmStore,
    /** The farm whose Mines this home shows. */
    val farmId: Long,
    scope: CoroutineScope,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    player: ChecklistPlayer = ChecklistPlayer.HOST,
    /** Opens an item's detail (iOS `dependencies.openItem`). */
    openItem: (String) -> Unit,
    /** Opens a monster's page (iOS `dependencies.showMonster`); null: monster names are plain text. */
    showMonster: ((String) -> Unit)? = null,
) {
    private val itemOpener = openItem
    private val monsterShower = showMonster

    /** Where a "Browse" row opens (iOS `Destination`). */
    enum class Destination { FLOOR_BROWSER, TREASURE, RESOURCE_FINDER, PREP }

    /** One Guild category's line on the gear card (iOS `GearLine`). */
    data class GearLine(
        val category: GuildShopCategory,
        /** "Weapon: Steel Smallsword", or "Weapon: nothing yet". */
        val title: String,
        /** "Next unlocks at floor 45: Lava Katana", or "Nothing more to unlock". */
        val subtitle: String,
        val itemId: String?,
    ) {
        val id: String get() = category.raw
    }

    /** A "Browse" row: its title and where it opens. */
    data class BrowseRow(val title: String, val destination: Destination)

    private val progress = MinesProgress(store, farmId, player)
    private val rows = MinesFloorRowBuilder(tables, monstersOpen = monsterShower != null)

    /** The farm's date (the clamped context); the new-farm default for a farm the store does not hold. */
    private val farmContext = store.farms()
        .map { farms -> farms.firstOrNull { it.id == farmId }?.context ?: FarmContext.NEW_FARM_DEFAULT }
        .distinctUntilChanged()

    val state: StateFlow<MinesHomeState> = combine(progress.observe(), farmContext, ::state)
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, MinesHomeState())

    /** Whether monster names take a tap. */
    val monstersOpen: Boolean get() = monsterShower != null

    /** iOS `reload()`: the planner over this state, every published value from it. */
    private fun state(mines: MinesState, context: FarmContext): MinesHomeState {
        val planner = MinesPlanner(tables.mines.floors, tables.mines.guildShop, tables.mines.rules, mines)
        val state = planner.state
        val next = planner.nextElevator
        val open = tables.mines.rules?.openDate
        return MinesHomeState(
            isLoaded = true,
            deepestFloor = state.deepestFloor,
            dangerousMode = state.dangerousMode,
            closedBanner = if (planner.isOpen(context) || open == null) {
                null
            } else {
                tr("The Mines open on %@", MinesText.date(open.season, open.day, open.year))
            },
            nextElevatorText = if (next != null) MinesText.nextElevator(next, planner.floorsToNextElevator) else tr("Bottom reached"),
            progressText = "${state.deepestFloor} / ${MinesState.MAX_FLOOR}",
            upcoming = planner.upcomingFloors().map { rows.row(it, state.deepestFloor) },
            newAreaWarning = planner.bandChangeAhead()?.let {
                tr("New area ahead: %@ from floor %@", MinesText.bandName(it.to), it.floor)
            },
            gear = planner.recommendedGear.guild.map(::gearLine),
            elevatorStops = planner.elevatorStops,
            elevatorStart = planner.elevatorStart,
        )
    }

    private fun gearLine(recommendation: MinesPlanner.GearRecommendation): GearLine {
        val category = MinesText.categoryName(recommendation.category)
        val current = recommendation.current?.let { rows.name(it.itemId) } ?: tr("nothing yet")
        val next = recommendation.next?.let { tr("Next unlocks at floor %@: %@", it.unlockFloor, rows.name(it.itemId)) }
        return GearLine(
            category = recommendation.category,
            title = "$category: $current",
            subtitle = next ?: tr("Nothing more to unlock"),
            itemId = recommendation.current?.itemId,
        )
    }

    // Controls

    /** An edit (iOS writes it past the check-off wrapper): the stepper's value, clamped to 0…120 by [MinesProgress]. */
    suspend fun setDeepestFloor(floor: Int) {
        progress.setDeepestFloor(floor)
    }

    /**
     * An edit (iOS writes it past the check-off wrapper): +1 from the stored floor, read fresh under the per-farm lock
     * ([MinesProgress.stepDeepestFloor]), never from the floor the screen drew, so two quick taps step twice.
     */
    suspend fun stepUp() {
        progress.stepDeepestFloor(+1)
    }

    /** An edit (iOS writes it past the check-off wrapper): −1, as [stepUp]. */
    suspend fun stepDown() {
        progress.stepDeepestFloor(-1)
    }

    /** An edit (iOS writes it past the check-off wrapper): the "Jump to elevator" picker. */
    suspend fun jumpToElevator(floor: Int) = setDeepestFloor(floor)

    /** An edit (iOS writes it past the check-off wrapper): the Dangerous switch. */
    suspend fun setDangerousMode(on: Boolean) {
        progress.setDangerousMode(on)
    }

    // Taps

    fun openItem(id: String) {
        itemOpener(id)
    }

    /** A monster name: calls [showMonster] when the host wired it; otherwise the name is text. */
    fun showMonster(id: String) {
        monsterShower?.invoke(id)
    }

    /** One of a row's custom actions, as a screen reader or a tap on the icon would run it. */
    fun perform(action: MinesFloorRow.Action) {
        when (val target = action.target) {
            is MinesFloorRow.Action.Target.Item -> openItem(target.itemId)
            is MinesFloorRow.Action.Target.Monster -> showMonster(target.monsterId)
        }
    }

    companion object {
        /** iOS `screenName`. */
        val SCREEN_NAME: String get() = tr("The Mines")

        /**
         * The "Browse" rows on the Mines home, in order: each row's title (its screen's name, iOS `browseRows`) and
         * where it opens.
         */
        val BROWSE_ROWS: List<BrowseRow> get() = listOf(
            BrowseRow(tr("Floor browser"), Destination.FLOOR_BROWSER),
            BrowseRow(tr("Treasure"), Destination.TREASURE),
            BrowseRow(tr("Resource finder"), Destination.RESOURCE_FINDER),
            BrowseRow(tr("Prep checklist"), Destination.PREP),
        )
    }
}
