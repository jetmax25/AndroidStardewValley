package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.l10n.tr
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

// ASV-576: iOS `CaveAreaAction` and `CaveAreasText` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/
// CaveAreasViewModels.swift:12-63` at `034ccf35`), English word for word. Shared by the Volcano model (ASV-576) and the
// Forge and secret-area models (ASV-577).

/**
 * A tap a cave-area row offers besides its box: "Open Cinder Shard", "Show Magma Sprite", "Open Forge". Every one is
 * drawn for touch and is a named screen-reader custom action (iOS `CaveAreaAction`).
 */
data class CaveAreaAction(val name: String, val target: Target) {
    sealed interface Target {
        data class Item(val itemId: String) : Target

        data class Monster(val monsterId: String) : Target

        /** The Forge screen (the Volcano's forge floor). */
        data object Forge : Target

        /** The Volcano screen's Dwarf shop section (the shop floor). */
        data object DwarfShop : Target
    }
}

/** Words the cave-area screens share. No raw enum value reaches the screen (iOS `CaveAreasText`). */
object CaveAreasText {
    fun featureName(feature: VolcanoFeature): String = when (feature) {
        VolcanoFeature.DWARF_SHOP -> tr("Dwarf shop")
        VolcanoFeature.PARROT_EXIT -> tr("Parrot exit")
        VolcanoFeature.CHEST -> tr("Chest")
        VolcanoFeature.FORGE -> tr("Forge")
        VolcanoFeature.CALDERA -> tr("Caldera")
    }

    fun targetName(target: ForgeTarget): String = when (target) {
        ForgeTarget.WEAPON -> tr("Weapons")
        ForgeTarget.INNATE -> tr("Innate")
        ForgeTarget.RING_COMBINE -> tr("Rings")
        ForgeTarget.AXE -> tr("Axe")
        ForgeTarget.FISHING_ROD -> tr("Fishing rod")
        ForgeTarget.HOE -> tr("Hoe")
        ForgeTarget.PICKAXE -> tr("Pickaxe")
        ForgeTarget.WATERING_CAN -> tr("Watering can")
        ForgeTarget.PAN -> tr("Pan")
    }

    /**
     * "1,000" in every locale, as the tables' own figures read (iOS formats with `en_US_POSIX` and a `,` separator).
     * A new format per call: [DecimalFormat] is not thread-safe.
     */
    fun number(value: Int): String = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US)).format(value.toLong())
}
