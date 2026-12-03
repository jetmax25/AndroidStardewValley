package com.pickledgames.stardewvalleyguide.crops

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Ports of iOS `CropSortOrderTests` (`Packages/CropsFeature/Tests/CropsFeatureTests/CropSortOrderTests.swift` at
 * `034ccf35`), each named after its iOS case, over the committed `Crops.json` and every season, as legacy's list
 * started (GitHub #99: a sort re-sorted whatever order the previous one left, so ties came out differently). No farm:
 * the "plantable now" cut is off, as on iOS with no farm services.
 *
 * As on iOS, [key] reads the [CropRow] itself rather than the model's figures, so it does not borrow the production
 * metric.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CropSortOrderTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = FarmStore(
        room.db.getFarmDao(), room.db.getTrackerProgressDao(),
        context.getSharedPreferences("crop-sort-order-farm", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )
    private val displayOptions = ListDisplayOptionsStore(
        context.getSharedPreferences("crop-sort-order-lists", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
    )
    private val crops: List<CropRow> by lazy { runBlocking { GuideDataTestFiles.guideData().crops().rows } }
    private val metricSorts = listOf(CropSort.PRICE, CropSort.GROWTH, CropSort.GOLD_PER_DAY)

    /** Every season, sorted by [sort] and [highFirst], as iOS's `viewModel(sort:highFirst:)`. */
    private fun model(sort: CropSort = CropSort.ALPHABETICAL, highFirst: Boolean = false): CropsListModel =
        CropsListModel(crops, emptyList(), store, displayOptions, Season.SPRING).also {
            it.chooseSeason(null)
            set(it, sort, highFirst)
        }

    private fun set(model: CropsListModel, sort: CropSort, highFirst: Boolean) {
        model.menu.update {
            val standard = if (sort == CropSort.IN_GAME) ListSort.IN_GAME else ListSort.ALPHABETICAL
            it.copy(sort = standard)
                .withCustomSort(sort.raw.takeIf { sort.isMetric })
                .withExtra(CropsListModel.ORDER_EXTRA, if (highFirst) CropsListModel.HIGH_FIRST_VALUE else null)
        }
    }

    private fun names(model: CropsListModel): List<String> = model.cropRows().map { it.name }

    @Test
    fun testSameSortGivesSameOrderWhateverWasChosenBefore() {
        val fresh = names(model(CropSort.GROWTH, highFirst = true))
        displayOptions.save(ListDisplayOptions(), CropsListModel.LIST_ID)

        val history = model(CropSort.GROWTH)
        set(history, CropSort.GROWTH, highFirst = true)
        set(history, CropSort.PRICE, highFirst = true)
        set(history, CropSort.GOLD_PER_DAY, highFirst = true)
        set(history, CropSort.GOLD_PER_DAY, highFirst = false)
        set(history, CropSort.GOLD_PER_DAY, highFirst = true)
        set(history, CropSort.GROWTH, highFirst = true)

        assertEquals(fresh, names(history))
    }

    @Test
    fun testTiesAreAlphabeticalInBothDirections() {
        val source = crops.associateBy { it.name }
        for (sort in metricSorts) {
            for (highFirst in listOf(false, true)) {
                val rows = names(model(sort, highFirst))
                for ((a, b) in rows.zipWithNext()) {
                    if (key(sort, source.getValue(a)) == key(sort, source.getValue(b))) {
                        assertTrue("$sort highFirst=$highFirst: tie out of name order ($a, $b)", a < b)
                    }
                }
            }
        }
    }

    @Test
    fun testHighFirstFlipsTheKeyOrder() {
        val ascending = model(CropSort.GROWTH).cropRows().map { it.crop.growthTime }
        assertEquals(ascending.sorted(), ascending)

        val descending = model(CropSort.GROWTH, highFirst = true).cropRows().map { it.crop.growthTime }
        assertEquals(ascending.sortedDescending(), descending)
    }

    @Test
    fun testAToZIgnoresTheDirection() {
        val alphabetical = names(model())
        assertEquals(alphabetical.sorted(), alphabetical)
        assertEquals(alphabetical, names(model(highFirst = true)))
    }

    /**
     * iOS's ends, worked out from `Crops.json` away from the code: Fiber (1g) leads by price, Carrot (3 days) by
     * growth, Pineapple joins the top gold per day, Unmilled Rice the bottom (negative gold per day, which `abs` would
     * put at the other end).
     */
    @Test
    fun testTheRealListsEndsAreTheDatas() {
        assertEquals(listOf("Fiber", "Coffee Bean", "Hops", "Wheat"), names(model(CropSort.PRICE)).take(4))
        assertEquals(
            listOf("Sweet Gem Berry", "Starfruit", "Ancient Fruit"),
            names(model(CropSort.PRICE, highFirst = true)).take(3),
        )
        assertEquals(listOf("Carrot", "Bok Choy", "Garlic", "Parsnip"), names(model(CropSort.GROWTH)).take(4))
        assertEquals(
            listOf("Sweet Gem Berry", "Ancient Fruit", "Pineapple", "Starfruit"),
            names(model(CropSort.GOLD_PER_DAY, highFirst = true)).take(4),
        )
        assertEquals(listOf("Coffee Bean", "Sunflower", "Unmilled Rice"), names(model(CropSort.GOLD_PER_DAY)).take(3))
        assertEquals(
            listOf("Parsnip", "Cactus Fruit", "Green Bean", "Cauliflower"),
            names(model(CropSort.IN_GAME)).take(4),
        )
    }

    private fun key(sort: CropSort, crop: CropRow): Double = when (sort) {
        CropSort.PRICE -> (crop.stats.base?.price ?: 0).toDouble()
        CropSort.GROWTH -> crop.stages.sum().toDouble()
        CropSort.GOLD_PER_DAY -> crop.goldPerDay ?: 0.0
        CropSort.IN_GAME, CropSort.ALPHABETICAL -> 0.0
    }
}
