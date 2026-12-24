package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.l10n.trn

// ASV-564: iOS `MinesFloorRow`, `MinesText` and `MinesFloorRowBuilder`
// (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViewModel.swift` at `034ccf35`), English word for word.

/**
 * One floor as the Mines screens draw it: the next-floors list, and a floor browser row opened (iOS `MinesFloorRow`).
 *
 * The row is one screen-reader stop: [accessibilityLabel] says everything it shows, and every icon or name that also
 * takes a tap is a named custom action ([actions]).
 */
data class MinesFloorRow(
    val floor: Int,
    val band: MineBand,
    val subTheme: String?,
    val isElevatorStop: Boolean,
    val isReached: Boolean,
    val icons: List<ItemIcon>,
    val monsters: List<Monster>,
    val specialFloors: List<MineSpecialFloor>,
    /** Whether monster names take a tap (`showMonster` is wired). */
    val monstersOpen: Boolean,
) {
    /** An item icon on the row: an ore, gem or geode node, or the floor's treasure (iOS `ItemIcon`). */
    data class ItemIcon(val kind: Kind, val itemId: String, val name: String) {
        enum class Kind(val raw: String) { ORE("ore"), GEM("gem"), GEODE("geode"), TREASURE("treasure") }

        val id: String get() = "${kind.raw}.$itemId"
    }

    data class Monster(val id: String, val name: String)

    /** A tap the row offers besides its own: "Open Gold Ore", "Show Green Slime" (iOS `Action`). */
    data class Action(val name: String, val target: Target) {
        sealed interface Target {
            data class Item(val itemId: String) : Target

            data class Monster(val monsterId: String) : Target
        }
    }

    val id: Int get() = floor

    /** "Floor 37". */
    val title: String get() = tr("Floor %@", floor)

    /** "Earth · Elevator · Reached": the band, then what else is true of the floor. */
    val subtitle: String
        get() {
            val parts = mutableListOf(MinesText.bandName(band))
            if (subTheme != null) parts += subTheme
            if (isElevatorStop) parts += tr("Elevator")
            if (isReached) parts += trc("CaveGuideFeature", "Reached")
            return parts.joinToString(" · ")
        }

    /** "Possible: Infested, Mushroom"; null when the floor never turns special. */
    val specialFloorsText: String?
        get() = if (specialFloors.isEmpty()) {
            null
        } else {
            tr("Possible: %@", specialFloors.joinToString(", ") { MinesText.specialFloorName(it) })
        }

    /** "Monsters: Green Slime, Duggy"; null on a floor with none. */
    val monstersText: String?
        get() = if (monsters.isEmpty()) null else tr("Monsters: %@", monsters.joinToString(", ") { it.name })

    /** What a screen reader reads for the whole row. */
    val accessibilityLabel: String
        get() {
            val parts = mutableListOf(title, subtitle)
            for (kind in ItemIcon.Kind.entries) {
                val names = icons.filter { it.kind == kind }.map { it.name }
                if (names.isEmpty()) continue
                parts += "${MinesText.iconKindName(kind)}: " + names.joinToString(", ")
            }
            parts += listOfNotNull(monstersText, specialFloorsText)
            return parts.joinToString(", ")
        }

    /** The row's custom actions, one per icon and (when they open) one per monster, in drawn order. */
    val actions: List<Action>
        get() = icons.map { Action(tr("Open %@", it.name), Action.Target.Item(it.itemId)) } +
            if (monstersOpen) monsters.map { Action(trc("CaveGuideFeature", "Show %@", it.name), Action.Target.Monster(it.id)) } else emptyList()
}

/** Words the Mines screens share (iOS `MinesText`). */
object MinesText {
    fun bandName(band: MineBand): String = when (band) {
        MineBand.EARTH -> tr("Earth")
        MineBand.FROZEN -> tr("Frozen")
        MineBand.LAVA -> tr("Lava")
        MineBand.BOTTOM -> tr("Bottom")
    }

