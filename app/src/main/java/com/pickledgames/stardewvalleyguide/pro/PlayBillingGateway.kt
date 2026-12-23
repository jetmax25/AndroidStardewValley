package com.pickledgames.stardewvalleyguide.pro

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** [BillingGateway] over Play Billing 9. */
class PlayBillingGateway(context: Context) : BillingGateway, BillingClientStateListener, PurchasesUpdatedListener {

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .setListener(this)
        .build()

    private var listener: BillingGateway.Listener? = null
    private val waiters = mutableListOf<(Boolean) -> Unit>()
    private var connecting = false
    private var reconnects = 0

    override val isReady: Boolean
        get() = client.isReady

    override fun setListener(listener: BillingGateway.Listener) {
        this.listener = listener
    }

    override suspend fun connect(): Boolean {
        if (client.isReady) return true
        return suspendCancellableCoroutine { continuation ->
            waiters += { ok -> if (continuation.isActive) continuation.resume(ok) }
            if (!connecting) {
                connecting = true
                reconnects = 0
                client.startConnection(this)
            }
        }
    }

    override fun onBillingSetupFinished(billingResult: BillingResult) {
        val ok = billingResult.responseCode == BillingResponseCode.OK
        finishConnecting(ok)
        if (ok) listener?.onConnected()
    }

    override fun onBillingServiceDisconnected() {
        if (reconnects < MAX_RECONNECTS) {
            reconnects++
            connecting = true
            client.startConnection(this)
        } else {
            finishConnecting(false)
        }
    }

    private fun finishConnecting(ok: Boolean) {
        connecting = false
        val waiting = waiters.toList()
        waiters.clear()
        waiting.forEach { it(ok) }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        listener?.onPurchasesUpdated(reply(result, purchases.orEmpty()))
    }

    override suspend fun queryPurchases(): BillingGateway.PurchasesReply = suspendCancellableCoroutine { continuation ->
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (continuation.isActive) continuation.resume(reply(result, purchases))
        }
    }

    override suspend fun queryPrice(productId: String): BillingGateway.PriceReply {
        val (result, product) = queryProduct(productId)
        return BillingGateway.PriceReply(result.responseCode, product?.oneTimePurchaseOfferDetails?.formattedPrice)
    }

    override suspend fun launch(activity: Activity, productId: String): BillingGateway.Reply {
        val (result, product) = queryProduct(productId)
        if (product == null) {
            val code = result.responseCode.takeIf { it != BillingResponseCode.OK } ?: BillingResponseCode.ITEM_UNAVAILABLE
            return BillingGateway.Reply(code, result.debugMessage.ifBlank { null })
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
        // Billing 8+ requires the backwards-compatible one-time offer token.
        product.oneTimePurchaseOfferDetails?.offerToken?.let { productParams.setOfferToken(it) }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams.build()))
            .build()
        val launched = client.launchBillingFlow(activity, params)
        return BillingGateway.Reply(launched.responseCode, launched.debugMessage.ifBlank { null })
    }

    override suspend fun acknowledge(token: String): Int = suspendCancellableCoroutine { continuation ->
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()
        client.acknowledgePurchase(params) { result ->
            Log.i(TAG, "Acknowledge response code: ${result.responseCode}")
            if (continuation.isActive) continuation.resume(result.responseCode)
        }
    }

    private suspend fun queryProduct(productId: String): Pair<BillingResult, ProductDetails?> =
        suspendCancellableCoroutine { continuation ->
            val product = QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
            val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
            client.queryProductDetailsAsync(params) { result, details ->
                if (continuation.isActive) {
                    continuation.resume(result to details.productDetailsList.firstOrNull { it.productId == productId })
                }
            }
        }

    private fun reply(result: BillingResult, purchases: List<Purchase>) = BillingGateway.PurchasesReply(
        result.responseCode,
        purchases.map { purchase ->
            BillingGateway.OwnedPurchase(
                products = purchase.products,
                state = when (purchase.purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> BillingGateway.State.PURCHASED
                    Purchase.PurchaseState.PENDING -> BillingGateway.State.PENDING
                    else -> BillingGateway.State.OTHER
                },
                token = purchase.purchaseToken,
                acknowledged = purchase.isAcknowledged,
            )
        },
        result.debugMessage.ifBlank { null },
    )

    private companion object {
        const val TAG = "PlayBillingGateway"
        const val MAX_RECONNECTS = 3
    }
}
