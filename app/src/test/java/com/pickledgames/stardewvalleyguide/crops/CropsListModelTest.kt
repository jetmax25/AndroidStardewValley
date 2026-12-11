package com.pickledgames.stardewvalleyguide.crops

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.QualityStats
import com.pickledgames.stardewvalleyguide.guidedata.StatRow
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [CropsListModel] (ASV-419) over a Room in-memory [FarmStore] and a real [ListDisplayOptionsStore]: the model cases of
 * iOS `CropsDisplayOptionsTests`, `CropsPlanningTests` and `CropsFeatureTests` (`Packages/CropsFeature/Tests/
 * CropsFeatureTests/` at `034ccf35`), each named after the iOS case it ports.
 *
 * Fixtures are iOS's: [SORT_CROPS] is `SortLoader` (whose gold-quality price runs the other way from the normal one,
 * so a sort reading the wrong quality cannot pass), [PLANNING_CROPS] and the two trees are `PlanningLoader` and
 * `Harness`. `CropsDisplayOptionsTests` run with no farm services on iOS: here, with no farm (no cut, no last safe day,
 * no "Too late to plant"). The planning cases run on a farm whose date the test sets.
 *
 * What iOS reads from cells and the sheet is read here from the model: [drawn] is the crop rows' names, [labels] their
 * spoken labels, [marked] the chosen Season, Sort and Order.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CropsListModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = FarmStore(
        room.db.getFarmDao(), room.db.getTrackerProgressDao(),
        context.getSharedPreferences("crops-list-model-farm", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )
    private val displayOptions = ListDisplayOptionsStore(
        context.getSharedPreferences("crops-list-model-lists", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
    )

    // The bed

    private fun model(
        crops: List<CropRow> = SORT_CROPS,
        trees: List<FruitTreeRow> = emptyList(),
        season: Season = Season.SPRING,
    ) = CropsListModel(crops, trees, store, displayOptions, season)

    /** A farm on [season] [day], current (the only farm). */
    private fun farm(day: Int, season: Season = Season.SPRING): Long = runBlocking {
        val id = store.createFarm("Pelican", FarmType.Standard)
        store.updateContext(id) { it.copy(day = day, season = season) }
        id
    }

    /** The first state that passes [until]: the model has then read the farm's date. */
    private fun state(model: CropsListModel, until: (CropsListState) -> Boolean = { true }): CropsListState =
        runBlocking { withTimeout(10_000) { model.state().first(until) } }

    private fun drawn(model: CropsListModel): List<String> = model.cropRows().map { it.name }

    private fun labels(model: CropsListModel): List<String> = model.cropRows().map { it.accessibilityLabel }

    private fun section(model: CropsListModel, key: String): ListDisplayOptionsMenu.Section? =
        model.menu.sections.firstOrNull { it.key == key }

    private fun words(model: CropsListModel, key: String): List<String>? = section(model, key)?.choices?.map { it.title }

    /** Selects the one choice titled [title] in any section. */
    private fun choose(model: CropsListModel, title: String) {
        model.menu.sections.flatMap { it.choices }.single { it.title == title }.select()
    }

    /** Selects [title] in section [key]. */
    private fun choose(model: CropsListModel, key: String, title: String) {
        section(model, key)!!.choices.single { it.title == title }.select()
    }

    /** iOS `marked()`: the chosen Season, Sort and (for a metric sort) Order. */
    private fun marked(model: CropsListModel): List<String> =
        listOf(CropsListModel.SEASON_SECTION_KEY, ListDisplayOptionsMenu.SORT_SECTION_KEY, ORDER)
            .mapNotNull { key -> section(model, key)?.choices?.firstOrNull { it.isOn }?.title }

    private fun seasonDefault(model: CropsListModel): List<String> =
        section(model, CropsListModel.SEASON_SECTION_KEY)!!.choices.filter { it.isDefault }.map { it.title }

    // CropsDisplayOptionsTests: rows

    /** Literals from `Crops.json`: Parsnip's seeds cost 20g, it sells for 35g, grows in 4 days, 3.75g a day. */
    @Test
    fun testEachRowShowsSeedSellAndDaysAndUnderGoldPerDayTheGoldPerDayForTheSeed() {
        val crops = runBlocking { GuideDataTestFiles.guideData().crops().rows }
        val model = model(crops = crops)
        choose(model, CropsText.ALL_SEASONS_TITLE)
        assertTrue(labels(model).contains("Parsnip, Seeds 20 gold, sells for 35 gold, 4 days"))

        choose(model, CropsText.GOLD_PER_DAY_TITLE)

        val labels = labels(model)
        assertTrue(labels.contains("Parsnip, sells for 35 gold, 4 days, 3.75 gold a day"))
        assertFalse("four figures do not fit a phone's row", labels.any { it.contains("Seeds") })
        assertTrue(labels.any { it.startsWith("Sunflower, ") && it.endsWith(", -15 gold a day") })
        assertTrue(labels.last(), labels.last().endsWith(", 83.33 gold a day"))
        val parsnip = model.cropRows().single { it.name == "Parsnip" }.figures
        assertEquals(listOf("35", "4", "3.75/day"), parsnip.map { it.text })
    }

    @Test
    fun testAMissingValueIsLeftOutNeverShownAsZero() {
        assertEquals("Moss, 1 days", labels(model()).last())
    }

    // CropsDisplayOptionsTests: sorts

    @Test
    fun testADefaultListIsInGameOrderUnderTheFarmsSeason() {
        val model = model()

        assertEquals(listOf("Parsnip", "Garlic", "Kale", "Moss"), drawn(model))
        assertEquals(listOf("Spring", "In-game order"), marked(model))
    }

    @Test
    fun testAToZDiffersFromInGameOrderAndPersists() {
        val model = model()

        choose(model, ListDisplayOptionsMenu.ALPHABETICAL_TITLE)

        assertEquals(listOf("Garlic", "Kale", "Moss", "Parsnip"), drawn(model))
        assertEquals(ListSort.ALPHABETICAL, displayOptions.options(CropsListModel.LIST_ID).sort)
        assertEquals(listOf("Garlic", "Kale", "Moss", "Parsnip"), drawn(model()))
    }

    @Test
    fun testAnUnnumberedCropFollowsTheNumberedOnes() {
        val model = model()
        choose(model, CropsText.ALL_SEASONS_TITLE)

        assertEquals(listOf("Parsnip", "Garlic", "Kale", "Melon", "Moss"), drawn(model))
    }

    @Test
    fun testTheOrderOnlyShowsForASortItMeansSomethingTo() {
        val model = model()
        assertNull(words(model, ORDER))

        for (sort in listOf(CropsText.PRICE_TITLE, CropsText.TIME_TITLE, CropsText.GOLD_PER_DAY_TITLE)) {
            choose(model, sort)
            assertEquals(sort, listOf(LOW_TO_HIGH, HIGH_TO_LOW), words(model, ORDER))
            assertEquals(sort, LOW_TO_HIGH, marked(model).last())
        }

        choose(model, ListDisplayOptionsMenu.ALPHABETICAL_TITLE)
        assertNull(words(model, ORDER))
    }

    @Test
    fun testEachMetricSortsBothWaysWithTiesAToZ() {
        val model = model()

        choose(model, CropsText.PRICE_TITLE)
        assertEquals(listOf("Moss", "Parsnip", "Garlic", "Kale"), drawn(model))
        choose(model, HIGH_TO_LOW)
        assertEquals(listOf("Kale", "Garlic", "Parsnip", "Moss"), drawn(model))

        choose(model, CropsText.TIME_TITLE)
        assertEquals(listOf("Kale", "Garlic", "Parsnip", "Moss"), drawn(model))
        choose(model, LOW_TO_HIGH)
        assertEquals(listOf("Moss", "Garlic", "Parsnip", "Kale"), drawn(model))

        choose(model, CropsText.GOLD_PER_DAY_TITLE)
        assertEquals(listOf("Moss", "Parsnip", "Garlic", "Kale"), drawn(model))
        choose(model, HIGH_TO_LOW)
        assertEquals(listOf("Garlic", "Kale", "Parsnip", "Moss"), drawn(model))
    }

    /** The sheet writes iOS's keys and values (`customSort`, `order`). */
    @Test
    fun testAMetricSortAndItsDirectionSurviveANewScreen() {
        val model = model()
        choose(model, CropsText.GOLD_PER_DAY_TITLE)
        choose(model, HIGH_TO_LOW)
        assertEquals(
            ListDisplayOptions().withExtra("order", "high").withCustomSort("goldPerDay"),
            displayOptions.options(CropsListModel.LIST_ID),
        )

        val second = model()

        assertEquals(listOf("Garlic", "Kale", "Parsnip", "Moss"), drawn(second))
        assertEquals(listOf("Spring", CropsText.GOLD_PER_DAY_TITLE, HIGH_TO_LOW), marked(second))
    }

    @Test
    fun testAnUnknownStoredSortFallsBackToTheChosenStandardOne() {
        displayOptions.save(
            ListDisplayOptions(sort = ListSort.ALPHABETICAL).withCustomSort("sold-by-the-ton"),
            CropsListModel.LIST_ID,
        )

        val model = model()

        assertEquals(listOf("Garlic", "Kale", "Moss", "Parsnip"), drawn(model))
        assertEquals(listOf("Spring", ListDisplayOptionsMenu.ALPHABETICAL_TITLE), marked(model))
    }

    // CropsDisplayOptionsTests: season

    @Test
    fun testTheSeasonIsNotStored() {
        val model = model()

        choose(model, "Summer")

        assertEquals(listOf("Melon"), drawn(model))
        assertEquals(ListDisplayOptions(), displayOptions.options(CropsListModel.LIST_ID))
        assertEquals("Spring", marked(model()).first())
    }

    /** SVG-487: Season's default is the farm's season as the list last saw it, also once the user moved off it. */
    @Test
    fun testTheSeasonDefaultFollowsAFarmSeasonChange() {
        val farm = farm(day = 1, season = Season.SPRING)
        val model = model()
        state(model)
        assertEquals(listOf("Spring"), seasonDefault(model))
        choose(model, CropsText.ALL_SEASONS_TITLE)
        state(model)
        assertEquals("a choice is not the default", listOf("Spring"), seasonDefault(model))
        assertEquals(CropsText.ALL_SEASONS_TITLE, marked(model).first())

        runBlocking { store.updateContext(farm) { it.copy(season = Season.FALL) } }
        val fall = state(model) { it.choices.farmSeason == Season.FALL }

        assertEquals(listOf("Fall"), seasonDefault(model))
        assertEquals("Fall", marked(model).first())
        assertEquals(Season.FALL, fall.choices.season)
    }

    /** A search that leaves nothing is cleared first; with the field empty, the way out is All seasons. */
    @Test
    fun testNoMatchesClearsTheQueryThenTheSeason() {
        val model = model()
        model.search.value = "zzzz"
        assertEquals(ListEmptyState.NoMatches, state(model).emptyState)

        model.resolveNoMatches()
        assertEquals("", model.search.value)
        assertEquals(listOf("Parsnip", "Garlic", "Kale", "Moss"), state(model).cropNames)
        assertEquals("the season stays", "Spring", marked(model).first())

        choose(model, "Winter")
        assertEquals("no crop in Winter here", ListEmptyState.NoMatches, state(model).emptyState)
        model.resolveNoMatches()
        assertEquals(CropsText.ALL_SEASONS_TITLE, marked(model).first())
        assertEquals(5, state(model).crops.size)
    }

    // CropsPlanningTests

    @Test
    fun testOnSpring20TheThirteenDayCropIsCutAndTheFourDayCropStays() {
        farm(day = 20)
        val model = model(crops = PLANNING_CROPS)
        val names = state(model).cropNames

        assertEquals(15, model.lastSafeDay(SLOWROOT))
        assertFalse("last safe day 15 < 20", names.contains("Slowroot"))
        assertTrue("last safe day 24 ≥ 20", names.contains("Quickleaf"))
    }

    @Test
    fun testOnSpring10BothAreIncluded() {
        farm(day = 10)
        val names = state(model(crops = PLANNING_CROPS)).cropNames

        assertTrue(names.contains("Slowroot"))
        assertTrue(names.contains("Quickleaf"))
    }

    /** The cut on the farm's season, gone on another season, and the sheet's toggles stored under their extras keys. */
    @Test
    fun testTheListCutsOnlyOnTheFarmsSeasonAndItsTogglesAreStored() {
        farm(day = 20)
        val model = model(crops = PLANNING_CROPS, trees = TREES)
        state(model)
        // Spring 20: Slowroot (safe to 15), Cauliflower (16) and Green Bean (18) are too late.
        assertEquals("Plantable now on Spring 20", listOf("Quickleaf"), drawn(model))

        assertEquals(listOf("Hide", "Show"), words(model, CropsListModel.TOO_LATE_SECTION_KEY))
        choose(model, CropsListModel.TOO_LATE_SECTION_KEY, "Show")
        assertEquals("on", stored()["tooLate"])
        assertEquals(listOf("Green Bean", "Cauliflower", "Slowroot", "Quickleaf"), drawn(model))

        choose(model, CropsListModel.GIANT_SECTION_KEY, "Giant only")
        assertEquals("on", stored()["giant"])
        assertEquals(listOf("Cauliflower"), drawn(model))
        assertEquals(emptyList<FruitTreeListRow>(), model.fruitTreeRows())
        choose(model, CropsListModel.GIANT_SECTION_KEY, "All crops")

        choose(model, CropsListModel.REGROWING_SECTION_KEY, "Regrowing only")
        assertEquals("on", stored()["regrowing"])
        assertEquals(listOf("Green Bean"), drawn(model))
        choose(model, CropsListModel.REGROWING_SECTION_KEY, "All crops")
        choose(model, CropsListModel.TOO_LATE_SECTION_KEY, "Hide")
        assertNull(stored()["tooLate"])
        assertEquals(listOf("Quickleaf"), drawn(model))

        // Another season: every crop of it, no cut (Melon's 12 days from Summer 20 would be cut).
        choose(model, CropsListModel.SEASON_SECTION_KEY, "Summer")
        assertEquals(listOf("Melon"), drawn(model))
    }

    /** The row's figures: regrowth, then the last safe day, only while Season is the farm's. */
    @Test
    fun testARowSaysItsLastSafeDayOnTheFarmsSeason() {
        farm(day = 1)
        val model = model(crops = PLANNING_CROPS)
        state(model)
        val bean = model.cropRows().single { it.name == "Green Bean" }.figures
        assertEquals(listOf("10 (3)", "Last safe day: 18"), bean.map { it.text }.takeLast(2))
        assertEquals(
            listOf("10 days, regrows every 3 days", "last safe day 18"),
            bean.map { it.accessibilityLabel }.takeLast(2),
        )
        assertEquals("Last safe day: 24", model.cropRows().single { it.name == "Quickleaf" }.figures.last().text)

        choose(model, CropsText.ALL_SEASONS_TITLE)
        val beanAllSeasons = model.cropRows().single { it.name == "Green Bean" }.figures
        assertFalse(beanAllSeasons.any { it.text.startsWith("Last safe") })
    }

    @Test
    fun testFruitTreesFollowTheSeasonAndNeverTheCut() {
        farm(day = 20)
        val model = model(crops = PLANNING_CROPS, trees = TREES)
        val trees = state(model).fruitTrees

        assertEquals("Cherry in spring", listOf("Cherry Tree"), trees.map { it.name })
        assertEquals(listOf("Spring", "28", "3400"), trees.single().figures.map { it.text })
        assertEquals("the fruit's item screen", "(O)638", trees.single().tree.fruitItemId)
        assertEquals(CropsText.FRUIT_TREES_TITLE, "Fruit trees")
    }

    // CropsFeatureTests

    @Test
    fun testViewModelFiltersBySeason() {
        val parsnip = crop("Parsnip", "(O)24", stages = listOf(1, 2, 0, 1), seedPrice = 20, goldPerDay = 4.0)

        assertEquals(1, model(crops = listOf(parsnip)).cropRows().size)
        assertEquals(0, model(crops = listOf(parsnip), season = Season.FALL).cropRows().size)
    }

    // Beyond the iOS cases

    /** iOS counts every planting not marked Harvested, a season-over one too ("N growing"). */
    @Test
    fun growingCountsEveryPlantingNotMarkedHarvested() {
        val farm = farm(day = 1, season = Season.SUMMER)
        val plantings = PlantingsStore(store)
        val springBean = planting("(O)188", Season.SPRING)
        val melon = planting("(O)254", Season.SUMMER)
        val cauliflower = planting("(O)190", Season.SPRING)
        runBlocking {
            plantings.add(farm, springBean)
            plantings.add(farm, melon)
            plantings.add(farm, cauliflower)
            plantings.setHarvested(farm, cauliflower.id, true)
        }
        val model = model(crops = PLANNING_CROPS)

        val state = state(model) { it.growingCount == 2 }

        assertTrue(state.showsPlantingsRow)
        assertEquals("2 growing", state.growingText)
        model.search.value = "melon"
        assertFalse("hidden while a search is on", state(model) { it.search == "melon" }.showsPlantingsRow)
    }

    /** With no farm there is no plantings row, no cut and no "Too late to plant" (iOS with no farm services). */
    @Test
    fun withNoFarmThereIsNoPlantingsRowCutOrTooLateSection() {
        val state = state(model(crops = PLANNING_CROPS))

        assertNull(state.growingCount)
        assertFalse(state.showsPlantingsRow)
        assertNull(state.choices.farmDay)
        assertNull(words(model(crops = PLANNING_CROPS), CropsListModel.TOO_LATE_SECTION_KEY))
        assertEquals(listOf("Green Bean", "Cauliflower", "Slowroot", "Quickleaf"), state.cropNames)
    }

    /** A season name the build does not know is no season (iOS `GDSeason(rawValue:)`), never spring. */
    @Test
    fun anUnknownSeasonNameIsNoSeason() {
        val odd = crop("Odd", "(O)1", seasons = listOf("monsoon"), stages = listOf(4))
        val model = model(crops = listOf(odd))

        assertEquals(emptyList<String>(), drawn(model))
        choose(model, CropsText.ALL_SEASONS_TITLE)
        assertEquals(listOf("Odd"), drawn(model))
        assertEquals(emptyList<Season>(), odd.knownSeasons)
    }

    /** `FruitTrees.json` types through `typedTable`; Banana and Mango have no sapling price, so it is left out. */
    @Test
    fun theBundledFruitTreesLoadAndFollowTheSeason() {
        val model = runBlocking {
            CropsListModel.load(GuideDataTestFiles.guideData(), store, displayOptions)
        }
        choose(model, "Summer")

        val summer = model.fruitTreeRows()
        assertEquals(listOf("Banana Tree", "Mango Tree", "Orange Tree", "Peach Tree"), summer.map { it.name })
        assertEquals(listOf("Summer", "28"), summer.first().figures.map { it.text })
        assertEquals("Banana Tree, fruits in Summer, 28 days to mature", summer.first().accessibilityLabel)
    }

    // ASV-540: the rules iOS's loader applies to the tables (`PipelineRows.swift` at `034ccf35`)

    /**
     * iOS `StatRow.dto` keeps a quality only when price, energy and health all exist, so `stats[.common]?.price` is nil
     * for a normal quality missing either: no sell figure, and 0 under the Price sort.
     */
    @Test
    fun aCropWhoseNormalQualityLacksEnergyOrHealth_hasNoSellPrice() {
        fun withBase(name: String, itemId: String, base: StatRow) =
            crop(name, itemId, stages = listOf(4)).copy(stats = QualityStats(base, null, null, null))
        val noEnergy = withBase("Dryroot", "(O)901", StatRow(500, null, 5))
        val noHealth = withBase("Hollowleaf", "(O)903", StatRow(400, 5, null))
        val full = withBase("Sunberry", "(O)905", StatRow(50, 2, 3))
        val model = model(crops = listOf(full, noHealth, noEnergy))

        assertNull(noEnergy.sellPrice)
        assertNull(noHealth.sellPrice)
        assertEquals(50, full.sellPrice)
        val figures = model.cropRows().associate { row -> row.name to row.figures.map { it.kind to it.text } }
        assertEquals(listOf(CropFigure.Kind.DAYS to "4"), figures["Dryroot"])
        assertEquals(listOf(CropFigure.Kind.DAYS to "4"), figures["Hollowleaf"])
        assertEquals(listOf(CropFigure.Kind.SELL_PRICE to "50", CropFigure.Kind.DAYS to "4"), figures["Sunberry"])

        choose(model, CropsText.PRICE_TITLE)
        assertEquals("both sort as 0, ties A to Z", listOf("Dryroot", "Hollowleaf", "Sunberry"), drawn(model))
        choose(model, HIGH_TO_LOW)
        assertEquals(listOf("Sunberry", "Dryroot", "Hollowleaf"), drawn(model))
    }

    /** iOS `FruitTreeRow.dto` is nil when any season is unknown, and the loader's `compactMap(\.dto)` drops the tree. */
    @Test
    fun aFruitTreeWithAnUnknownSeason_isDropped() {
        val odd = FruitTreeRow("(O)700", "Monsoon Tree", "(O)700", "(O)701", listOf("spring", "monsoon"), 28, 1000, 3)
        val model = model(trees = TREES + odd)

        assertFalse(odd.isFullyKnown)
        assertTrue(TREES.all { it.isFullyKnown })
        for (season in listOf("Spring", "Summer", "Fall", "Winter", CropsText.ALL_SEASONS_TITLE)) {
            choose(model, season)
            assertFalse(season, "Monsoon Tree" in model.fruitTreeRows().map { it.name })
        }
        assertEquals(listOf("Apple Tree", "Cherry Tree"), model.fruitTreeRows().map { it.name })
        choose(model, "Spring")
        assertEquals(listOf("Cherry Tree"), state(model) { it.choices.season == Season.SPRING }.fruitTrees.map { it.name })
    }

    /** The pages' lookup ([known]): a tree that is not fully known is an unknown id, as for an id the table lacks. */
    @Test
    fun aFruitTreeWithAnUnknownSeason_isAnUnknownIdToThePages() {
        val odd = FruitTreeRow("(O)700", "Monsoon Tree", "(O)700", "(O)701", listOf("spring", "monsoon"), 28, 1000, 3)
        val trees = TREES + odd

        assertNull(trees.known("(O)700"))
        assertNull(trees.known("(O)99999"))
        assertEquals("Cherry Tree", trees.known("(O)638")?.name)
    }

    /** iOS keeps a tree's seasons in the table's order (`seasons.compactMap(GDSeason.init)`), not the game's. */
    @Test
    fun aFruitTreesSeasons_readInTheTablesOrder() {
        val tree = FruitTreeRow("(O)702", "Twice Tree", "(O)702", "(O)703", listOf("fall", "summer"), 28, 1000, 3)
        val model = model(trees = listOf(tree))
        choose(model, CropsText.ALL_SEASONS_TITLE)

        assertEquals(listOf(Season.FALL, Season.SUMMER), tree.knownSeasons)
        assertEquals("Fall, Summer", model.fruitTreeRows().single().figures.first().text)
    }

    private fun stored(): Map<String, String> = displayOptions.options(CropsListModel.LIST_ID).extras

    private fun planting(cropItemId: String, season: Season) = Planting(
        id = Planting.newId(),
        cropItemId = cropItemId,
        plantedOn = Planting.PlantedOn(day = 1, season = season.raw, year = 1),
        modifiers = Planting.Modifiers(fertilizerId = null, agriculturist = false, paddyNearWater = false),
        location = "outdoor",
        quantity = null,
    )

    companion object {
        private const val ORDER = ListDisplayOptionsMenu.Section.ORDER_SECTION_KEY
        private const val LOW_TO_HIGH = ListDisplayOptionsMenu.LOW_TO_HIGH_TITLE
        private const val HIGH_TO_LOW = ListDisplayOptionsMenu.HIGH_TO_LOW_TITLE

        fun crop(
            name: String,
            itemId: String,
            seasons: List<String> = listOf("spring"),
            price: Int? = null,
            goldQuality: Int = 0,
            goldPerDay: Double? = null,
            stages: List<Int>,
            regrowthDays: Int? = null,
            canBeGiant: Boolean = false,
            seedPrice: Int? = null,
        ): CropRow = CropRow(
            id = itemId, itemId = itemId, name = name, seedName = null, seedItemId = null, seasons = seasons,
            stages = stages, regrowthDays = regrowthDays, seedPrice = seedPrice, goldPerDay = goldPerDay,
            stats = QualityStats(
                base = price?.let { StatRow(it, 0, 0) }, silver = null,
                gold = price?.let { StatRow(goldQuality, 0, 0) }, iridium = null,
            ),
            harvestYield = null, isPaddy = false, isTrellis = false, canBeGiant = canBeGiant, seedPrices = emptyList(),
            inGameOrder = null,
        )

        /** iOS `SortLoader`: the gold-quality price runs the other way from the normal one. */
        val SORT_CROPS: List<CropRow> = listOf(
            crop("Kale", "(O)250", price = 110, goldQuality = 1, goldPerDay = 5.0, stages = listOf(6)),
            crop("Parsnip", "(O)24", price = 35, goldQuality = 3, goldPerDay = 4.0, stages = listOf(4)),
            crop("Moss", "(UNSOURCED)Moss", stages = listOf(1)),
            crop("Garlic", "(O)248", price = 60, goldQuality = 2, goldPerDay = 5.0, stages = listOf(4)),
            crop("Melon", "(O)254", seasons = listOf("summer"), price = 250, goldPerDay = 11.0, stages = listOf(12)),
        )

        private fun planningCrop(
            name: String,
            itemId: String,
            stages: List<Int>,
            regrowthDays: Int? = null,
            canBeGiant: Boolean = false,
            seasons: List<String> = listOf("spring"),
            price: Int = 100,
        ) = crop(
            name, itemId, seasons = seasons, price = price, stages = stages, regrowthDays = regrowthDays,
            canBeGiant = canBeGiant, seedPrice = 20,
        )

        /** iOS `PlanningLoader`: a 13-day spring crop (last safe day 15), a 4-day one, Cauliflower, a regrower, Melon. */
        val SLOWROOT = planningCrop("Slowroot", "(O)900", listOf(1, 2, 4, 4, 2))
        val PLANNING_CROPS: List<CropRow> = listOf(
            SLOWROOT,
            planningCrop("Quickleaf", "(O)902", listOf(1, 1, 1, 1)),
            planningCrop("Cauliflower", "(O)190", listOf(1, 2, 4, 4, 1), canBeGiant = true, price = 175),
            planningCrop("Green Bean", "(O)188", listOf(1, 1, 1, 3, 4), regrowthDays = 3),
            planningCrop("Melon", "(O)254", listOf(1, 2, 3, 3, 3), seasons = listOf("summer")),
        )

        /** iOS `Harness`: Apple (fall) and Cherry (spring). */
        val TREES: List<FruitTreeRow> = listOf(
            FruitTreeRow("(O)613", "Apple Tree", "(O)613", "(O)633", listOf("fall"), 28, 4000, 1),
            FruitTreeRow("(O)638", "Cherry Tree", "(O)638", "(O)628", listOf("spring"), 28, 3400, 2),
        )
    }
}
