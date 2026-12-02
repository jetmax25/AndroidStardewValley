package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Machines in global search: one [SearchKind.MACHINE] entity per machine, id `machine:<item id>`, its source as the
 * subtitle, no item (so the result opens the machine, not the item screen). Port of iOS `MachineSearchProvider`
 * (`Packages/ArtisanFeature/Sources/ArtisanFeature/MachineSearchProvider.swift` at `034ccf35`). The table is read
 * only when search reads the entities.
 */
class MachineSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> = entities(guideData.machineRows())

    companion object {
        const val ID_PREFIX = "machine:"

        internal fun entities(machines: List<MachineRow>): List<SearchEntity> = machines.map { machine ->
            SearchEntity(ID_PREFIX + machine.id, SearchKind.MACHINE, machine.name, machine.source.text, listOf("Machine"), null)
        }

        /** The machine's item id a result's entity id names, or null for another kind's. */
        fun machineId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
