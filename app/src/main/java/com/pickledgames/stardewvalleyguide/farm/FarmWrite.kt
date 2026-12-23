package com.pickledgames.stardewvalleyguide.farm

/**
 * What [FarmStore.writes] reports, after the write's transaction has committed (ASV-603). The check-off sound, the ad
 * quiet period and the review record follow it (iOS `CheckOffServices.swift` at `034ccf35`).
 */
sealed interface FarmWrite {

    /**
     * A check-off: a completion flag written through [FarmStore.setCompleted], [FarmStore.toggleCompleted] or
     * [FarmStore.toggleCompletedIf] with `checkOff` true, ticking or unticking.
     *
     * [playerId] is the player the row is stored under ([ProgressScope.HOST] for a shared domain). [checked] is the
     * flag as stored. [changed] compares it with the flag read in the same transaction: false when the write set what
     * was already stored (iOS then only opens the quiet period), except a to-do ticked over a set flag, which is a real
     * tick (iOS SVG-405). [completedMilestone] is true only for a check-on that newly completed its bundle.
     */
    data class CheckOff(
            val farmId: Long,
            val domain: String,
            val entityId: String,
            val playerId: String,
            val checked: Boolean,
            val changed: Boolean,
            val completedMilestone: Boolean
    ) : FarmWrite

    /** The user acted, with nothing checked off ([FarmStore.noteCheckOff]): only the ad quiet period counts it. */
    data object QuietOnly : FarmWrite

    /** A save import committed on farm [farmId] ([FarmStore.applyImport]). Never a check-off. */
    data class Imported(val farmId: Long) : FarmWrite
}
