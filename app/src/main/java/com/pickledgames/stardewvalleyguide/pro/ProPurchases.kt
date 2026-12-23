package com.pickledgames.stardewvalleyguide.pro

import android.app.Activity
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** What a purchase screen needs (ASV-601). Whether the player has Pro is [ProEntitlement]'s to say. */
interface ProPurchases {

    /** Play's formatted price of the Pro product; null while unknown. */
    val price: StateFlow<String?>

    /** A purchase or restore is in flight. */
    val busy: StateFlow<Boolean>

    /** One-off outcomes; nothing is replayed to a later collector. */
    val events: SharedFlow<PurchaseEvent>

    fun buy(activity: Activity)

    fun restore()

    /** Asks Play for owned purchases and the price; false when Play could not be asked. */
    suspend fun refresh(): Boolean
}

sealed interface PurchaseEvent {
    object Purchased : PurchaseEvent
    object Pending : PurchaseEvent
    object Cancelled : PurchaseEvent
    data class Failed(val message: String?) : PurchaseEvent
    object Restored : PurchaseEvent
    object NothingToRestore : PurchaseEvent
    data class RestoreFailed(val message: String?) : PurchaseEvent
}
