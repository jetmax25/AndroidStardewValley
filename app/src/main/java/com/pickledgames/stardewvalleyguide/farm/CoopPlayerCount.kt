package com.pickledgames.stardewvalleyguide.farm

/**
 * The farm's `playerCount` (1…8, [FarmContext]) on a co-op farm: iOS `CoopPlayerCount`
 * (`Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift` at `034ccf35`). With more than one player on the roster,
 * `playerCount` is the roster's size and the settings stepper is hidden; a single-player farm keeps its stepper and
 * whatever it set.
 */
object CoopPlayerCount {
    /**
     * The game's player limit in 1.6: the host and up to 7 farmhands, 8 in all. The stored `playerCount` clamps to it,
     * so a farm imported with more players reads 8 and the add button stops there.
     */
    const val GAME_LIMIT = 8

    /** Whether settings shows the player-count stepper: only for a farm with one player on its roster. */
    fun showsStepper(players: Int): Boolean = players <= 1

    /**
     * The `playerCount` for a roster of [players] that had [before], given the stored [current]: the roster's size
     * (clamped to [GAME_LIMIT]) while there is more than one player; 1 when a remove takes the farm back to one player;
     * otherwise [current] (a single-player farm's stepper value is its own).
     */
    fun playerCount(players: Int, before: Int? = null, current: Int): Int {
        if (players > 1) return minOf(players, GAME_LIMIT)
        if (before != null && before > 1) return 1
        return current
    }

    /** Whether another player may be added by hand: below the game's limit (an import may go past it). */
    fun canAdd(players: Int): Boolean = players < GAME_LIMIT
}
