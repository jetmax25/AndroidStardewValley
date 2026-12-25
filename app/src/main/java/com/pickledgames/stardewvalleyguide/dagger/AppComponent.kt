package com.pickledgames.stardewvalleyguide.dagger

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.managers.PurchasesManager
import dagger.Component
import javax.inject.Singleton

@Component(modules = [
    AppModule::class,
    DatabaseModule::class,
    RepositoryModule::class
])
@Singleton
interface AppComponent {
    /** For screens Dagger does not inject, such as the debug-only Compose shell (ASV-007). */
    fun farmStore(): FarmStore

    /** The singleton game tables, for the same screens (ASV-131). */
    fun guideData(): GuideData

    /** Billing, for the Compose purchase screen (ASV-601). */
    fun purchasesManager(): PurchasesManager
}
