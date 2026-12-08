package com.pickledgames.stardewvalleyguide.checklists

import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

/**
 * A co-op farm for a checklist test (ASV-412): a real [CoopPlayers] over [store], so a write asks it for the viewed
 * player at write time as the app does ([ChecklistPlayer.forWrite]), never a player id the test hands the model.
 * [preferences] hold the viewed player (`coop.activePlayerId.<farmId>`); clear them between tests.
 */
class CoopTestPlayers(store: FarmStore, preferences: SharedPreferences, scope: CoroutineScope) {
    val coop = CoopPlayers(store, ActivePlayerPreference(preferences), scope)

    /** Adds farmhand [id] (named [name]) to farm [farmId]'s roster. */
    fun add(farmId: Long, id: String, name: String = "Sam"): PlayerRecord = runBlocking {
        PlayerRecord(id = id, name = name).also { coop.addPlayer(farmId, it) }
    }

    /** Views player [id] of farm [farmId] on this device (the host by its record id, [PlayerRecord.hostId]). */
    fun view(farmId: Long, id: String) {
        check(runBlocking { coop.setViewedPlayer(farmId, id) }) { "$id is not on farm $farmId's roster" }
    }

    /** The checklist player of farm [farmId]: reads key on its viewed player, writes ask [coop] when they run. */
    @Suppress("UNUSED_PARAMETER")
    fun player(farmId: Long): ChecklistPlayer = ChecklistPlayer(coop)

    /** Adds farmhand [id] to farm [farmId], views them, and returns [player]. */
    fun farmhandViewed(farmId: Long, id: String, name: String = "Sam"): ChecklistPlayer {
        add(farmId, id, name)
        view(farmId, id)
        return player(farmId)
    }
}
