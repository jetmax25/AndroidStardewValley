package com.pickledgames.stardewvalleyguide.equipment

import com.pickledgames.stardewvalleyguide.achievements.AchievementsTables
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow

// ASV-312: iOS `EquipmentRows.swift` (`Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentRows.swift` at
// `034ccf35`) and `EquipmentFeature.rowID(forItem:)` (`EquipmentFeature.swift:127-134`).
// Words are read through the catalog (ASV-665).

/** The five collections, each a tracker list with a frozen list id and placeholder (iOS `EquipmentCollection`, R24). */
enum class EquipmentCollection(
    /** The list id's last part (`"weapons"`); never persisted on its own. */
    val raw: String,
    /** The list's bar title, its root row's title and its plank's. */
    private val titleKey: String,
    /** Frozen once shipped (R24). */
    private val placeholderKey: String,
) {
    WEAPONS("weapons", L("Weapons"), L("Search weapons")),
    RINGS("rings", L("Rings"), L("Search rings")),
    BOOTS("boots", L("Boots"), L("Search boots")),
    HATS("hats", L("Hats"), L("Search hats")),
    TRINKETS("trinkets", L("Trinkets"), L("Search trinkets"));

    val title: String get() = tr(titleKey)

    val placeholder: String get() = tr(placeholderKey)

    /** Frozen once shipped (R24): `equipment.<raw>`. */
    val listId: String get() = "equipment.$raw"

    /**
     * The stable English name a root row's test tag is built from (iOS `key`, `EquipmentRows.swift:26-36`): its own
     * literals, never [title], so it stays English while the title is translated (SVG-538, R51).
     */
    val key: String
        get() = when (this) {
            WEAPONS -> "Weapons"
            RINGS -> "Rings"
            BOOTS -> "Boots"
            HATS -> "Hats"
            TRINKETS -> "Trinkets"
        }

    companion object {
        fun fromRaw(raw: String): EquipmentCollection? = entries.firstOrNull { it.raw == raw }
    }
}

/** One equipment row of any of the five tables, as the screens read it (iOS `EquipmentEntry`). */
data class EquipmentEntry(
    val id: String,
    val collection: EquipmentCollection,
    val itemId: String?,
    /** The Items row's name, else the row's `unresolvedName`, else its id. */
    val name: String,
    val order: Int,
    val sources: List<EquipmentSource>,
    val isIslandOnly: Boolean,
    /** Weapons only: "Swords", "Daggers", "Clubs", "Slingshots". */
    val sectionTitle: String?,
    /** What the row says under its name (the weapon's kind and damage, the ring's effect, the boots' stats, …). */
    val summary: String?,
    val weapon: WeaponRow? = null,
    val ring: RingRow? = null,
    val boots: BootsRow? = null,
    val trinket: TrinketRow? = null,
)

/** What the doable-now classes and the boxes read from the farm: owned flags, the `combat` mastery, Ginger Island. */
data class EquipmentFarmState(
    val owned: Set<String> = emptySet(),
    val hasCombatMastery: Boolean = false,
    val gingerIslandUnlocked: Boolean = false,
)

/**
 * One row of a collection as the tracker list draws it (iOS `EquipmentRow: TrackerRow`): the name, its summary under
 * it, the place it waits for as a [badge] while the farm cannot have it yet.
 */
data class EquipmentRow(
    /** [EquipmentEntry.id]. */
    override val id: String,
    override val title: String,
    override val subtitle: String?,
    /** Owned on this farm ([EquipmentProgress.DOMAIN]). */
    override val isCompleted: Boolean,
    override val inGameOrder: Int,
    override val sectionTitle: String?,
    /** Gate G2 / R28: null for a row no class gates; else doable now or already owned. */
    override val relevantNow: Boolean?,
    /** A row the farm cannot have yet draws no box, unless it is already owned (so it can be unticked). */
    override val isToggleable: Boolean,
    override val badge: String?,
) : TrackerRow

/** An achievement whose `rewardHatItemIds` names a hat: one "Reward for" row each. */
data class HatReward(val achievementId: String, val name: String)

/**
 * The five tables read as rows, with the doable-now classes over an [EquipmentFarmState] (iOS `EquipmentCatalog`).
 * Pure: the farm's flags come in as a state, so a model recomputes rows when its flows change. Build it with [load].
 */
