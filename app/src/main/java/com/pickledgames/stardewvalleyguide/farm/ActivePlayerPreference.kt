package com.pickledgames.stardewvalleyguide.farm

import android.content.SharedPreferences

/**
 * The player this device views on a farm: iOS `ActivePlayerPreference`
 * (`Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift` at `034ccf35`). Device-local, never synced, so two
 * devices may view different players of one farm. Stored in [preferences] under [key] (`coop.activePlayerId.<farmId>`);
 * absent = the host.
 */
class ActivePlayerPreference(
    private val preferences: SharedPreferences,
    /** False while the saved data cannot be opened (ASV-700): the ids it would be keyed on are throwaway ones. */
    private val canWrite: () -> Boolean = { true },
) {

    /** The stored player when it is in [roster], else the host ([roster]'s host, or the derived one). */
    fun activePlayerId(farmId: Long, roster: List<PlayerRecord>): String {
        val stored = storedPlayerId(farmId)
        if (stored != null && roster.any { it.id == stored }) return stored
        return roster.firstOrNull { it.isHost }?.id ?: PlayerRecord.hostId(farmId)
    }

    /** The id stored for farm [farmId], whether or not it is still on the roster (null = none stored, the host). */
    fun storedPlayerId(farmId: Long): String? = preferences.getString(key(farmId), null)

    /** Stores [id] as the viewed player of farm [farmId]; null clears it (back to the host). */
    fun set(farmId: Long, id: String?) {
        if (!canWrite()) return
        val editor = preferences.edit()
        if (id != null) editor.putString(key(farmId), id) else editor.remove(key(farmId))
        editor.apply()
    }

    companion object {
        /** The key for one farm: `coop.activePlayerId.` + the farm id. Persisted: never change it. */
        fun key(farmId: Long): String = "coop.activePlayerId.$farmId"
    }
}
