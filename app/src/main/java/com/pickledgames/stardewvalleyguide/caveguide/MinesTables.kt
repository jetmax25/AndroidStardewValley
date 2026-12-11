package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.squareup.moshi.JsonDataException
import java.io.FileNotFoundException

// ASV-560: the Mines tables (`MineFloors`, `GuildShopUnlocks`, `MinePrepItems`, `MinesRules`), typed through
// `GuideData.typedTable`. The types are iOS `GDMineFloor`, `GDGuildShopUnlock`, `GDMinePrepCategory` and
// `GDMinesRules` (`Packages/GuideData/Sources/GuideData/GDMines.swift` at `034ccf35`); the drop rules are their decoders
// `MineFloorRow`, `GuildShopUnlockRow`, `MinePrepCategoryRow` and `MinesRulesRow` (`PipelineRows.swift`); the order is
// `PipelineGuideDataLoader`'s `cachedMineFloors`, `cachedGuildShopUnlocks`, `cachedMinePrepItems` and `cachedMinesRules`.
// Data only: no progress, no model (the planner is ASV-563).

/** iOS `GDMineFloor.Band`: floors 1–39, 40–79, 80–119, and 120. */
enum class MineBand(val raw: String) {
    EARTH("earth"),
    FROZEN("frozen"),
    LAVA("lava"),
    BOTTOM("bottom"),
    ;

