package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.guidedata.GiftTasteRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.guidedata.sortedInGameOrder
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import java.util.Locale
import java.util.WeakHashMap

/**
 * A villager's reaction to a gift: iOS GiftsFeature `Reaction` over GuideData `GDReaction`
 * (`Packages/GiftsFeature/Sources/GiftsFeature/GiftsModels.swift`, `GuideData/Enums.swift` at `034ccf35`).
 * Declared in the order the planks run: love first, hate last.
 */
enum class Reaction(
    val friendshipPoints: Int,
    /** iOS `displayLabel`. */
    /** Hearts drawn each side of the plank title: legacy's `ReactionStack`. */
    val heartCount: Int,
    /** The iOS imageset name of that heart (resolve it with `SpriteIndex.drawableName`). */
    val heartAsset: String,
) {
    LOVE(80, 3, FRIENDSHIP_ICON),
    LIKE(45, 2, FRIENDSHIP_ICON),
    NEUTRAL(20, 1, FRIENDSHIP_ICON),
    DISLIKE(-20, 1, HATE_ICON),
    HATE(-40, 2, HATE_ICON);

    val displayLabel: String
        get() = when (this) {
            LOVE -> tr("Love")
            LIKE -> tr("Like")
            NEUTRAL -> tr("Neutral")
            DISLIKE -> tr("Dislike")
            HATE -> tr("Hate")
        }

    /** iOS `plankTitle`, legacy's `ReactionHeader`: one whole phrase per reaction, never the label plus "s". */
    val plankTitle: String
        get() = when (this) {
            LOVE -> trc("GiftsFeature", "Loves %@", "+80")
            LIKE -> tr("Likes %@", "+45")
            NEUTRAL -> tr("Neutrals %@", "+20")
            DISLIKE -> tr("Dislikes %@", "-20")
            HATE -> tr("Hates %@", "-40")
        }

    companion object {
        /**
         * A `GiftTastes.json` `taste` (`"love"`…): iOS reads `GDReaction(rawValue: taste.uppercased())`, so case does
         * not matter. Null for a taste the app does not know (iOS drops that row).
         */
        fun fromTaste(taste: String): Reaction? {
            val upper = taste.uppercase(Locale.ROOT)
            return entries.firstOrNull { it.name == upper }
        }
    }
}

private const val FRIENDSHIP_ICON = "Friendship_Icon"
private const val HATE_ICON = "Hate_Icon"

/**
 * One villager's reaction to one item, as the gift screens read it: iOS `GDGiftReaction`, built by
 * `PipelineGuideDataLoader.giftReactions` (`PipelineGuideDataLoader.swift:758`).
 */
data class GiftReaction(
    /** The villager row's `name` (its id when no row has that id). */
    val villagerName: String,
    val itemName: String,
    /** The item graph's category, `""` for none (ASV-160 `VillagerTables.giftCategory`). */
    val category: String,
    val reaction: Reaction,
) {
    companion object {
        /** iOS `giftReactions(_:villagers:graph:)`: `GiftTastes.json` order; a row with an unknown taste is dropped. */
        fun of(rows: List<GiftTasteRow>, villagers: List<VillagerRow>, graph: ItemGraph): List<GiftReaction> {
            val names = LinkedHashMap<String, String>()
            for (villager in villagers) names.putIfAbsent(villager.id, villager.name)
            return rows.mapNotNull { row ->
                val reaction = Reaction.fromTaste(row.taste) ?: return@mapNotNull null
                GiftReaction(
                    villagerName = names[row.villagerId] ?: row.villagerId,
                    itemName = row.itemName,
                    category = VillagerTables.giftCategory(graph, row.itemId),
                    reaction = reaction,
                )
            }
        }
    }
}

/** One gift on a villager's grid: iOS GiftsFeature `Gift`. */
data class Gift(
    /** `"<villager>.<item>"`. */
    val id: String,
    val itemName: String,
    val category: String,
    val reaction: Reaction,
    val villagerName: String,
) {
    companion object {
        fun of(reaction: GiftReaction): Gift = Gift(
            id = "${reaction.villagerName}.${reaction.itemName}",
            itemName = reaction.itemName,
            category = reaction.category,
            reaction = reaction.reaction,
            villagerName = reaction.villagerName,
        )
    }
}

/** One item on the Gifts list: its name and its category (`""` for none). iOS `GiftItem`. */
data class GiftItem(val name: String, val category: String)

/** A run of gift items under one category plank. iOS `GiftCategory`. */
data class GiftCategory(
    /** The category, or [OTHER_TITLE] for items with none. */
    val title: String,
    val items: List<GiftItem>,
) {
    companion object {
        /** The plank an item with no category goes under, last. */
        val OTHER_TITLE: String get() = tr("Other")
    }
}

