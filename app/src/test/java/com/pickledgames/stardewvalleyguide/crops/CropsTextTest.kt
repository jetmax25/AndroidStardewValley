package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [CropsText]'s rounding and words (ASV-423, the orchestrator's review notes 2 and 3).
 *
 * - [CropsText.goldPerDay] is iOS `Crop.goldPerDayText`: `String(format: "%.2f")` is C printf on the exact binary value
 *   (a true tie to even), then the trailing zeros and point dropped. Java's `String.format("%.2f")` rounds HALF_UP, so
 *   0.125 (exactly representable, a true tie) read "0.13" on Android and "0.12" on iOS before this ticket.
 * - [CropsText.seasonTitle] is [Season.displayName] (ASV-441): the same words.
 */
class CropsTextTest {

    @Test
    fun goldPerDay_roundsAsIosPrintfDoes() {
        // True ties (exact in binary) go to the even digit, as printf does.
        assertEquals("0.12", CropsText.goldPerDay(0.125))
        assertEquals("0.38", CropsText.goldPerDay(0.375))
        assertEquals("-0.12", CropsText.goldPerDay(-0.125))
        assertEquals("2.62", CropsText.goldPerDay(2.625))
        // 1.005 is stored just under the tie: down, on both platforms.
        assertEquals("1", CropsText.goldPerDay(1.005))
        // Trailing zeros and the point dropped; whole values keep no point.
        assertEquals("3.75", CropsText.goldPerDay(3.75))
        assertEquals("20.8", CropsText.goldPerDay(20.8))
        assertEquals("-15", CropsText.goldPerDay(-15.0))
        assertEquals("0", CropsText.goldPerDay(0.0))
        // printf keeps the sign of a loss that rounds to zero ("-0.00" → "-0").
        assertEquals("-0", CropsText.goldPerDay(-0.001))
    }

    @Test
    fun goldPerDay_differsFromJavasFormatOnATie() {
        // The bug the review found: Java's HALF_UP.
        assertEquals("0.13", String.format(java.util.Locale.ROOT, "%.2f", 0.125))
        assertEquals("0.12", CropsText.goldPerDay(0.125))
    }

    @Test
    fun seasonTitle_isTheSeasonsDisplayName() {
        assertEquals(listOf("Spring", "Summer", "Fall", "Winter"), Season.entries.map(CropsText::seasonTitle))
        Season.entries.forEach { assertEquals(it.displayName, CropsText.seasonTitle(it)) }
    }

    @Test
    fun theCalculatorsWords() {
        assertEquals("Planted: Summer 1", CropsText.planted(Season.SUMMER, 1))
        assertEquals("Year 2", CropsText.year(2))
        assertEquals("How many: 12", CropsText.howMany(12))
        assertEquals("Harvest 1: Spring 11, year 1", CropsText.harvestLine(0, "Spring 11, year 1"))
        assertEquals("Season: Spring", CropsText.menuTitle(CropsText.SEASON_TITLE, "Spring"))
        assertEquals("1. Keg", CropsText.bestUseHeading(0, "Keg"))
        assertEquals(
            "Gold quality: raw 12.5 gold a day, keg 30 gold a day, jar none",
            CropsText.profitSpoken(HarvestProfitRow(CropQuality.GOLD, "Gold", listOf(12.5, 30.0, null))),
        )
    }
}
