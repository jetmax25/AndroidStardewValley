package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph

// ASV-264: the one place a bundle row's name resolves to an item. iOS `AppShellCoordinator.bundleItemIDForName` and
// `baseName(ofQualityRow:)` (`AppShellCoordinator.swift:2328-2342` at `034ccf35`). The Community Center list
// ([CommunityCenterRooms]), its row sprite and the shopping list ([BundleShoppingListBuilder]) all read it.

/** A bundle row's name and the item it stands for. iOS `bundleItemIDForName`. */
object BundleItemNames {

    /** iOS `baseName(ofQualityRow:)`'s pattern, byte for byte. Spelled out, so a new qualifier stays unmatched until decided. */
    private val QUALITY_QUALIFIER = Regex("""\s+\(?(High|Silver|Gold|Gold or iridium) Quality\)?$""")

    /**
     * "Wine Silver Quality" → "Wine", "Ancient Fruit (Gold Quality)" → "Ancient Fruit"; null for a name with no
     * quality qualifier ("Quality Fertilizer", "Parsnip"). iOS `AppShellCoordinator.baseName(ofQualityRow:)`.
     */
    fun baseName(qualityRow: String): String? =
        QUALITY_QUALIFIER.find(qualityRow)?.let { qualityRow.substring(0, it.range.first) }

    /**
     * The item a bundle row named [name] stands for in [graph]: the item of that name, else a quality row's base item
     * ("Parsnip High Quality" → `(O)24`); null for a row with no item (money, a lost book). iOS `bundleItemIDForName`.
     * Only the row's item for sort, sprite, grouping and Details; never a key (ASV-008, ASV-123).
     */
    fun itemId(name: String, graph: ItemGraph): String? =
        graph.itemNamed(name)?.id ?: baseName(name)?.let(graph::itemNamed)?.id
}
