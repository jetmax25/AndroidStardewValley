package com.pickledgames.stardewvalleyguide

import com.pickledgames.stardewvalleyguide.feedback.FeedbackHost
import com.pickledgames.stardewvalleyguide.feedback.FeedbackInbox
import com.pickledgames.stardewvalleyguide.feedback.FeedbackProofFactory
import com.pickledgames.stardewvalleyguide.feedback.FeedbackSender
import com.pickledgames.stardewvalleyguide.feedback.FirestoreFeedbackSender
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.usage.UsageLog
import kotlin.concurrent.thread
import androidx.annotation.VisibleForTesting
import android.app.Application
import android.content.res.Configuration
import android.util.Log
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.AdSdkProvider
import com.pickledgames.stardewvalleyguide.ads.GmsAdSdk
import com.pickledgames.stardewvalleyguide.dagger.*
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.reminders.ReminderScheduler
import com.pickledgames.stardewvalleyguide.review.PlayReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import com.pickledgames.stardewvalleyguide.widgets.WidgetRefresher

open class StardewApp : Application(), AdSdkProvider, FeedbackHost {

    val component: AppComponent by lazy {
        DaggerAppComponent
                .builder()
                .appModule(AppModule(this))
                .databaseModule(DatabaseModule())
                .build()
    }

    override fun onCreate() {
        super.onCreate()
        // First: widgets, reminders and receivers draw text in a process with no activity (ASV-660).
        L10n.install(this)
        // A process started by a language change keeps the channel's old name until something posts.
        renameReminderChannel()
        registerDailyDomains()
    }

    /** The device or per-app language changed while the process lives. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val before = L10n.language
        L10n.install(this)
        // Also here, not only in the manifest's receiver: whichever runs first redraws the widgets (ASV-668).
        if (L10n.language != before) WidgetRefresher.languageChanged(this)
        // Every time: the locale receiver may have installed the language first, which hides the change from here.
        renameReminderChannel()
    }

    /** The last channel rename started; a test waits for it. */
    @VisibleForTesting
    internal var channelRename: Thread? = null
        private set

    /** Off the main thread: the name waits for the catalog, which must not hold up a start (ASV-660). */
    private fun renameReminderChannel() {
        channelRename = thread(name = "channel-rename") {
            try {
                ReminderScheduler.renameChannel(this)
            } catch (e: Exception) {
                // Only the name: the old one stays, and the app goes on.
                Log.w("StardewApp", "channel rename", e)
            }
        }
    }

    private val gmsAdSdk by lazy { GmsAdSdk(this) }

    /** The consent and ads SDKs the new shell uses. Open so a Robolectric test application returns a fake. */
    override fun adSdk(): AdSdk = gmsAdSdk

    /**
     * Registers the daily-reset domains once per process, before anything can advance a farm day (ASV-121; iOS
     * registers in `AppShellCoordinator.init`). Open so a Robolectric test application can count the call.
     */
    protected open fun registerDailyDomains() {
        DailyDomainRegistrations.registerAll()
    }


    private val playReviewRequester by lazy { PlayReviewRequester(this) }

    /**
     * Play's in-app review (ASV-607), built when first asked for. Open so a Robolectric test application returns
     * `NoReviewRequester`.
     */
    open fun reviewRequester(): ReviewRequester = playReviewRequester

    private val firestoreFeedbackSender by lazy {
        val inbox = FeedbackInbox(BuildConfig.FEEDBACK_ENDPOINT, BuildConfig.FEEDBACK_PROJECT_ID, BuildConfig.FEEDBACK_API_KEY)
        FirestoreFeedbackSender(inbox, FeedbackProofFactory.create(this))
    }

    /** Sends the feedback form (ASV-713). */
    override fun feedbackSender(): FeedbackSender = firestoreFeedbackSender

    override val usageLog: UsageLog by lazy { UsageLog(AppSettings.create(this)::currentUsageTracking) }

    companion object {
        const val PREFS = "PREFS"
    }
}
