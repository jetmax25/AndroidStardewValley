package com.pickledgames.stardewvalleyguide.guidedata

import com.pickledgames.stardewvalleyguide.farm.Season

/** A villager's taste for an item: iOS `GDItemTaste`. [taste] is the `GiftTastes` string (`"love"`, …). */
data class ItemTaste(
    val villagerId: String,
    val taste: String,
)

/** Something that needs an item ("needed for"): iOS `GDItemUse`. */
data class ItemUse(
    val kind: Kind,
    val ownerId: String,
    val ownerName: String,
    val quantity: Int,
) {
    /** iOS `GDItemUse.Kind`; [raw] is the Swift case name. */
    enum class Kind(val raw: String) {
        BUNDLE("bundle"), RECIPE("recipe"), MUSEUM("museum"), QUEST("quest"), SPECIAL_ORDER("specialOrder"), SHIPPING("shipping")
    }
}

/**
 * Items by id or name plus the back-links computed once at load: iOS `ItemGraphIndex`
 * (`PipelineGuideDataLoader.swift:788-837` at `034ccf35`) behind `ItemGraphProviding` (`ItemGraph.swift`).
 * Built by [GuideData.itemGraph]; immutable. Item ids are the qualified game ids (`"(O)128"`).
 *
 * [bundles] must already be the standard ones only: iOS builds the graph from
 * `bundleRows.filter { $0.variant == GDBundle.standardVariant }` (`:781-782`), as remixed bundles exist only in
 * Remixed mode.
 */
class ItemGraph(
    items: List<ItemRow>,
    giftTastes: List<GiftTasteRow>,
    bundles: List<BundleRow>,
    recipes: List<RecipeRow>,
    museum: List<MuseumRow>,
) {
    /** Every item, in `Items.json` order. */
    val allItems: List<ItemRow> = items

    private val byId: Map<String, ItemRow> = LinkedHashMap<String, ItemRow>().apply {
        for (item in items) putIfAbsent(item.id, item)
    }

    /** Lower-cased name or alias → item id; the first item to claim a name keeps it. */
    private val byName: Map<String, String> = HashMap<String, String>().apply {
        for (item in items) {
            for (name in listOf(item.name) + item.aliases) putIfAbsent(name.lowercase(), item.id)
        }
    }

    private val lovedByIndex: Map<String, List<ItemTaste>> =
        giftTastes.filter { it.taste == LOVE }
            .groupBy({ it.itemId }, { ItemTaste(it.villagerId, LOVE) })
            .mapValues { (_, tastes) -> tastes.sortedBy { it.villagerId } }

    private val neededForIndex: Map<String, List<ItemUse>> = HashMap<String, MutableList<ItemUse>>().apply {
        fun add(itemId: String?, use: ItemUse) {
            if (itemId != null) getOrPut(itemId) { mutableListOf() } += use
        }
        for (bundle in bundles) {
            for (item in bundle.items) add(item.itemId, ItemUse(ItemUse.Kind.BUNDLE, bundle.id, bundle.name, item.quantity))
        }
        for (recipe in recipes) {
            for (ingredient in recipe.ingredients) {
                add(ingredient.itemId, ItemUse(ItemUse.Kind.RECIPE, recipe.id, recipe.name, ingredient.count))
            }
        }
        for (entry in museum) add(entry.itemId, ItemUse(ItemUse.Kind.MUSEUM, entry.id, entry.name, 1))
    }

    /** Lower-cased villager id → the items they love, by (name, id). Built on first use. */
    private val lovedGiftIndex: Map<String, List<ItemRow>> by lazy {
        val index = HashMap<String, MutableList<ItemRow>>()
        for (item in allItems) {
            for (taste in lovedBy(item.id)) index.getOrPut(taste.villagerId.lowercase()) { mutableListOf() } += item
        }
        index.mapValues { (_, loved) -> loved.sortedWith(compareBy<ItemRow>({ it.name }, { it.id })) }
    }

    fun item(id: String): ItemRow? = byId[id]

    /** Case-insensitive match on an item's name, then any alias. */
    fun itemNamed(name: String): ItemRow? = byName[name.lowercase()]?.let(byId::get)

    /** Villagers who love the item, by villager id. */
    fun lovedBy(id: String): List<ItemTaste> = lovedByIndex[id].orEmpty()

    /** Standard bundles, then recipes, then museum entries that need the item; table order within a kind. */
    fun neededFor(id: String): List<ItemUse> = neededForIndex[id].orEmpty()

    /** Every source when [season] is null; else those with no seasons (all year) or listing [season]. */
    fun sources(id: String, season: Season?): List<ItemSource> {
        val all = item(id)?.sources.orEmpty()
        return if (season == null) all else all.filter { isAvailable(it, season) }
    }

    /** The items [villagerId] loves (case-insensitive), by (name, id): iOS `StructuredFactService.lovedGiftItems`. */
    fun lovedGiftItems(villagerId: String): List<ItemRow> = lovedGiftIndex[villagerId.lowercase()].orEmpty()

    companion object {
        private const val LOVE = "love"

        /** iOS `GDItemSource.isAvailable(in:)`. */
        fun isAvailable(source: ItemSource, season: Season): Boolean =
            source.seasons.isEmpty() || season.raw in source.seasons

        /**
         * The number the game's collections order items by: `(O)128` is 128. Null for an id with no number, such as
         * a 1.6 string id or `(UNSOURCED)Goby`. iOS `GDItemID.gameOrder`.
         */
        fun gameOrder(id: String): Int? {
            val close = id.indexOf(')')
            val number = if (close >= 0) id.substring(close + 1) else id
            if (number.isEmpty() || !number.all { it in '0'..'9' }) return null
            return number.toIntOrNull()
        }
    }
}
