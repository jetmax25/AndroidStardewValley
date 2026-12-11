package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.squareup.moshi.JsonDataException
import java.io.FileNotFoundException

// ASV-561: the cave-area tables (`SkullCavernRules`, `QiFloorTargets`, `SkullCavernPlannerConstants`, `VolcanoFloors`,
// `VolcanoDwarfShop`, `ForgeEnchantments`, `CaveSecretAreas`), typed through `GuideData.typedTable`. The types are iOS
// `GDCaveAreas.swift`'s (`Packages/GuideData/Sources/GuideData/GDCaveAreas.swift` at `034ccf35`); the drop rules are
// their decoders (`PipelineRows.swift`, `SkullCavernRulesRow` … `CaveSecretAreaRow`); the order is
// `PipelineGuideDataLoader`'s `cachedSkullCavernRules` … `cachedCaveSecretAreas`. Data only: the Skull Cavern planner
// is ASV-572, the Volcano, Forge and secret-area engines ASV-575.

/** The Fortune Teller's five daily-luck tiers, best first (iOS `GDLuckTier`). [raw] is the JSON's and is persisted. */
enum class LuckTier(val raw: String) {
    VERY_GOOD("veryGood"),
    GOOD("good"),
    NEUTRAL("neutral"),
    BAD("bad"),
    VERY_BAD("veryBad"),
    ;

    companion object {
        fun fromRaw(raw: String): LuckTier? = entries.firstOrNull { it.raw == raw }
    }
}

/** Facts about the Skull Cavern as a whole, one row (iOS `GDSkullCavernRules`). */
data class SkullCavernRules(
    /** The Skull Key. */
    val unlockItemId: String,
    val openHours: OpenHours,
    /** All five tiers, best first. */
    val luckTiers: List<LuckTierLabel>,
    /** Short facts, in the app's own words. */
    val facts: List<String>,
) {
    /** The cavern never closes; these are the hours of the bus that takes the player to the Desert (`via` "bus"). */
    data class OpenHours(
        /** `"HH:mm"`, 24-hour. */
        val opens: String,
        val closes: String,
        val via: String,
    )

    /** A luck tier with the app's own label, in the Fortune Teller's order (`inGameOrder` 1 = best). */
    data class LuckTierLabel(val tier: LuckTier, val label: String, val inGameOrder: Int)
}

/** A quest or special order from Mr. Qi whose goal is reaching a cave floor (iOS `GDQiFloorTarget`). */
data class QiFloorTarget(
    /** The name's slug (`"qis-challenge"`). */
    val id: String,
    val source: Source,
    /** The quest or order's name, free text (there is no quests table to point at). */
    val sourceId: String,
    val cave: Cave,
    val targetFloor: Int,
    /** The cave turns dangerous while the order runs. */
    val dangerous: Boolean,
    /** Days allowed; null for the story quest, which has no limit. */
    val timeLimitDays: Int?,
    /** The reward, in the app's own short words. */
    val reward: String,
) {
    enum class Source(val raw: String) {
        QUEST("quest"),
        SPECIAL_ORDER("specialOrder"),
        ;

        companion object {
            fun fromRaw(raw: String): Source? = entries.firstOrNull { it.raw == raw }
        }
    }

    enum class Cave(val raw: String) {
        SKULL_CAVERN("skullCavern"),
        MINES("mines"),
        ;

        companion object {
            fun fromRaw(raw: String): Cave? = entries.firstOrNull { it.raw == raw }
        }
    }
}

/**
 * The Skull Cavern planner's heuristic, one row (iOS `GDSkullCavernPlannerConstants`). **An app estimate, not game
 * data** ([isAppEstimate] is always true): the planner labels its output "Estimate" and shows the arithmetic.
 */
data class SkullCavernPlannerConstants(
    val isAppEstimate: Boolean,
    /** Cherry-bomb equivalents per explosive (every case present). */
    val explosiveWeights: Map<Explosive, Int>,
    /** Cherry-bomb equivalents one floor costs on a day of each luck tier (every tier present). */
    val cherryEquivalentsPerFloor: Map<LuckTier, Int>,
) {
    enum class Explosive(val raw: String) {
        CHERRY_BOMB("cherryBomb"),
        BOMB("bomb"),
        MEGA_BOMB("megaBomb"),
        ;

        companion object {
            fun fromRaw(raw: String): Explosive? = entries.firstOrNull { it.raw == raw }
        }
    }
}

