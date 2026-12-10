package com.pickledgames.stardewvalleyguide.calendar

import android.app.Application
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-503: [PrizeShopModel] over [FestivalFixtures]' prize shops and the bundled tables. Ports iOS
 * `FestivalViewModelTests` (`CalendarFeatureTests/FestivalViewModelTests.swift:187-241` at `034ccf35`) and
 * `AppShellTests/FestivalsWiringTests.swift:89-98` by name. "I have N" is the value the screen keeps: each `setHave`
 * returns it, and the rows are read with it. Robolectric: `setHave(text)` reads ICU's numeric type (`android.icu`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PrizeShopModelTest {

    private fun shop(festivalId: String, tables: FestivalTables = FestivalFixtures.tables, names: (String) -> String? = FestivalFixtures.itemNames::get) =
        PrizeShopModel(checkNotNull(tables.prizeShop(festivalId)) { festivalId }, names)

    @Test
    fun calicoEggAffordabilityFlipsExactlyAtTheCost() {
        val shop = shop("desert-festival")
        assertEquals(PrizeShopMode.BUY, shop.shop.mode)
        assertEquals("Calico Egg shop", shop.title)
        assertEquals("Calico Eggs", shop.currencyName)
        fun affordable(have: Int) = shop.rows(have).filter { it.state == PrizeShopModel.State.AFFORDABLE }.map { it.title }
        assertEquals(emptyList<String>(), affordable(0))
        assertEquals(listOf("Cheap Thing"), affordable(shop.setHave(19)))
        assertEquals("a row costing N is affordable with N", listOf("Cheap Thing", "Middle Thing"), affordable(shop.setHave(20)))
        val have = shop.setHave(21)
        assertEquals(listOf("Cheap Thing", "Middle Thing"), affordable(have))
        assertEquals(listOf("Affordable", "Affordable", null), shop.rows(have).map { it.stateText })
        assertEquals(
            listOf("10 Calico Eggs", "20 Calico Eggs · up to 10", "30 Calico Eggs · one of these each day"),
            shop.rows(have).map { it.subtitle },
        )
        assertEquals("I have 21 Calico Eggs", shop.haveText(have))
        assertFalse("a buy shop marks nothing reached", shop.rows(have).any { it.state == PrizeShopModel.State.REACHED })
    }

    @Test
    fun goldenTagMarksExactlyTheFirstNRowsReached() {
        val shop = shop("trout-derby")
        assertEquals(PrizeShopMode.SEQUENCE, shop.shop.mode)
        assertEquals("Golden Tag prizes", shop.title)
        fun reached(have: Int) = shop.rows(have).filter { it.state == PrizeShopModel.State.REACHED }.map { it.title }
        assertEquals(emptyList<String>(), reached(shop.setHave(0)))
        assertEquals(listOf("Tent Kit"), reached(shop.setHave(1)))
        val all = shop.setHave(shop.rows(0).size)
        assertEquals(listOf("Tent Kit", "Bucket Hat", "Bait ×20"), reached(all))
        assertEquals(listOf("Reached", "Reached", "Reached"), shop.rows(all).map { it.stateText })
        assertFalse("a sequence shop is not cost ≤ N", shop.rows(all).any { it.state == PrizeShopModel.State.AFFORDABLE })
        assertEquals("1 Golden Tag · up to 1", shop.rows(all).first().subtitle)
    }

    @Test
    fun theHaveFieldReadsDigitsAndClamps() {
        val shop = shop("desert-festival")
        assertEquals(100, shop.setHave("100"))
        assertEquals(10, shop.setHave("1x0"))
        assertEquals(0, shop.setHave(""))
        assertEquals(0, shop.setHave(-3))
        assertEquals(PrizeShopModel.MAXIMUM, shop.setHave(5000))
        // Swift `Int(text.filter(\.isNumber).prefix(4))`: numbers that are not ASCII digits are kept, then refused.
        assertEquals("Arabic-Indic three", 0, shop.setHave("٣"))
        assertEquals("full-width 12", 0, shop.setHave("１２"))
        assertEquals("1 and a half", 0, shop.setHave("1½"))
        assertEquals("10 squared", 0, shop.setHave("10²"))
        assertEquals("the first four digits, clamped", PrizeShopModel.MAXIMUM, shop.setHave("12345"))
        assertEquals("letters dropped", 42, shop.setHave("a4b2c"))
        assertEquals("only the first four digits are read", 1, shop.setHave("00012"))
        assertNull("a festival with no prize shop shows none", FestivalFixtures.tables.prizeShop("luau"))
    }

    /** The Calico Egg shop over the bundled tables: "I have 100" marks the rows costing 100 or less. */
    @Test
    fun theRealCalicoEggShopWithOneHundredEggs() {
        val guideData = GuideDataTestFiles.guideData()
        val (tables, graph) = runBlocking { withTimeout(60_000) { FestivalTables.load(guideData) to guideData.itemGraph() } }
        val shop = shop("desert-festival", tables) { graph.item(it)?.name }
        assertEquals("by id", listOf("calicoEgg", "goldenTag"), tables.prizeShops.map { it.id })
        assertEquals("(O)CalicoEgg", shop.shop.currencyItemId)
        assertEquals("Calico Eggs", shop.currencyName)
        val rows = shop.rows(shop.setHave(100))
        val costs = checkNotNull(tables.prizeShops.firstOrNull { it.id == "calicoEgg" }).stock.map { it.cost }
        assertEquals(costs.count { it <= 100 }, rows.count { it.state == PrizeShopModel.State.AFFORDABLE })
        assertTrue(120 in costs)
        assertTrue("the 120-egg row is affordable with 100", rows.any { it.state == null })
        assertEquals(listOf<PrizeShopModel.State?>(null), rows.filter { it.subtitle.startsWith("120 ") }.map { it.state })

        // iOS `PrizeShopRow.dto` and `cachedPrizeShops`: an unknown mode drops the row; the rest by id.
        fun json(id: String, mode: String) = PrizeShopJson(id, "f", "(O)1", mode, emptyList())
        assertEquals(
            listOf("a", "b"),
            FestivalTables.prizeShopsOf(listOf(json("b", "sequence"), json("c", "other"), json("a", "buy"))).map { it.id },
        )
    }
}
