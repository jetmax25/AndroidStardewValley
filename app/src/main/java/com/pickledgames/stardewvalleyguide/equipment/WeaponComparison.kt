package com.pickledgames.stardewvalleyguide.equipment

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlin.math.roundToLong

// ASV-314: iOS `WeaponComparison.swift` (`Packages/EquipmentFeature/Sources/EquipmentFeature/WeaponComparison.swift:8-86`
// at `034ccf35`). The words are read through the catalog (ASV-665).

/**
 * The weapon comparison's arithmetic (gate G3): which weapons hold the best value of a stat, and what each cell says.
 * Pure: no store, no view. The comparison table highlights exactly the ids [best] returns.
 */
object WeaponComparison {

    /** The table's rows, top to bottom. */
    enum class Stat(
        /** The stable English name a comparison cell's test tag is built from: never localized (iOS SVG-538, R51). */
        val key: String,
        /** The row's label. */
        private val titleKey: String,
    ) {
        DAMAGE("Damage", L("Damage")),
        SPEED("Speed", L("Speed")),
        CRIT_CHANCE("Crit. chance", L("Crit. chance")),
        CRIT_POWER("Crit. power", L("Crit. power")),
        DEFENSE("Defense", L("Defense")),
        PRECISION("Precision", L("Precision")),
        ;

        val title: String get() = tr(titleKey)
    }

    /** What a cell with no value says. */
    const val MISSING: String = "—"

    /**
     * The number [stat] is compared by; null when the weapon states none (a slingshot's damage, which depends on its
     * ammo; a precision no committed source states). Damage is the range's mean, `(min + max) / 2` (gate G3).
     */
    fun value(stat: Stat, weapon: WeaponRow): Double? = when (stat) {
        Stat.DAMAGE -> {
            val low = weapon.damageMin
            val high = weapon.damageMax
            if (low == null || high == null) null else (low + high) / 2.0
        }
        Stat.SPEED -> weapon.speed.toDouble()
        Stat.CRIT_CHANCE -> weapon.critChance
        Stat.CRIT_POWER -> weapon.critPower.toDouble()
        Stat.DEFENSE -> weapon.defense.toDouble()
        Stat.PRECISION -> weapon.precision?.toDouble()
    }

    /**
     * The ids of the weapons holding the highest value of [stat] (higher is better for every stat). On a tie every tied
     * weapon is returned. A weapon with no value takes no part; with fewer than two values there is nothing to compare,
     * so nothing is best.
     */
    fun best(stat: Stat, among: List<WeaponRow>): Set<String> {
        val valued = among.mapNotNull { weapon -> value(stat, weapon)?.let { weapon.id to it } }
        if (valued.size < 2) return emptySet()
        val top = valued.maxOf { it.second }
        return valued.filter { it.second == top }.mapTo(LinkedHashSet()) { it.first }
    }

    /** The cell's text: "60–80" (one number when min and max are equal), "+4", "-1", "2.5%", "50", [MISSING]. */
    fun text(stat: Stat, weapon: WeaponRow): String = when (stat) {
        Stat.DAMAGE -> {
            val low = weapon.damageMin
            val high = weapon.damageMax
            when {
                low == null || high == null -> MISSING
                low == high -> "$low"
                else -> "$low–$high"
            }
        }
        Stat.SPEED -> signed(weapon.speed)
        Stat.CRIT_CHANCE -> percent(weapon.critChance)
        Stat.CRIT_POWER -> "${weapon.critPower}"
        Stat.DEFENSE -> signed(weapon.defense)
        Stat.PRECISION -> weapon.precision?.toString() ?: MISSING
    }

    internal fun signed(value: Int): String = if (value > 0) "+$value" else "$value"

    /** 0.02 → "2%", 0.025 → "2.5%" (to a tenth of a percent). */
    internal fun percent(fraction: Double): String {
        val tenths = (fraction * 1000).roundToLong()
        return if (tenths % 10 == 0L) "${tenths / 10}%" else "${tenths / 10.0}%"
    }
}
