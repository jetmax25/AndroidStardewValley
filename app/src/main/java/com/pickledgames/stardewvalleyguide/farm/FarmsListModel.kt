package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * The current farm's id, emitted again only when it changes (DECISIONS A14, LANES rule 3): a day change, a rename or a
 * Farm Settings edit of the same farm emits nothing. A farm switch, by the Farms list, a delete of the current farm or
 * any other writer of the selection, emits the new id once. The shell pops the other tabs on it (ASV-402, iOS
 * `farmDidSwitch`), and every screen group holder keys its source on it.
 */
fun FarmStore.currentFarmId(): Flow<Long?> = currentFarm().map { it?.id }.distinctUntilChanged()

/**
 * What the app shows for a farm type (iOS `GDFarmType.displayName`, `Farm.swift:31-41` at `034ccf35`): "Forest",
 * "Four Corners", "Beach", "Meadowlands"… Android's stored string ([FarmType.type]) is already that name, so the name
 * is the stored string.
 */
val FarmType.displayName: String get() = type

/**
 * One farm of the Farms list (iOS `FarmCreationListViewController.cellForRowAt`): [title] the farm's display name,
 * [typeLine] "<Type> Farm", with " · Current" on the current farm ([isCurrent]); [canDelete] false for the primary
 * farm (`FarmStore.canDelete`). [name] and [type] are what the editor starts from.
 */
data class FarmsListRow(
    val id: Long,
    val name: String,
    val type: FarmType,
    val title: String,
    val typeLine: String,
    val isCurrent: Boolean,
    val canDelete: Boolean,
)

/**
 * The Farms list and the farm editor's model (ASV-402; iOS `FarmCreationViewModel` over `SDFarmService`): the farms
 * from [FarmStore.farms] in iOS's order (by name, then by id: `SDFarmService.allSDFarms`, `($0.name, $0.key) <`), the
 * current one marked from [currentFarmId], and the four writes through ASV-401's API, each a [launchEdit] write on
 * [scope] (A13), so leaving the page never drops one half-way.
 *
 * Nothing here reports a switch: the shell follows [currentFarmId] itself, so a switch made here, a delete of the
 * current farm, or a switch made anywhere else pops the other tabs once, and a save (create or rename) never does
 * (iOS `FarmCreatorViewController.save`: "Neither branch changes the current farm").
 */
class FarmsListModel(private val store: FarmStore, private val scope: CoroutineScope) {

    /** The rows, null until the farms are first read. */
    val rows: StateFlow<List<FarmsListRow>?> =
        combine(store.farms(), store.currentFarmId()) { farms, currentId -> rows(farms, currentId) }
            .stateIn(scope, SharingStarted.Eagerly, null)

    private fun rows(farms: List<StoredFarm>, currentId: Long?): List<FarmsListRow> =
        farms.sortedWith(ORDER).map { farm ->
            val isCurrent = farm.id == currentId
            FarmsListRow(
                id = farm.id,
                name = farm.name,
                type = farm.context.farmType,
                title = farm.displayName,
                typeLine = typeLine(farm.context.farmType, isCurrent),
                isCurrent = isCurrent,
                canDelete = store.canDelete(farm.id, farms),
            )
        }

    /**
     * Makes farm [id] the current farm (iOS `switchTo`). Switching to the current farm writes nothing
     * ([FarmStore.selectFarm] reads the selection fresh under its lock), so nothing pops.
     */
    fun switchTo(id: Long): Job = scope.launchEdit { store.selectFarm(id) }

    /**
     * Deletes farm [id] with no confirmation (iOS `commit editingStyle: .delete`); the primary farm is refused
     * ([FarmStore.deleteFarm]). Deleting the current farm moves the selection, which is a switch.
     */
    fun delete(id: Long): Job = scope.launchEdit { store.deleteFarm(id) }

    /**
     * The editor's Submit (iOS `FarmCreatorViewController.save`): [id] null adds a farm named [name] of [type]
     * ([FarmStore.createFarm]), else saves farm [id]'s name and type ([FarmStore.updateFarm]). The name is stored as
     * typed, blank included ("Unnamed Farm" on screen). Never a switch.
     */
    fun save(id: Long?, name: String, type: FarmType): Job = scope.launchEdit {
        if (id == null) store.createFarm(name, type) else store.updateFarm(id, name, type)
    }

    companion object {
        /** The type line's mark on the current farm (iOS `currentMark`). */
        val CURRENT: String get() = tr("Current")

        /** iOS `typeLine(for:isCurrent:)`: "Standard Farm", "Four Corners Farm · Current". */
        fun typeLine(type: FarmType, isCurrent: Boolean): String {
            val line = tr("%@ Farm", tr(type.displayName))
            return if (isCurrent) "$line · $CURRENT" else line
        }

        /** iOS's farm order: by name (binary, not localised), then by id for two farms of one name. */
        val ORDER: Comparator<StoredFarm> = compareBy<StoredFarm> { it.name }.thenBy { it.id }
    }
}
