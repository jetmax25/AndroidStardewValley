package com.pickledgames.stardewvalleyguide.checklists.fishing

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.TimeRange
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [FishTimeOfDay], [FishLocationFilter] and [FishWeatherFilter] (ASV-206): the filter cases of iOS
 * `FishingDisplayOptionsTests` at `034ccf35` (`Packages/FishingFeature/Tests/FishingFeatureTests/`), each named after
 * the iOS case it ports. The real-data cases read the committed `Fish.json` over every season.
 */
class FishFiltersTest {

    private val all: List<Fish> by lazy {
        runBlocking { GuideDataTestFiles.guideData().fish().rows }.map { Fish.of(it, isCompleted = false) }
    }

    private fun window(start: Int, end: Int) = TimeRange(start, end)

    private fun names(filters: FishFilterChoices): Set<String> =
        FishingModel.shown(all, ListDisplayOptions(), filters, "").map { it.name }.toSet()

    private fun names(time: FishTimeOfDay) = names(FishFilterChoices(timeOfDay = time))
    private fun names(location: FishLocationFilter) = names(FishFilterChoices(location = location))
    private fun names(weather: FishWeatherFilter) = names(FishFilterChoices(weather = weather))

    // Stored values

    @Test
    fun rawValuesAreTheStoredExtrasAndAnUnknownOneIsTheDefault() {
        assertEquals(listOf("any", "morning", "afternoon", "evening", "night"), FishTimeOfDay.entries.map { it.raw })
        assertEquals(listOf("all", "ocean", "river", "lake", "other"), FishLocationFilter.entries.map { it.raw })
        assertEquals(listOf("any", "sunny", "rainy"), FishWeatherFilter.entries.map { it.raw })
        assertEquals(FishTimeOfDay.AFTERNOON, FishTimeOfDay.fromRaw("afternoon"))
        assertEquals(FishTimeOfDay.ANY, FishTimeOfDay.fromRaw("midday"))
        assertEquals(FishLocationFilter.ALL, FishLocationFilter.fromRaw(null))
        assertEquals(FishWeatherFilter.ANY, FishWeatherFilter.fromRaw("snowy"))
    }

    @Test
    fun theWordsAreIosWords() {
        assertEquals(
            listOf("Any time", "Morning (6am–12pm)", "Afternoon (12pm–5pm)", "Evening (5pm–9pm)", "Night (9pm–2am)"),
            FishTimeOfDay.entries.map { it.title },
        )
        assertEquals(listOf("Any", "Morning", "Midday", "Evening", "Night"), FishTimeOfDay.entries.map { it.pillTitle })
        assertEquals(listOf("All locations", "Ocean", "River", "Lake", "Other"), FishLocationFilter.entries.map { it.title })
        assertEquals(listOf("All", "Ocean", "River", "Lake", "Other"), FishLocationFilter.entries.map { it.pillTitle })
        assertEquals(listOf("Any", "Sunny", "Rainy"), FishWeatherFilter.entries.map { it.title })
        assertEquals(listOf(null, "Sunny", "Rainy"), FishWeatherFilter.entries.map { it.icon })
    }

    // Time of day

    /** iOS `testEachPresetCoversItsStatedHours`: a window touching the range at an hour does not match. */
    @Test
    fun eachPresetCoversItsStatedHours() {
        val inside = listOf(
            FishTimeOfDay.MORNING to window(6, 7), FishTimeOfDay.MORNING to window(11, 12),
            FishTimeOfDay.AFTERNOON to window(12, 13), FishTimeOfDay.AFTERNOON to window(16, 17),
            FishTimeOfDay.EVENING to window(17, 18), FishTimeOfDay.EVENING to window(20, 21),
            FishTimeOfDay.NIGHT to window(21, 22), FishTimeOfDay.NIGHT to window(25, 26),
        )
        for ((time, hour) in inside) assertTrue("$time should reach $hour", time.matches(listOf(hour)))
        val outside = listOf(
            FishTimeOfDay.MORNING to window(12, 13), FishTimeOfDay.AFTERNOON to window(11, 12),
            FishTimeOfDay.AFTERNOON to window(17, 18), FishTimeOfDay.EVENING to window(16, 17),
            FishTimeOfDay.EVENING to window(21, 22), FishTimeOfDay.NIGHT to window(20, 21),
        )
        for ((time, hour) in outside) assertFalse("$time should not reach $hour", time.matches(listOf(hour)))
    }

