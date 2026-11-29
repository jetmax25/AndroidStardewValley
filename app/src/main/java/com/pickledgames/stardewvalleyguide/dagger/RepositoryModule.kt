package com.pickledgames.stardewvalleyguide.dagger

import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.database.FarmDao
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.TrackerProgressDao
import com.pickledgames.stardewvalleyguide.database.tableChanges
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.LegacyChecklistAdapter
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.repositories.*
import com.squareup.moshi.Moshi
import dagger.Module
import dagger.Provides
import javax.inject.Singleton

@Module
class RepositoryModule {

    @Provides
    @Singleton
    fun providesVillagerModule(stardewApp: StardewApp, moshi: Moshi): VillagerRepository {
        return VillagerRepository(stardewApp, moshi)
    }

    @Provides
    @Singleton
    fun providesGiftReactionRepository(stardewApp: StardewApp): GiftReactionRepository {
        return GiftReactionRepository(stardewApp)
    }

    @Provides
    @Singleton
    fun providesFarmRepository(
            farmDao: FarmDao,
            sharedPreferences: SharedPreferences,
            trackerProgressDao: TrackerProgressDao,
            stardewApp: StardewApp,
            stardewDatabase: StardewDatabase
    ): FarmRepository {
        val checklists = LegacyChecklistAdapter(trackerProgressDao, { V4IdMap.fromAssets(stardewApp) })
        // The old screens see the new UI's writes live (ASV-104).
        return FarmRepository(farmDao, sharedPreferences, checklists, stardewDatabase.tableChanges())
    }

    @Provides
    @Singleton
    fun providesFarmStore(
            farmDao: FarmDao,
            trackerProgressDao: TrackerProgressDao,
            sharedPreferences: SharedPreferences
    ): FarmStore {
        return FarmStore(farmDao, trackerProgressDao, sharedPreferences)
    }

    @Provides
    @Singleton
    fun providesCommunityCenterRepository(stardewApp: StardewApp): CommunityCenterRepository {
        return CommunityCenterRepository(stardewApp)
    }

    @Provides
    @Singleton
    fun providesFishRepository(stardewApp: StardewApp): FishRepository {
        return FishRepository(stardewApp)
    }

    @Provides
    @Singleton
    fun providesMuseumItemRepository(stardewApp: StardewApp): MuseumItemRepository {
        return MuseumItemRepository(stardewApp)
    }

    @Provides
    @Singleton
    fun providesCropRepository(stardewApp: StardewApp): CropRepository {
        return CropRepository(stardewApp)
    }
}
