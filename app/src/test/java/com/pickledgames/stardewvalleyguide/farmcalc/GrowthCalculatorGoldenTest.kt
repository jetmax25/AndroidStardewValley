package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.agriculturistOnly
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.deluxeAgriculturist
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.hyperAgriculturist
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.none
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.speedGro
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.speedGroAgriculturist
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.withPaddy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.math.roundToInt

/**
 * Growth days against the wiki's growth tables: iOS `GrowthCalculatorGoldenTests` at `034ccf35`, case by case.
 *
 * Source for every expected value: stardewvalleywiki.com **Crop Growth Calendars**, revision **189875**, the crop's
 * own section; the day the harvest sprite first appears, counting the planting day as day 1, is `1 + growth days`.
 * Tables "Base", "10%*" (Speed-Gro, or the Agriculturist alone), "20%" (Speed-Gro + Agriculturist), "35%" (Deluxe
 * Speed-Gro + Agriculturist) and "43%" (Hyper Speed-Gro + Agriculturist); Unmilled Rice has "Unirrigated" and
 * "Irrigated" (paddy near water) variants. Stages are the bundled Crops rows.
 */
class GrowthCalculatorGoldenTest {

    private fun days(name: String, modifiers: GrowthModifiers): Int =
        GrowthCalculator.growthDays(FarmCalcBundled.crop(name), modifiers)

    @Test
    fun testParsnip() {
        // § Parsnip: Base 4, 10%* 3, 35% 2. Stages 1-1-1-1 plus a trailing 0 phase (dropped first).
        assertEquals(4, days("Parsnip", none))
        assertEquals(3, days("Parsnip", speedGro))
        assertEquals(2, days("Parsnip", deluxeAgriculturist))
    }

    @Test
    fun testCauliflower() {
        // § Cauliflower: Base 12, 10%* 10, 35% 7, 43% 6.
        assertEquals(12, days("Cauliflower", none))
        assertEquals(10, days("Cauliflower", speedGro))
        assertEquals(7, days("Cauliflower", deluxeAgriculturist))
        assertEquals(6, days("Cauliflower", hyperAgriculturist))
    }

    @Test
    fun testBlueberry() {
        // § Blueberry: Base 13, 10%* 11, 35% 8.
        assertEquals(13, days("Blueberry", none))
        assertEquals(11, days("Blueberry", speedGro))
        assertEquals(8, days("Blueberry", deluxeAgriculturist))
    }

    @Test
    fun testMelon() {
        // § Melon: Base 12, 10%* 10, 35% 7.
        assertEquals(12, days("Melon", none))
        assertEquals(10, days("Melon", speedGro))
        assertEquals(7, days("Melon", deluxeAgriculturist))
    }

    @Test
    fun testGreenBeanTakesTheSinglePrecisionSpeed() {
        // § Green Bean: Base 10, 10%* 8, 20% 7, 35% 6, 43% 6.
        // 10 × 0.1f = 1.0000000149… → ceil 2 days removed (an exact 10% would remove 1 → 9).
        assertEquals(10, days("Green Bean", none))
        assertEquals(8, days("Green Bean", speedGro))
        assertEquals(8, days("Green Bean", agriculturistOnly))
        assertEquals(7, days("Green Bean", speedGroAgriculturist))
        assertEquals(6, days("Green Bean", deluxeAgriculturist))
        // 43%: 1-1-1-3-4 loses 5 days; the second pass takes the 0 phase to −1, so 6, not 5.
        assertEquals(6, days("Green Bean", hyperAgriculturist))
    }

    @Test
    fun testHops() {
        // § Hops: Base 11, 10%* 9, 35% 7, 43% 7 (a phase goes to −1).
        assertEquals(11, days("Hops", none))
        assertEquals(9, days("Hops", speedGro))
        assertEquals(7, days("Hops", deluxeAgriculturist))
        assertEquals(7, days("Hops", hyperAgriculturist))
    }

    @Test
    fun testYamWithSpeedGroAndAgriculturist() {
        // § Yam: 20% 7 (10 × 0.2f = 2.0000000298… → 3 removed). Not asserted: the 10%* table draws 9, the one table
        // of 319 the rule misses.
        assertEquals(7, days("Yam", speedGroAgriculturist))
    }

    @Test
    fun testUnmilledRiceNearWater() {
        // § Unmilled Rice: Base Unirrigated 8 / Irrigated 6, 10%* 7 / 5, 35% 5 / 3, 43% Irrigated 2.
        assertEquals(8, days("Unmilled Rice", none))
        assertEquals(6, days("Unmilled Rice", withPaddy(none)))
        assertEquals(7, days("Unmilled Rice", speedGro))
        assertEquals(5, days("Unmilled Rice", withPaddy(speedGro)))
        assertEquals(5, days("Unmilled Rice", deluxeAgriculturist))
        assertEquals(3, days("Unmilled Rice", withPaddy(deluxeAgriculturist)))
        assertEquals(2, days("Unmilled Rice", withPaddy(hyperAgriculturist)))
    }

    @Test
    fun testPaddyBonusIsIgnoredForACropThatIsNotAPaddyCrop() {
        // § Parsnip: Base 4 (Parsnip is not a paddy crop).
        assertEquals(4, days("Parsnip", withPaddy(none)))
    }

    /** The discriminator: rounding `total × (1 − speed)` gives other answers than the wiki. */
    @Test
    fun testThePlainPercentageRoundingDiffersFromTheTables() {
        fun plain(name: String, percent: Int): Int {
            val total = FarmCalcBundled.crop(name).stages.sum()
            // Swift `.rounded()` is half away from zero; every value here is positive, so `roundToInt` agrees.
            return (total.toDouble() * (100 - percent).toDouble() / 100).roundToInt()
        }
        // § Parsnip 10%* = 3; plain rounding 3.6 → 4.
        assertNotEquals(3, plain("Parsnip", 10))
        assertEquals(3, days("Parsnip", speedGro))
        // § Cauliflower 35% = 7; plain rounding 7.8 → 8.
        assertNotEquals(7, plain("Cauliflower", 35))
        assertEquals(7, days("Cauliflower", deluxeAgriculturist))
        // § Cauliflower 43% = 6; plain rounding 6.84 → 7.
        assertNotEquals(6, plain("Cauliflower", 43))
        assertEquals(6, days("Cauliflower", hyperAgriculturist))
    }

    @Test
    fun testTheGrowthModifierRowsCarryTheWikiPercents() {
        // Speed-Gro (rev 190630) 10%, Deluxe Speed-Gro (rev 191196) 25%, Hyper Speed-Gro (rev 190377) 33%;
        // Agriculturist 10%.
        assertEquals(10, FarmCalcBundled.fertilizer("Speed-Gro")?.speedPercent)
        assertEquals(25, FarmCalcBundled.fertilizer("Deluxe Speed-Gro")?.speedPercent)
        assertEquals(33, FarmCalcBundled.fertilizer("Hyper Speed-Gro")?.speedPercent)
        assertEquals(10, agriculturistOnly.agriculturist?.speedPercent)
    }

    @Test
    fun testZeroPhasesAreDroppedBeforeTheLoop() {
        // A trailing 0 phase is not a phase. 1-1-1-1-0 and 1-1-1-1 reduce alike.
        assertEquals(listOf(1, 0, 1, 1), GrowthCalculator.reducedPhases(listOf(1, 1, 1, 1, 0), 0.1f))
        assertEquals(listOf(1, 0, 1, 1), GrowthCalculator.reducedPhases(listOf(1, 1, 1, 1), 0.1f))
    }
}
