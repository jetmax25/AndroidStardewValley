package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-502: the Festivals table as the festival screens read it: iOS `festivals()` (`PipelineGuideDataLoader.swift:638-639`
// at `034ccf35`, by `inGameOrder`) over `FestivalRow.dto` (`PipelineRows.swift:1039-1057`), which drops a festival with an
// unknown season, shop-stock kind or bring purpose. The row type is `guidedata.FestivalRow` (its `endTime` KDoc states
// the next-day rule); `search/providers/WorldSearchRows.kt` keeps its own `festivalRows()` (sprint 6b README decision 10).

/** A festival shop row's kind: iOS `GDFestival.ShopItem.Kind`. [raw] is the table's value. */
enum class FestivalStockKind(val raw: String) {
    ITEM("item"),

    /** The recipe for the row's item, not the item itself. */
    RECIPE("recipe"),
    ;

    companion object {
        fun fromRaw(raw: String): FestivalStockKind? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * What a bring entry is for: iOS `GDFestival.BringEntry.Purpose`. [raw] is the table's value and the last part of a
 * `festivalBring` id (ASV-503): persisted, never change it.
 */
enum class FestivalBringPurpose(val raw: String) {
    EGG_HUNT("eggHunt"),
    LUAU_SOUP("luauSoup"),
    GRANGE_DISPLAY("grangeDisplay"),
    OTHER("other"),
    ;

    companion object {
        fun fromRaw(raw: String): FestivalBringPurpose? = entries.firstOrNull { it.raw == raw }
    }
}

/** The festival's season; null for a spelling this build does not know (a row [FestivalTables.of] drops). */
val FestivalRow.seasonOrNull: Season? get() = Season.entries.firstOrNull { it.raw == season }

/** The year's festivals, by `inGameOrder` as [load] reads them (iOS `festivals()`). */
class FestivalTables(val festivals: List<FestivalRow>) {

    private val byId: Map<String, FestivalRow> = festivals.associateBy { it.id }

    /** The festival with [id], or null when the tables hold none (iOS `festivals.first { $0.id == id }`). */
    fun festival(id: String): FestivalRow? = byId[id]

    companion object {
        /**
         * iOS `festivals()`: `Festivals.json`'s rows that decode, by `inGameOrder`. A file that cannot be read or decoded
         * throws here (the Android [GuideData] convention), where iOS reads no rows.
         */
        suspend fun load(guideData: GuideData): FestivalTables = of(guideData.festivals().rows)

        /** [rows] as iOS reads them: a row [isDecodable] refuses is dropped, the rest by `inGameOrder`. */
        fun of(rows: List<FestivalRow>): FestivalTables =
            FestivalTables(rows.filter(::isDecodable).sortedBy { it.inGameOrder })

        /** iOS `FestivalRow.dto` is non-nil: a known season, every stock kind known, every bring purpose known. */
        fun isDecodable(row: FestivalRow): Boolean =
            row.seasonOrNull != null &&
                row.shopStock.all { FestivalStockKind.fromRaw(it.kind) != null } &&
                row.bringList.all { FestivalBringPurpose.fromRaw(it.purpose) != null }
    }
}
