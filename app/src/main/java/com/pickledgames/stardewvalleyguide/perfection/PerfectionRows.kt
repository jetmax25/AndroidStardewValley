package com.pickledgames.stardewvalleyguide.perfection

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-317: the four Perfection tables, typed through `GuideData.typedTable`. Field names are the JSON's (`itemId`, not
// iOS's `itemID`); the types and the drop rules are iOS `GDPerfectionCategory`, `GDStardrop`,
// `GDShippingCollectionItem`, `GDPerfectionFriendship` (`Packages/GuideData/Sources/GuideData/GDPerfection.swift` at
// `034ccf35`) and their `dto` (`PipelineRows.swift:1800-1880`); the order is `PipelineGuideDataLoader.swift:690-706`.

/**
 * iOS `GDPerfectionCategory.Kind`, in its `allCases` order. [raw] is `PerfectionCategories.json`'s `id`: never change one.
 */
enum class PerfectionCategoryKind(val raw: String) {
    PRODUCE_SHIPPED("produceShipped"),
    OBELISKS("obelisks"),
    GOLDEN_CLOCK("goldenClock"),
    MONSTER_SLAYER("monsterSlayer"),
    GREAT_FRIENDS("greatFriends"),
    FARMER_LEVEL("farmerLevel"),
    STARDROPS("stardrops"),
    COOKING_RECIPES("cookingRecipes"),
    CRAFTING_RECIPES("craftingRecipes"),
    FISH_CAUGHT("fishCaught"),
    GOLDEN_WALNUTS("goldenWalnuts");