class EquipmentCatalog(
    val weapons: List<WeaponRow>,
    val rings: List<RingRow>,
    val boots: List<BootsRow>,
    val hats: List<HatRow>,
    val trinkets: List<TrinketRow>,
    /** The item graph's name for an item id; null when no Items row has it. */
    private val itemName: (String) -> String?,
    /**
     * The achievements table's rows, in its order (iOS `achievements()`, by `inGameOrder`): read through
     * [AchievementsTables], so a row the Achievements screens drop (an unknown platform or metric kind) is not here.
     */
    private val achievements: List<AchievementHats>,
) {

    /** An achievement and the hats it rewards (`Achievements.json`'s `rewardHatItemIds`). */
    data class AchievementHats(val id: String, val name: String, val hatItemIds: List<String>)

    private val entriesByCollection: Map<EquipmentCollection, List<EquipmentEntry>> =
        EquipmentCollection.entries.associateWith(::buildEntries)

    private val entriesById: Map<String, EquipmentEntry> =
        entriesByCollection.values.flatten().associateBy { it.id }

    // Entries

    fun entries(collection: EquipmentCollection): List<EquipmentEntry> = entriesByCollection.getValue(collection)

    /** The entry with row slug [id] in any collection; null for an id no table holds. */
    fun entry(id: String): EquipmentEntry? = entriesById[id]

    /** Whether an Items row has [itemId]: a list row opens its item only then (iOS `items.item(itemID) != nil`). */
    fun hasItem(itemId: String): Boolean = itemName(itemId) != null

    /** The Items row's name; a row with no item (a name several items share) shows its wiki name. */
    fun name(row: EquipmentTableRow): String = row.itemId?.let(itemName) ?: row.unresolvedName ?: row.id

    /**
     * iOS `rowID(forItem:)`: the equipment row whose item is [itemId], looked up weapons, rings, boots, hats, then
     * trinkets; null when none is. How an item page's "Equipment details" reaches its row.
     */
    fun rowId(forItem: String): String? =
        weapons.firstOrNull { it.itemId == forItem }?.id
            ?: rings.firstOrNull { it.itemId == forItem }?.id
            ?: boots.firstOrNull { it.itemId == forItem }?.id
            ?: hats.firstOrNull { it.itemId == forItem }?.id
            ?: trinkets.firstOrNull { it.itemId == forItem }?.id

    private fun buildEntries(collection: EquipmentCollection): List<EquipmentEntry> = when (collection) {
        EquipmentCollection.WEAPONS -> weapons.map {
            entry(it, collection, summary(it), section = sectionTitle(it.kind), weapon = it)
        }
        EquipmentCollection.RINGS -> rings.map { entry(it, collection, it.effect, ring = it) }
        EquipmentCollection.BOOTS -> boots.map {
            entry(it, collection, tr("Defense %@ · Immunity %@", it.defense, it.immunity), boots = it)
        }
        EquipmentCollection.HATS -> hats.map { hat ->
            val names = rewards(hat.itemId).map(HatReward::name)
            entry(hat, collection, if (names.isEmpty()) hat.sources.firstOrNull()?.text else rewardText(names))
        }
        EquipmentCollection.TRINKETS -> trinkets.map {
            entry(it, collection, it.sources.firstOrNull()?.text, trinket = it)
        }
    }

    private fun entry(
        row: EquipmentTableRow,
        collection: EquipmentCollection,
        summary: String?,
        section: String? = null,
        weapon: WeaponRow? = null,
        ring: RingRow? = null,
        boots: BootsRow? = null,
        trinket: TrinketRow? = null,
    ) = EquipmentEntry(
        row.id, collection, row.itemId, name(row), row.order, row.sources, row.isIslandOnly, section, summary,
        weapon, ring, boots, trinket,
    )

    // Doable now (gate G2, R28)

    /**
     * Whether the farm can have [entry] now: trinkets once Combat Mastery is claimed, island-only rows once Ginger
     * Island is unlocked; null for a row no class gates (desert, mine depth and achievement hats are not gated: a
     * recorded known limit, iOS `EquipmentRows.swift:151-152`).
     */
    fun isDoable(entry: EquipmentEntry, state: EquipmentFarmState): Boolean? = when {
        entry.collection == EquipmentCollection.TRINKETS -> state.hasCombatMastery
        entry.isIslandOnly -> state.gingerIslandUnlocked
        else -> null
    }

    /** Relevant now: doable or already owned (an owned row stays visible); null when no class gates it. */
    fun isRelevantNow(entry: EquipmentEntry, state: EquipmentFarmState): Boolean? =
        isDoable(entry, state)?.let { it || entry.id in state.owned }

    /** The box is shown (and acts) when the row is doable, ungated, or already owned. */
    fun isToggleable(entry: EquipmentEntry, state: EquipmentFarmState): Boolean =
        (isDoable(entry, state) ?: true) || entry.id in state.owned

    /** "After Combat Mastery" on a trinket, "Ginger Island" on an island-only row, while the farm cannot have it. */
    fun badge(entry: EquipmentEntry, state: EquipmentFarmState): String? {
        if (isDoable(entry, state) != false) return null
        return if (entry.collection == EquipmentCollection.TRINKETS) MASTERY_BADGE else ISLAND_BADGE
    }

    // Rows

    fun rows(collection: EquipmentCollection, state: EquipmentFarmState): List<EquipmentRow> =
        entries(collection).map { entry ->
            EquipmentRow(
                id = entry.id,
                title = entry.name,
                subtitle = entry.summary,
                isCompleted = entry.id in state.owned,
                inGameOrder = entry.order,
                sectionTitle = entry.sectionTitle,
                relevantNow = isRelevantNow(entry, state),
                isToggleable = isToggleable(entry, state),
                badge = badge(entry, state),
            )
        }

    /** "3 / 62 owned". */
    fun ownedLine(collection: EquipmentCollection, owned: Set<String>): String {
        val all = entries(collection)
        return tr("%@ / %@ owned", all.count { it.id in owned }, all.size)
    }

    // Hats → achievements (gate G1)

    /**
     * Every achievement whose `rewardHatItemIds` names the hat [itemId], in the table's order: one "Reward for" row
     * each. A hat with no item id is named by none.
     */
    fun rewards(itemId: String?): List<HatReward> {
        if (itemId == null) return emptyList()
        return achievements.filter { itemId in it.hatItemIds }.map { HatReward(it.id, it.name) }
    }

    /**
     * Whether the achievements table holds [id] (ASV-447): a "Reward for" row pushes the achievement's page only then,
     * as iOS pushes only what `makeDetail` returns (`AppShellCoordinator.swift:1003-1010`).
     */
    fun hasAchievement(id: String): Boolean = achievements.any { it.id == id }

    companion object {
        /** A game place name: stays English (iOS SVG-462 Q8). */
        const val ISLAND_BADGE = "Ginger Island"
        val MASTERY_BADGE: String get() = tr("After Combat Mastery")

        /** "Reward for: Ol' Mariner, …". */
        fun rewardText(names: List<String>): String = tr("Reward for: %@", names.joinToString(", "))

        fun sectionTitle(kind: WeaponKind): String = when (kind) {
            WeaponKind.SWORD -> tr("Swords")
            WeaponKind.DAGGER -> tr("Daggers")
            WeaponKind.CLUB -> tr("Clubs")
            WeaponKind.SLINGSHOT -> tr("Slingshots")
        }

        fun title(kind: WeaponKind): String = when (kind) {
            WeaponKind.SWORD -> tr("Sword")
            WeaponKind.DAGGER -> tr("Dagger")
            WeaponKind.CLUB -> tr("Club")
            WeaponKind.SLINGSHOT -> tr("Slingshot")
        }

        /** "Sword · Level 13 · 60–80 damage"; a slingshot says only its kind. */
        fun summary(weapon: WeaponRow): String {
            val parts = mutableListOf(title(weapon.kind))
            weapon.level?.let { parts += tr("Level %@", it) }
            if (weapon.damageMin != null) parts += tr("%@ damage", WeaponComparison.text(WeaponComparison.Stat.DAMAGE, weapon))
            return parts.joinToString(" · ")
        }

        /** Reads the five tables, the item graph's names and the achievements' hat rewards. */
        suspend fun load(guideData: GuideData): EquipmentCatalog {
            val tables = EquipmentTables(guideData)
            val graph = guideData.itemGraph()
            val achievements = AchievementsTables(guideData).achievements()
                .map { AchievementHats(it.id, it.name, it.rewardHatItemIds) }
            return EquipmentCatalog(
                tables.weapons(), tables.rings(), tables.boots(), tables.hats(), tables.trinkets(),
                itemName = { graph.item(it)?.name },
                achievements = achievements,
            )
        }
    }
}
