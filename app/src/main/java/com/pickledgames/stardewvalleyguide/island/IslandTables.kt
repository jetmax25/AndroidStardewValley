package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-580: the Ginger Island tables (`Walnuts`, `ParrotUnlocks`, `IslandTraderTrades`, `FieldOfficeCollections`,
// `JournalScraps`), typed through `GuideData.typedTable`. The types, the drop rules and the orders are iOS
// `GDGingerIsland.swift` (`Packages/GuideData/Sources/GuideData/` at `034ccf35`), its decoders `WalnutRow`,
// `ParrotUnlockRow`, `IslandTradeRow`, `FieldOfficeCollectionRow` and `JournalScrapRow` (`PipelineRows.swift`), read as
// `PipelineGuideDataLoader.cachedWalnuts` … `cachedJournalScraps` read them.

/** Where a walnut source or a parrot sits on the island (iOS `GDIslandArea`); declaration order is iOS's. */
enum class IslandArea(val raw: String) {
    ANYWHERE("anywhere"),
    ISLAND_EAST("islandEast"),
    ISLAND_WEST("islandWest"),
    ISLAND_NORTH("islandNorth"),
    ISLAND_SOUTH("islandSouth"),
    ISLAND_SOUTH_EAST("islandSouthEast"),
    PIRATE_COVE("pirateCove"),
    VOLCANO("volcano"),
    FIELD_OFFICE("fieldOffice"),
    ;

    companion object {
        fun fromRaw(raw: String): IslandArea? = entries.firstOrNull { it.raw == raw }
    }
}

/** How a walnut is found (iOS `GDWalnut.Method`); declaration order is iOS's. */
enum class WalnutMethod(val raw: String) {
    DIG("dig"),
    BUSH("bush"),
    PUZZLE("puzzle"),
    FISHING("fishing"),
    FARMING("farming"),
    COLLECTION("collection"),
    COMBAT("combat"),
    MINIGAME("minigame"),
    OTHER("other"),
    ;

    companion object {
        fun fromRaw(raw: String): WalnutMethod? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * One Golden Walnut source (iOS `GDWalnut`); [count] is how many walnuts it awards. [id] is persisted
 * ([IslandDomains.WALNUTS]): never change one.
 */
data class IslandWalnut(
    val id: String,
    val area: IslandArea,
    val method: WalnutMethod,
    val count: Int,
    val inGameOrder: Int,
    /** The [ParrotUnlock.id] that must be bought first, if any. */
    val requiresUnlockId: String?,
    val hint: String,
    val solution: String,
    val itemIds: List<String>,
)

/** Something the island's parrots build for walnuts (iOS `GDParrotUnlock`). [id] is persisted ([IslandDomains.PARROT_UNLOCKS]). */
data class ParrotUnlock(
    val id: String,
    val name: String,
    val area: IslandArea,
    val walnutCost: Int,
    val inGameOrder: Int,
    val prerequisiteIds: List<String>,
)

/** What an Island Trader barter gives (iOS `GDIslandTrade.ReceiveKind`). */
enum class TradeReceiveKind(val raw: String) {
    ITEM("item"),
    RECIPE("recipe"),
    ;

    companion object {
        fun fromRaw(raw: String): TradeReceiveKind? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * When an Island Trader barter is stocked (iOS `GDIslandTrade.Availability`). iOS declares `oddDays` too, which no
 * bundled row uses; it is kept so a row naming it decodes as on iOS (D1).
 */
enum class TradeAvailability(val raw: String) {
    ALWAYS("always"),
    WEEKDAYS("weekdays"),
    EVEN_DAYS("evenDays"),
    ODD_DAYS("oddDays"),
    CONDITIONAL("conditional"),
    ;

    companion object {
        fun fromRaw(raw: String): TradeAvailability? = entries.firstOrNull { it.raw == raw }
    }
}

/** One Island Trader barter (iOS `GDIslandTrade`). */
data class IslandTrade(
    val id: String,
    val giveItemId: String,
    val giveQuantity: Int,
    /** For a recipe trade, the dish the recipe makes. */
    val receiveItemId: String,
    val receiveQuantity: Int,
    val receiveKind: TradeReceiveKind,
    val availability: TradeAvailability,
    /** Lower-case English weekday names, set when [availability] is [TradeAvailability.WEEKDAYS]; else empty. */
    val weekdays: List<String>,
    val availabilityNote: String?,
)

/** One slot of a Field Office collection (iOS `GDFieldOfficeCollection.Slot`). */
data class FieldOfficeSlot(val itemId: String, val quantity: Int)

/** A donation set at the Island Field Office (iOS `GDFieldOfficeCollection`). */
data class FieldOfficeCollection(
    val id: String,
    val name: String,
    val inGameOrder: Int,
    val slots: List<FieldOfficeSlot>,
    val walnutReward: Int,
    /** The [IslandWalnut.id] this reward is counted in. */
    val walnutId: String,
)

/** A journal scrap (iOS `GDJournalScrap`); [location] says where its clue points, in the app's words. */
data class JournalScrap(
    val id: String,
    val number: Int,
    val location: String,
    val walnutId: String?,
)

/** The five island tables, each in iOS's order. */
data class IslandTables(
    /** By `inGameOrder` (the tracker's order). */
    val walnuts: List<IslandWalnut>,
    /** By `inGameOrder` (the wiki's reward order). */
    val parrotUnlocks: List<ParrotUnlock>,
    /** In table order. */
    val trades: List<IslandTrade>,
    /** By `inGameOrder`. */
    val fieldOfficeCollections: List<FieldOfficeCollection>,
    /** By `number`. */
    val journalScraps: List<JournalScrap>,
) {
    companion object {
        const val WALNUTS = "Walnuts"
        const val PARROT_UNLOCKS = "ParrotUnlocks"
        const val TRADES = "IslandTraderTrades"
        const val FIELD_OFFICE_COLLECTIONS = "FieldOfficeCollections"
        const val JOURNAL_SCRAPS = "JournalScraps"

        /**
         * iOS `walnuts()`, `parrotUnlocks()`, `islandTrades()`, `fieldOfficeCollections()`, `journalScraps()`: a walnut
         * with an unknown area or method, an unlock with an unknown area and a trade with an unknown kind or
         * availability are dropped (iOS `dto` nil); no collection or scrap is dropped. A file that cannot be read or
         * decoded throws here (the Android [GuideData] convention), where iOS reads no rows.
         */
        suspend fun of(guideData: GuideData): IslandTables = IslandTables(
            walnuts = guideData.typedTable(WALNUTS, WalnutJson::class.java).rows
                .mapNotNull(WalnutJson::toRow).sortedBy { it.inGameOrder },
            parrotUnlocks = guideData.typedTable(PARROT_UNLOCKS, ParrotUnlockJson::class.java).rows
                .mapNotNull(ParrotUnlockJson::toRow).sortedBy { it.inGameOrder },
            trades = guideData.typedTable(TRADES, TradeJson::class.java).rows.mapNotNull(TradeJson::toRow),
            fieldOfficeCollections = guideData.typedTable(FIELD_OFFICE_COLLECTIONS, CollectionJson::class.java).rows
                .map(CollectionJson::toRow).sortedBy { it.inGameOrder },
            journalScraps = guideData.typedTable(JOURNAL_SCRAPS, ScrapJson::class.java).rows
                .map(ScrapJson::toRow).sortedBy { it.number },
        )
    }

    /** `Walnuts.json` as parsed: enums stay strings so an unknown one drops the row; `itemIds` may be absent. */
    internal data class WalnutJson(
        val id: String,
        val area: String,
        val method: String,
        val count: Int,
        val inGameOrder: Int,
        val requiresUnlockId: String?,
        val hint: String,
        val solution: String,
        val itemIds: List<String>?,
    ) {
        fun toRow(): IslandWalnut? {
            val area = IslandArea.fromRaw(area) ?: return null
            val method = WalnutMethod.fromRaw(method) ?: return null
            return IslandWalnut(id, area, method, count, inGameOrder, requiresUnlockId, hint, solution, itemIds.orEmpty())
        }
    }

    /** `ParrotUnlocks.json` as parsed: an unknown area drops the row. */
    internal data class ParrotUnlockJson(
        val id: String,
        val name: String,
        val area: String,
        val walnutCost: Int,
        val inGameOrder: Int,
        val prerequisiteIds: List<String>,
    ) {
        fun toRow(): ParrotUnlock? {
            val area = IslandArea.fromRaw(area) ?: return null
            return ParrotUnlock(id, name, area, walnutCost, inGameOrder, prerequisiteIds)
        }
    }

    /** `IslandTraderTrades.json` as parsed; `weekdays` may be null or absent. */
    internal data class TradeJson(
        val id: String,
        val giveItemId: String,
        val giveQuantity: Int,
        val receiveItemId: String,
        val receiveQuantity: Int,
        val receiveKind: String,
        val availability: String,
        val weekdays: List<String>?,
        val availabilityNote: String?,
    ) {
        fun toRow(): IslandTrade? {
            val kind = TradeReceiveKind.fromRaw(receiveKind) ?: return null
            val availability = TradeAvailability.fromRaw(availability) ?: return null
            return IslandTrade(
                id, giveItemId, giveQuantity, receiveItemId, receiveQuantity, kind, availability, weekdays.orEmpty(),
                availabilityNote,
            )
        }
    }

    /** `FieldOfficeCollections.json` as parsed. */
    internal data class CollectionJson(
        val id: String,
        val name: String,
        val inGameOrder: Int,
        val slots: List<SlotJson>,
        val walnutReward: Int,
        val walnutId: String,
    ) {
        data class SlotJson(val itemId: String, val quantity: Int)

        fun toRow(): FieldOfficeCollection = FieldOfficeCollection(
            id, name, inGameOrder, slots.map { FieldOfficeSlot(it.itemId, it.quantity) }, walnutReward, walnutId,
        )
    }

    /** `JournalScraps.json` as parsed. */
    internal data class ScrapJson(val id: String, val number: Int, val location: String, val walnutId: String?) {
        fun toRow(): JournalScrap = JournalScrap(id, number, location, walnutId)
    }
}
