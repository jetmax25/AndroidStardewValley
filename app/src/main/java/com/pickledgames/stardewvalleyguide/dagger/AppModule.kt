package com.pickledgames.stardewvalleyguide.dagger

import android.content.Context.MODE_PRIVATE
import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.guidedata.AssetGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.managers.PurchasesManager
import com.pickledgames.stardewvalleyguide.pro.BillingGatewayFactory
import dagger.Module
import dagger.Provides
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
    fun providesSharedPreferences(): SharedPreferences {
        return stardewApp.getSharedPreferences(StardewApp.PREFS, MODE_PRIVATE)
    }

    @Provides
    @Singleton
    fun providesPurchasesManager(stardewApp: StardewApp, sharedPreferences: SharedPreferences): PurchasesManager {
        return PurchasesManager(stardewApp, sharedPreferences, BillingGatewayFactory.create(stardewApp))
    }

    /** The app's one copy of the game tables (ASV-131): each table is parsed once and shared by every screen. */
    @Provides
    @Singleton
    fun providesGuideData(): GuideData {
        return GuideData(AssetGuideDataSource(stardewApp.assets))
    }
}
