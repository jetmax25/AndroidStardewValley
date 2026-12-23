package com.pickledgames.stardewvalleyguide.pro

import android.app.Activity

/**
 * The only surface that touches Google Play Billing (ASV-601): one-time products only. Response codes are
 * `BillingClient.BillingResponseCode` values. Release builds use [PlayBillingGateway], debug builds a fake
 * (`BillingGatewayFactory`), tests their own.
 */
interface BillingGateway {

    enum class State { PURCHASED, PENDING, OTHER }

    data class OwnedPurchase(
        val products: List<String>,
        val state: State,
        val token: String,
        val acknowledged: Boolean,
    )

    /** An owned-purchases query, or a purchase update. [message] is Play's debug message, when it gave one. */
    data class PurchasesReply(
        val responseCode: Int,
        val purchases: List<OwnedPurchase> = emptyList(),
        val message: String? = null,
    )

    data class PriceReply(val responseCode: Int, val price: String? = null)

    data class Reply(val responseCode: Int, val message: String? = null)

    interface Listener {
        /** A connection to Play was made, the first or a later one. */
        fun onConnected()

        fun onPurchasesUpdated(update: PurchasesReply)
    }

    /** True while Play can be asked without connecting first. */
    val isReady: Boolean

    fun setListener(listener: Listener)

    /** Connects if needed; true when Play can be asked. */
    suspend fun connect(): Boolean

    suspend fun queryPurchases(): PurchasesReply

    suspend fun queryPrice(productId: String): PriceReply

    /** Opens Play's purchase sheet. The result of an opened sheet arrives at [Listener.onPurchasesUpdated]. */
    suspend fun launch(activity: Activity, productId: String): Reply

    suspend fun acknowledge(token: String): Int

    /** The debug "toggle Pro" button: only the debug fake keeps anything to change. */
    fun onDebugToggle(isPro: Boolean) = Unit
}
