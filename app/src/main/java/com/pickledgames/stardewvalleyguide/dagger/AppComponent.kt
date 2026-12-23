package com.pickledgames.stardewvalleyguide.dagger

import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.managers.PurchasesManager
import dagger.Component
import dagger.android.support.AndroidSupportInjectionModule
import javax.inject.Singleton

@Component(modules = [
    ActivityModule::class,
    AndroidSupportInjectionModule::class,
    AppModule::class,
    DatabaseModule::class,
    FragmentModule::class,
    RepositoryModule::class
])
@Singleton
interface AppComponent {
    fun inject(stardewApp: StardewApp)

    /** For screens Dagger does not inject, such as the debug-only Compose shell (ASV-007). */
    fun farmStore(): FarmStore

    /** The singleton game tables, for the same screens (ASV-131). */
    fun guideData(): GuideData

    /** Billing, for the Compose purchase screen (ASV-601). */
    fun purchasesManager(): PurchasesManager
}
