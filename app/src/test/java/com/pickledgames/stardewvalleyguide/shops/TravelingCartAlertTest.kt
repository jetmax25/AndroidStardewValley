package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-512: [TravelingCartAlert] over the Kotlin copy of iOS's fake Center rooms ([ShopsFixtures.rooms]) and the bundled
 * cart days. Ports iOS `TravelingCartAlertTests` (`TravelingCartAlertTests.swift` at `034ccf35`) by name.
 */
class TravelingCartAlertTest {

    private val cartDays: List<FarmWeekday> get() = ShopsFixtures.bundled.openWeekdays["traveling-cart"].orEmpty()

    private val bundles: List<CartBundle> get() = CartBundle.from(ShopsFixtures.rooms)

    /** AC5: on Friday and Sunday farm dates and not on Saturday; N from the fake rooms is 2. */
    @Test
    fun theAlertIsOnFridayAndSundayOnlyAndCountsTwo() {
        assertEquals("the bundled cart days", listOf(FarmWeekday.FRIDAY, FarmWeekday.SUNDAY), cartDays)
        for (day in listOf(5, 7, 12, 14)) {
            val alert = TravelingCartAlert.make(FarmWeekday.ofDay(day), cartDays, Season.SPRING, bundles, remixed = false)
            assertNotNull("day $day", alert)
            assertEquals("day $day", 2, alert!!.count)
            assertEquals("Traveling Cart is here — 2 open bundle items can appear in its stock", alert.text)
        }
        for (day in listOf(1, 2, 3, 4, 6)) {
            assertNull(
                "day $day",
                TravelingCartAlert.make(FarmWeekday.ofDay(day), cartDays, Season.SPRING, bundles, remixed = false),
            )
        }
    }

    /**
     * G2: the flag alone is not enough: an in-season item, an unflagged one, one with no known availability and one in
     * a completed bundle are left out.
     */
    @Test
    fun onlyOpenFlaggedOutOfSeasonItemsOfOpenBundlesCount() {
        val items = TravelingCartAlert.openItems(Season.SPRING, bundles)
        assertEquals(listOf("Melon", "Blueberry"), items.map { it.name })
        assertEquals(listOf("Summer Crops Bundle", "Summer Crops Bundle"), items.map { it.bundleName })
        assertEquals(
            "in summer the summer items are in season and the spring one is not",
            listOf("Parsnip"),
            TravelingCartAlert.openItems(Season.SUMMER, bundles).map { it.name },
        )
        val mystery = bundles.flatMap { it.items }.single { it.name == "Mystery" }
        assertNull("a row listing no season has no known availability", mystery.seasons)
        assertEquals("Summer Crops Bundle/Melon", items.first().id)
    }

    @Test
    fun theWordsForOneAndNone() {
        assertEquals(
            "Traveling Cart is here — 1 open bundle item can appear in its stock",
            TravelingCartAlert(listOf(TravelingCartAlert.Item("Melon", "B")), isRemixed = false).text,
        )
        assertEquals(
            "Traveling Cart is here — no open bundle items out of season can appear in its stock",
            TravelingCartAlert(emptyList(), isRemixed = false).text,
        )
    }

    /** G2 KnownLimit: a Remixed farm keeps the count of the standard rooms and says so. */
    @Test
    fun aRemixedFarmCarriesTheNote() {
        val alert = TravelingCartAlert.make(FarmWeekday.FRIDAY, cartDays, Season.SPRING, bundles, remixed = true)
        assertTrue(checkNotNull(alert).isRemixed)
        assertEquals(2, alert.count)
        assertEquals(
            "Counts the standard bundles only: remixed bundle picks are not included.",
            TravelingCartAlert.REMIX_NOTE,
        )
    }
}
