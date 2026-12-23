package com.pickledgames.stardewvalleyguide.dagger

import android.content.Context.MODE_PRIVATE
import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdsService
import com.pickledgames.stardewvalleyguide.guidedata.AssetGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.managers.AdsManager
import com.pickledgames.stardewvalleyguide.managers.AnalyticsManager
import com.pickledgames.stardewvalleyguide.managers.LoginManager
import com.pickledgames.stardewvalleyguide.managers.PurchasesManager
import com.pickledgames.stardewvalleyguide.pro.BillingGatewayFactory
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Lazy
import dagger.Module
import dagger.Provides
import javax.inject.Named
import javax.inject.Singleton

@Module
class AppModule(private val stardewApp: StardewApp) {

    @Provides
    @Singleton
    fun providesApplication(): StardewApp {
        return stardewApp
    }

    @Provides
    @Singleton
    fun providesMoshi(): Moshi {
        return Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    @Provides
    @Singleton
    fun providesSharedPreferences(): SharedPreferences {
        return stardewApp.getSharedPreferences(StardewApp.PREFS, MODE_PRIVATE)
    }

    @Provides
    @Singleton
    fun providesAdsManager(stardewApp: StardewApp, purchasesManager: PurchasesManager): AdsManager {
        return AdsManager(stardewApp, purchasesManager)
    }

    @Provides
    @Singleton
    fun providesPurchasesManager(stardewApp: StardewApp, analyticsManager: Lazy<AnalyticsManager>, sharedPreferences: SharedPreferences): PurchasesManager {
        return PurchasesManager(stardewApp, analyticsManager, sharedPreferences, BillingGatewayFactory.create(stardewApp))
    }

    @Provides
    @Singleton
    fun providesAnalyticsManager(stardewApp: StardewApp, loginManager: LoginManager, purchasesManager: PurchasesManager): AnalyticsManager {
        return AnalyticsManager(stardewApp, loginManager, purchasesManager)
    }

    @Provides
    @Singleton
    fun providesLoginManager(sharedPreferences: SharedPreferences): LoginManager {
        return LoginManager(sharedPreferences)
    }

    /** The app's one copy of the game tables (ASV-131): each table is parsed once and shared by every screen. */
    @Provides
    @Singleton
    fun providesGuideData(): GuideData {
        return GuideData(AssetGuideDataSource(stardewApp.assets))
    }

    @Provides
    @Named("ads_settings")
    fun provideAdsSharedPreferences(): SharedPreferences {
        return stardewApp.getSharedPreferences(AdsService.PREFS_NAME, MODE_PRIVATE)
    }
}
