package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Farm animals in global search: one [SearchKind.ANIMAL] entity per farm-animal type, id `animal:<id>`, its minimum
 * building as the subtitle, no item. Pets are not indexed. Port of iOS `AnimalSearchProvider` (`Packages/
 * AnimalsFeature/Sources/AnimalsFeature/AnimalSearchProvider.swift` at `034ccf35`). The tables are read only when
 * search reads the entities.
 */
class AnimalSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> =
        entities(guideData.animalRows(), guideData.animalBuildingRows())

    companion object {
        const val ID_PREFIX = "animal:"

        /** The subtitle is the building's name, or its raw id when no building has it (as iOS). */
        internal fun entities(animals: List<AnimalRow>, buildings: List<AnimalBuildingRow>): List<SearchEntity> {
            // The first building with an id wins (iOS `uniquingKeysWith: { first, _ in first }`).
            val names = HashMap<String, String>()
            for (building in buildings) names.putIfAbsent(building.id, building.name)
            return animals.map { animal ->
                SearchEntity(
                    ID_PREFIX + animal.id, SearchKind.ANIMAL, animal.name,
                    names[animal.buildingId] ?: animal.buildingId, listOf("Animal"), null,
                )
            }
        }

        /** The animal id a result's entity id names, or null for another kind's. */
        fun animalId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