    /** The ticket's edge: 6–12 only touches Afternoon. */
    @Test
    fun sixToTwelveIsMorningNotAfternoon() {
        assertTrue(FishTimeOfDay.MORNING.matches(listOf(window(6, 12))))
        assertFalse(FishTimeOfDay.AFTERNOON.matches(listOf(window(6, 12))))
        assertTrue(FishTimeOfDay.ANY.matches(emptyList()))
    }

    /** iOS `testHoursPastMidnightAreNight`: 24–26 must not wrap to 0–2. */
    @Test
    fun hoursPastMidnightAreNight() {
        assertTrue(FishTimeOfDay.NIGHT.matches(listOf(window(24, 26))))
        assertFalse(FishTimeOfDay.MORNING.matches(listOf(window(24, 26))))
        assertFalse(FishTimeOfDay.EVENING.matches(listOf(window(24, 26))))
    }

    /** iOS `testAnyTimeShowsEverything`. */
    @Test
    fun anyTimeShowsEverything() {
        assertEquals(77, names(FishTimeOfDay.ANY).size)
        for (time in FishTimeOfDay.entries - FishTimeOfDay.ANY) assertTrue("$time", names(time).size < 77)
    }

    /** iOS `testAlbacoreAndHalibutMatchThroughTheirSecondWindow`. */
    @Test
    fun albacoreAndHalibutMatchThroughTheirSecondWindow() {
        for (time in listOf(FishTimeOfDay.EVENING, FishTimeOfDay.NIGHT)) {
            val names = names(time)
            assertTrue("Albacore bites 6pm-2am but is hidden by $time", "Albacore" in names)
            assertTrue("Halibut bites 7pm-2am but is hidden by $time", "Halibut" in names)
            assertFalse("Octopus (6am-1pm) shouldn't show for $time", "Octopus" in names)
        }
    }

    /** iOS `testTheGapBetweenTwoWindowsHidesThem`. */
    @Test
    fun theGapBetweenTwoWindowsHidesThem() {
        val names = names(FishTimeOfDay.AFTERNOON)
        assertFalse("Albacore" in names)
        assertFalse("Halibut" in names)
    }

    // Location (legacy FishingLocationFilterTests, same assertions)

    /** iOS `testOceanListsPierAndSaltwaterFish`. */
    @Test
    fun oceanListsPierAndSaltwaterFish() {
        val ocean = names(FishLocationFilter.OCEAN)
        for (fish in listOf("Crimsonfish", "Son of Crimsonfish", "Sea Jelly", "Tuna")) {
            assertTrue("$fish is caught in the ocean", fish in ocean)
        }
        assertFalse("Crayfish is a freshwater crab-pot catch", "Crayfish" in ocean)
    }

    /** The ticket's landmark case, on the words alone. */
    @Test
    fun aLandmarkLocationIsUnderItsWaterType() {
        assertTrue(FishLocationFilter.OCEAN.matches(listOf("East Pier on The Beach")))
        assertTrue(FishLocationFilter.RIVER.matches(listOf("North of JojaMart on the wooden plank bridge")))
        assertTrue(FishLocationFilter.RIVER.matches(listOf("Freshwater")))
        assertTrue(FishLocationFilter.LAKE.matches(listOf("Freshwater")))
        assertFalse(FishLocationFilter.OTHER.matches(listOf("East Pier on The Beach")))
        assertTrue(FishLocationFilter.OTHER.matches(listOf("Desert", "Ocean")))
        assertTrue(FishLocationFilter.ALL.matches(emptyList()))
    }

