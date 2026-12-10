package com.pickledgames.stardewvalleyguide.guidedata

// Typed rows for the tables sprints 2–3 read first. Field names and nullability mirror the
// iOS generator (`tools/content/tables/*.py` at the pinned iOS commit) and its Swift decoders
// (`Packages/GuideData/Sources/GuideData/PipelineRows.swift`): a field is nullable here when the
// Swift decoder or the generator allows null or absence, even if every pinned row has a value.
// Moshi rejects a missing non-null field, so the loader tests catch drift.
// Enum-like strings (seasons, tastes, kinds) stay strings until a screen needs a closed set.

// Items

data class ItemRow(
    val id: String,
    val name: String,
    val category: String?,
    val spriteKey: String?,
    val sellPrices: QualityPrices,
    val sources: List<ItemSource>,
    val aliases: List<String>,
)

data class ItemSource(
    val kind: String,
    val detail: String?,
    val seasons: List<String>,
    val times: List<TimeRange>?,
    /** Absent or `"any"` means no restriction. */
    val weather: String?,
)

// Villagers, gift tastes

data class VillagerRow(
    val id: String,
    val name: String,
    val birthday: Birthday?,
    val marriageable: Boolean,
    val giftable: Boolean,
    val events: List<HeartEvent>,
)

data class Birthday(
    val season: String?,
    val day: Int,
)

data class HeartEvent(
    val id: Int,
    val hearts: Int,
    val trigger: String,
    val details: String,
    val choices: List<EventChoice>,
    val spouseOnly: Boolean,
)

data class EventChoice(
    val option: String,
    val reaction: Int,
)

data class GiftTasteRow(
    val id: String,
    val villagerId: String,
    val itemId: String,
    val itemName: String,
    val taste: String,
)

// Bundles

data class BundleRow(
    val id: String,
    val name: String,
    val room: String,
    val roomReward: String,
    val variant: String,
    val needed: Int,
    val itemPickCount: Int?,
    val items: List<BundleItem>,
    val reward: BundleReward,
)

data class BundleItem(
    val name: String,
    val itemId: String?,
    val quantity: Int,
    val minQuality: String?,
    val alternativeGroup: Int?,
    val seasons: List<String>,
    val guide: List<String>,
    val travelingMerchant: Boolean,
)

data class BundleReward(
    val name: String,
    val itemId: String?,
    val quantity: Int,
)

data class BundleSlotRow(
    val id: String,
    val room: String,
    val inGameOrder: Int,
    /** The standard bundle at the same `inGameOrder`; null when the remixed room has more slots than the standard one. */
    val standardBundleId: String?,
    val remixOptionIds: List<String>,
)

// Fish, crops

data class FishRow(
    val id: String,
    val itemId: String,
    val name: String,
    val description: String,
    val seasons: List<String>,
    val locations: List<String>,
    val times: List<TimeRange>,
    val weather: String,
    val behavior: String,
    val difficulty: Int,
    val fishingLevel: Int,
    val xp: Int,
    val legendary: Boolean,
    val stats: QualityStats,
)

data class CropRow(
    val id: String,
    val itemId: String,
    val name: String,
    val seedName: String?,
    val seedItemId: String?,
    val seasons: List<String>,
    val stages: List<Int>,
    /** Days between harvests after the first; `0` (or null) means the crop does not regrow. */
    val regrowthDays: Int?,
    val seedPrice: Int?,
    val goldPerDay: Double?,
    val stats: QualityStats,
    val harvestYield: HarvestYield?,
    val isPaddy: Boolean,
    val isTrellis: Boolean,
    val canBeGiant: Boolean,
    val seedPrices: List<SeedPrice>,
    val inGameOrder: Int?,
)

data class HarvestYield(
    val min: Int,
    val max: Int,
    val extraChance: Double,
)

data class SeedPrice(
    val shop: String,
    val price: Int,
)

// Museum

data class MuseumRow(
    val id: String,
    val name: String,
    val kind: String,
    val itemId: String?,
    val description: String,
    val locations: List<String>,
    val price: Int?,
    /** Mine floors the item drops on; absent for most rows. */
    val mines: FloorRange?,
)

data class FloorRange(
    val min: Int,
    val max: Int,
)

// Cooking and crafting recipes

data class RecipeRow(
    val id: String,
    val name: String,
    val kind: String,
    val legacyKey: Int,
    val ingredients: List<RecipeIngredient>,
    val sources: List<String>,
    val buff: String?,
    val stats: StatRow,
)

data class RecipeIngredient(
    val name: String,
    val itemId: String?,
    val count: Int,
)

data class CraftingRecipeRow(
    val id: String,
    val name: String,
    val kind: String,
    val category: String,
    val inGameOrder: Int,
    val countsForPerfection: Boolean,
    val outputItemId: String,
    val outputQuantity: Int,
    /** Each ingredient names exactly one of `itemId` or `category`. */
    val ingredients: List<CraftingIngredient>,
    val unlock: CraftingUnlock,
)

data class CraftingIngredient(
    val itemId: String?,
    val category: String?,
    val count: Int,
)

data class CraftingUnlock(
    val kind: String,
    val text: String,
    val skill: String?,
    val level: Int?,
    val villagerId: String?,
    val hearts: Int?,
    val shop: String?,
    val price: Int?,
    val priceItemId: String?,
)

// Festivals

data class FestivalRow(
    val id: String,
    val name: String,
    val season: String,
    val days: List<Int>,
    /** 24-hour `"HH:MM"`, e.g. `"09:00"`. */
    val startTime: String,
    /**
     * 24-hour `"HH:MM"`, e.g. `"14:00"`. An [endTime] earlier than [startTime] (and not `"00:00"`, midnight) ends on
     * the next day, e.g. `"22:00"`–`"02:00"`, so never compare the two as times of one day (iOS
     * `FestivalText.hours`, `FestivalText.swift:76-80`).
     */
    val endTime: String,
    val location: String,
    val summary: String,
    val shopsClosed: Boolean,
    val inGameOrder: Int,
    val minigameTips: List<String>,
    val bringList: List<FestivalBringItem>,
    val shopStock: List<FestivalStock>,
)

/** An entry names items, a category rule, or both. */
data class FestivalBringItem(
    val purpose: String,
    val itemIds: List<String>,
    val categoryRule: String?,
    val note: String?,
)

data class FestivalStock(
    val itemId: String,
    val kind: String,
    val price: Int,
    val limit: Int?,
    val currencyItemId: String?,
)

// Schedules

data class ScheduleRow(
    /** The villager id. */
    val id: String,
    val variants: List<ScheduleVariant>,
)

data class ScheduleVariant(
    val id: String,
    val label: String,
    val priority: Int,
    val condition: ScheduleCondition,
    val entries: List<ScheduleEntry>,
)

data class ScheduleCondition(
    val seasons: List<String>,
    val weekdays: List<String>,
    val daysOfMonth: List<Int>,
    val year: Int?,
    val rain: Boolean?,
    val flags: List<String>,
    val notFlags: List<String>,
    val eventSeen: String?,
    val hearts: List<HeartsCondition>,
    val alternativeGroup: String?,
)

data class HeartsCondition(
    val villagerId: String,
    val atLeast: Int?,
    val below: Int?,
)

data class ScheduleEntry(
    /** Game clock `HHMM`, 600…2600 (e.g. 1030 = 10:30 am, 2540 = 1:40 am the next day). Not `TimeRange`'s hour scale. */
    val time: Int,
    val locationId: String,
    val locationName: String,
    val note: String?,
)