/**
 * The Gifts list and each villager's gifts: iOS `GiftsViewModel` (`GiftsViewModel.swift`). No paging: a Compose lazy
 * grid replaces iOS's UIKit paging (ticket decision).
 *
 * Gift reactions carry a name, not an id, so in-game order goes through [itemIdForName], as on iOS, where the host
 * passes `guideData.item(named:)?.id`. A name it does not know sorts after the numbered items, A–Z.
 */
class GiftsModel(
    private val reactions: List<GiftReaction>,
    private val itemIdForName: (String) -> String? = { null },
) {
    /** Every gift item once, by name, in `GiftTastes.json` order: the first reaction naming it gives its category. */
    val uniqueItems: List<GiftItem> by lazy {
        val seen = HashSet<String>()
        reactions.mapNotNull { if (seen.add(it.itemName)) GiftItem(it.itemName, it.category) else null }
    }

    /**
     * The Gifts list: every gift item once, under its category's plank. The planks run A–Z by category under either
     * sort, with [GiftCategory.OTHER_TITLE] (no category) last; [sort] orders the items within a category, in-game by
     * item id with an unnumbered name after the numbered ones, A–Z by name.
     */
    fun itemCategories(sort: ListSort): List<GiftCategory> {
        val grouped = uniqueItems.groupBy { it.category }
        val titles = grouped.keys.filter { it.isNotEmpty() }.sorted() + (if ("" in grouped) listOf("") else emptyList())
        return titles.map { category ->
            val items = grouped[category].orEmpty()
            val ordered = when (sort) {
                ListSort.IN_GAME -> items.sortedInGameOrder(id = { itemIdForName(it.name) }, name = { it.name })
                ListSort.ALPHABETICAL -> items.sortedBy { it.name }
            }
            GiftCategory(if (category.isEmpty()) GiftCategory.OTHER_TITLE else category, ordered)
        }
    }

    /**
     * One villager's gifts by reaction, each reaction's rows in [sort]; reactions with no gifts are left out, and the
     * map iterates love first, hate last. Without a sort the rows would be `GiftTastes.json`'s order, the string order
     * of the ids (`(O)100` before `(O)16`).
     */
    fun gifts(villagerName: String, sort: ListSort = ListSort.IN_GAME): Map<Reaction, List<Gift>> {
        val gifts = reactions.filter { it.villagerName == villagerName }.map(Gift::of)
        val grouped = gifts.groupBy { it.reaction }
        val result = LinkedHashMap<Reaction, List<Gift>>()
        for (reaction in Reaction.entries) {
            val rows = grouped[reaction] ?: continue
            result[reaction] = when (sort) {
                ListSort.IN_GAME -> rows.sortedInGameOrder(id = { itemIdForName(it.itemName) }, name = { it.itemName })
                ListSort.ALPHABETICAL -> rows.sortedBy { it.itemName }
            }
        }
        return result
    }

    companion object {
        /**
         * The load started for each [GuideData], kept while that [GuideData] lives. Read and written only under
         * `synchronized(loaded)`: the lock that makes two first visits share one build.
         */
        private val loaded = WeakHashMap<GuideData, Deferred<GiftsModel>>()

        /**
         * Where the builds run: the loader's own scope, not the caller's, so a page that leaves mid-load neither
         * cancels the build the next page will reuse nor holds anything the next page waits on.
         */
        private val loadScope = CoroutineScope(SupervisorJob())

        /**
         * The model over the bundled tables, with the item graph's name lookup as [itemIdForName]. Built once per
         * [guideData] on [Dispatchers.Default], whatever the caller's dispatcher (about 16k gift rows to map: ASV-347),
         * and kept, so the next villager page reuses it. A build that failed is started again on the next call.
         */
        suspend fun load(guideData: GuideData): GiftsModel = load(guideData, Dispatchers.Default, ::build)

        /** [load] with its dispatcher and its mapping as seams, for the tests. */
        internal suspend fun load(
            guideData: GuideData,
            dispatcher: CoroutineDispatcher,
            build: suspend (GuideData) -> GiftsModel,
        ): GiftsModel {
            val started = synchronized(loaded) {
                loaded[guideData]?.takeUnless { it.isCancelled }
                    ?: loadScope.async(dispatcher) { build(guideData) }.also { loaded[guideData] = it }
            }
            return started.await()
        }

        /** Maps the gift tastes to the model: the work [load] keeps off the caller's thread. */
        internal suspend fun build(guideData: GuideData): GiftsModel {
            val graph = guideData.itemGraph()
            val reactions = GiftReaction.of(guideData.giftTastes().rows, guideData.villagers().rows, graph)
            return GiftsModel(reactions) { name -> graph.itemNamed(name)?.id }
        }
    }
}
