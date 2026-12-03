package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.QualityStats
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierKind
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierRow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.fail

/**
 * The bundled content tables, read once: iOS `Bundled` at `034ccf35` (`Packages/FarmCalc/Tests/FarmCalcTests/
 * Bundled.swift`). The committed `guidedata/` assets are byte-identical to iOS's (`tools/sync_ios_content.py --check`).
 */
object FarmCalcBundled {
    private val guideData = GuideDataTestFiles.guideData()

    val crops: List<CropRow> by lazy { runBlocking { guideData.crops().rows } }
    val catalog: FarmCalcCatalog by lazy { runBlocking { FarmCalcCatalog.load(guideData) } }

    /** The first bundled crop named [name]; fails the test when there is none. */
    fun crop(name: String): CropRow =
        crops.firstOrNull { it.name == name } ?: run { fail("no bundled crop named $name"); error("unreachable") }

    fun fertilizer(name: String): GrowthModifierRow? = catalog.fertilizers.firstOrNull { it.name == name }

    val none: GrowthModifiers = GrowthModifiers.NONE

    /** 10%: the calendars' "10%*" table (Speed-Gro alone, or the Agriculturist alone). */
    val speedGro: GrowthModifiers
        get() = catalog.growthModifiers(fertilizer("Speed-Gro"), agriculturist = false, paddyNearWater = false)
    val agriculturistOnly: GrowthModifiers
        get() = catalog.growthModifiers(null, agriculturist = true, paddyNearWater = false)

    /** 20%: Speed-Gro + Agriculturist. */
    val speedGroAgriculturist: GrowthModifiers
        get() = catalog.growthModifiers(fertilizer("Speed-Gro"), agriculturist = true, paddyNearWater = false)

    /** 35%: Deluxe Speed-Gro + Agriculturist. */
    val deluxeAgriculturist: GrowthModifiers
        get() = catalog.growthModifiers(fertilizer("Deluxe Speed-Gro"), agriculturist = true, paddyNearWater = false)

    /** 43%: Hyper Speed-Gro + Agriculturist. */
    val hyperAgriculturist: GrowthModifiers
        get() = catalog.growthModifiers(fertilizer("Hyper Speed-Gro"), agriculturist = true, paddyNearWater = false)

    fun withPaddy(modifiers: GrowthModifiers): GrowthModifiers =
        modifiers.copy(paddyNearWater = catalog.growthModifierRows.firstOrNull { it.kind == GrowthModifierKind.PADDY })

    /** A crop row for a fixture (iOS builds a `GDCrop` in the test). */
    fun fixtureCrop(
        name: String = "Fixture",
        seasons: List<String>,
        stages: List<Int>,
        regrowthDays: Int? = null,
        isPaddy: Boolean = false,
    ): CropRow = CropRow(
        id = name, itemId = name, name = name, seedName = null, seedItemId = null, seasons = seasons, stages = stages,
        regrowthDays = regrowthDays, seedPrice = null, goldPerDay = null, stats = QualityStats(null, null, null, null),
        harvestYield = null, isPaddy = isPaddy, isTrellis = false, canBeGiant = false, seedPrices = emptyList(),
        inGameOrder = null,
    )
}
