package com.pickledgames.stardewvalleyguide.feedback

import android.content.Context

object FeedbackProofFactory {
    fun create(context: Context): FeedbackProof = AppCheckProof(context.applicationContext)
}
