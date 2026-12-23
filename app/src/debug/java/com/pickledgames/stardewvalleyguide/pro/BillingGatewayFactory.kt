package com.pickledgames.stardewvalleyguide.pro

import android.content.Context

/** Debug builds never talk to Google Play: the debug application id has no products there. */
object BillingGatewayFactory {
    fun create(context: Context): BillingGateway = FakeBillingGateway(context)
}
