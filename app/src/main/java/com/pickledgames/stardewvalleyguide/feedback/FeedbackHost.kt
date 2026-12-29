package com.pickledgames.stardewvalleyguide.feedback

import com.pickledgames.stardewvalleyguide.usage.UsageLog

/** What has a [FeedbackSender] and the process's [UsageLog]: `StardewApp`. */
interface FeedbackHost {
    fun feedbackSender(): FeedbackSender

    /** The features used in this process (ASV-712), in memory only. */
    val usageLog: UsageLog
}
