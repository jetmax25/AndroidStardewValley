package com.pickledgames.stardewvalleyguide.pro

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient.BillingResponseCode

/** A store that sells at once, for debug builds. What it "owns" is kept in its own preference file. */
class FakeBillingGateway(context: Context) : BillingGateway {

    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var listener: BillingGateway.Listener? = null

    override var isReady: Boolean = false
        private set

    override fun setListener(listener: BillingGateway.Listener) {
        this.listener = listener
    }

    override suspend fun connect(): Boolean {
        if (!isReady) {
            isReady = true
            listener?.onConnected()
        }
        return true
    }

    override suspend fun queryPurchases() = owned()

    override suspend fun queryPrice(productId: String) = BillingGateway.PriceReply(BillingResponseCode.OK, PRICE)

    override suspend fun launch(activity: Activity, productId: String): BillingGateway.Reply {
        setOwned(productId)
        listener?.onPurchasesUpdated(owned())
        return BillingGateway.Reply(BillingResponseCode.OK)
    }

    override suspend fun acknowledge(token: String) = BillingResponseCode.OK

    override fun onDebugToggle(isPro: Boolean) = setOwned(if (isPro) "pro_update" else null)

    private fun setOwned(productId: String?) {
        preferences.edit().putString(KEY_OWNED, productId).apply()
    }

    private fun owned(): BillingGateway.PurchasesReply {
        val product = preferences.getString(KEY_OWNED, null)
        val purchases = listOfNotNull(product).map {
            BillingGateway.OwnedPurchase(listOf(it), BillingGateway.State.PURCHASED, "fake-$it", acknowledged = true)
        }
        return BillingGateway.PurchasesReply(BillingResponseCode.OK, purchases)
    }

    private companion object {
        const val PREFS_NAME = "fake_billing"
        const val KEY_OWNED = "owned"
        const val PRICE = "$0.00 (test)"
    }
}