    companion object {
        fun fromRaw(raw: String): MineBand? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDMineFloor.SpecialFloor`: what a floor *can* become on a given day, never how likely it is. */
enum class MineSpecialFloor(val raw: String) {
    /** Monsters must all be killed before a ladder appears. */
    INFESTED("infested"),

    /** An infested floor filled with slimes. */
    SLIME_INFESTED("slimeInfested"),

    /** A floor of mushrooms and few rocks (floors 81–119 only). */
    MUSHROOM("mushroom"),

    /** A dungeon floor like the Quarry Mine's, once the Quarry Mine has been entered. */
    QUARRY("quarry"),
    ;

    companion object {
        fun fromRaw(raw: String): MineSpecialFloor? = entries.firstOrNull { it.raw == raw }
    }
}

/** A reward floor's chest (iOS `GDMineFloor.Treasure`). */
data class MineTreasure(
    val itemId: String,
    /** Set when remixed mine rewards can put a different item in the chest. */
    val note: String?,
)

/**
 * One floor of the Mines, 1–120 (iOS `GDMineFloor`). Floors that are multiples of 10 are reward rooms: no monsters,
 * rocks or forage, and usually a [treasure] chest.
 */
data class MineFloor(
    /** `floor-<n>`. */
    val id: String,
    val floor: Int,
    val band: MineBand,
    /** The floor table's theme for the floor's 9-floor row; null on reward floors. */
    val subTheme: String?,
    val isElevatorStop: Boolean,
    val ores: List<String>,
    val gems: List<String>,
    val geodes: List<String>,
    val forage: List<String>,
    /** Monster ids (`monsters/MonstersRows.kt` `MonsterRow.id`) met in the normal Mines. */
    val monsterIds: List<String>,
    /** Monster ids met while the Mines are dangerous. */
    val dangerousMonsterIds: List<String>,
    val possibleSpecialFloors: List<MineSpecialFloor>,
    val treasure: MineTreasure?,
    val note: String?,
)

/** iOS `GDGuildShopUnlock.Category`. */
enum class GuildShopCategory(val raw: String) {
    WEAPON("weapon"),
    BOOTS("boots"),
    RING("ring"),
    SLINGSHOT("slingshot"),
    AMMO("ammo"),
    OTHER("other"),
    ;

    companion object {
        fun fromRaw(raw: String): GuildShopCategory? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * An Adventurer's Guild item and the deepest Mines floor needed to buy it, 0 when sold from the start
 * (iOS `GDGuildShopUnlock`).
 */
data class GuildShopUnlock(
    /** The item's slug (`lava-katana`). */
    val id: String,
    val itemId: String,
    val price: Int,
    val unlockFloor: Int,
    val category: GuildShopCategory,
)

/** iOS `GDMinePrepCategory.Kind`: the prep category's id. */
enum class MinePrepKind(val raw: String) {
    FOOD("food"),
    HEALING("healing"),
    BOMBS("bombs"),
    STAIRCASES("staircases"),
    WEAPON("weapon"),
    OTHER("other"),
    ;

    companion object {
        fun fromRaw(raw: String): MinePrepKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** A kind of thing to bring into the Mines, with the items that fill it (iOS `GDMinePrepCategory`). */
data class MinePrepCategory(
    val id: MinePrepKind,
    val name: String,
    val inGameOrder: Int,
    val itemIds: List<String>,
    /** One line, in the app's own words, on what these items do. */
    val purpose: String,
)

/** The day the Mines open (iOS `GDMinesRules.OpenDate`). */
data class MinesOpenDate(val season: Season, val day: Int, val year: Int)

/** Facts about the Mines as a whole, one row (iOS `GDMinesRules`). */
data class MinesRules(
    val openDate: MinesOpenDate,
    /** The elevator stops on every floor that is a multiple of this. */
    val elevatorInterval: Int,
    val floorCount: Int,
    /** The ways the Mines turn dangerous, in the app's own words. */
    val dangerousModeSources: List<String>,
)

/** The four Mines tables, each in iOS's order. */
data class MinesTables(
    /** iOS `mineFloors()`: floors 1 to 120, in floor order. */
    val floors: List<MineFloor>,
    /** iOS `guildShopUnlocks()`: by unlock floor, then id. */
    val guildShop: List<GuildShopUnlock>,
    /** iOS `minePrepItems()`: by `inGameOrder`. */
    val prep: List<MinePrepCategory>,
    /**
     * iOS `minesRules()`: null when the file is missing or does not decode, has no row, or its first row has an unknown
     * season.
     */
    val rules: MinesRules?,
) {
    companion object {
        const val MINE_FLOORS = "MineFloors"
        const val GUILD_SHOP_UNLOCKS = "GuildShopUnlocks"
        const val MINE_PREP_ITEMS = "MinePrepItems"
        const val MINES_RULES = "MinesRules"

        /**
         * A floor with an unknown band or special floor, a guild row with an unknown category, a prep row with an unknown
         * id and a rules row with an unknown season are dropped (iOS `dto` nil, `compactMap(\.dto)`). The floors, guild
         * and prep files throw here when they are missing or cannot be decoded (the Android [GuideData] convention, where
         * iOS reads no rows); a missing or undecodable rules file (a row without its `id`, say) is null rules, as iOS's
         * optional.
         */
        suspend fun of(guideData: GuideData): MinesTables = MinesTables(
            floors = guideData.typedTable(MINE_FLOORS, MineFloorJson::class.java).rows
                .mapNotNull(MineFloorJson::toRow).sortedBy { it.floor },
            guildShop = guideData.typedTable(GUILD_SHOP_UNLOCKS, GuildShopUnlockJson::class.java).rows
                .mapNotNull(GuildShopUnlockJson::toRow).sortedWith(compareBy({ it.unlockFloor }, { it.id })),
            prep = guideData.typedTable(MINE_PREP_ITEMS, MinePrepCategoryJson::class.java).rows
                .mapNotNull(MinePrepCategoryJson::toRow).sortedBy { it.inGameOrder },
            rules = rulesOf(guideData),
        )

        /** iOS `table(...)?.rows.first?.dto`: a table that fails to load is nil; only the first row is read. */
        private suspend fun rulesOf(guideData: GuideData): MinesRules? {
            val rows = try {
                guideData.typedTable(MINES_RULES, MinesRulesJson::class.java).rows
            } catch (e: FileNotFoundException) {
                return null
            } catch (e: JsonDataException) {
                return null
            }
            return rows.firstOrNull()?.toRow()
        }
    }

    /** `MineFloors.json` as parsed: enums stay strings so an unknown one drops the row. */
    internal data class MineFloorJson(
        val id: String,
        val floor: Int,
        val band: String,
        val subTheme: String?,
        val isElevatorStop: Boolean,
        val ores: List<String>,
        val gems: List<String>,
        val geodes: List<String>,
        val forage: List<String>,
        val monsters: List<String>,
        val dangerousMonsters: List<String>,
        val possibleSpecialFloors: List<String>,
        val treasure: TreasureJson?,
        val note: String?,
    ) {
        data class TreasureJson(val itemId: String, val note: String?)

        fun toRow(): MineFloor? {
            val band = MineBand.fromRaw(band) ?: return null
            val special = possibleSpecialFloors.mapNotNull(MineSpecialFloor::fromRaw)
            if (special.size != possibleSpecialFloors.size) return null
            return MineFloor(
                id, floor, band, subTheme, isElevatorStop, ores, gems, geodes, forage, monsters, dangerousMonsters,
                special, treasure?.let { MineTreasure(it.itemId, it.note) }, note,
            )
        }
    }

    /** `GuildShopUnlocks.json` as parsed. */
    internal data class GuildShopUnlockJson(
        val id: String,
        val itemId: String,
        val price: Int,
        val unlockFloor: Int,
        val category: String,
    ) {
        fun toRow(): GuildShopUnlock? {
            val category = GuildShopCategory.fromRaw(category) ?: return null
            return GuildShopUnlock(id, itemId, price, unlockFloor, category)
        }
    }

    /** `MinePrepItems.json` as parsed. */
    internal data class MinePrepCategoryJson(
        val id: String,
        val name: String,
        val inGameOrder: Int,
        val itemIds: List<String>,
        val purpose: String,
    ) {
        fun toRow(): MinePrepCategory? {
            val kind = MinePrepKind.fromRaw(id) ?: return null
            return MinePrepCategory(kind, name, inGameOrder, itemIds, purpose)
        }
    }

    /**
     * `MinesRules.json` as parsed. [id] (`mines`) is read but unused, as iOS `MinesRulesRow.id`: required, so a row
     * without it fails the table.
     */
    internal data class MinesRulesJson(
        val id: String,
        val openDate: OpenDateJson,
        val elevatorInterval: Int,
        val floorCount: Int,
        val dangerousModeSources: List<String>,
    ) {
        data class OpenDateJson(val season: String, val day: Int, val year: Int)

        fun toRow(): MinesRules? {
            // iOS `GDSeason(rawValue:)`: an unknown season is nil (`Season.fromRaw` would default to spring).
            val season = Season.entries.firstOrNull { it.raw == openDate.season } ?: return null
            return MinesRules(
                MinesOpenDate(season, openDate.day, openDate.year), elevatorInterval, floorCount, dangerousModeSources,
            )
        }
    }
}
