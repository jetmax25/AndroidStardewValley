package com.pickledgames.stardewvalleyguide.dagger

import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.database.FarmDao
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.TrackerProgressDao
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import dagger.Module
import dagger.Provides
import javax.inject.Singleton

@Module
class DatabaseModule {

    @Provides
    @Singleton
    fun providesStardewDatabase(stardewApp: StardewApp): StardewDatabase {
        return StardewDatabase.buildDatabase(stardewApp)
    }

    @Provides
    @Singleton
    fun providesGameLimitDao(stardewDatabase: StardewDatabase): FarmDao {
        return stardewDatabase.getFarmDao()
    }

    @Provides
    @Singleton
    fun providesTrackerProgressDao(stardewDatabase: StardewDatabase): TrackerProgressDao {
        return stardewDatabase.getTrackerProgressDao()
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
}
