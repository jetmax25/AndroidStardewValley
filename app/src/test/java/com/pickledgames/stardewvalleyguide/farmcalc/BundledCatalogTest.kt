package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.skills.ModifierGroup
import com.pickledgames.stardewvalleyguide.skills.ModifierProfession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * FarmCalc over the bundled tables: iOS `BundledCatalogTests` at `034ccf35` (`Packages/FarmCalc/Tests/FarmCalcTests/
 * BundledCatalogTests.swift`), case by case with the same values, plus the MachineRecipes drop rules and order (iOS
 * `MachineRecipeRow.dto`, `PipelineGuideDataLoader.cachedMachineRecipes`) and [FarmCalcCatalog.profession]'s first-row
 * rule.
 */
class BundledCatalogTest {

    private val catalog get() = FarmCalcBundled.catalog

    @Test
    fun testTheCatalogCarriesTheBundledTables() {
        assertTrue(catalog.items.size > 800)
        assertFalse(catalog.machineRecipes.isEmpty())
        // The fertilizers keep table order (ASV-415 review: untested until here).
        assertEquals(listOf("Speed-Gro", "Deluxe Speed-Gro", "Hyper Speed-Gro"), catalog.fertilizers.map { it.name })
        assertEquals(40, catalog.profession(ModifierProfession.ARTISAN)?.percent)
        assertEquals(10, catalog.profession(ModifierProfession.TILLER)?.percent)
    }

    @Test
    fun testTheSeedCostIsTheCheapestShopPrice() {
        // Crops (rev 193979) § Parsnip: Pierre's 20, JojaMart 25.
        assertEquals(20, ProfitCalculator.seedCost(FarmCalcBundled.crop("Parsnip")))
        // Ancient Fruit: no shop price; the row's seedPrice.
        assertEquals(
            FarmCalcBundled.crop("Ancient Fruit").seedPrice,
            ProfitCalculator.seedCost(FarmCalcBundled.crop("Ancient Fruit")),
        )
    }

    @Test
    fun testEachCropFindsItsKegAndJarRecipe() {
        fun recipeId(crop: String, processing: Processing): String? {
            val item = checkNotNull(catalog.items[FarmCalcBundled.crop(crop).itemId]) { "no item for $crop" }
            return ProfitCalculator.recipe(item, processing, catalog)?.id
        }
        assertEquals("keg:wine", recipeId("Blueberry", Processing.KEG))
        assertEquals("preserves-jar:jelly", recipeId("Blueberry", Processing.JAR))
        assertEquals("keg:juice", recipeId("Parsnip", Processing.KEG))
        assertEquals("preserves-jar:pickles:vegetable", recipeId("Parsnip", Processing.JAR))
        assertEquals("the item's own recipe beats Juice", "keg:pale-ale", recipeId("Hops", Processing.KEG))
        assertEquals("keg:beer", recipeId("Wheat", Processing.KEG))
        assertEquals("keg:coffee", recipeId("Coffee Bean", Processing.KEG))
    }

    @Test
    fun testBundledValues() {
        fun value(crop: String, processing: Processing, artisan: Boolean = false, tiller: Boolean = false): Double? =
            ProfitCalculator.unitValue(FarmCalcBundled.crop(crop), CropQuality.NORMAL, processing, artisan, tiller, catalog)
        // Keg (rev 195253): wine 3 × Blueberry 50 = 150; Artisan × 1.4 = 210.
        assertEquals(150.0, value("Blueberry", Processing.KEG))
        assertEquals(210.0, value("Blueberry", Processing.KEG, artisan = true))
        // Coffee: 5 beans → 1 Coffee (150), which Artisan does not raise: 30 per bean either way.
        assertEquals(30.0, value("Coffee Bean", Processing.KEG))
        assertEquals(30.0, value("Coffee Bean", Processing.KEG, artisan = true))
        // Tiller on raw Blueberry: 50 × 1.1 = 55.
        assertEquals(55.0, value("Blueberry", Processing.RAW, tiller = true))
    }

    @Test
    fun testBlueberryProfitPerDay() {
        // Summer 1: harvests 14, 18, 22, 26 (Crop Growth Calendars rev 189875 § Blueberry); 3 + 0.02/0.98 items each
        // at 50; seed 80; window 25 days.
        val estimate = checkNotNull(
            ProfitCalculator.perDay(
                crop = FarmCalcBundled.crop("Blueberry"), plantedOn = FarmDate(day = 1, season = Season.SUMMER),
                modifiers = FarmCalcBundled.none, quality = CropQuality.NORMAL, processing = Processing.RAW,
                artisan = false, tiller = false, catalog = catalog,
            ),
        )
        val revenue = 4 * (3 + 0.02 / 0.98) * 50
        assertEquals(25, estimate.daysInWindow)
        assertEquals((revenue - 80) / 25, estimate.perDay, 1e-9)
    }

