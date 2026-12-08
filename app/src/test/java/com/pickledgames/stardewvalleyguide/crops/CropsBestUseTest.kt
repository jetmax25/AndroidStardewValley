package com.pickledgames.stardewvalleyguide.crops

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.BestUse
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.MachineFixture
import com.pickledgames.stardewvalleyguide.farmcalc.MachineQuality
import com.pickledgames.stardewvalleyguide.farmcalc.MachineValue
import com.pickledgames.stardewvalleyguide.farmcalc.ProcessingTime
import com.pickledgames.stardewvalleyguide.farmcalc.QualityRule
import com.pickledgames.stardewvalleyguide.farmcalc.QualityStep
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.skills.ModifierGroup
import com.pickledgames.stardewvalleyguide.skills.ModifierProfession
import com.pickledgames.stardewvalleyguide.skills.ProfessionToggle
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The harvest calculator's Best use (ASV-422): iOS `CropsBestUseTests` (`Packages/CropsFeature/Tests/CropsFeatureTests/
 * CropsBestUseTests.swift` at `034ccf35`) by name, over its fixture ([CATALOG]: a fruit four ways). Best use shows the
 * top three of `BestUse.rank` for the crop's item, at the chosen quality and with the farm's Artisan and Tiller, and
 * "See all" calls the host's opener with the crop's item id. iOS's drawn-section case is the screen's (ASV-423).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CropsBestUseTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = FarmStore(
        room.db.getFarmDao(), room.db.getTrackerProgressDao(),
        context.getSharedPreferences("crops-best-use-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )
    private val shown = mutableListOf<String>()

    @Before
    fun spring1() = runBlocking {
        val id = store.createFarm("Pelican", FarmType.Standard)
        store.updateContext(id) { it.copy(day = 1, season = Season.SPRING) }
        Unit
    }

    private fun model(crop: CropRow = BERRY_CROP, catalog: FarmCalcCatalog = CATALOG, seeAll: Boolean = true) =
        runBlocking {
            HarvestCalculatorModel.forCurrentFarm(
                crop, catalog, store, showMachineChains = if (seeAll) { id -> shown += id } else null,
            )
        } ?: error("no current farm")

    private fun bestUse(model: HarvestCalculatorModel): List<HarvestBestUseRow> =
        runBlocking { withTimeout(10_000) { model.state().first().bestUse } }

    private fun rank(quality: CropQuality = CropQuality.NORMAL, artisan: Boolean = false, tiller: Boolean = false) =
        BestUse.rank(BERRY, quality, artisan, tiller, CATALOG)

    @Test
    fun testBestUseIsTheTopThreeOfTheRankingAndSeeAllOpensTheCropsItem() {
        val model = model()
        assertEquals("the fixture ranks four entries, so three is a cut", 4, rank().size)
        val rows = bestUse(model)
        assertEquals(rank().take(3), rows.map { it.entry })
        assertEquals(listOf("Keg", "Preserves Jar", "Dehydrator"), rows.map { it.title })
        val keg = rows.first()
        assertEquals("Keg shows its wine and its Cask chain", 2, keg.lines.size)
        assertTrue(keg.lines[0], keg.lines[0].startsWith("Wine 300g each"))
        assertTrue(keg.lines[1], keg.lines[1].startsWith("→ Cask: Wine 600g each"))
        assertEquals("Wine 300g each · 6.3 days", keg.lines[0])
        assertEquals("Keg, Wine 300g each · 6.3 days, ${keg.lines[1]}", keg.spoken)
        assertTrue(model.offersSeeAll)
        model.seeAllMachineChains()
        assertEquals("See all did not pass the crop's item id", listOf(BERRY), shown)
    }

    @Test
    fun testBestUseFollowsTheQualityAndTheFarmsArtisanAndTiller() = runBlocking {
        val model = model()
        model.update { it.copy(bestUseQuality = CropQuality.GOLD) }
        assertEquals(rank(CropQuality.GOLD).take(3), bestUse(model).map { it.entry })
        model.flipProfession(ProfessionToggle.ARTISAN, model.playerId)
        val artisan = bestUse(model)
        assertEquals(rank(CropQuality.GOLD, artisan = true).take(3), artisan.map { it.entry })
        assertTrue("Artisan did not raise Keg", artisan[0].entry.best.value > rank(CropQuality.GOLD)[0].best.value)
        model.flipProfession(ProfessionToggle.TILLER, model.playerId)
        model.update { it.copy(bestUseQuality = CropQuality.NORMAL) }
        assertEquals(rank(artisan = true, tiller = true).take(3), bestUse(model).map { it.entry })
    }

    @Test
    fun testRawShowsWhenItRanksAndNothingShowsWithoutAPrice() {
        // Without the Dehydrator and the Jar, raw is in the top three.
        val small = FarmCalcCatalog(
            items = CATALOG.items.values.toList(),
            machineRecipes = CATALOG.machineRecipes.filter { it.machineItemId == MachineFixture.KEG },
            professionModifiers = CATALOG.professionModifiers,
            growthModifierRows = emptyList(),
        )
        assertEquals(listOf("Keg", "Sell raw"), bestUse(model(catalog = small)).map { it.title })
        assertEquals(listOf("100g each"), bestUse(model(catalog = small)).last().lines)
        // Gate-227 note: an item with no Items price ranks nothing; the section is not drawn.
        val unpriced = CropsListModelTest.crop("Mystery", "(O)fx-none", stages = listOf(1, 1))
        assertEquals(emptyList<HarvestBestUseRow>(), bestUse(model(unpriced)))
        // No host opener: no "See all".
        assertFalse(model(seeAll = false).offersSeeAll)
    }

    /** iOS fix round: a run under a day reads in game hours and minutes, a long one in days. */
    @Test
    fun testBestUseTimesReadInMinutesUnderADay() {
        assertEquals("50 minutes", CropsText.duration(50.0 / 1600))
        assertEquals("3 hours 20 minutes", CropsText.duration(200.0 / 1600))
        assertEquals("1 day", CropsText.duration(1.0))
        assertEquals("6.3 days", CropsText.duration(6.25))
    }

    /** The bundled tables: Ancient Fruit's Best use starts with Keg (iOS exit demo 4). */
    @Test
    fun testAncientFruitPutsKegFirstOnTheBundledTables() {
        val rows = bestUse(model(FarmCalcBundled.crop("Ancient Fruit"), FarmCalcBundled.catalog))
        assertEquals(3, rows.size)
        assertEquals("Keg", rows.first().title)
    }

    companion object {
        const val BERRY = MachineFixture.BERRY

        private fun item(id: String, name: String, category: String?, base: Int?): ItemRow = ItemRow(
            id = id, name = name, category = category, spriteKey = null,
            sellPrices = base?.let { QualityPrices(it, it * 5 / 4, it * 3 / 2, it * 2) } ?: QualityPrices(null, null, null, null),
            sources = emptyList(), aliases = emptyList(),
        )

        /**
         * iOS's fixture: a fruit four ways, Keg (3×, its wine aged ×2 in a Cask), Jar (2× + 50), Dehydrator (5 → 7.5×
         * + 25) and raw. Per berry at base 100: Keg → Cask 600, Jar 250, Dehydrator 155, raw 100: raw is fourth.
         */
        val CATALOG = FarmCalcCatalog(
            items = listOf(
                item(BERRY, "Berry", "Fruit", 100), item("(O)fx-wine", "Wine", "Artisan Goods", null),
                item("(O)fx-jelly", "Jelly", "Artisan Goods", null), item("(O)fx-dried", "Dried Fruit", "Artisan Goods", null),
                item(MachineFixture.KEG, "Keg", null, null), item(MachineFixture.JAR, "Preserves Jar", null, null),
                item(MachineFixture.CASK, "Cask", null, null), item(MachineFixture.DEHYDRATOR, "Dehydrator", null, null),
            ),
            machineRecipes = listOf(
                MachineFixture.recipe("keg:wine", machine = MachineFixture.KEG, category = "Fruit", output = "(O)fx-wine",
                    value = MachineValue.Formula(multiplier = 3.0, addend = 0), time = ProcessingTime.Minutes(10000)),
                MachineFixture.recipe("jar:jelly", machine = MachineFixture.JAR, category = "Fruit", output = "(O)fx-jelly",
                    value = MachineValue.Formula(multiplier = 2.0, addend = 50), time = ProcessingTime.Minutes(4000)),
                MachineFixture.recipe("dehydrator:dried", machine = MachineFixture.DEHYDRATOR, category = "Fruit",
                    quantity = 5, output = "(O)fx-dried", value = MachineValue.Formula(multiplier = 7.5, addend = 25),
                    time = ProcessingTime.Days(1)),
                MachineFixture.recipe("cask:wine", machine = MachineFixture.CASK, itemId = "(O)fx-wine",
                    output = "(O)fx-wine", value = MachineValue.Formula(multiplier = 1.0, addend = 0),
                    time = ProcessingTime.Days(56), rule = QualityRule.AGED,
                    steps = listOf(
                        QualityStep(MachineQuality.SILVER, 14, 1.25),
                        QualityStep(MachineQuality.GOLD, 28, 1.5),
                        QualityStep(MachineQuality.IRIDIUM, 56, 2.0),
                    )),
            ),
            professionModifiers = listOf(
                MachineFixture.profession(ModifierProfession.ARTISAN, 40, ModifierGroup.ARTISAN_GOODS),
                MachineFixture.profession(ModifierProfession.TILLER, 10, ModifierGroup.CROPS),
            ),
            growthModifierRows = emptyList(),
        )

        /** iOS `berryCrop`: `PlanningLoader.crop("Berry", berry, phases: [1, 1, 1, 1])`. */
        val BERRY_CROP: CropRow = CropsListModelTest.crop("Berry", BERRY, price = 100, stages = listOf(1, 1, 1, 1), seedPrice = 20)
    }
}
