package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// ASV-511: what Shops reads of the Community Center. iOS reads it through the Community Center service
// (`AppShellCoordinator.swift:895-896` `ccRestored` / `bundleRooms`, `:903-908` `isCommunityCenterRestored` at
// `034ccf35`), whose rooms are the farm's stored standard bundles (`SDCommunityCenterService.swift:24-55`).

/**
 * The Community Center as Shops reads it: read only. Shops never toggles a bundle item, so there is no write here (and
 * no lock): the rooms are [CommunityCenterRooms.rooms] of the farm read as a standard farm. The Community Center
 * domains are shared in co-op ([com.pickledgames.stardewvalleyguide.farm.ProgressScope]), so no viewed player applies.
 */
class ShopsCenter(private val rooms: CommunityCenterRooms) {

    /**
     * The farm's standard rooms, following its check-offs: [CommunityCenterRooms.rooms] of [farm] with Remixed Bundles
     * off, whatever the farm's setting, as iOS's service holds the standard records (remixed picks are not counted,
     * gate G2 KnownLimit). Keyed on the farm's id only: its date and settings change nothing here.
     */
    fun standardRooms(farm: StoredFarm): Flow<List<CcRoom>> =
        rooms.rooms(farm.copy(context = farm.context.copy(remixedBundles = false)))

    /** Whether [farm]'s Community Center is restored ([isRestored] of its [standardRooms]), re-read on every check. */
    fun restored(farm: StoredFarm): Flow<Boolean> = standardRooms(farm).map(::isRestored).distinctUntilChanged()

    companion object {
        /** iOS `isCommunityCenterRestored`: there are bundles and every one is complete. */
        fun isRestored(rooms: List<CcRoom>): Boolean {
            val bundles = rooms.flatMap { it.bundles }
            return bundles.isNotEmpty() && bundles.all { it.isCompleted }
        }
    }
}
