package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideTable

/**
 * One `FruitTrees.json` row: iOS `GDFruitTree` (`GuideData` at `034ccf35`). [seasons] are raw season names as the table
 * writes them; read them through [knownSeasons]. [saplingPrice] is null for a sapling no shop sells (Banana, Mango).
 */
data class FruitTreeRow(
    val id: String,
    val name: String,
    val fruitItemId: String,
    val saplingItemId: String?,
    val seasons: List<String>,
    val daysToMature: Int,
    val saplingPrice: Int?,
    val inGameOrder: Int?,
)

/** The bundled `FruitTrees.json`, typed in this feature (LANES: `guidedata/Rows.kt` has no writer in sprint 6). */
suspend fun GuideData.fruitTrees(): GuideTable<FruitTreeRow> = typedTable(FRUIT_TREES_TABLE, FruitTreeRow::class.java)

/** The table name of [fruitTrees]. */
const val FRUIT_TREES_TABLE: String = "FruitTrees"

/**
 * The seasons named in [raw], in the game's order. A name this build does not know is no season (iOS
 * `GDSeason(rawValue:)` gives nil), never `Season.fromRaw`'s spring fallback.
 */
fun knownSeasons(raw: List<String>): List<Season> = Season.entries.filter { it.raw in raw }

/** The crop's seasons ([knownSeasons]): iOS `Crop.seasons`. */
val CropRow.knownSeasons: List<Season> get() = knownSeasons(seasons)

/**
 * The tree's fruiting seasons in the table's order (iOS `FruitTreeRow.dto`: `seasons.compactMap(GDSeason.init)`,
 * `PipelineRows.swift:225-243` at `034ccf35`), a name this build does not know left out, never `Season.fromRaw`'s spring
 * fallback. Crops keep [knownSeasons] in game order (iOS `decodeAvailability` reads a set back).
 */
val FruitTreeRow.knownSeasons: List<Season>
    get() = seasons.mapNotNull { raw -> Season.entries.firstOrNull { it.raw == raw } }

/**
 * Every season name is one this build knows. iOS's loader drops a tree that fails this (`FruitTreeRow.dto` is nil,
 * `PipelineGuideDataLoader.swift:661-662` `compactMap(\.dto)`), so no list or page holds it.
 */
val FruitTreeRow.isFullyKnown: Boolean get() = knownSeasons.size == seasons.size

/**
 * The tree [id] as iOS's loader holds it: null for an id the table does not hold and for a tree that is not
 * [isFullyKnown]. The fruit's item page and the tree page both look a tree up here.
 */
fun List<FruitTreeRow>.known(id: String): FruitTreeRow? = firstOrNull { it.id == id && it.isFullyKnown }

/** Days to grow with no modifier, the summed stages: iOS `GDCrop.growthTime`, the Time sort's figure. */
val CropRow.growthTime: Int get() = stages.sum()

/** Days between harvests, or null for a crop that does not regrow (`regrowthDays` 0 or null; iOS maps 0 to nil). */
val CropRow.regrowth: Int? get() = regrowthDays?.takeIf { it > 0 }

/** Regrowing is `regrowthDays > 0` (LANES, `guidedata/Rows.kt`). */
val CropRow.isRegrowing: Boolean get() = regrowth != null

/**
 * The normal-quality sell price: iOS `stats[.common]?.price`. Null when the table has none, and when the normal quality
 * lacks its energy or health: iOS `StatRow.dto` keeps a quality only when price, energy and health all exist
 * (`PipelineRows.swift:37-63` at `034ccf35`; as [com.pickledgames.stardewvalleyguide.ui.crops.CropPageFacts.statRows]).
 */
val CropRow.sellPrice: Int?
    get() {
        val base = stats.base ?: return null
        if (base.energy == null || base.health == null) return null
        return base.price
    }

/** Legacy's seed art: the seed's own name, else `<Name>_Seeds` (iOS `Crop.seedAssetName`). */
val CropRow.seedAssetName: String get() = seedName ?: "${name}_Seeds"

/**
 * One figure of a row: what is drawn ([text]), what a screen reader says ([accessibilityLabel]) and which icon the
 * screen puts beside it ([kind]): iOS `StardewRowStat`, without the art.
 */
data class CropFigure(val kind: Kind, val text: String, val accessibilityLabel: String) {
    /** The icon beside the figure (iOS `figures(of:)`): the seed's art, gold, the calendar, or none. */
    enum class Kind {
        /** The seed price, beside the seed's art ([CropRow.seedAssetName]). */
        SEED_PRICE,

        /** The sell price, beside gold. */
        SELL_PRICE,

        /** Days to grow ("10 (3)" for a regrowing crop), beside the calendar. */
        DAYS,

        /** Gold per day ("3.75/day"), beside gold; only under the Gold/Day sort. */
        GOLD_PER_DAY,

        /** "Last safe day: N", no icon; only while Season is the farm's season. */
        LAST_SAFE_DAY,

        /** A fruit tree's seasons, no icon. */
        SEASONS,

        /** A fruit tree's days to mature, beside the calendar. */
        DAYS_TO_MATURE,

        /** A fruit tree's sapling price, beside gold. */
        SAPLING_PRICE,
    }
}

/** One crop row of the list: the crop and its figures, a missing figure left out (never 0). */
data class CropListRow(val crop: CropRow, val figures: List<CropFigure>) {
    val name: String get() = crop.name
    val itemId: String get() = crop.itemId

    /** "Parsnip, Seeds 20 gold, sells for 35 gold, 4 days": the name, then each figure's words (iOS's cell label). */
    val accessibilityLabel: String get() = (listOf(name) + figures.map { it.accessibilityLabel }).joinToString(", ")
}

/** One fruit tree row of the list's "Fruit trees" section; it opens the fruit's item ([FruitTreeRow.fruitItemId]). */
data class FruitTreeListRow(val tree: FruitTreeRow, val figures: List<CropFigure>) {
    val name: String get() = tree.name

    val accessibilityLabel: String get() = (listOf(name) + figures.map { it.accessibilityLabel }).joinToString(", ")
}
