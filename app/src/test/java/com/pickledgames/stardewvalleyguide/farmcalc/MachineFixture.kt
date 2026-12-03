package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.HarvestYield
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.guidedata.QualityStats
import com.pickledgames.stardewvalleyguide.guidedata.SeedPrice
import com.pickledgames.stardewvalleyguide.skills.ModifierGroup
import com.pickledgames.stardewvalleyguide.skills.ModifierProfession
import com.pickledgames.stardewvalleyguide.skills.ProfessionModifierRow

/**
 * Hand-worked tables for the machine-chain and best-use tests: iOS `MachineFixture` at `034ccf35`
 * (`Packages/FarmCalc/Tests/FarmCalcTests/MachineFixture.swift`). Every figure in those tests is worked from these rows
 * in the test's comments. The row builders ([item], [recipe], [profession], [crop]) also serve the profit tests.
 */
object MachineFixture {
    const val BERRY = "(O)fx-berry" // Fruit, base 100
    const val GRAPE = "(O)fx-grape" // Fruit, base 80; the dehydrator's own recipe (raisins)
    const val WINE = "(O)fx-wine" // Keg output; the Cask takes it
    const val JELLY = "(O)fx-jelly"
    const val STONE = "(O)fx-stone" // no machine takes it
    const val EGG = "(O)fx-egg" // Animal Product: Tiller never raises it
    const val TIE = "(O)fx-tie" // two machines, same value, different times
    const val CHAIN_A = "(O)fx-a" // A → B → C → D: three machines in a row
    const val CHAIN_B = "(O)fx-b"
    const val CHAIN_C = "(O)fx-c"
    const val CHAIN_D = "(O)fx-d"

    const val KEG = "(BC)12"
    const val JAR = "(BC)15"
    const val DEHYDRATOR = "(BC)Dehydrator"
    const val CASK = "(BC)163"

    /** An item with base [base] and the game's quality prices (× 5/4, × 3/2, × 2 in integers); no prices when null. */
    fun item(id: String, category: String?, base: Int?): ItemRow = item(
        id, category,
        base?.let { QualityPrices(base = it, silver = it * 5 / 4, gold = it * 3 / 2, iridium = it * 2) }
            ?: QualityPrices(null, null, null, null),
    )

    fun item(id: String, category: String?, prices: QualityPrices): ItemRow =
        ItemRow(id = id, name = id, category = category, spriteKey = null, sellPrices = prices, sources = emptyList(),
            aliases = emptyList())

    fun recipe(
        id: String,
        machine: String,
        itemId: String? = null,
        category: String? = null,
        quantity: Int = 1,
        exclude: List<String> = emptyList(),
        output: String,
        value: MachineValue,
        time: ProcessingTime,
        rule: QualityRule = QualityRule.NORMAL,
        steps: List<QualityStep> = emptyList(),
        artisan: Boolean = true,
        outputQuality: MachineQuality? = null,
    ): MachineRecipeRow = MachineRecipeRow(
        id = id, machineItemId = machine,
        input = MachineRecipeInput(itemId = itemId, category = category, quantity = quantity, excludeItemIds = exclude,
            flavorItemId = null),
        fuel = null, output = MachineRecipeOutput(itemId = output, isFlavoredByInput = itemId == null, quantity = 1),
        processingTime = time, value = value, isArtisanGood = artisan, qualityRule = rule,
        outputQuality = outputQuality, qualitySteps = steps,
    )

    fun profession(
        profession: ModifierProfession,
        percent: Int,
        appliesTo: ModifierGroup,
        excluded: List<String> = emptyList(),
    ): ProfessionModifierRow = ProfessionModifierRow(
        id = profession.raw, profession = profession, percent = percent, appliesTo = appliesTo,
        excludedItemIds = excluded, alsoItemIds = emptyList(), note = "",
    )

    /** A crop row for a profit fixture (iOS builds a `GDCrop` with an `itemID` in the test); spring only by default. */
    fun crop(
        name: String,
        itemId: String,
        stages: List<Int>,
        seedPrice: Int? = null,
        regrowthDays: Int? = null,
        harvestYield: HarvestYield? = null,
        seedPrices: List<SeedPrice> = emptyList(),
        seasons: List<String> = listOf("spring"),
    ): CropRow = CropRow(
        id = name, itemId = itemId, name = name, seedName = null, seedItemId = null, seasons = seasons,
        stages = stages, regrowthDays = regrowthDays, seedPrice = seedPrice, goldPerDay = null,
        stats = QualityStats(null, null, null, null), harvestYield = harvestYield, isPaddy = false, isTrellis = false,
        canBeGiant = false, seedPrices = seedPrices, inGameOrder = null,
    )