/** iOS `GDVolcanoFloor.Feature`. */
enum class VolcanoFeature(val raw: String) {
    /** The dwarf's shop (and a water pool); no monsters spawn here. */
    DWARF_SHOP("dwarfShop"),

    /** A parrot can dig an exit to the outside here, for Golden Walnuts. */
    PARROT_EXIT("parrotExit"),

    /** A chest is always on this floor. */
    CHEST("chest"),
    FORGE("forge"),

    /** The Volcano Caldera, the dungeon's last floor. */
    CALDERA("caldera"),
    ;

    companion object {
        fun fromRaw(raw: String): VolcanoFeature? = entries.firstOrNull { it.raw == raw }
    }
}

/** One floor of the Volcano Dungeon, in the wiki's numbering 1–10 (iOS `GDVolcanoFloor`). */
data class VolcanoFloor(
    /** `"volcano-<n>"`. */
    val id: String,
    val floor: Int,
    val features: List<VolcanoFeature>,
    /**
     * Monster ids (`monsters/MonstersRows.kt` `MonsterRow.id`) only, never drops. The wiki lists the dungeon's monsters
     * once, so every floor with monsters carries the whole list.
     */
    val monsterIds: List<String>,
    /** What the floor's mining nodes can hold. */
    val resources: List<String>,
)

/** An item the Volcano Dungeon's dwarf sells, on floor 5 (iOS `GDVolcanoShopItem`). */
data class VolcanoShopItem(
    /** The stock name's slug (`"ginger-ale-recipe"`). */
    val id: String,
    val itemId: String,
    val kind: Kind,
    val price: Int,
    /** What the price is paid in; null means gold. */
    val currencyItemId: String?,
    val availability: Availability,
    val chancePercent: Int?,
    /** Most the player can buy; null when the wiki gives no limit. */
    val limit: Int?,
) {
    enum class Kind(val raw: String) {
        ITEM("item"),

        /** The recipe for `itemId`, not the item itself. */
        RECIPE("recipe"),
        ;

        companion object {
            fun fromRaw(raw: String): Kind? = entries.firstOrNull { it.raw == raw }
        }
    }

    enum class Availability(val raw: String) {
        ALWAYS("always"),

        /** Stocked on a given day with `chancePercent` chance. */
        DAILY_CHANCE("dailyChance"),

        /** Sold every day until bought once. */
        UNTIL_PURCHASED("untilPurchased"),
        ;

        companion object {
            fun fromRaw(raw: String): Availability? = entries.firstOrNull { it.raw == raw }
        }
    }
}

/** iOS `GDForgeEnchantment.Target`. */
enum class ForgeTarget(val raw: String) {
    /** Melee weapons (combat enchantments). */
    WEAPON("weapon"),

    /** Melee weapons' innate enchantments (`innateSet` 1 or 2). */
    INNATE("innate"),
    RING_COMBINE("ring-combine"),
    AXE("axe"),
    FISHING_ROD("fishingRod"),
    HOE("hoe"),
    PICKAXE("pickaxe"),
    WATERING_CAN("wateringCan"),
    PAN("pan"),
    ;

    companion object {
        fun fromRaw(raw: String): ForgeTarget? = entries.firstOrNull { it.raw == raw }
    }
}

/** Something the Forge adds: an enchantment, an innate enchantment, or ring combining (iOS `GDForgeEnchantment`). */
data class ForgeEnchantment(
    /** The name's slug (`"bug-killer"`, `"combined-rings"`). */
    val id: String,
    val name: String,
    val appliesTo: List<ForgeTarget>,
    /** 1: may be given; 2: one is always given. Null on every other row. */
    val innateSet: Int?,
    /** In the app's own words. */
    val effect: String,
    val cost: List<Cost>,
) {
    data class Cost(val itemId: String, val quantity: Int)
}

/** A cave area beyond the Mines and how it opens (iOS `GDCaveSecretArea`). */
data class CaveSecretArea(
    /** `"quarry-mine"`, `"sewers"`, `"mutant-bug-lair"`, … */
    val id: String,
    val name: String,
    /** In the app's own words. */
    val unlockText: String,
    /** Items the player must hold to get in (the Rusty Key, the Skull Key); empty for the rest. */
    val unlockItemIds: List<String>,
    /** The order a player usually opens them in. */
    val inGameOrder: Int,
)

