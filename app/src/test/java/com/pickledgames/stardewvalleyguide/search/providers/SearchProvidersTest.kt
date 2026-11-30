package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.CoreSearchEntities
import com.pickledgames.stardewvalleyguide.search.SearchKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** The registration list (ASV-143): iOS `makeSearchController(on:)` order at `034ccf35`. */
class SearchProvidersTest {

    @Test
    fun theProvidersAreRegisteredInIosOrder() {
        val providers = SearchProviders.all(GuideDataTestFiles.guideData())
        assertEquals(
            listOf(
                CoreSearchEntities::class, MonsterSearchProvider::class, FestivalSearchProvider::class,
                MachineSearchProvider::class, AnimalSearchProvider::class, CraftingSearchProvider::class,
                BuildingsSearchProvider::class, QuestsSearchProvider::class, SecretNotesSearchProvider::class,
                SkillsSearchProvider::class, ShopsSearchProvider::class, AchievementsSearchProvider::class,
                HeartEventsSearchProvider::class,
            ),
            providers.map { it::class },
        )
    }

    @Test
    fun theKindsFirstAppearInIosOrder() {
        val kinds = runBlocking {
            SearchProviders.all(GuideDataTestFiles.guideData()).flatMap { it.searchEntities() }.map { it.kind }.distinct()
        }
        assertEquals(
            listOf(
                SearchKind.ITEM, SearchKind.VILLAGER, SearchKind.BUNDLE, SearchKind.RECIPE, SearchKind.MUSEUM,
                SearchKind.MONSTER, SearchKind.FESTIVAL, SearchKind.MACHINE, SearchKind.ANIMAL, SearchKind.CRAFTING,
                SearchKind.UPGRADE, SearchKind.QUEST, SearchKind.SECRET_NOTE, SearchKind.SKILL, SearchKind.SHOP,
                SearchKind.ACHIEVEMENT, SearchKind.HEART_EVENT,
            ),
            kinds,
        )
    }
}
