package com.pickledgames.stardewvalleyguide.buildings

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn

// ASV-470: the planner's pure parts, iOS `UpgradePlanner.swift` (`Packages/BuildingsFeature/Sources/BuildingsFeature/`
// at `034ccf35`): what a row costs, the shopping list, and Clint's reminder.

/**
 * What one checklist row costs: its gold and its materials (iOS `UpgradeCost`). A tool upgrade's materials are its
 * bars; a renovation has gold only. [daysAtBlacksmith] is set for a tool upgrade only.
 */
data class UpgradeCost(
    val ref: UpgradeRef,
    val name: String,
    val gold: Int,
    val materials: List<BuildingMaterial>,
    val daysAtBlacksmith: Int? = null,
)

/**
 * The planner's shopping list (iOS `ShoppingList`): the targets' gold summed, and each material summed across them,
 * minus nothing (no inventory is tracked). Materials keep the order they first appear in. A target already done still
 * counts.
 */
data class ShoppingList(val gold: Int, val materials: List<Line>) {
    /** One material line: an item id and the summed count. */
    data class Line(val itemId: String, val quantity: Int)

    val isEmpty: Boolean get() = gold == 0 && materials.isEmpty()

    companion object {
        /** The list [targets] make. */
        fun of(targets: List<UpgradeCost>): ShoppingList {
            val sums = LinkedHashMap<String, Int>()
            for (material in targets.flatMap { it.materials }) {
                sums[material.itemId] = (sums[material.itemId] ?: 0) + material.quantity
            }
            return ShoppingList(targets.sumOf { it.gold }, sums.map { (id, quantity) -> Line(id, quantity) })
        }
    }
}

/**
 * "Clint keeps the tool for 2 days — ready on Summer 1" (iOS `ClintReminder`): today plus `daysAtBlacksmith`, through
 * [FarmDate.adding], so a season's or a year's end rolls over.
 */
object ClintReminder {
    fun readyDate(days: Int, today: FarmDate): FarmDate = today.adding(days)

    fun text(days: Int, today: FarmDate): String =
        trn(
            days,
            "Clint keeps the tool for %lld day — ready on %@",
            "Clint keeps the tool for %lld days — ready on %@",
            days,
            dateText(readyDate(days, today), today),
        )

    /** "Summer 1", with ", year 2" when the year is not today's. */
    fun dateText(date: FarmDate, today: FarmDate): String {
        val season = date.season.displayName // English, as iOS (`UpgradePlanner.swift:64`)
        return if (date.year == today.year) "$season ${date.day}" else tr("%@ %@, year %@", season, date.day, date.year)
    }
}
