package com.pickledgames.stardewvalleyguide.machines

import com.pickledgames.stardewvalleyguide.farmcalc.ProcessingTime
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * ASV-461: [ArtisanText]. Ports iOS `ArtisanTextTests` (`Packages/ArtisanFeature/Tests/ArtisanFeatureTests/
 * ArtisanTextTests.swift` at `034ccf35`) by name, plus the half-away-from-zero rounding Swift's `rounded()` does.
 */
class ArtisanTextTest {

    @Test
    fun aRunUnderADayReadsInHoursAndMinutes() {
        assertEquals("50 minutes", ArtisanText.time(ProcessingTime.Minutes(50)))
        assertEquals("3 hours 20 minutes", ArtisanText.time(ProcessingTime.Minutes(200)))
        assertEquals("3 hours", ArtisanText.time(ProcessingTime.Minutes(180)))
        assertEquals("1 hour", ArtisanText.time(ProcessingTime.Minutes(60)))
        // Fractional days from FarmCalc (minutes ÷ 1600) read the same way.
        assertEquals("50 minutes", ArtisanText.days(50.0 / 1600))
        assertEquals("3 hours 20 minutes", ArtisanText.days(200.0 / 1600))
        assertEquals("1 minute", ArtisanText.duration(1))
        assertEquals("0 minutes", ArtisanText.duration(0))
    }

    @Test
    fun wholeAndLongRunsReadInDays() {
        assertEquals("1 day", ArtisanText.time(ProcessingTime.Days(1)))
        assertEquals("56 days", ArtisanText.time(ProcessingTime.Days(56)))
        assertEquals("1 day", ArtisanText.time(ProcessingTime.Minutes(1600)))
        assertEquals("6.3 days", ArtisanText.time(ProcessingTime.Minutes(10000)))
    }

    @Test
    fun aMultiplierKeepsItsDigits() {
        assertEquals("2.25", ArtisanText.multiplier(2.25))
        assertEquals("7.5", ArtisanText.multiplier(7.5))
        assertEquals("3", ArtisanText.multiplier(3.0))
        assertEquals("2", ArtisanText.multiplier(2.0))
    }

    /** iOS `ArtisanFeatureLocalizationTests.testPluralKeysReadSingularAndPluralFromTheCatalog`. */
    @Test
    fun pluralKeysReadSingularAndPluralFromTheCatalog() {
        assertEquals("1 hour 1 minute", ArtisanText.duration(61))
        assertEquals("2 hours 10 minutes", ArtisanText.duration(130))
    }

    @Test
    fun aHalfRoundsAwayFromZero() {
        assertEquals("2.3", ArtisanText.number(2.25))
        assertEquals("-2.3", ArtisanText.number(-2.25))
        assertEquals("0.3", ArtisanText.number(0.25))
        assertEquals("1650", ArtisanText.number(1650.0))
        assertEquals("12.5", ArtisanText.number(12.5))
        assertEquals("0", ArtisanText.number(-0.04))
        assertEquals("175.7g", ArtisanText.gold(175.66))
        assertEquals("1 recipe", ArtisanText.recipes(1))
        assertEquals("6 recipes", ArtisanText.recipes(6))
    }
}
