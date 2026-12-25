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
    /**
     * Non-null while the saved data cannot be opened (ASV-700): the choice is kept there instead, since the farm ids it
     * is keyed on are throwaway ones.
     */
    private val unsaved: () -> MutableMap<Long, String>? = { null },
) {

    /** The stored player when it is in [roster], else the host ([roster]'s host, or the derived one). */
    fun activePlayerId(farmId: Long, roster: List<PlayerRecord>): String {
        val stored = storedPlayerId(farmId)
        if (stored != null && roster.any { it.id == stored }) return stored
        return roster.firstOrNull { it.isHost }?.id ?: PlayerRecord.hostId(farmId)
    }

    /** The id stored for farm [farmId], whether or not it is still on the roster (null = none stored, the host). */
    fun storedPlayerId(farmId: Long): String? {
        val kept = unsaved() ?: return preferences.getString(key(farmId), null)
        return kept[farmId]
    }

    /** Stores [id] as the viewed player of farm [farmId]; null clears it (back to the host). */
    fun set(farmId: Long, id: String?) {
        val kept = unsaved()
        if (kept != null) {
            if (id != null) kept[farmId] = id else kept.remove(farmId)
            return
        }
        val editor = preferences.edit()
        if (id != null) editor.putString(key(farmId), id) else editor.remove(key(farmId))
        editor.apply()
    }

    companion object {
        /** The key for one farm: `coop.activePlayerId.` + the farm id. Persisted: never change it. */
        fun key(farmId: Long): String = "coop.activePlayerId.$farmId"
    }
}
