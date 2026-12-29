package com.pickledgames.stardewvalleyguide.feedback

import android.content.Context

/** Debug builds send only to a local emulator, which asks for no proof, and hold no Firebase. */
object FeedbackProofFactory {
    @Suppress("UNUSED_PARAMETER")
    fun create(context: Context): FeedbackProof = FeedbackProof { emptyMap() }
}
