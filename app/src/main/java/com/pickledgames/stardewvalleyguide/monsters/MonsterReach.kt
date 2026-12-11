package com.pickledgames.stardewvalleyguide.monsters

import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideDomains
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Which areas a farm can reach (iOS `MonsterReach`, `MonstersProgress.swift:52-92` at `034ccf35`), the input of
 * "Not reached yet".
 *
 * - A Mines location is reached while its `floorMin` (default 1) is no deeper than [deepestFloor].
 * - A Volcano location is reached while Ginger Island is unlocked.
 * - Skull Cavern, the Quarry Mine, the Bug Lair and elsewhere are not modelled and count as reached.
 * - Dangerous mode is not read (iOS `:59-62`).
 */
data class MonsterReach(val deepestFloor: Int, val gingerIslandUnlocked: Boolean) {

    fun isReached(location: MonsterLocation): Boolean = when (location.area) {
        MonsterArea.MINES -> (location.floorMin ?: 1) <= deepestFloor
        MonsterArea.VOLCANO -> gingerIslandUnlocked
        MonsterArea.SKULL_CAVERN, MonsterArea.QUARRY_MINE, MonsterArea.BUG_LAIR, MonsterArea.OTHER -> true
    }

    /** "Not reached yet": the monster lives somewhere, and every place it lives is out of reach. */
    fun isNotReachedYet(monster: MonsterRow): Boolean =
        monster.locations.isNotEmpty() && monster.locations.none(::isReached)

    companion object {
        /**
         * The Cave Guide's `mines` domain (shared, `ProgressScope.swift:80`) and its int slot `deepestFloor`: the very
         * strings its writer, [MinesProgress] (ASV-562), stores under.
         */
        const val MINES_DOMAIN = CaveGuideDomains.MINES
        const val DEEPEST_FLOOR_ID = MinesProgress.DEEPEST_FLOOR_ID

        /**
         * Farm [farmId]'s reach as it changes: the deepest floor (absent or negative = 0) and the farm's Ginger Island
         * flag (iOS `init(store:farmContext:)`). A farm that is not stored reaches nothing modelled.
         */
        fun observe(store: FarmStore, farmId: Long): Flow<MonsterReach> = combine(
            store.progress(farmId, MINES_DOMAIN, ProgressScope.HOST)
                .map { maxOf(0, it[DEEPEST_FLOOR_ID]?.intValue ?: 0) },
            store.farms().map { farms -> farms.firstOrNull { it.id == farmId }?.context?.gingerIslandUnlocked ?: false },
        ) { deepest, island -> MonsterReach(deepest, island) }.distinctUntilChanged()
    }
}
