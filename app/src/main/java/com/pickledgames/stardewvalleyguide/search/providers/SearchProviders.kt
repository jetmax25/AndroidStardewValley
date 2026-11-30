package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.CoreSearchEntities
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchViewModel

/**
 * Every provider global search reads, registered in iOS order (ASV-143): the tables' own entities
 * ([CoreSearchEntities]: items, villagers, bundles, recipes, museum), then the features' providers in the order
 * iOS `AppShellCoordinator.makeSearchController(on:)` appends them (`AppShellCoordinator.swift:2089-2118` at
 * `034ccf35`): monsters, festivals, machines, animals, crafting, buildings and upgrades, quests, Secret Notes,
 * skills, shops, achievements, heart events. Each reads its tables only when search builds its index.
 *
 * The order is the order of a kind's ties in the results, so it is iOS's, never alphabetical.
 */
object SearchProviders {

    /** The providers over [guideData], [core] first. */
    fun all(guideData: GuideData, core: CoreSearchEntities = CoreSearchEntities(guideData)): List<SearchEntityProvider> =
        listOf(
            core,
            MonsterSearchProvider(guideData),
            FestivalSearchProvider(guideData),
            MachineSearchProvider(guideData),
            AnimalSearchProvider(guideData),
            CraftingSearchProvider(guideData),
            BuildingsSearchProvider(guideData),
            QuestsSearchProvider(guideData),
            SecretNotesSearchProvider(guideData),
            SkillsSearchProvider(guideData),
            ShopsSearchProvider(guideData),
            AchievementsSearchProvider(guideData),
            HeartEventsSearchProvider(guideData),
        )

    /** A hub's [SearchViewModel] over [all] providers and `Synonyms.json` (iOS `deps.searchSynonyms`). */
    fun viewModel(guideData: GuideData): SearchViewModel {
        val core = CoreSearchEntities(guideData)
        return SearchViewModel(all(guideData, core), core::synonyms)
    }
}
