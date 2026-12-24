package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.DrawnText
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Monsters in global search: one [SearchKind.MONSTER] entity per monster, id `monster:<id>`, the monster's areas as
 * the subtitle, no item. Port of iOS `MonsterSearchProvider` (`Packages/MonstersFeature/Sources/MonstersFeature/
 * MonsterSearchProvider.swift` at `034ccf35`). The table is read only when search reads the entities.
 */
class MonsterSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> = entities(guideData.monsterRows())

    companion object {
        const val ID_PREFIX = "monster:"

        /**
         * iOS `MonsterText.areaName` (`MonsterText.swift:11-20`), keyed by `GDMonster.Area` raw value in the enum's
         * order. `other` reads "Elsewhere" (iOS SVG-217).
         */
        internal val AREAS: Map<String, String> = linkedMapOf(
            "mines" to L("The Mines"),
            "skullCavern" to L("Skull Cavern"),
            "volcano" to L("Volcano Dungeon"),
            "quarryMine" to "Quarry Mine",
            "bugLair" to "Mutant Bug Lair",
            "other" to L("Elsewhere"),
        )

        internal fun entities(monsters: List<MonsterRow>): List<SearchEntity> = monsters.map { monster ->
            SearchEntity(
                ID_PREFIX + monster.id, SearchKind.MONSTER, monster.name, areas(monster), listOf("Monster"), null,
                drawnSubtitle = DrawnText.Joined(
                    areaNames(monster).map { (area, name) -> if (area in LEFT_ENGLISH) name else DrawnText.Key(name) },
                    ", ",
                ),
            )
        }

        /** iOS `MonsterText.areas(of:)` (`MonsterText.swift:43-46`): each area once, in the areas' order. */
        internal fun areas(monster: MonsterRow): String = areaNames(monster).values.joinToString(", ")

        private fun areaNames(monster: MonsterRow): Map<String, String> =
            AREAS.filterKeys { area -> monster.locations.any { it.area == area } }

        /** The areas iOS draws in English (`MonsterText.swift:17-18`). */
        private val LEFT_ENGLISH = setOf("quarryMine", "bugLair")

        /** The monster id a result's entity id names, or null for another kind's. */
        fun monsterId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