    companion object {
        fun fromRaw(raw: String): PerfectionCategoryKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** One of the 11 Perfection Tracker categories (iOS `GDPerfectionCategory`). */
data class PerfectionCategoryRow(
    val kind: PerfectionCategoryKind,
    /** The wiki's Name cell ("Produce & Forage Shipped"). */
    val name: String,
    /** Share of the score in percent; the 11 sum to 100. */
    val weight: Int,
    /** The wiki's Total Required. Runtime totals come from the tables (iOS). */
    val wikiTotal: Int,
    /** 1…11, the tracker's order. */
    val inGameOrder: Int,
) {
    val id: String get() = kind.raw
}

/** iOS `GDStardrop.Gate`: when a stardrop can be had. [raw] is the JSON's `gate`. */
enum class StardropGate(val raw: String) {
    /** Always (Mines floor 100, Old Master Cannoli, the museum collection). */
    NONE("none"),

    /** At the Stardew Valley Fair, Fall 16. */
    FAIR_FALL_16("fairFall16"),

    /** From a spouse or roommate. */
    SPOUSE_OR_ROOMMATE("spouseOrRoommate"),

    /** Krobus's shop in the Sewers, opened by the Rusty Key (60 museum donations). */
    MUSEUM_DONATIONS_60("museumDonations60"),

    /** Needs Ginger Island (Master Angler needs the island fish). */
    GINGER_ISLAND("gingerIsland");

    companion object {
        fun fromRaw(raw: String): StardropGate? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDStardrop.Price.Currency`. */
enum class StardropCurrency(val raw: String) {
    GOLD("gold"), STAR_TOKEN("starToken");

    companion object {
        fun fromRaw(raw: String): StardropCurrency? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDStardrop.Price`. */
data class StardropPrice(val amount: Int, val currency: StardropCurrency)

/** One of the 7 stardrops (iOS `GDStardrop`). */
data class StardropRow(
    /** A slug (`"mines-floor-100"`), persisted by [PerfectionTrackers.STARDROP]: never change one. */
    val id: String,
    val name: String,
    /** 1…7, the Stardrop page's order. */
    val inGameOrder: Int,
    /** App-written: where it comes from. */
    val source: String,
    val gate: StardropGate,
    /** True exactly when [gate] is [StardropGate.GINGER_ISLAND]. */
    val gingerIsland: Boolean = gate == StardropGate.GINGER_ISLAND,
    /** `Festivals.json` id (the Fair). */
    val festivalId: String? = null,
    /** `MineFloors.json` id (`floor-100`). */
    val mineFloorId: String? = null,
    /** `Shops.json` id (`krobus`). */
    val shopId: String? = null,
    /** `Achievements.json` id (`master-angler`). */
    val achievementId: String? = null,
    /** What Old Master Cannoli is given (Sweet Gem Berry). */
    val giftItemId: String? = null,
    /** Where the gift is given (`secretWoods`). */
    val location: String? = null,
    val price: StardropPrice? = null,
    /** The spouse or roommate friendship needed (12.5). */
    val hearts: Double? = null,
    /** Museum donations needed: 60 (the Rusty Key, for Krobus) or the whole collection (95). */
    val museumDonations: Int? = null,
)

/** One slot of the shipping collection, "Produce & Forage Shipped" (iOS `GDShippingCollectionItem`). */
data class ShippingRow(
    /** A slug of the item's name (`"brown-egg"`), persisted by [PerfectionTrackers.SHIPPED]: never change one. */
    val id: String,
    /** Only a reference: some are `(UNSOURCED)` until a source gives the game's id. */
    val itemId: String,
    val name: String,
    /** Every flavour counts (the collection's "(any)": Wine, Jelly, Roe …). */
    val anyFlavor: Boolean,
    /** 1…3, the collection page. */
    val page: Int,
    /** 1…154, the collection's order. */
    val inGameOrder: Int,
    /** The crop's or fruit tree's valley seasons; empty = any season. */
    val seasons: List<Season>,
    /** Needs Ginger Island. */
    val islandOnly: Boolean,
)

/** The hearts a villager needs for Great Friends (iOS `GDPerfectionFriendship`): 8 if datable, else 10. */
data class PerfectionFriendshipRow(
    /** A `Villagers.json` id (`"Abigail"`). */
    val villagerId: String,
    val hearts: Int,
)

/** The Perfection tables in iOS `PipelineGuideDataLoader` order. */
class PerfectionTables(private val guideData: GuideData) {

    /** By `inGameOrder`; an unknown category id drops the row. */
    suspend fun categories(): List<PerfectionCategoryRow> =
        guideData.typedTable(CATEGORIES, CategoryJson::class.java).rows
            .mapNotNull(CategoryJson::toRow).sortedBy { it.inGameOrder }

    /** By `inGameOrder`; an unknown gate or price currency drops the row. */
    suspend fun stardrops(): List<StardropRow> =
        guideData.typedTable(STARDROPS, StardropJson::class.java).rows
            .mapNotNull(StardropJson::toRow).sortedBy { it.inGameOrder }

    /** By `inGameOrder`; an unknown season drops the row. */
    suspend fun shippingCollection(): List<ShippingRow> =
        guideData.typedTable(SHIPPING_COLLECTION, ShippingJson::class.java).rows
            .mapNotNull(ShippingJson::toRow).sortedBy { it.inGameOrder }

    /** By villager id (iOS sorts by `villagerID`). */
    suspend fun friendship(): List<PerfectionFriendshipRow> =
        guideData.typedTable(FRIENDSHIP, FriendshipJson::class.java).rows
            .map { PerfectionFriendshipRow(it.villagerId, it.hearts) }.sortedBy { it.villagerId }

    internal data class CategoryJson(
        val id: String,
        val name: String,
        val weight: Int,
        val wikiTotal: Int,
        val inGameOrder: Int,
    ) {
        fun toRow(): PerfectionCategoryRow? =
            PerfectionCategoryKind.fromRaw(id)?.let { PerfectionCategoryRow(it, name, weight, wikiTotal, inGameOrder) }
    }

    internal data class StardropJson(
        val id: String,
        val name: String,
        val inGameOrder: Int,
        val source: String,
        val gate: String,
        val gingerIsland: Boolean,
        val festivalId: String?,
        val mineFloorId: String?,
        val shopId: String?,
        val achievementId: String?,
        val giftItemId: String?,
        val location: String?,
        val price: PriceJson?,
        val hearts: Double?,
        val museumDonations: Int?,
    ) {
        data class PriceJson(val amount: Int, val currency: String)

        fun toRow(): StardropRow? {
            val known = StardropGate.fromRaw(gate) ?: return null
            val decodedPrice = price?.let { StardropPrice(it.amount, StardropCurrency.fromRaw(it.currency) ?: return null) }
            return StardropRow(
                id, name, inGameOrder, source, known, gingerIsland, festivalId, mineFloorId, shopId, achievementId,
                giftItemId, location, decodedPrice, hearts, museumDonations,
            )
        }
    }

    internal data class ShippingJson(
        val id: String,
        val itemId: String,
        val name: String,
        val anyFlavor: Boolean,
        val page: Int,
        val inGameOrder: Int,
        val seasons: List<String>,
        val islandOnly: Boolean,
    ) {
        fun toRow(): ShippingRow? {
            val decoded = seasons.map { raw -> Season.entries.firstOrNull { it.raw == raw } ?: return null }
            return ShippingRow(id, itemId, name, anyFlavor, page, inGameOrder, decoded, islandOnly)
        }
    }

    internal data class FriendshipJson(val id: String, val villagerId: String, val hearts: Int)

    companion object {
        const val CATEGORIES = "PerfectionCategories"
        const val STARDROPS = "Stardrops"
        const val SHIPPING_COLLECTION = "ShippingCollection"
        const val FRIENDSHIP = "PerfectionFriendship"
    }
}