    @Test
    fun recipesAreInIdOrderWithTheMalformedRowsDropped() = runBlocking {
        // The bundled table: every row decodes, in id order (the file happens to be sorted; the sort is the rule).
        val bundled = MachineRecipesTable(GuideDataTestFiles.guideData()).machineRecipes()
        assertEquals(GuideDataTestFiles.expectedRowCounts.getValue("MachineRecipes.json"), bundled.size)
        assertEquals(bundled.map { it.id }.sorted(), bundled.map { it.id })
        assertEquals(bundled, catalog.machineRecipes)

        // A fixture out of id order, with one row per drop rule.
        val rows = MachineRecipesTable(fixture(FIXTURE)).machineRecipes()
        assertEquals(listOf("a:first", "m:middle", "z:last"), rows.map { it.id })
        val first = rows[0]
        assertEquals(MachineRecipeInput(itemId = "(O)1", category = null, quantity = 1), first.input)
        assertEquals(MachineValue.Formula(multiplier = 2.25, addend = 0), first.value) // a missing addend is 0
        assertEquals(ProcessingTime.Minutes(4000), first.processingTime)
        assertEquals(2.5, first.processingTime.days, 0.0)
        assertTrue(first.output.isFlavoredByInput)
        assertNull(first.fuel)
        val middle = rows[1]
        assertEquals(listOf("(O)398"), middle.input.excludeItemIds)
        assertEquals(MachineValue.Fixed(600), middle.value)
        assertEquals(ProcessingTime.Days(1), middle.processingTime)
        assertEquals(MachineRecipeFuel("(O)382", 1), middle.fuel)
        assertEquals(MachineQuality.GOLD, middle.outputQuality)
        assertFalse(middle.output.isFlavoredByInput)
        val last = rows[2]
        assertEquals(QualityRule.AGED, last.qualityRule)
        assertEquals(listOf(MachineQuality.SILVER, MachineQuality.IRIDIUM), last.qualitySteps.map { it.quality })
        assertEquals("(O)fish", last.input.flavorItemId)
    }

    @Test
    fun professionIsTheFirstRowOfItsKindAndNullWithoutOne() {
        val catalog = FarmCalcCatalog(
            items = emptyList(), machineRecipes = emptyList(),
            professionModifiers = listOf(
                MachineFixture.profession(ModifierProfession.TILLER, 10, ModifierGroup.CROPS),
                MachineFixture.profession(ModifierProfession.TILLER, 99, ModifierGroup.CROPS),
            ),
            growthModifierRows = emptyList(),
        )
        assertEquals(10, catalog.profession(ModifierProfession.TILLER)?.percent)
        assertNull(catalog.profession(ModifierProfession.ARTISAN))
    }

    private fun fixture(rows: String): GuideData {
        val json = """{"table": "MachineRecipes", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
            "generatedBy": "fixture", "rows": $rows}"""
        return GuideData(GuideDataSource { path ->
            if (path == "MachineRecipes.json") json.byteInputStream() else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
    }

    private companion object {
        /** A row with every field; [row] overrides parts of it as JSON fragments. */
        fun row(
            id: String,
            input: String = """{"itemId": "(O)1", "quantity": 1}""",
            time: String = """{"minutes": 4000}""",
            value: String = """{"multiplier": 2.25}""",
            rule: String = "none",
            outputQuality: String = "null",
            steps: String = "[]",
            fuel: String = "null",
            flavoredFrom: String = "\"input\"",
        ) = """{"id": "$id", "machineItemId": "(BC)12", "input": $input, "fuel": $fuel,
            "output": {"itemId": "(O)350", "flavoredFrom": $flavoredFrom, "quantity": 1},
            "processingTime": $time, "value": $value, "isArtisanGood": true, "qualityRule": "$rule",
            "outputQuality": $outputQuality, "qualitySteps": $steps}"""

        val FIXTURE = listOf(
            row(
                "z:last", input = """{"itemId": "(O)812", "quantity": 1, "flavorItemId": "(O)fish"}""",
                time = """{"days": 56}""", rule = "aged",
                steps = """[{"quality": "silver", "days": 14, "priceMultiplier": 1.25},
                    {"quality": "iridium", "days": 56, "priceMultiplier": 2}]""",
            ),
            row("a:first"),
            row(
                "m:middle", input = """{"category": "Fruit", "quantity": 5, "excludeItemIds": ["(O)398"]}""",
                time = """{"days": 1}""", value = """{"fixed": 600}""", outputQuality = "\"gold\"",
                fuel = """{"itemId": "(O)382", "quantity": 1}""", flavoredFrom = "null",
            ),
            // Dropped: an input with both an item and a category, or neither.
            row("b:both-inputs", input = """{"itemId": "(O)1", "category": "Fruit", "quantity": 1}"""),
            row("b:no-input", input = """{"quantity": 1}"""),
            // Dropped: both minutes and days, or neither.
            row("c:both-times", time = """{"minutes": 60, "days": 1}"""),
            row("c:no-time", time = "{}"),
            // Dropped: both a fixed price and a multiplier, or neither.
            row("d:both-values", value = """{"fixed": 10, "multiplier": 2}"""),
            row("d:no-value", value = """{"addend": 5}"""),
            // Dropped: an unknown quality rule, output quality or step quality.
            row("e:rule", rule = "smoked"),
            row("e:output-quality", outputQuality = "\"platinum\""),
            row("e:step", rule = "aged", steps = """[{"quality": "bronze", "days": 7, "priceMultiplier": 1.1}]"""),
        ).joinToString(prefix = "[", postfix = "]")
    }
}
