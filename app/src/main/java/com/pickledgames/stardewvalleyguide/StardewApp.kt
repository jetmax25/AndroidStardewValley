package com.pickledgames.stardewvalleyguide

import kotlin.concurrent.thread
import androidx.annotation.VisibleForTesting
import android.app.Application
import android.content.res.Configuration
import android.util.Log
import com.facebook.drawee.backends.pipeline.Fresco
import com.google.android.gms.ads.MobileAds
import com.jakewharton.threetenabp.AndroidThreeTen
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
import dagger.android.AndroidInjector
import dagger.android.DispatchingAndroidInjector
import dagger.android.HasAndroidInjector
import javax.inject.Inject

open class StardewApp : Application(), HasAndroidInjector, AdSdkProvider {

    @Inject lateinit var androidInjector : DispatchingAndroidInjector<Any>
    val component: AppComponent by lazy {
        DaggerAppComponent
                .builder()
                .appModule(AppModule(this))
                .databaseModule(DatabaseModule())
                .repositoryModule(RepositoryModule())
                .build()
    }

    override fun onCreate() {
        super.onCreate()
        // First: widgets, reminders and receivers draw text in a process with no activity (ASV-660).
        L10n.install(this)
        // A process started by a language change keeps the channel's old name until something posts.
        renameReminderChannel()
        component.inject(this)
        registerDailyDomains()
        AndroidThreeTen.init(this)
        Fresco.initialize(this)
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

    /**
     * Starts the Google Mobile Ads SDK, for the old screens: `MainActivity` calls it for a free player only. The new
     * shell starts it behind consent (`ads/AdHost.kt`, ASV-605).
     */
    fun startAdsSdk() {
        initializeAds()
    }

    /** What [startAdsSdk] does. Open so a Robolectric test application can record the call without the real SDK. */
    protected open fun initializeAds() {
        MobileAds.initialize(this) {}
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

    override fun androidInjector(): AndroidInjector<Any> {
        return androidInjector
    }

    companion object {
        const val PREFS = "PREFS"
    }
}