    /** iOS `testRiverListsLandmarkAndFreshwaterFish`. */
    @Test
    fun riverListsLandmarkAndFreshwaterFish() {
        val river = names(FishLocationFilter.RIVER)
        for (fish in listOf(
            "Angler", "Ms. Angler", "Glacierfish", "Glacierfish Jr.", "Goby",
            "Crayfish", "Periwinkle", "Snail", "River Jelly", "Bream",
        )) {
            assertTrue("$fish is caught in a river", fish in river)
        }
        assertFalse("Crimsonfish" in river)
    }

    /** iOS `testLakeListsFreshwaterCrabPotCatches`. */
    @Test
    fun lakeListsFreshwaterCrabPotCatches() {
        val lake = names(FishLocationFilter.LAKE)
        for (fish in listOf("Crayfish", "Periwinkle", "Snail", "River Jelly", "Legend")) {
            assertTrue("$fish is caught in a lake", fish in lake)
        }
    }

    /** iOS `testOtherNoLongerHoldsWaterTypeFish`. */
    @Test
    fun otherNoLongerHoldsWaterTypeFish() {
        val other = names(FishLocationFilter.OTHER)
        for (fish in listOf("Crimsonfish", "Angler", "Glacierfish Jr.", "Crayfish", "Sea Jelly")) {
            assertFalse("$fish belongs under a water type, not Other", fish in other)
        }
        for (fish in listOf("Sandfish", "Stonefish", "Blobfish", "Woodskip")) {
            assertTrue("$fish isn't caught in ocean, river or lake", fish in other)
        }
    }

    /** iOS `testEveryFishIsUnderAtLeastOneLocation`. */
    @Test
    fun everyFishIsUnderAtLeastOneLocation() {
        val filed = names(FishLocationFilter.OCEAN) + names(FishLocationFilter.RIVER) +
            names(FishLocationFilter.LAKE) + names(FishLocationFilter.OTHER)
        assertEquals(names(FishLocationFilter.ALL), filed)
    }

    // Weather (legacy's includeSunny and includeRainy)

    /** iOS `WeatherLoader`: the real weathers of three real fish, and one with none. */
    private val weathers = listOf("Sunfish" to "sunny", "Catfish" to "rainy", "Bream" to "any", "Goby" to null)

    private fun weatherNames(filter: FishWeatherFilter) = weathers.filter { filter.matches(it.second) }.map { it.first }

    /** iOS `testAnyWeatherShowsEveryFish`. */
    @Test
    fun anyWeatherShowsEveryFish() {
        assertEquals(listOf("Sunfish", "Catfish", "Bream", "Goby"), weatherNames(FishWeatherFilter.ANY))
    }

    /** iOS `testSunnyHidesOnlyTheRainFish`. */
    @Test
    fun sunnyHidesOnlyTheRainFish() {
        assertEquals(listOf("Sunfish", "Bream", "Goby"), weatherNames(FishWeatherFilter.SUNNY))
    }

    /** iOS `testRainyHidesOnlyTheSunFish`. */
    @Test
    fun rainyHidesOnlyTheSunFish() {
        assertEquals(listOf("Catfish", "Bream", "Goby"), weatherNames(FishWeatherFilter.RAINY))
    }

    /** iOS `testTheRealListCountsMatchTheData`: 68 any, 6 rainy, 3 sunny in `Fish.json`. */
    @Test
    fun theRealListCountsMatchTheData() {
        val counts = all.groupingBy { it.weather }.eachCount()
        assertEquals(mapOf("any" to 68, "rainy" to 6, "sunny" to 3), counts)
        assertEquals(77, names(FishWeatherFilter.ANY).size)
        assertEquals(counts.getValue("any") + counts.getValue("sunny"), names(FishWeatherFilter.SUNNY).size)
        assertEquals(counts.getValue("any") + counts.getValue("rainy"), names(FishWeatherFilter.RAINY).size)
    }
}
