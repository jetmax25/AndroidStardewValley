package com.pickledgames.stardewvalleyguide.buildings

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn
import java.text.NumberFormat
import java.util.Locale

/**
 * The app's words for the Buildings tables: never a raw enum value on screen. iOS `BuildingsText`
 * (`Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsText.swift` at `034ccf35`), with the English plural
 * variations of iOS's string catalog ("1 day").
 */
object BuildingsText {
    /** iOS "Free": a price of no gold. */
    val FREE: String get() = tr("Free")

    /** "4,000g", grouped as en-US whatever the device's language (iOS `Locale(identifier: "en_US")`); "Free" for 0. */
    fun gold(amount: Int): String =
        if (amount == 0) FREE else "${NumberFormat.getIntegerInstance(Locale.US).format(amount)}g"

    /** "Wood × 300", as Crafting writes an ingredient; the name alone for one. */
    fun quantity(count: Int, name: String): String = if (count > 1) "$name × $count" else name

    /** "Robin", "the Wizard". */
    fun builder(builder: BuildingBuilder): String = when (builder) {
        BuildingBuilder.ROBIN -> "Robin"
        BuildingBuilder.WIZARD -> tr("the Wizard")
    }

    /** "Built by Robin in 3 days", "Built by Robin in 1 day", "Built by the Wizard overnight". */
    fun buildTime(building: BuildingRow): String {
        val who = builder(building.builder)
        return when (building.buildDays) {
            0 -> tr("Built by %@ overnight", who)
            1 -> tr("Built by %@ in 1 day", who)
            else -> tr("Built by %@ in %@ days", who, building.buildDays)
        }
    }

    /** "Clint keeps the tool for 2 days", "… for 1 day". */
    fun blacksmith(days: Int): String = trn(days, "Clint keeps the tool for %lld day", "Clint keeps the tool for %lld days")

    /** "2 days", "1 day": the catalog's plural variation. */
    fun days(count: Int): String = trn(count, "%lld day", "%lld days")
}
