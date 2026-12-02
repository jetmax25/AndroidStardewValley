package com.pickledgames.stardewvalleyguide.equipment

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-312: the Weapons, Rings, Boots, Hats and Trinkets tables, typed through `GuideData.typedTable`. Field names are
// the JSON's (`itemId`, not iOS's `itemID`), as in `Rows.kt`; the types and the drop rules are iOS `GDEquipment.swift`
// (`Packages/GuideData/Sources/GuideData/GDEquipment.swift:1-223` at `034ccf35`) and their `dto`
// (`PipelineRows.swift:1884-2028`); the order is the loader's (`PipelineGuideDataLoader.swift:708-717`): by `order`.

/**
 * What every equipment row shares (iOS `GDEquipmentRow`).
 *
 * [id] is the row's own slug (`"galaxy-sword"`, `"party-hat-red"`), unique across the five tables and persisted by
 * [EquipmentProgress.DOMAIN]: never change one. A row whose wiki name several items share has no [itemId] and shows
 * [unresolvedName] instead; exactly one of the two is set (a row breaking that is dropped on load).
 */
sealed interface EquipmentTableRow {
    val id: String
    val itemId: String?
    val unresolvedName: String?

    /** 1…N, the wiki page's order. */
    val order: Int
    val sources: List<EquipmentSource>

    /** iOS `isIslandOnly`: the row has sources and every one is on Ginger Island. */
    val isIslandOnly: Boolean get() = sources.isNotEmpty() && sources.all { it.islandOnly }
}

/** iOS `GDEquipmentSource.Kind`. [raw] is the JSON's; never persisted. */
enum class EquipmentSourceKind(val raw: String) {
    SHOP("shop"),
    MINE_CHEST("mineChest"),
    MINE_FLOORS("mineFloors"),
    OTHER("other");

