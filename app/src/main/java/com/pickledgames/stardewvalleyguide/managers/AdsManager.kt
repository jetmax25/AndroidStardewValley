package com.pickledgames.stardewvalleyguide.managers

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.pickledgames.stardewvalleyguide.BuildConfig
import com.pickledgames.stardewvalleyguide.StardewApp
import java.util.*

class AdsManager(
        stardewApp: StardewApp,
        private val purchasesManager: PurchasesManager,
        private val random: Random = Random(),
        private val loadAd: (Context, String, AdRequest, InterstitialAdLoadCallback) -> Unit = InterstitialAd::load
) {

    private val ads: HashMap<String, StardewInterstitialAd> = hashMapOf(
            VILLAGER_FRAGMENT to StardewInterstitialAd(stardewApp, random, loadAd, { purchasesManager.isPro },
                    "ca-app-pub-5594325776314197/6267368292",
                    6
            ),
            GIFT_FRAGMENT to StardewInterstitialAd(stardewApp, random, loadAd, { purchasesManager.isPro },
                    "ca-app-pub-5594325776314197/8401850693",
                    6
            ),
            COMMUNITY_CENTER_ITEM_FRAGMENT to StardewInterstitialAd(stardewApp, random, loadAd, { purchasesManager.isPro },
                    "ca-app-pub-5594325776314197/4573629781",
                    6
            ),
            FISH_FRAGMENT to StardewInterstitialAd(stardewApp, random, loadAd, { purchasesManager.isPro },
                    "ca-app-pub-5594325776314197/1372751378",
                    6
            ),
            MUSEUM_ITEM_FRAGMENT to StardewInterstitialAd(stardewApp, random, loadAd, { purchasesManager.isPro },
                    "ca-app-pub-5594325776314197/5975706715",
                    6
            ),
            CROP_FRAGMENT to StardewInterstitialAd(stardewApp, random, loadAd, { purchasesManager.isPro },
                    "ca-app-pub-5594325776314197/7443050293",
                    6
            )
    )

    /**
     * Starts [name]'s ad now and then, unless [PurchasesManager.isPro]. That value starts from the saved state;
     * `isProSubject` says nothing until Google Play confirms the purchase, so a slow or failed check used to
     * give a Pro owner ads.
     */
    fun showAdFor(name: String, activity: Activity) {
        if (!purchasesManager.isPro) {
            ads[name]?.showAd(activity)
        }
    }

    class StardewInterstitialAd(
            private val context: Context,
            private val random: Random,
            private val loadAd: (Context, String, AdRequest, InterstitialAdLoadCallback) -> Unit,
            private val isPro: () -> Boolean,
            private val adId: String,
            private val limit: Int
    ) {

        private var forceShow: Boolean = false
        private var shown: Boolean = false

        private fun initializeAdAndShow(activity: Activity) {
            val adRequest = AdRequest.Builder().build()
            val adUnitId =
                if (BuildConfig.DEBUG) "ca-app-pub-3940256099942544/1033173712" else adId
            loadAd(
                context,
                adUnitId,
                adRequest,
                object : InterstitialAdLoadCallback() {
                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        forceShow = true
                    }

                    override fun onAdLoaded(interstitialAd: InterstitialAd) {
                        // Pro can turn on while the ad loads, so this is read again now.
                        if (isPro()) return
                        interstitialAd.show(activity)
                        shown = true
                        forceShow = false
                    }
                })
        }

        fun showAd(activity: Activity) {
            // Don't show ad twice in a row
            if (shown) {
                shown = false
                return
            }
            // bound is exclusive
            val randomInt = random.nextInt(limit)
            if (randomInt == 0 || forceShow) {
                initializeAdAndShow(activity)
            }
        }
    }

    companion object {
        const val VILLAGER_FRAGMENT = "VILLAGER_FRAGMENT"
        const val GIFT_FRAGMENT = "GIFT_FRAGMENT"
        const val COMMUNITY_CENTER_ITEM_FRAGMENT = "COMMUNITY_CENTER_ITEM_FRAGMENT"
        const val FISH_FRAGMENT = "FISH_FRAGMENT"
        const val MUSEUM_ITEM_FRAGMENT = "MUSEUM_ITEM_FRAGMENT"
        const val CROP_FRAGMENT = "CROP_FRAGMENT"
    }
}