/** The seven cave-area tables, each in iOS's order. */
data class CaveAreaTables(
    /** iOS `skullCavernRules()`: null when the file is missing or does not decode, has no row, or drops its row. */
    val skullCavernRules: SkullCavernRules?,
    /** iOS `qiFloorTargets()`: by cave (raw value), then target floor, then id. */
    val qiFloorTargets: List<QiFloorTarget>,
    /** iOS `skullCavernPlannerConstants()`: null as [skullCavernRules]. */
    val skullCavernPlannerConstants: SkullCavernPlannerConstants?,
    /** iOS `volcanoFloors()`: floors 1 to 10, in floor order. */
    val volcanoFloors: List<VolcanoFloor>,
    /** iOS `volcanoDwarfShop()`: by id. */
    val volcanoDwarfShop: List<VolcanoShopItem>,
    /** iOS `forgeEnchantments()`: by id. */
    val forgeEnchantments: List<ForgeEnchantment>,
    /** iOS `caveSecretAreas()`: by `inGameOrder`. */
    val caveSecretAreas: List<CaveSecretArea>,
) {
    companion object {
        const val SKULL_CAVERN_RULES = "SkullCavernRules"
        const val QI_FLOOR_TARGETS = "QiFloorTargets"
        const val SKULL_CAVERN_PLANNER_CONSTANTS = "SkullCavernPlannerConstants"
        const val VOLCANO_FLOORS = "VolcanoFloors"
        const val VOLCANO_DWARF_SHOP = "VolcanoDwarfShop"
        const val FORGE_ENCHANTMENTS = "ForgeEnchantments"
        const val CAVE_SECRET_AREAS = "CaveSecretAreas"

        /**
         * A row with an unknown enum value is dropped (iOS `dto` nil, `compactMap(\.dto)`). The five list files throw
         * here when they are missing or cannot be decoded (the Android [GuideData] convention, where iOS reads no rows);
         * the two one-row files are null when missing or undecodable, as iOS's optionals (`MinesTables.rules`' rule).
         */
        suspend fun of(guideData: GuideData): CaveAreaTables = CaveAreaTables(
            skullCavernRules = firstRow(guideData, SKULL_CAVERN_RULES, SkullCavernRulesJson::class.java)?.toRow(),
            qiFloorTargets = guideData.typedTable(QI_FLOOR_TARGETS, QiFloorTargetJson::class.java).rows
                .mapNotNull(QiFloorTargetJson::toRow)
                .sortedWith(compareBy({ it.cave.raw }, { it.targetFloor }, { it.id })),
            skullCavernPlannerConstants = firstRow(
                guideData, SKULL_CAVERN_PLANNER_CONSTANTS, SkullCavernPlannerConstantsJson::class.java,
            )?.toRow(),
            volcanoFloors = guideData.typedTable(VOLCANO_FLOORS, VolcanoFloorJson::class.java).rows
                .mapNotNull(VolcanoFloorJson::toRow).sortedBy { it.floor },
            volcanoDwarfShop = guideData.typedTable(VOLCANO_DWARF_SHOP, VolcanoShopItemJson::class.java).rows
                .mapNotNull(VolcanoShopItemJson::toRow).sortedBy { it.id },
            forgeEnchantments = guideData.typedTable(FORGE_ENCHANTMENTS, ForgeEnchantmentJson::class.java).rows
                .mapNotNull(ForgeEnchantmentJson::toRow).sortedBy { it.id },
            caveSecretAreas = guideData.typedTable(CAVE_SECRET_AREAS, CaveSecretAreaJson::class.java).rows
                .map(CaveSecretAreaJson::toRow).sortedBy { it.inGameOrder },
        )

        /** iOS `table(...)?.rows.first?.dto`: a table that fails to load is nil; only the first row is read. */
        private suspend fun <R> firstRow(guideData: GuideData, name: String, row: Class<R>): R? = try {
            guideData.typedTable(name, row).rows.firstOrNull()
        } catch (e: FileNotFoundException) {
            null
        } catch (e: JsonDataException) {
            null
        }
    }

    /** `SkullCavernRules.json` as parsed; [id] (`skull-cavern`) is required and unused, as iOS. */
    internal data class SkullCavernRulesJson(
        val id: String,
        val unlockItemId: String,
        val openHours: OpenHoursJson,
        val luckTiers: List<LuckTierJson>,
        val facts: List<String>,
    ) {
        data class OpenHoursJson(val opens: String, val closes: String, val via: String)
        data class LuckTierJson(val id: String, val label: String, val inGameOrder: Int)

        /** An unknown luck tier drops the row, so the rules are null. */
        fun toRow(): SkullCavernRules? {
            val tiers = luckTiers.mapNotNull { row ->
                LuckTier.fromRaw(row.id)?.let { SkullCavernRules.LuckTierLabel(it, row.label, row.inGameOrder) }
            }
            if (tiers.size != luckTiers.size) return null
            return SkullCavernRules(
                unlockItemId,
                SkullCavernRules.OpenHours(openHours.opens, openHours.closes, openHours.via),
                tiers.sortedBy { it.inGameOrder },
                facts,
            )
        }
    }

    /** `QiFloorTargets.json` as parsed: an unknown source or cave drops the row. */
    internal data class QiFloorTargetJson(
        val id: String,
        val source: String,
        val sourceId: String,
        val cave: String,
        val targetFloor: Int,
        val dangerous: Boolean,
        val timeLimitDays: Int?,
        val reward: String,
    ) {
        fun toRow(): QiFloorTarget? {
            val source = QiFloorTarget.Source.fromRaw(source) ?: return null
            val cave = QiFloorTarget.Cave.fromRaw(cave) ?: return null
            return QiFloorTarget(id, source, sourceId, cave, targetFloor, dangerous, timeLimitDays, reward)
        }
    }

    /** `SkullCavernPlannerConstants.json` as parsed; [id] is required and unused, as iOS. */
    internal data class SkullCavernPlannerConstantsJson(
        val id: String,
        val isAppEstimate: Boolean,
        val explosiveWeights: Map<String, Int>,
        val cherryEquivalentsPerFloor: Map<String, Int>,
    ) {
        /** A key that is not an explosive or a luck tier, or a missing one, drops the row: no planner with a hole. */
        fun toRow(): SkullCavernPlannerConstants? {
            val weights = explosiveWeights.mapNotNull { (key, value) ->
                SkullCavernPlannerConstants.Explosive.fromRaw(key)?.let { it to value }
            }.toMap()
            val perFloor = cherryEquivalentsPerFloor.mapNotNull { (key, value) ->
                LuckTier.fromRaw(key)?.let { it to value }
            }.toMap()
            if (weights.size != explosiveWeights.size ||
                weights.size != SkullCavernPlannerConstants.Explosive.entries.size ||
                perFloor.size != cherryEquivalentsPerFloor.size ||
                perFloor.size != LuckTier.entries.size
            ) {
                return null
            }
            return SkullCavernPlannerConstants(isAppEstimate, weights, perFloor)
        }
    }

    /** `VolcanoFloors.json` as parsed: an unknown feature drops the row. */
    internal data class VolcanoFloorJson(
        val id: String,
        val floor: Int,
        val features: List<String>,
        val monsters: List<String>,
        val resources: List<String>,
    ) {
        fun toRow(): VolcanoFloor? {
            val known = features.mapNotNull(VolcanoFeature::fromRaw)
            if (known.size != features.size) return null
            return VolcanoFloor(id, floor, known, monsters, resources)
        }
    }

    /** `VolcanoDwarfShop.json` as parsed: an unknown kind or availability drops the row. */
    internal data class VolcanoShopItemJson(
        val id: String,
        val itemId: String,
        val kind: String,
        val price: Int,
        val currencyItemId: String?,
        val availability: String,
        val chancePercent: Int?,
        val limit: Int?,
    ) {
        fun toRow(): VolcanoShopItem? {
            val kind = VolcanoShopItem.Kind.fromRaw(kind) ?: return null
            val availability = VolcanoShopItem.Availability.fromRaw(availability) ?: return null
            return VolcanoShopItem(id, itemId, kind, price, currencyItemId, availability, chancePercent, limit)
        }
    }

    /** `ForgeEnchantments.json` as parsed: an unknown target drops the row. */
    internal data class ForgeEnchantmentJson(
        val id: String,
        val name: String,
        val appliesTo: List<String>,
        val innateSet: Int?,
        val effect: String,
        val cost: List<CostJson>,
    ) {
        data class CostJson(val itemId: String, val quantity: Int)

        fun toRow(): ForgeEnchantment? {
            val targets = appliesTo.mapNotNull(ForgeTarget::fromRaw)
            if (targets.size != appliesTo.size) return null
            return ForgeEnchantment(
                id, name, targets, innateSet, effect, cost.map { ForgeEnchantment.Cost(it.itemId, it.quantity) },
            )
        }
    }

    /** `CaveSecretAreas.json` as parsed: no row is dropped. */
    internal data class CaveSecretAreaJson(
        val id: String,
        val name: String,
        val unlockText: String,
        val unlockItemIds: List<String>,
        val inGameOrder: Int,
    ) {
        fun toRow(): CaveSecretArea = CaveSecretArea(id, name, unlockText, unlockItemIds, inGameOrder)
    }
}