    val catalog: FarmCalcCatalog = FarmCalcCatalog(
        items = listOf(
            item(BERRY, "Fruit", 100), item(GRAPE, "Fruit", 80), item(WINE, "Artisan Good", null),
            item(JELLY, "Artisan Good", null), item(STONE, "Mineral", 20), item(EGG, "Animal Product", 50),
            item(TIE, "Seed", 10), item(CHAIN_A, "Mineral", 10), item(CHAIN_B, "Artisan Good", null),
            item(CHAIN_C, "Artisan Good", null), item(CHAIN_D, "Artisan Good", null),
        ),
        machineRecipes = listOf(
            // Keg wine: 3 × base, 10000 minutes = 6.25 days.
            recipe("keg:wine", machine = KEG, category = "Fruit", output = WINE,
                value = MachineValue.Formula(multiplier = 3.0, addend = 0), time = ProcessingTime.Minutes(10000)),
            // Jar jelly: 2 × base + 50, 4000 minutes = 2.5 days.
            recipe("jar:jelly", machine = JAR, category = "Fruit", output = JELLY,
                value = MachineValue.Formula(multiplier = 2.0, addend = 50), time = ProcessingTime.Minutes(4000)),
            // Dehydrator: 5 fruit (not grapes) → 7.5 × base + 25; 5 grapes → 600. One day.
            recipe("dehydrator:dried", machine = DEHYDRATOR, category = "Fruit", quantity = 5, exclude = listOf(GRAPE),
                output = "(O)fx-dried", value = MachineValue.Formula(multiplier = 7.5, addend = 25),
                time = ProcessingTime.Days(1)),
            recipe("dehydrator:raisins", machine = DEHYDRATOR, itemId = GRAPE, quantity = 5, output = "(O)fx-raisins",
                value = MachineValue.Fixed(600), time = ProcessingTime.Days(1)),
            // Cask on wine: × 1.25 / 1.5 / 2 after 14 / 28 / 56 days from base quality.
            recipe("cask:wine", machine = CASK, itemId = WINE, output = WINE,
                value = MachineValue.Formula(multiplier = 1.0, addend = 0), time = ProcessingTime.Days(56),
                rule = QualityRule.AGED,
                steps = listOf(
                    QualityStep(MachineQuality.SILVER, 14, 1.25),
                    QualityStep(MachineQuality.GOLD, 28, 1.5),
                    QualityStep(MachineQuality.IRIDIUM, 56, 2.0),
                )),
            // Two machines pay 100 for the tie item: X in 2 days, Y in 1.
            recipe("x:tie", machine = "(BC)X", itemId = TIE, output = "(O)fx-x", value = MachineValue.Fixed(100),
                time = ProcessingTime.Days(2)),
            recipe("y:tie", machine = "(BC)Y", itemId = TIE, output = "(O)fx-y", value = MachineValue.Fixed(100),
                time = ProcessingTime.Days(1)),
            // A → B → C → D on three machines.
            recipe("m1:b", machine = "(BC)M1", itemId = CHAIN_A, output = CHAIN_B, value = MachineValue.Fixed(100),
                time = ProcessingTime.Days(1)),
            recipe("m2:c", machine = "(BC)M2", itemId = CHAIN_B, output = CHAIN_C, value = MachineValue.Fixed(200),
                time = ProcessingTime.Days(1)),
            recipe("m3:d", machine = "(BC)M3", itemId = CHAIN_C, output = CHAIN_D, value = MachineValue.Fixed(400),
                time = ProcessingTime.Days(1)),
        ),
        professionModifiers = listOf(
            profession(ModifierProfession.ARTISAN, 40, ModifierGroup.ARTISAN_GOODS),
            profession(ModifierProfession.TILLER, 10, ModifierGroup.CROPS),
        ),
        growthModifierRows = emptyList(),
    )

    val artisanPercent: Int get() = catalog.profession(ModifierProfession.ARTISAN)?.percent ?: 0
}