    fun specialFloorName(special: MineSpecialFloor): String = when (special) {
        MineSpecialFloor.INFESTED -> tr("Infested")
        MineSpecialFloor.SLIME_INFESTED -> tr("Slime infested")
        MineSpecialFloor.MUSHROOM -> tr("Mushroom")
        MineSpecialFloor.QUARRY -> tr("Quarry")
    }

    fun iconKindName(kind: MinesFloorRow.ItemIcon.Kind): String = when (kind) {
        MinesFloorRow.ItemIcon.Kind.ORE -> tr("Ores")
        MinesFloorRow.ItemIcon.Kind.GEM -> tr("Gems")
        MinesFloorRow.ItemIcon.Kind.GEODE -> tr("Geodes")
        MinesFloorRow.ItemIcon.Kind.TREASURE -> tr("Treasure")
    }

    fun categoryName(category: GuildShopCategory): String = when (category) {
        GuildShopCategory.WEAPON -> tr("Weapon")
        GuildShopCategory.BOOTS -> tr("Boots")
        GuildShopCategory.RING -> tr("Ring")
        GuildShopCategory.SLINGSHOT -> tr("Slingshot")
        GuildShopCategory.AMMO -> tr("Ammo")
        GuildShopCategory.OTHER -> tr("Other")
    }

    /** "Spring 5, Year 1" (iOS `season.rawValue.capitalized`). */
    fun date(season: Season, day: Int, year: Int): String = tr("%@ %@, Year %@", season.displayName, day, year)

    /**
     * "Next elevator: floor 40 — 3 floors to go"; "— 1 floor to go" for one floor (iOS's one key with the catalog's
     * plural variation: `one` "%arg floor to go", `other` "%arg floors to go").
     */
    fun nextElevator(next: Int, left: Int): String = trn(
        left,
        "Next elevator: floor %lld — 1 floor to go",
        "Next elevator: floor %lld — %lld floors to go",
        next,
        left,
    )
}

/**
 * Builds [MinesFloorRow]s from one planner's floors and the tables' names (iOS `MinesFloorRowBuilder`): item names from
 * the item graph, monster names from the monster rows (the first row of an id wins); an unknown id shows its raw id.
 */
class MinesFloorRowBuilder(
    private val tables: CaveGuideTables,
    /** Whether monster names take a tap (iOS `dependencies.showMonster != nil`). */
    private val monstersOpen: Boolean,
) {
    private val monsterNames: Map<String, String> = LinkedHashMap<String, String>().apply {
        tables.monsters.forEach { putIfAbsent(it.id, it.name) }
    }

    /** The item's graph name, else its raw id: no invented name (iOS `dependencies.name(of:)`). */
    fun name(of: String): String = tables.items.item(of)?.name ?: of

    fun row(floor: MinesPlanner.UpcomingFloor, deepest: Int): MinesFloorRow {
        fun icons(ids: List<String>, kind: MinesFloorRow.ItemIcon.Kind) =
            ids.map { MinesFloorRow.ItemIcon(kind, it, name(it)) }
        val treasure = floor.treasure?.let { icons(listOf(it.itemId), MinesFloorRow.ItemIcon.Kind.TREASURE) }.orEmpty()
        return MinesFloorRow(
            floor = floor.floor,
            band = floor.band,
            subTheme = floor.subTheme,
            isElevatorStop = floor.isElevatorStop,
            isReached = floor.floor <= deepest,
            icons = icons(floor.ores, MinesFloorRow.ItemIcon.Kind.ORE) +
                icons(floor.gems, MinesFloorRow.ItemIcon.Kind.GEM) +
                icons(floor.geodes, MinesFloorRow.ItemIcon.Kind.GEODE) + treasure,
            monsters = floor.monsterIds.map { MinesFloorRow.Monster(it, monsterNames[it] ?: it) },
            specialFloors = floor.possibleSpecialFloors,
            monstersOpen = monstersOpen,
        )
    }
}
