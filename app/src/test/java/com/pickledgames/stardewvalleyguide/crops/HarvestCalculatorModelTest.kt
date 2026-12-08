package com.pickledgames.stardewvalleyguide.crops

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.farmcalc.GrowthModifiers
import com.pickledgames.stardewvalleyguide.farmcalc.HarvestPlanner
import com.pickledgames.stardewvalleyguide.farmcalc.Processing
import com.pickledgames.stardewvalleyguide.farmcalc.ProfitCalculator
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierKind
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierRow
import com.pickledgames.stardewvalleyguide.skills.ProfessionToggle
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.InputStream

/**
 * [HarvestCalculatorModel] (ASV-422) over a Room in-memory [FarmStore]: the calculator cases of iOS `CropsPlanningTests`
 * (`Packages/CropsFeature/Tests/CropsFeatureTests/CropsPlanningTests.swift` at `034ccf35`) by name, with iOS's
 * `PlanningLoader` crops ([CropsListModelTest.PLANNING_CROPS]) and growth modifiers ([MODIFIERS]); the bundled tables
 * for the profit table. Plus the stored planting, paddy near water, the printf rounding of the figures and the
 * pack-merged catalog (the orchestrator's decision recorded in the ticket).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class HarvestCalculatorModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val temporary = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val store = FarmStore(
        room.db.getFarmDao(), trackerDao,
        context.getSharedPreferences("harvest-calculator-model-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )

    /** A farm on [season] [day]; the first one made is the current farm. */
    private fun farm(day: Int, season: Season = Season.SPRING): Long = runBlocking {
        val id = store.createFarm("Pelican", FarmType.Standard)
        store.updateContext(id) { it.copy(day = day, season = season) }
        id
    }

    private fun calculator(crop: CropRow = CAULIFLOWER, catalog: FarmCalcCatalog = CATALOG): HarvestCalculatorModel =
        runBlocking { HarvestCalculatorModel.forCurrentFarm(crop, catalog, store) }
            ?: error("no current farm")

    private fun state(model: HarvestCalculatorModel): HarvestCalculatorState =
        runBlocking { withTimeout(10_000) { model.state().first() } }

    private fun text(farmId: Long, domain: String, id: String): String? =
        trackerDao.allRows(farmId).firstOrNull { it.domain == domain && it.entityId == id }?.textValue

    private fun completions(farmId: Long): List<String> =
        trackerDao.allRows(farmId).filter { it.completed }.map { "${it.domain}/${it.entityId}" }

    // iOS CropsPlanningTests, AC2: the calculator

    @Test
    fun testTheCalculatorStartsOnTheFarmsTodayAndMatchesFarmCalc() {
        farm(day = 3)
        val state = state(calculator())
        assertEquals(FarmDate(day = 3, season = Season.SPRING), state.plantedOn)
        val expected = HarvestPlanner.harvests(
            CAULIFLOWER, FarmDate(day = 3, season = Season.SPRING), GrowthModifiers.NONE, FarmLocation.OUTDOOR,
        )
        assertEquals(expected, state.harvestDates)
        assertEquals(listOf("Spring 15, year 1"), state.harvestTexts)
        assertEquals(
            HarvestPlanner.lastSafePlantingDay(CAULIFLOWER, Season.SPRING, GrowthModifiers.NONE),
            state.lastSafeDay,
        )
        assertEquals(16, state.lastSafeDay)
        assertEquals("Last safe planting day: Spring 16", state.lastSafeText)
        assertEquals("12 days to grow · 1 harvest", state.harvestSummary)
    }

    @Test
    fun testSpeedGroChangesTheDatesAndTheLastSafeDay() {
        farm(day = 3)
        val model = calculator()
        model.update { it.copy(fertilizerId = "(O)465") }
        val modifiers = CATALOG.growthModifiers(SPEED_GRO, agriculturist = false, paddyNearWater = false)
        var state = state(model)
        assertEquals(modifiers, state.modifiers)
        assertEquals(
            HarvestPlanner.harvests(CAULIFLOWER, FarmDate(day = 3, season = Season.SPRING), modifiers, FarmLocation.OUTDOOR),
            state.harvestDates,
        )
        assertEquals("12 days → 10 with Speed-Gro", listOf("Spring 13, year 1"), state.harvestTexts)
        assertEquals(18, state.lastSafeDay)
        assertEquals("Speed-Gro", state.fertilizerTitle)

        model.update { it.copy(agriculturist = true) }
        state = state(model)
        assertEquals("agriculturist", state.modifiers.agriculturist?.id)
        assertEquals(
            HarvestPlanner.lastSafePlantingDay(CAULIFLOWER, Season.SPRING, state.modifiers),
            state.lastSafeDay,
        )
        model.update { it.copy(paddyNearWater = true) }
        assertNull("only a paddy crop takes it", state(model).modifiers.paddyNearWater)
    }

    /**
     * The profit table is FarmCalc's per cell, from the bundled tables; Artisan and Tiller are the farm's one setting
     * (iOS R13), per farm (iOS switches the tracker's farm; here a model on the other farm's id).
     */
    @Test
    fun testTheProfitTableIsFarmCalcsAndTheProfessionTogglesAreTheFarmsSetting() = runBlocking {
        val catalog = FarmCalcBundled.catalog
        val blueberry = FarmCalcBundled.crop("Blueberry")
        val farmA = farm(day = 1, season = Season.SUMMER)
        val model = calculator(blueberry, catalog)
        fun cell(state: HarvestCalculatorState, quality: CropQuality, processing: Processing): Double? =
            ProfitCalculator.perDay(
                blueberry, FarmDate(day = 1, season = Season.SUMMER), GrowthModifiers.NONE, FarmLocation.OUTDOOR,
                quality, processing, state.artisan, state.tiller, catalog,
            )?.perDay

        var state = state(model)
        assertEquals(listOf("Normal", "Silver", "Gold", "Iridium"), state.profitRows.map { it.title })
        for (row in state.profitRows) {
            assertEquals(row.title, HarvestCalculatorModel.PROCESSINGS.map { cell(state, row.quality, it) }, row.perDay)
        }
        val kegBefore = state.perDay(CropQuality.NORMAL, Processing.KEG)
        assertNotNull(kegBefore)

        model.flipProfession(ProfessionToggle.ARTISAN, model.playerId)
        assertEquals("on", text(farmA, SkillsDomains.PROFESSION_TOGGLES, "artisan"))
        state = state(model)
        assertTrue(state.artisan)
        assertTrue(state.perDay(CropQuality.NORMAL, Processing.KEG)!! > kegBefore!!)
        for (row in state.profitRows) {
            assertEquals(row.title, HarvestCalculatorModel.PROCESSINGS.map { cell(state, row.quality, it) }, row.perDay)
        }
        model.flipProfession(ProfessionToggle.TILLER, model.playerId)
        assertEquals("on", text(farmA, SkillsDomains.PROFESSION_TOGGLES, "tiller"))
        assertTrue(state(model).tiller)
        assertEquals("an edit, not a check-off", emptyList<String>(), completions(farmA))

        val farmB = store.createFarm("Other", FarmType.Standard)
        val onB = HarvestCalculatorModel(blueberry, catalog, store, farmB, FarmDate(day = 1, season = Season.SUMMER))
        assertFalse("another farm's setting", state(onB).artisan)
        assertTrue(state(model).artisan)
    }

    /** LANES rule 12: Artisan and Tiller are per player; a farmhand's calculator reads and writes their own. */
    @Test
    fun theProfessionTogglesAreThePlayersOwn() = runBlocking {
        val farmId = farm(day = 1)
        val host = calculator()
        val farmhand = HarvestCalculatorModel(CAULIFLOWER, CATALOG, store, farmId, FarmDate(1, Season.SPRING), playerId = "p2")
        host.flipProfession(ProfessionToggle.ARTISAN, ProgressScope.HOST)
        assertTrue(state(host).artisan)
        assertFalse(state(farmhand).artisan)
        farmhand.flipProfession(ProfessionToggle.TILLER, "p2")
        assertEquals(setOf("" to "artisan", "p2" to "tiller"),
            trackerDao.allRows(farmId).filter { it.domain == SkillsDomains.PROFESSION_TOGGLES }
                .map { it.playerId to it.entityId }.toSet())
        assertFalse(state(host).tiller)
    }

    /**
     * ASV-497: [HarvestCalculatorModel.flipProfession] flips the stored value (on → off), and writes for the player it is
     * given (the one the screen looks up when the write runs), not the player the model was built for.
     */
    @Test
    fun flipProfessionFlipsTheStoredValueForThePlayerGiven() = runBlocking {
        withTimeout(10_000) {
            val farmId = farm(day = 1)
            val host = calculator()
            assertTrue(host.flipProfession(ProfessionToggle.ARTISAN, ProgressScope.HOST))
            assertTrue(state(host).artisan)
            assertFalse(host.flipProfession(ProfessionToggle.ARTISAN, ProgressScope.HOST))
            assertNull("off is no text", text(farmId, SkillsDomains.PROFESSION_TOGGLES, "artisan"))
            assertFalse(state(host).artisan)

            assertTrue(host.flipProfession(ProfessionToggle.TILLER, player = "p2"))
            assertEquals(
                "the flip landed on the model's player",
                listOf("p2" to "tiller"),
                trackerDao.allRows(farmId).filter { it.domain == SkillsDomains.PROFESSION_TOGGLES && it.textValue != null }
                    .map { it.playerId to it.entityId },
            )
            assertFalse(state(host).tiller)
        }
    }

    // Add planting (iOS testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID, through the calculator)

    @Test
    fun addPlantingStoresTheInputsAndConfirms() = runBlocking {
        val farmId = farm(day = 1)
        val model = calculator()
        model.update { it.copy(fertilizerId = "(O)465", quantity = 12) }
        val planting = model.addPlanting()!!
        assertEquals("(O)190", planting.cropItemId)
        assertEquals("a new id is upper case, as iOS UUID().uuidString", planting.id.uppercase(), planting.id)
        assertEquals("[\"${planting.id}\"]", text(farmId, CropsDomains.PLANTINGS, PlantingsStore.INDEX_ID))
        assertEquals(
            "{\"cropItemId\":\"(O)190\",\"id\":\"${planting.id}\",\"location\":\"outdoor\"," +
                "\"modifiers\":{\"agriculturist\":false,\"fertilizerId\":\"(O)465\",\"paddyNearWater\":false}," +
                "\"plantedOn\":{\"day\":1,\"season\":\"spring\",\"year\":1},\"quantity\":12}",
            text(farmId, CropsDomains.PLANTINGS, planting.id),
        )
        val added = "Added 12 Cauliflower, planted Spring 1, year 1"
        assertEquals(added, model.confirmation.value)
        assertEquals(added, state(model).confirmation)
        assertEquals("adding is an edit", emptyList<String>(), completions(farmId))
        assertEquals(listOf(planting), PlantingsStore(store).plantings(farmId).first())

        // The inputs as they stand: a greenhouse planting on another day, any season.
        model.update { it.copy(plantDay = 20, plantSeason = Season.WINTER, plantYear = 2, location = FarmLocation.GREENHOUSE, fertilizerId = null, quantity = 1) }
        val second = model.addPlanting()!!
        assertEquals(Planting.PlantedOn(day = 20, season = "winter", year = 2), second.plantedOn)
        assertEquals("greenhouse", second.location)
        assertNull(second.modifiers.fertilizerId)
        assertEquals("Added 1 Cauliflower, planted Winter 20, year 2", model.confirmation.value)
        assertEquals(listOf(planting.id, second.id), PlantingsStore(store).plantings(farmId).first().map { it.id })
    }

    @Test
    fun paddyNearWaterIsOfferedOnlyForAPaddyCrop() = runBlocking {
        val farmId = farm(day = 1, season = Season.SUMMER)
        val rice = CAULIFLOWER.copy(id = "(O)271", itemId = "(O)271", name = "Unmilled Rice", seasons = listOf("spring", "summer"), isPaddy = true)

        val paddy = calculator(rice)
        assertTrue(paddy.offersPaddy)
        paddy.update { it.copy(paddyNearWater = true) }
        val withWater = state(paddy)
        assertTrue(withWater.offersPaddy)
        assertEquals("paddy-near-water", withWater.modifiers.paddyNearWater?.id)
        assertTrue(withWater.growthDays < state(calculator(rice)).growthDays)
        assertTrue(paddy.addPlanting()!!.modifiers.paddyNearWater)

        val plain = calculator(CAULIFLOWER)
        assertFalse(plain.offersPaddy)
        plain.update { it.copy(paddyNearWater = true) }
        assertFalse(state(plain).offersPaddy)
        assertNull(state(plain).modifiers.paddyNearWater)
        assertFalse("a non-paddy planting never stores it", plain.addPlanting()!!.modifiers.paddyNearWater)
        assertEquals(2, PlantingsStore(store).plantings(farmId).first().size)
    }

    // Rounding (review of #204, finding 5)

    /**
     * iOS `text(of:)` is `String(format: "%.1f")`: printf on the exact binary value, so a true tie goes to even and a
     * negative value that rounds to zero keeps its sign; only `duration(days:)` pre-rounds half away from zero.
     * `String.format("%.1f")` (HALF_UP) fails on 2.25 ("2.3") and -2.25 ("-2.3"); a half-away figure rounding fails the
     * same two; a plain `BigDecimal` fails on -0.03 and -0.0 ("0"); a half-even day rounding fails on 6.25 ("6.2 days")
     * and on 50.5 minutes ("50 minutes").
     */
    @Test
    fun profitFiguresRoundLikePrintf_daysRoundHalfAwayFromZero() {
        assertEquals("2.2", CropsText.figure(2.25))
        assertEquals("-2.2", CropsText.figure(-2.25))
        assertEquals("stored just above the tie", "2.4", CropsText.figure(2.35))
        assertEquals("12", CropsText.figure(12.0))
        assertEquals("12.5", CropsText.figure(12.5))
        assertEquals("-0", CropsText.figure(-0.03))
        assertEquals("-0", CropsText.figure(-0.0))
        assertEquals("0", CropsText.figure(0.03))
        assertEquals("0", CropsText.figure(0.0))
        assertEquals("—", CropsText.figure(null))
        assertEquals("1650g", CropsText.gold(1650.0))

        assertEquals("6.3 days", CropsText.duration(6.25))
        assertEquals("1 day", CropsText.duration(1.0))
        val halfMinute = 101.0 / 3200
        assertEquals("the test's own premise", 50.5, halfMinute * 1600, 0.0)
        assertEquals("51 minutes", CropsText.duration(halfMinute))
        assertEquals("1 hour 1 minute", CropsText.duration(61.0 / 1600))
    }

    // The saved inputs (DECISIONS A13)

    @Test
    fun theInputsRoundTripThroughTheirSavedValues() {
        val inputs = HarvestCalculatorInputs(
            plantDay = 7, plantSeason = Season.FALL, plantYear = 3, fertilizerId = "(O)466", agriculturist = true,
            paddyNearWater = true, location = FarmLocation.ISLAND, quantity = 40, bestUseQuality = CropQuality.GOLD,
        )
        assertEquals(inputs, HarvestCalculatorInputs.restore(inputs.saved()))
        val start = HarvestCalculatorInputs.startingOn(FarmDate(day = 9, season = Season.SUMMER, year = 2))
        assertEquals(start, HarvestCalculatorInputs.restore(start.saved()))
        assertNull(HarvestCalculatorInputs.restore(listOf(1, 2)))
    }

    // The pack-merged catalog (orchestrator's decision: iOS builds FarmCalc from `loader.allItems`)

    /** An item an active content pack adds has a price in FarmCalc; with the pack off it is not in the catalog. */
    @Test
    fun aPackItemGetsAPriceInTheCatalog() = runBlocking {
        val moshi = Moshi.Builder().build()
        val map = moshi.adapter<Map<String, Any?>>(
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java),
        )
        @Suppress("UNCHECKED_CAST")
        val parsnip = (map.fromJson(File(GuideDataTestFiles.assetsDir, "Items.json").readText())!!["rows"] as List<Map<String, Any?>>)
            .first { it["id"] == "(O)24" }
        val packItem = parsnip + mapOf("id" to PACK_ITEM, "name" to "Pack Parsnip")
        val folder = File(temporary.root, "Packs/farmcalc").apply { mkdirs() }
        File(folder, "Items.json").writeText(
            map.toJson(
                mapOf("table" to "Items", "schemaVersion" to 1, "contentVersion" to 1, "gameVersion" to "1.6.15",
                    "rows" to listOf(packItem)),
            ),
        )
        File(folder, "manifest.json").writeText(
            map.toJson(
                mapOf("id" to "farmcalc", "name" to "Pack farmcalc", "version" to "1.0.0", "attribution" to "Synthetic",
                    "gameVersion" to "1.6.15", "schemaVersion" to 1, "tables" to listOf("Items.json")),
            ),
        )
        val guideData = GuideData(PacksSource(GuideDataTestFiles.assetsDir, temporary.root))

        assertNull("no pack, no pack item", FarmCalcCatalog.load(guideData).items[PACK_ITEM])
        assertTrue(guideData.setActivePacks(listOf("farmcalc")))
        val catalog = FarmCalcCatalog.load(guideData)
        val item = catalog.items[PACK_ITEM]
        assertNotNull("the catalog is the pack-merged item list", item)
        assertEquals(35, item!!.sellPrices.base)
        assertEquals(35, ProfitCalculator.rawValue(item, CropQuality.NORMAL, tiller = false, catalog = catalog))
        assertEquals("vanilla items stay", 35, catalog.items["(O)24"]?.sellPrices?.base)
    }

    /** Vanilla tables from the committed assets; `Packs/` from the temporary folder. */
    private class PacksSource(private val vanilla: File, private val packsRoot: File) : GuideDataSource {
        private fun file(path: String) =
            if (path == "Packs" || path.startsWith("Packs/")) File(packsRoot, path) else File(vanilla, path)

        override fun open(path: String): InputStream = file(path).inputStream()
        override fun list(path: String): List<String> = file(path).list()?.toList().orEmpty()
    }

    companion object {
        private const val PACK_ITEM = "farmcalc:Pack Parsnip"

        /** iOS `PlanningLoader.modifiers`: Speed-Gro 10 %, Deluxe 25 %, Agriculturist 10 %, paddy near water 25 %. */
        val SPEED_GRO = GrowthModifierRow("(O)465", GrowthModifierKind.FERTILIZER, "Speed-Gro", "(O)465", 10)
        val MODIFIERS: List<GrowthModifierRow> = listOf(
            SPEED_GRO,
            GrowthModifierRow("(O)466", GrowthModifierKind.FERTILIZER, "Deluxe Speed-Gro", "(O)466", 25),
            GrowthModifierRow("agriculturist", GrowthModifierKind.PROFESSION, "Agriculturist", null, 10),
            GrowthModifierRow("paddy-near-water", GrowthModifierKind.PADDY, "Paddy crop near water", null, 25),
        )

        /** iOS `PlanningLoader.catalog`: no items, no machines, only the growth modifiers. */
        val CATALOG = FarmCalcCatalog(
            items = emptyList(), machineRecipes = emptyList(), professionModifiers = emptyList(), growthModifierRows = MODIFIERS,
        )

        /** iOS `PlanningLoader.cauliflower`: 12 days (1-2-4-4-1), 10 with Speed-Gro. */
        val CAULIFLOWER: CropRow = CropsListModelTest.PLANNING_CROPS.single { it.name == "Cauliflower" }
    }
}
