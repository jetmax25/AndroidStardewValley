package com.pickledgames.stardewvalleyguide.equipment

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlin.math.roundToLong

/** A hat's "Reward for: Ol' Mariner" row (iOS `EquipmentDetailViewModel.RewardRow`): opens the achievement's page. */
data class EquipmentRewardRow(val achievementId: String, val title: String) {
    val id: String get() = achievementId
}

/** One snapshot of a row's page: iOS `EquipmentDetailViewModel`'s published values after `reload()`. */
data class EquipmentPageState(
    /** False until the farm's flags have been read once. */
    val isLoaded: Boolean = false,
    val isOwned: Boolean = false,
    /** False: the page draws [waitNote]'s card in place of the Owned row. */
    val isToggleable: Boolean = true,
    /** Why the box is missing (the row's doable-now class) while the farm cannot have it; else null. */
    val waitNote: String? = null,
)

/**
 * One equipment row's page (iOS `EquipmentDetailViewModel`, `EquipmentViewModels.swift:268-366`), drawn top to bottom
 * (`EquipmentViews.swift:225-255`): the title; the "Owned" row, or the card saying why it has no box; for a hat the
 * "Achievement" plank with one "Reward for: X" row per achievement naming it ([openAchievement]); the "Stats" plank
 * ([facts], none for hats); the "Where to find" plank ([sources]). Built with [of] (a row id) or [ofItem] (an item
 * page's "Equipment details"): null when nothing resolves.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EquipmentPageModel private constructor(
    val rowId: String,
    /** The row's name: the page title. */
    val title: String,
    val collection: EquipmentCollection,
    /** The stats, one fact per line; empty when the row states none (hats). */
    val facts: List<String>,
    val sources: List<String>,
    val rewards: List<EquipmentRewardRow>,
    private val source: EquipmentScreenSource,
    /** The page's own scope (A14): the state is collected there. */
    scope: CoroutineScope,
) {
    /** Where the host pushes an achievement's page (`achievement/<id>`). */
    var openAchievement: ((String) -> Unit)? = null

    private val reads = MutableStateFlow(0)

    val state: StateFlow<EquipmentPageState> =
        reads.flatMapLatest { source.states() }
            .map { farm ->
                val entry = source.catalog.entry(rowId)
                val toggleable = entry != null && source.catalog.isToggleable(entry, farm)
                EquipmentPageState(
                    isLoaded = true,
                    isOwned = rowId in farm.owned,
                    isToggleable = toggleable,
                    waitNote = if (toggleable) null else waitNote(collection),
                )
            }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, EquipmentPageState())

    /** The box: the owned flag, a check-off (the list's own flag). Nothing while the farm cannot have the row. */
    suspend fun toggle() {
        source.toggle(rowId)
        reads.value += 1
    }

    /** A "Reward for" row: the achievement's page, through the host. Writes nothing. */
    fun open(reward: EquipmentRewardRow) {
        openAchievement?.invoke(reward.achievementId)
    }

    companion object {
        const val OWNED_TITLE: String = "Owned"
        const val STATS_TITLE: String = "Stats"
        const val SOURCES_TITLE: String = "Where to find"
        const val REWARDS_TITLE: String = "Achievement"
        const val ISLAND_NOTE: String = "Can be had once Ginger Island is unlocked."
        const val MASTERY_NOTE: String = "Trinkets drop once the Combat Mastery perk is claimed."

        /** What a stat with no value says (iOS `WeaponComparison.missing`). */
        private const val MISSING: String = "—"

        /** The card in place of the box: trinkets wait for Combat Mastery, every other gated row for the island. */
        fun waitNote(collection: EquipmentCollection): String =
            if (collection == EquipmentCollection.TRINKETS) MASTERY_NOTE else ISLAND_NOTE

        /** The page of row [rowId] over [source]; null for an id no table holds. */
        fun of(rowId: String, source: EquipmentScreenSource, scope: CoroutineScope): EquipmentPageModel? {
            val catalog = source.catalog
            val entry = catalog.entry(rowId) ?: return null
            return EquipmentPageModel(
                rowId = rowId,
                title = entry.name,
                collection = entry.collection,
                facts = facts(entry),
                sources = entry.sources.map { it.text },
                rewards = catalog.rewards(entry.itemId).map {
                    EquipmentRewardRow(it.achievementId, EquipmentCatalog.rewardText(listOf(it.name)))
                },
                source = source,
                scope = scope,
            )
        }

        /**
         * The page of the row whose item is [itemId] (an item page's "Equipment details", `equipment/item/<itemId>`),
         * through [EquipmentCatalog.rowId]; null when no row has that item.
         */
        fun ofItem(itemId: String, source: EquipmentScreenSource, scope: CoroutineScope): EquipmentPageModel? =
            source.catalog.rowId(forItem = itemId)?.let { of(it, source, scope) }

        /**
         * The Stats card's lines (iOS `facts(of:)`, `EquipmentViewModels.swift:341-364`). A weapon: its summary, the
         * six comparison stats ("Damage: 60–80", "Speed: +4", "Crit. chance: 2%", "Crit. power: 0", "Defense: 0",
         * "Precision: 0"), "Knockback: +2" when non-zero, then its special. A ring: its effect. Boots: "Defense: n",
         * "Immunity: n". A trinket: "Re-forging changes: x", "Best: y" where stated. A hat: none.
         */
        fun facts(entry: EquipmentEntry): List<String> {
            entry.weapon?.let { weapon ->
                val lines = mutableListOf(EquipmentCatalog.summary(weapon))
                lines += "Damage: ${EquipmentCatalog.damageText(weapon)}"
                lines += "Speed: ${signed(weapon.speed)}"
                lines += "Crit. chance: ${percent(weapon.critChance)}"
                lines += "Crit. power: ${weapon.critPower}"
                lines += "Defense: ${signed(weapon.defense)}"
                lines += "Precision: ${weapon.precision?.toString() ?: MISSING}"
                if (weapon.knockback != 0) lines += "Knockback: ${signed(weapon.knockback)}"
                weapon.special?.let { lines += it }
                return lines
            }
            entry.ring?.let { return listOf(it.effect) }
            entry.boots?.let { return listOf("Defense: ${it.defense}", "Immunity: ${it.immunity}") }
            entry.trinket?.let { trinket ->
                return listOfNotNull(
                    trinket.reforgeStat?.let { "Re-forging changes: $it" },
                    trinket.maxStat?.let { "Best: $it" },
                )
            }
            return emptyList()
        }

        /** "+4", "-1", "0" (iOS `WeaponComparison.signed`). */
        internal fun signed(value: Int): String = if (value > 0) "+$value" else "$value"

        /** 0.02 → "2%", 0.025 → "2.5%" (iOS `WeaponComparison.percent`: tenths of a percent, rounded half up). */
        internal fun percent(fraction: Double): String {
            val tenths = (fraction * 1000).roundToLong()
            return if (tenths % 10 == 0L) "${tenths / 10}%" else "${tenths / 10.0}%"
        }
    }
}
