package com.pickledgames.stardewvalleyguide.extras

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ASV-256: the Books, RaccoonRequests, FishPonds and BooksellerVisits tables over the committed assets (iOS `034ccf35`). */
class ExtrasRowsTest {

    private val tables = ExtrasTables(GuideDataTestFiles.guideData())

    @Test
    fun twentySixBooksNineteenPowerThenSevenSkillInGameOrder() = runBlocking {
        val books = tables.books()
        assertEquals(26, books.size)
        assertEquals(19, books.count { it.kind == BookKind.POWER })
        assertEquals(7, books.count { it.kind == BookKind.SKILL })
        assertEquals((1..26).toList(), books.map { it.inGameOrder })
        assertTrue(books.take(19).all { it.kind == BookKind.POWER })
        val price = books.first()
        assertEquals("price-catalogue", price.id)
        assertEquals("(UNSOURCED)PriceCatalogue", price.itemId)
        val source = price.sources.single()
        assertEquals(BookSourceKind.BOOKSELLER, source.kind)
        assertEquals(BookPrice(3000, null, BookCurrency.GOLD), source.price)
        assertTrue(books.flatMap { it.sources }.any { it.price?.currency == BookCurrency.CALICO_EGG })
    }

    @Test
    fun sixRaccoonRowsRequestsOneToFiveThenOneRepeat() = runBlocking {
        val requests = tables.raccoonRequests()
        assertEquals(6, requests.size)
        assertEquals(listOf("1", "2", "3", "4", "5", "repeat"), requests.map { it.id })
        assertEquals(5, requests.count { it.kind == RaccoonRequestKind.REQUEST })
        assertEquals(1, requests.count { it.kind == RaccoonRequestKind.REPEAT })
        assertEquals((1..5).toList(), requests.take(5).map { it.number })
        assertEquals("the-giant-stump", requests[0].questId)
        assertTrue(requests.drop(1).all { it.questId == null })
        val repeat = requests.last()
        assertNull(repeat.number)
        assertTrue(repeat.slots.isEmpty())
        val smoked = requests[0].slots.first { it.label == "Smoked fish" }
        assertEquals(listOf(Season.SPRING), smoked.options.first().seasons)
        assertEquals(25, requests[0].rewards.single().quantity)
    }

    @Test
    fun seventyThreePondsTenLegendaryAndGobyGates() = runBlocking {
        val ponds = tables.fishPonds()
        assertEquals(73, ponds.size)
        assertEquals(10, ponds.count { it.legendary })
        assertEquals((1..73).toList(), ponds.map { it.inGameOrder })
        val goby = ponds.single { it.id == "goby" }
        assertEquals(3, goby.initialCapacity)
        assertEquals(10, goby.maxCapacity)
        assertEquals(listOf(3, 5, 7), goby.gates.map { it.population })
        assertEquals(5, goby.gate(atCapacity = 5)?.population)
        assertNull(goby.gate(atCapacity = 4))
        assertTrue(ponds.filter { it.legendary }.all { it.initialCapacity == 1 && it.maxCapacity == 1 })
    }

    @Test
    fun fourBooksellerRowsInSeasonOrder() = runBlocking {
        val visits = tables.booksellerVisits()
        assertEquals(listOf("spring", "summer", "fall", "winter"), visits.map { it.season })
    }

    @Test
    fun wordsMatchExtrasText() {
        assertEquals("Spring", ExtrasStrings.season(Season.SPRING))
        assertEquals("Winter", ExtrasStrings.season(Season.WINTER))
        assertEquals("2, 3 and 5", ExtrasStrings.and(listOf("2", "3", "5")))
        assertEquals("3 and 5", ExtrasStrings.and(listOf("3", "5")))
        assertEquals("7", ExtrasStrings.and(listOf("7")))
        assertEquals("Coral ×3", ExtrasStrings.quantity("Coral", 3, 3))
        assertEquals("Sea Urchin ×1–2", ExtrasStrings.quantity("Sea Urchin", 1, 2))
        assertEquals("Coral", ExtrasStrings.quantity("Coral", 1))
    }
}
