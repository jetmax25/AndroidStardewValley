package com.pickledgames.stardewvalleyguide.ads

import android.app.Activity
import android.view.View
import kotlinx.coroutines.CompletableDeferred

/** Every outside effect of the ad code, recorded. Nothing here touches UMP or the ads SDK. */
class FakeAdSdk : AdSdk {
    /** The calls in order. */
    val calls = mutableListOf<String>()

    /** Each of these, when set, holds its call until completed. */
    var updateGate: CompletableDeferred<Unit>? = null
    var formGate: CompletableDeferred<Unit>? = null
    var initializeGate: CompletableDeferred<Unit>? = null

    var updateError: Throwable? = null
    var formError: Throwable? = null
    var requestable = true
    var broken = false

    override var privacyOptionsRequired = false

    /** The privacy forms shown and not yet closed, oldest first: run one to close it. */
    val privacyForms = mutableListOf<(Throwable?) -> Unit>()
    val privacyThreads = mutableListOf<Thread>()

    val debugEeaAsked = mutableListOf<Boolean>()
    val banners = mutableListOf<FakeBanner>()

    override suspend fun updateConsentInfo(activity: Activity, debugEea: Boolean): Throwable? {
        calls += UPDATE
        debugEeaAsked += debugEea
        check(!broken) { "no SDK" }
        updateGate?.await()
        return updateError
    }

    override suspend fun showConsentFormIfRequired(activity: Activity): Throwable? {
        calls += FORM
        formGate?.await()
        return formError
    }

    override fun canRequestAds(): Boolean = requestable

    override fun showPrivacyOptionsForm(activity: Activity, completion: (Throwable?) -> Unit) {
        calls += PRIVACY
        privacyThreads += Thread.currentThread()
        check(!broken) { "no SDK" }
        privacyForms += completion
    }

    override suspend fun initialize() {
        calls += INITIALIZE
        initializeGate?.await()
    }

    /** The interstitials asked for, in order, apart from [calls]. */
    val interstitialLoads = mutableListOf<FakeInterstitialLoad>()

    /** The interstitials that arrived, in order. */
    val interstitials = mutableListOf<FakeInterstitial>()

    /** When true, each load is answered at once with an ad. */
    var fillsInterstitials = false

    override fun loadInterstitial(unitId: String, onResult: (Interstitial?) -> Unit) {
        val load = FakeInterstitialLoad(unitId) { ad ->
            ad?.let(interstitials::add)
            onResult(ad)
        }
        interstitialLoads += load
        if (fillsInterstitials) load.arrive()
    }

    override fun banner(activity: Activity, unitId: String, widthDp: Int): AdBanner {
        calls += BANNER
        return FakeBanner(View(activity), unitId, widthDp).also { banners += it }
    }

    companion object {
        const val UPDATE = "update"
        const val FORM = "form"
        const val INITIALIZE = "initialize"
        const val BANNER = "banner"
        const val PRIVACY = "privacy"
    }
}

class FakeBanner(override val view: View, val unitId: String, val widthDp: Int) : AdBanner {
    override val heightDp = HEIGHT
    private var onLoaded: (() -> Unit)? = null
    var paused = false
    var destroys = 0

    override fun load(onLoaded: () -> Unit) {
        this.onLoaded = onLoaded
    }

    /** An ad arrives. */
    fun arrive() = checkNotNull(onLoaded) { "no load asked" }()

    override fun pause() {
        paused = true
    }

    override fun resume() {
        paused = false
    }

    override fun destroy() {
        destroys++
    }

    companion object {
        const val HEIGHT = 50
    }
}

class FakeInterstitialLoad(val unitId: String, private val onResult: (FakeInterstitial?) -> Unit) {
    fun arrive() = onResult(FakeInterstitial())

    fun fail() = onResult(null)
}

class FakeInterstitial : Interstitial {
    var shows = 0
        private set
    private var onShown: (() -> Unit)? = null
    private var onClosed: (() -> Unit)? = null

    override fun show(activity: Activity, onShown: () -> Unit, onClosed: () -> Unit) {
        shows++
        this.onShown = onShown
        this.onClosed = onClosed
    }

    /** It is on screen. */
    fun appear() = checkNotNull(onShown) { "not shown" }()

    fun close() = checkNotNull(onClosed) { "not shown" }()
}
