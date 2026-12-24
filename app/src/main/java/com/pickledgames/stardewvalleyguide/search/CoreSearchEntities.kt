package com.pickledgames.stardewvalleyguide.search

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.MuseumRow
import com.pickledgames.stardewvalleyguide.guidedata.RecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.guidedata.synonyms

/**
 * The guide tables' own entities: items, villagers, standard bundles, recipes and museum entries, in that order.
 * Port of iOS `PipelineGuideDataLoader.searchEntities()` (`GDSearch.swift:61-105` at `034ccf35`) and its
 * `recipeEntities` (`PipelineGuideDataLoader.swift:503-510`).
 *
 * Only names and labels the tables already hold: a bundle has no "Community Center" in its name, so it carries that
 * as a keyword, or `cc` could not find it (iOS SVG-125). Remixed bundles stay out of search (iOS SVG-206).
 */
class CoreSearchEntities(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> = entities(
        items = guideData.itemGraph().allItems,
        villagers = guideData.villagers().rows,
        bundles = guideData.bundles().rows,
        recipes = guideData.recipes().rows,
        museum = guideData.museum().rows,
    )

    /** `Synonyms.json` as search reads it (iOS `PipelineGuideDataLoader.synonyms()`). */
    suspend fun synonyms(): List<Synonym> = guideData.synonyms().rows.map { Synonym(it.term, it.expansions) }

    companion object {
        const val COMMUNITY_CENTER = "Community Center"
        const val MUSEUM = "Museum"
        val RECIPE = L("Recipe")

        fun entities(
            items: List<ItemRow>,
            villagers: List<VillagerRow>,
            bundles: List<BundleRow>,
            recipes: List<RecipeRow>,
            museum: List<MuseumRow>,
        ): List<SearchEntity> = items.map { item ->
            SearchEntity("item:${item.id}", SearchKind.ITEM, item.name, item.category, item.aliases, item.id)
        } + villagers.map { villager ->
            SearchEntity(
                "villager:${villager.name}", SearchKind.VILLAGER, villager.name,
                birthdayLabel(villager), emptyList(), null,
                drawnSubtitle = birthday(villager)?.let { (season, day) ->
                    DrawnText.Key(L("Birthday %@ %@"), listOf(season.displayName, day))
                },
            )
        } + bundles.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }.map { bundle ->
            SearchEntity(
                "bundle:${bundle.id}", SearchKind.BUNDLE, bundle.name, bundle.room,
                listOf(bundle.room, COMMUNITY_CENTER), null,
            )
        } + recipes.map { recipe ->
            // Every recipe, even one the dish list would skip for a missing stat: its result opens its item.
            SearchEntity(
                "recipe:${recipe.id}", SearchKind.RECIPE, recipe.name, RECIPE, emptyList(), recipe.id,
                drawnSubtitle = DrawnText.Key(RECIPE),
            )
        } + museum.mapNotNull { entry ->
            // iOS drops a row whose kind it does not know (`MuseumRow.dto`).
            val label = museumLabel(entry.kind) ?: return@mapNotNull null
            SearchEntity(
                "museum:${entry.id}", SearchKind.MUSEUM, entry.name, label, listOf(label, MUSEUM), entry.itemId,
                drawnSubtitle = DrawnText.Key(label),
            )
        }

        /**
         * "Birthday Fall 16", or null when the row has no birthday or an unknown season (iOS `VillagerRow.dto` then
         * has no date).
         */
        fun birthdayLabel(villager: VillagerRow): String? =
            birthday(villager)?.let { (season, day) -> "Birthday ${season.displayName} $day" }

        private fun birthday(villager: VillagerRow): Pair<Season, Int>? {
            val birthday = villager.birthday ?: return null
            val season = Season.entries.firstOrNull { it.raw == birthday.season } ?: return null
            return season to birthday.day
        }

        /**
         * The museum kind's English word, which is both the subtitle and the keyword (the index is English); null
         * for a kind iOS's `GDMuseumEntry.Kind` does not have.
         */
        fun museumLabel(kind: String): String? = when (kind) {
            "mineral" -> L("Mineral")
            "artifact" -> L("Artifact")
            "lostBook" -> L("Lost Book")
            else -> null
        }
    }
}
