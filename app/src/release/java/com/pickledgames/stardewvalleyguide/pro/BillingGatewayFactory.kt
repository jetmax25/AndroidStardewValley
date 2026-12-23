package com.pickledgames.stardewvalleyguide.pro

import android.content.Context

/** Release builds talk to Google Play. */
object BillingGatewayFactory {
    fun create(context: Context): BillingGateway = PlayBillingGateway(context)
}