    companion object {
        fun fromRaw(raw: String): EquipmentSourceKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** A Mines floor range; [max] null for "101+". */
data class FloorRange(val min: Int, val max: Int?)

/** One "where to find" line of an equipment row (iOS `GDEquipmentSource`). */
data class EquipmentSource(
    val text: String,
    val kind: EquipmentSourceKind,
    /** The `Shops.json` row a shop line names (`adventurers-guild`, `casino`, …). */
    val shopId: String? = null,
    /** The chest reward's Mines floor, or the floor a shop line waits for. */
    val floor: Int? = null,
    val floors: List<FloorRange> = emptyList(),
    /** A chest reward only with remixed mine rewards. */
    val remixedOnly: Boolean = false,
    /** The line names a Ginger Island place. */
    val islandOnly: Boolean = false,
)

/** iOS `GDWeapon.Kind`: the page section. [raw] is `Weapons.json`'s `type`; never persisted. */
enum class WeaponKind(val raw: String) {
    SWORD("sword"),
    DAGGER("dagger"),
    CLUB("club"),
    SLINGSHOT("slingshot");

    companion object {
        fun fromRaw(raw: String): WeaponKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** One obtainable weapon (iOS `GDWeapon`). */
data class WeaponRow(
    override val id: String,
    override val itemId: String?,
    override val unresolvedName: String?,
    override val order: Int,
    /** `Weapons.json`'s `type`. */
    val kind: WeaponKind,
    /** Null for slingshots. */
    val level: Int?,
    /** Null for slingshots, whose damage depends on the ammo. */
    val damageMin: Int?,
    val damageMax: Int?,
    /** 0.02 = 2%. */
    val critChance: Double,
    /** The in-game stat deltas ("Speed +2"); 0 when the weapon shows none. */
    val speed: Int,
    val defense: Int,
    val knockback: Int,
    val critPower: Int,
    /** Null when no committed source states the weapon's current precision. */
    val precision: Int?,
    /** Other text the stats show ("Vampiric (9%)"). */
    val special: String?,
    override val sources: List<EquipmentSource>,
) : EquipmentTableRow

/** iOS `GDRing.Stat.Kind`. [raw] is the JSON's `stat`; never persisted. */
enum class RingStatKind(val raw: String) {
    DEFENSE("defense"),
    IMMUNITY("immunity"),
    LUCK("luck"),
    KNOCKBACK("knockback"),
    CRIT_POWER("critPower"),
    CRIT_CHANCE("critChance"),
    WEAPON_SPEED("weaponSpeed"),
    ATTACK("attack"),
    MAGNETISM("magnetism"),
    LIGHT("light");

    companion object {
        fun fromRaw(raw: String): RingStatKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDRing.Stat.Unit`. */
enum class RingStatUnit(val raw: String) {
    POINTS("points"),
    PERCENT("percent"),
    TILES("tiles"),
    RADIUS("radius");

    companion object {
        fun fromRaw(raw: String): RingStatUnit? = entries.firstOrNull { it.raw == raw }
    }
}

/** A number a ring's effect states. */
data class RingStat(val kind: RingStatKind, val amount: Int, val unit: RingStatUnit)

/** One obtainable ring (iOS `GDRing`). */
data class RingRow(
    override val id: String,
    override val itemId: String?,
    override val unresolvedName: String?,
    override val order: Int,
    /** The effect, as plain text. */
    val effect: String,
    /** Empty for an effect that states no number. */
    val stats: List<RingStat>,
    override val sources: List<EquipmentSource>,
) : EquipmentTableRow

/** One obtainable pair of boots (iOS `GDBoots`). Boots keep their `(O)` object ids. */
data class BootsRow(
    override val id: String,
    override val itemId: String?,
    override val unresolvedName: String?,
    override val order: Int,
    val defense: Int,
    val immunity: Int,
    override val sources: List<EquipmentSource>,
) : EquipmentTableRow

/** One obtainable hat (iOS `GDHat`). The achievements that unlock it are [EquipmentCatalog.rewards]. */
data class HatRow(
    override val id: String,
    override val itemId: String?,
    override val unresolvedName: String?,
    override val order: Int,
    override val sources: List<EquipmentSource>,
) : EquipmentTableRow

/** One trinket (iOS `GDTrinket`). */
data class TrinketRow(
    override val id: String,
    override val itemId: String?,
    override val unresolvedName: String?,
    override val order: Int,
    /** What re-forging changes ("Level"); null where the page says N/A. */
    val reforgeStat: String?,
    /** Its best value ("5"); null where the page says N/A. */
    val maxStat: String?,
    override val sources: List<EquipmentSource>,
) : EquipmentTableRow

/**
 * The five equipment tables, each by `order` (iOS `weapons()` … `trinkets()`). A row with an unknown kind, stat or
 * unit, or with not exactly one of `itemId` / `unresolvedName`, is dropped (iOS `dto` is nil).
 */
class EquipmentTables(private val guideData: GuideData) {

    /** The 62 obtainable weapons: swords, daggers, clubs, slingshots. */
    suspend fun weapons(): List<WeaponRow> =
        guideData.typedTable(WEAPONS, WeaponJson::class.java).rows.mapNotNull(WeaponJson::toRow).sortedBy { it.order }

    /** The 29 obtainable rings. */
    suspend fun rings(): List<RingRow> =
        guideData.typedTable(RINGS, RingJson::class.java).rows.mapNotNull(RingJson::toRow).sortedBy { it.order }

    /** The 17 obtainable boots. */
    suspend fun boots(): List<BootsRow> =
        guideData.typedTable(BOOTS, BootsJson::class.java).rows.mapNotNull(BootsJson::toRow).sortedBy { it.order }

    /** The 117 obtainable hats. */
    suspend fun hats(): List<HatRow> =
        guideData.typedTable(HATS, HatJson::class.java).rows.mapNotNull(HatJson::toRow).sortedBy { it.order }

    /** The 8 trinkets. */
    suspend fun trinkets(): List<TrinketRow> =
        guideData.typedTable(TRINKETS, TrinketJson::class.java).rows.mapNotNull(TrinketJson::toRow)
            .sortedBy { it.order }

    /** A source line as parsed: the kind stays a string so an unknown one drops the row, not the table. */
    internal data class SourceJson(
        val text: String,
        val kind: String,
        val shopId: String?,
        val floor: Int?,
        val floors: List<FloorRange>?,
        val remixedOnly: Boolean,
        val islandOnly: Boolean,
    ) {
        fun toSource(): EquipmentSource? {
            val kind = EquipmentSourceKind.fromRaw(kind) ?: return null
            return EquipmentSource(text, kind, shopId, floor, floors.orEmpty(), remixedOnly, islandOnly)
        }
    }

    internal data class WeaponJson(
        val id: String,
        val itemId: String?,
        val unresolvedName: String?,
        val order: Int,
        val type: String,
        val level: Int?,
        val damageMin: Int?,
        val damageMax: Int?,
        val critChance: Double,
        val speed: Int,
        val defense: Int,
        val knockback: Int,
        val critPower: Int,
        val precision: Int?,
        val special: String?,
        val sources: List<SourceJson>,
    ) {
        fun toRow(): WeaponRow? {
            val kind = WeaponKind.fromRaw(type) ?: return null
            val decoded = common(itemId, unresolvedName, sources) ?: return null
            return WeaponRow(
                id, itemId, unresolvedName, order, kind, level, damageMin, damageMax, critChance, speed, defense,
                knockback, critPower, precision, special, decoded,
            )
        }
    }

    internal data class RingJson(
        val id: String,
        val itemId: String?,
        val unresolvedName: String?,
        val order: Int,
        val effect: String,
        val stats: List<StatJson>,
        val sources: List<SourceJson>,
    ) {
        data class StatJson(val stat: String, val amount: Int, val unit: String)

        fun toRow(): RingRow? {
            val decodedStats = stats.map {
                RingStat(RingStatKind.fromRaw(it.stat) ?: return null, it.amount, RingStatUnit.fromRaw(it.unit) ?: return null)
            }
            val decoded = common(itemId, unresolvedName, sources) ?: return null
            return RingRow(id, itemId, unresolvedName, order, effect, decodedStats, decoded)
        }
    }

    internal data class BootsJson(
        val id: String,
        val itemId: String?,
        val unresolvedName: String?,
        val order: Int,
        val defense: Int,
        val immunity: Int,
        val sources: List<SourceJson>,
    ) {
        fun toRow(): BootsRow? {
            val decoded = common(itemId, unresolvedName, sources) ?: return null
            return BootsRow(id, itemId, unresolvedName, order, defense, immunity, decoded)
        }
    }

    internal data class HatJson(
        val id: String,
        val itemId: String?,
        val unresolvedName: String?,
        val order: Int,
        val sources: List<SourceJson>,
    ) {
        fun toRow(): HatRow? {
            val decoded = common(itemId, unresolvedName, sources) ?: return null
            return HatRow(id, itemId, unresolvedName, order, decoded)
        }
    }

    internal data class TrinketJson(
        val id: String,
        val itemId: String?,
        val unresolvedName: String?,
        val order: Int,
        val reforgeStat: String?,
        val maxStat: String?,
        val sources: List<SourceJson>,
    ) {
        fun toRow(): TrinketRow? {
            val decoded = common(itemId, unresolvedName, sources) ?: return null
            return TrinketRow(id, itemId, unresolvedName, order, reforgeStat, maxStat, decoded)
        }
    }

    companion object {
        const val WEAPONS = "Weapons"
        const val RINGS = "Rings"
        const val BOOTS = "Boots"
        const val HATS = "Hats"
        const val TRINKETS = "Trinkets"

        /**
         * iOS `EquipmentCommon`: the decoded sources, or null (the row is dropped) when not exactly one of [itemId] /
         * [unresolvedName] is set or a source has an unknown kind.
         */
        internal fun common(itemId: String?, unresolvedName: String?, sources: List<SourceJson>): List<EquipmentSource>? {
            if ((itemId == null) == (unresolvedName == null)) return null
            return sources.map { it.toSource() ?: return null }
        }
    }
}
