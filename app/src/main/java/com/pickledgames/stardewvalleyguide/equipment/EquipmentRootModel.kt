package com.pickledgames.stardewvalleyguide.equipment

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Where a root row goes (iOS `EquipmentFeatureFactory.Destination`). The screen (ASV-315) turns it into a route: a
 * collection is `equipment/list/<raw>` ([EquipmentCollection.raw]), the comparison `equipment/compare`.
 */
sealed interface EquipmentDestination {
    data class Collection(val collection: EquipmentCollection) : EquipmentDestination

    data object Comparison : EquipmentDestination
}

/** One root row (iOS `EquipmentRootViewModel.Row`). */
data class EquipmentRootRow(
    val destination: EquipmentDestination,
    /** The stable English name: the row's identity and test tag (`equipment.root.<key>`), never localized (R51). */
    val key: String,
    val title: String,
    /** "3 / 62 owned"; null for the comparison. */
    val subtitle: String?,
) {
    val id: String get() = key
}

/** One snapshot of the root. */
data class EquipmentRootState(
    /** False until the farm's flags have been read once. */
    val isLoaded: Boolean = false,
    val rows: List<EquipmentRootRow> = emptyList(),
)

/**
 * The Equipment root (iOS `EquipmentRootViewModel`, `EquipmentViewModels.swift:9-48`): one row per collection with the
 * farm's "owned / total", then "Compare weapons" with no subtitle. Writes nothing. The counts follow the source's
 * flows, so they are fresh on every appearance and after a farm switch (iOS re-reads in `viewWillAppear` and on
 * `farmContextDidChange`, `EquipmentFeature.swift:137-177`).
 */
class EquipmentRootModel(
    private val source: EquipmentScreenSource,
    /** The screen's scope: the state is collected there. */
    scope: CoroutineScope,
) {
    /** Where the host pushes a row's screen. */
    var openDestination: ((EquipmentDestination) -> Unit)? = null

    val state: StateFlow<EquipmentRootState> =
        source.states()
            .map { EquipmentRootState(isLoaded = true, rows = rows(source.catalog, it.owned)) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, EquipmentRootState())

    /** A row's tap: its screen. Writes nothing. */
    fun open(row: EquipmentRootRow) {
        openDestination?.invoke(row.destination)
    }

    companion object {
        /**
         * The comparison row's title and its screen's bar title (iOS `WeaponComparisonViewModel.title`). ASV-314 owns
         * the comparison model; the root needs only these two words.
         */
        const val COMPARE_TITLE: String = "Compare weapons"

        /** The comparison row's key (`equipment.root.Compare weapons`): never localized (iOS SVG-538, R51). */
        const val COMPARE_KEY: String = "Compare weapons"

        /** The five collections in order, each "N / M owned", then the comparison (iOS `reload()`). */
        fun rows(catalog: EquipmentCatalog, owned: Set<String>): List<EquipmentRootRow> =
            EquipmentCollection.entries.map {
                EquipmentRootRow(EquipmentDestination.Collection(it), it.key, it.title, catalog.ownedLine(it, owned))
            } + EquipmentRootRow(EquipmentDestination.Comparison, COMPARE_KEY, COMPARE_TITLE, subtitle = null)
    }
}
