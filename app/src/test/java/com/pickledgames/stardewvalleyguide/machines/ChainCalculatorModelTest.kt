package com.pickledgames.stardewvalleyguide.machines

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.MachineChainCalculator
import com.pickledgames.stardewvalleyguide.farmcalc.MachineFixture
import com.pickledgames.stardewvalleyguide.farmcalc.MachineOption
import com.pickledgames.stardewvalleyguide.farmcalc.MachineValue
import com.pickledgames.stardewvalleyguide.farmcalc.ProcessingTime
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.skills.ModifierGroup
import com.pickledgames.stardewvalleyguide.skills.ModifierProfession
import com.pickledgames.stardewvalleyguide.skills.ProfessionToggle
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-462: [ChainCalculatorModel] over a Room [FarmStore] and [ArtisanFixtures] (with iOS's Artisan 40% and Tiller 10%
 * modifier rows). Ports iOS `ChainCalculatorViewModelTests`
 * (`Packages/ArtisanFeature/Tests/ArtisanFeatureTests/ChainCalculatorViewModelTests.swift` at `034ccf35`) by name with
 * its assertions, and the model half of `MachinesWiringTests.testSeeAllPushesTheCalculatorPresetToTheCropsItem`
 * (`Packages/AppShell/Tests/AppShellTests/MachinesWiringTests.swift`) over the bundled tables. Every `runBlocking` is
 * under [withTimeout]; the model's scope is [RoomTestDb]'s, cancelled before the database closes (A15).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ChainCalculatorModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("chain-calculator-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** Tracker writes through [store] ([FarmStore] reads its clock once per write). */
    private val writes = AtomicInteger(0)
    private val store = FarmStore(
        room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io,
        clock = { writes.incrementAndGet(); System.currentTimeMillis() },
    )
    private val farmA = timed { store.createFarm("A", FarmType.Standard) }
    private val farmB = timed { store.createFarm("B", FarmType.Standard) }
    private val opened = mutableListOf<String>()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** Every Artisan flip has let go of its farm's and player's lock before the next test (a flip never outlives it). */
    @After
    fun waitForTheLocks() = timed {
        listOf(farmA, farmB).forEach { farm ->
            listOf(ProgressScope.HOST, SAM).forEach { SkillsProgress.lockFor(farm, it).withLock { } }
        }
    }

    private fun model(
        inputItemId: String? = null,
        tables: ArtisanTables = TABLES,
        player: ChecklistPlayer = ChecklistPlayer.HOST,
    ): ChainCalculatorModel =
        ChainCalculatorModel(tables, store, player, room.scope(Dispatchers.Default), inputItemId) { opened += it }

    private fun expected(item: String, quality: CropQuality = CropQuality.NORMAL, artisan: Boolean): List<MachineOption> =
        MachineChainCalculator.outputs(item, quality, artisan, catalog = CATALOG) +
            MachineChainCalculator.chains(item, quality, artisan, catalog = CATALOG)

    /** The state once the current farm's professions are read and [check] holds. */
    private fun ChainCalculatorModel.until(check: (ChainCalculatorState) -> Boolean = { true }): ChainCalculatorState =
        state.await { it.isLoaded && check(it) }

    private fun stored(farmId: Long, player: String = ProgressScope.HOST): String? =
        timed { store.slots(farmId, SkillsDomains.PROFESSION_TOGGLES, ProfessionToggle.ARTISAN.raw, player).textValue }

    @Test
    fun theRowsAreTheCalculatorsOutputForTheFixtureItem() {
        val model = model(ArtisanFixtures.BERRY)
        val state = model.until()
        assertEquals("Berry", state.input?.name)
        val options = expected(ArtisanFixtures.BERRY, artisan = false)
        assertEquals("the fixture has a keg, a jar and a keg → cask chain", 3, options.size)
        assertEquals(options, state.rows.map { it.option })
        assertEquals(listOf("Keg", "Preserves Jar", "Keg → Cask"), state.rows.map { it.title })
        // Keg wine: 3 × 100 = 300 a berry, 10000 min = 6.25 days, (300 − 100) / 6.25 = 32 a day.
        assertEquals("Wine · 300g each · ${ArtisanText.days(6.25)} · 32g a day", state.rows.first().detail)
        assertEquals("Sell raw: 100g each", state.rawText)
        assertNull(state.noRowsText)
        assertEquals("Chain calculator", ChainCalculatorModel.SCREEN_NAME)
        assertEquals("Item to process…", ChainCalculatorModel.PLACEHOLDER)
    }

    @Test
    fun theArtisanToggleChangesTheRowsAndPersistsPerFarm() {
        val model = model(ArtisanFixtures.BERRY)
        val plain = model.until { it.farmId == farmA }.rows.map { it.option.value }
        assertEquals(true, timed { model.flipArtisan() })
        val on = model.until { it.artisan }
        assertTrue(on.artisan)
        assertEquals("Artisan is not the farm's setting (R13)", "on", stored(farmA))
        assertEquals(expected(ArtisanFixtures.BERRY, artisan = true), on.rows.map { it.option })
        for ((before, after) in plain.zip(on.rows.map { it.option.value })) {
            assertTrue("Artisan did not raise every row", after > before)
        }
        // Farm B has no Artisan; farm A keeps it.
        timed { store.selectFarm(farmB) }
        val onB = model.until { it.farmId == farmB }
        assertFalse(onB.artisan)
        assertEquals(plain, onB.rows.map { it.option.value })
        timed { store.selectFarm(farmA) }
        val backOnA = model.until { it.farmId == farmA }
        assertTrue(backOnA.artisan)
        assertEquals(expected(ArtisanFixtures.BERRY, artisan = true), backOnA.rows.map { it.option })
        // A new screen reads the farm's setting.
        assertTrue(model(ArtisanFixtures.BERRY).until { it.farmId == farmA }.artisan)
    }

    @Test
    fun theQualityChangesTheRows() {
        val model = model(ArtisanFixtures.BERRY)
        model.until()
        model.quality.value = CropQuality.GOLD
        val gold = model.until { it.quality == CropQuality.GOLD }
        assertEquals(expected(ArtisanFixtures.BERRY, quality = CropQuality.GOLD, artisan = false), gold.rows.map { it.option })
        assertEquals("Sell raw: 150g each", gold.rawText)
    }

    @Test
    fun theSearchOffersOnlyItemsAMachineTakes() {
        val model = model()
        val empty = model.until()
        assertNull(empty.input)
        assertEquals(emptyList<ChainRow>(), empty.rows)
        assertEquals("Stone (no machine) and unpriced Wine are not inputs", listOf("Berry"), model.candidates.map { it.name })
        model.search.value = "ber"
        val berry = model.until { it.search == "ber" }
        assertTrue(berry.showsResults)
        assertEquals(listOf(ArtisanFixtures.BERRY), berry.results.map { it.id })
        model.search.value = "stone"
        val stone = model.until { it.search == "stone" }
        assertEquals(emptyList<Any>(), stone.results)
        assertEquals("No results for “stone”", stone.noResultsMessage)
        model.select(ArtisanFixtures.BERRY)
        val chosen = model.until { it.input != null && it.search.isEmpty() }
        assertEquals("", chosen.search)
        assertFalse(chosen.showsResults)
        assertEquals(expected(ArtisanFixtures.BERRY, artisan = false), chosen.rows.map { it.option })
    }

    /** Gate-227 note: an item Items has no price for gives no option; the screen shows nothing, not an empty table. */
    @Test
    fun anUnpricedInputShowsNoRowsAndNoRawPrice() {
        val state = model(ArtisanFixtures.WINE).until()
        assertEquals(emptyList<ChainRow>(), state.rows)
        assertNull(state.rawText)
        assertEquals("No machine makes anything from this item", state.noRowsText)
    }

    /** Fix round: a 50-minute run reads "50 minutes" and its gain per run, not gain ÷ 0.03 days. */
    @Test
    fun aSubDayRunReadsInMinutesWithItsGainPerRun() {
        val smoker = "(BC)FishSmoker"
        val catalog = FarmCalcCatalog(
            items = CATALOG.items.values.toList() + listOf(
                MachineFixture.item("(O)fx-smoked", "Artisan Goods", null).copy(name = "Smoked"),
                MachineFixture.item(smoker, null, null).copy(name = "Fish Smoker"),
            ),
            machineRecipes = listOf(
                MachineFixture.recipe("smoker:berry", smoker, itemId = ArtisanFixtures.BERRY, output = "(O)fx-smoked",
                    value = MachineValue.Formula(2.25, 0), time = ProcessingTime.Minutes(50)),
            ),
            professionModifiers = CATALOG.professionModifiers,
            growthModifierRows = emptyList(),
        )
        val tables = ArtisanTables(
            ArtisanFixtures.machines + MachineRow(smoker, "Fish Smoker", MachineSource(MachineSourceKind.SHOP, "Willy"), 9),
            catalog,
        )
        // 2.25 × 100 = 225 a berry; 225 − 100 = 125 gained a run.
        assertEquals(
            listOf("Smoked · 225g each · 50 minutes · +125g a run"),
            model(ArtisanFixtures.BERRY, tables).until().rows.map { it.detail },
        )
    }

    @Test
    fun aRowOpensItsOutputAndArtisanIsNotACompletion() {
        val model = model(ArtisanFixtures.BERRY)
        val state = model.until()
        model.open(state.rows[1])
        assertEquals(listOf(ArtisanFixtures.JELLY), opened)
        timed { model.flipArtisan() }
        model.quality.value = CropQuality.SILVER
        model.until { it.artisan && it.quality == CropQuality.SILVER }
        assertEquals(
            "Artisan was written as a completion",
            emptySet<String>(),
            timed { store.completedIds(farmA, SkillsDomains.PROFESSION_TOGGLES).first() },
        )
    }

    /**
     * Artisan is one raw write (S6a README decision 6): from a known off, with Tiller and Agriculturist unchosen, turning
     * Artisan on stores exactly `professionToggles/artisan = "on"` for the host and nothing else (Tiller stays absent,
     * Agriculturist untouched), in one tracker write: unlike `SkillsProgress.toggle`, which would bring Tiller, its parent.
     */
    @Test
    fun artisanIsOneRawWrite() {
        val model = model(ArtisanFixtures.BERRY)
        assertFalse(model.until { it.farmId == farmA }.artisan)
        assertEquals("not a known off", emptyList<Any>(), rows(farmA))
        val before = writes.get()
        assertEquals(true, timed { model.flipArtisan() })
        assertEquals("the flip was not one write", before + 1, writes.get())
        assertEquals(
            listOf(Triple(SkillsDomains.PROFESSION_TOGGLES, "artisan", "on")),
            rows(farmA).map { Triple(it.domain, it.entityId, it.textValue) },
        )
        assertEquals(ProgressScope.HOST, rows(farmA).single().playerId)
        assertFalse(rows(farmA).single().completed)
    }

    /**
     * A20, sprint-6a README decision 9 (copied from ASV-497): the model is built while the host is viewed and has drawn
     * the host's rows; Sam is then viewed and the switch tapped. The flip asks [ChecklistPlayer.forWrite] at the tap, so
     * it lands on Sam's `professionToggles/artisan` and the host's stays absent. A [SkillsProgress] built once when the
     * model was built (for the build-time player) would write the host's row and fail here (recorded in the close-out).
     */
    @Test
    fun artisanFlipsForThePlayerViewedAtTheTap() {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        timed { coop.addPlayer(farmA, PlayerRecord(id = SAM, name = "Sam")) }
        val model = model(ArtisanFixtures.BERRY, player = ChecklistPlayer(coop))
        assertEquals(ProgressScope.HOST, model.until { it.farmId == farmA }.playerId)
        assertTrue(timed { coop.setViewedPlayer(farmA, SAM) })
        assertEquals(true, timed { model.flipArtisan() })
        assertEquals("on", stored(farmA, SAM))
        assertNull("the flip wrote the build-time player", stored(farmA, ProgressScope.HOST))
        // The page follows the viewed player: Sam's Artisan reads on (waits on what it asserts: Sam's key can be read
        // before the flip lands, so a wait on the player alone could return Sam's pre-flip state).
        assertTrue(model.until { it.playerId == SAM && it.artisan }.artisan)
    }

    /**
     * iOS `testSeeAllPushesTheCalculatorPresetToTheCropsItem`, the model half: the crop calculator's "See all" opens the
     * calculator preset to Ancient Fruit (`(O)454`) over the bundled tables; it opens on its rows, which hold a Keg row
     * (iOS's assertion) and, after every single step, the Keg → Cask chain.
     */
    @Test
    fun aPresetInputOpensOnItsRows() {
        // The bundled tables' first read parses the items (with the packs' item graph), machines, machine recipes and
        // skills tables (9 of the 76 guide-data files): a cold read on a loaded machine has taken over [TIMEOUT] (1 of 10
        // review runs), so it gets its own bound.
        val tables = runBlocking { withTimeout(LOAD_TIMEOUT) { ArtisanTables.load(GuideDataTestFiles.guideData()) } }
        val state = model(ANCIENT_FRUIT, tables).until()
        assertEquals("Ancient Fruit", state.input?.name)
        val titles = state.rows.map { it.title }
        assertTrue("no Keg row for Ancient Fruit", "Keg" in titles)
        assertTrue("no Keg → Cask chain for Ancient Fruit", "Keg → Cask" in titles)
        assertTrue("a chain came before a single step", titles.indexOf("Keg → Cask") > titles.indexOfLast { " → " !in it })
        // FarmCalc's table `id` order, the same on iOS: Dehydrator, not Keg, is first.
        assertEquals(listOf("Dehydrator", "Keg", "Preserves Jar", "Keg → Cask"), titles)
        assertEquals(
            MachineChainCalculator.outputs(ANCIENT_FRUIT, CropQuality.NORMAL, false, catalog = tables.catalog) +
                MachineChainCalculator.chains(ANCIENT_FRUIT, CropQuality.NORMAL, false, catalog = tables.catalog),
            state.rows.map { it.option },
        )
    }

    /** iOS `candidates`: A–Z by name, then by id for one name (not the Items table's order). */
    @Test
    fun theCandidatesAreSortedByNameThenId() {
        val items = listOf(
            MachineFixture.item("(O)fx-z-apple", "Fruit", 50).copy(name = "Apple"),
            MachineFixture.item("(O)fx-a-apple", "Fruit", 60).copy(name = "Apple"),
        ) + CATALOG.items.values
        val tables = ArtisanTables(
            ArtisanFixtures.machines,
            FarmCalcCatalog(items, CATALOG.machineRecipes, CATALOG.professionModifiers, emptyList()),
        )
        assertEquals(
            listOf("(O)fx-a-apple", "(O)fx-z-apple", ArtisanFixtures.BERRY),
            model(tables = tables).candidates.map { it.id },
        )
    }

    /** Tiller has no switch here and moves only the raw baseline: a 550g fruit sells raw for 605g (+10%). */
    @Test
    fun tillerMovesOnlyTheRawBaseline() {
        val melon = "(O)fx-melon"
        val tables = ArtisanTables(
            ArtisanFixtures.machines,
            FarmCalcCatalog(
                CATALOG.items.values.toList() + MachineFixture.item(melon, "Fruit", 550).copy(name = "Melon"),
                CATALOG.machineRecipes, CATALOG.professionModifiers, emptyList(),
            ),
        )
        val model = model(melon, tables)
        val plain = model.until { it.farmId == farmA }
        assertEquals("Sell raw: 550g each", plain.rawText)
        timed { SkillsProgress(store, farmA, emptyList()).setToggle(ProfessionToggle.TILLER, true) }
        val tilled = model.until { it.tiller }
        assertFalse(tilled.artisan)
        assertEquals("Sell raw: 605g each", tilled.rawText)
        assertEquals("Tiller moved a machine's value", plain.rows.map { it.option.value }, tilled.rows.map { it.option.value })
        assertEquals(
            "the rows are not FarmCalc's with Tiller",
            MachineChainCalculator.outputs(melon, CropQuality.NORMAL, artisan = false, tiller = true, catalog = tables.catalog) +
                MachineChainCalculator.chains(melon, CropQuality.NORMAL, artisan = false, tiller = true, catalog = tables.catalog),
            tilled.rows.map { it.option },
        )
    }

    /**
     * The switch writes on the farm current **when the write runs**: farm B is selected while the main looper is paused,
     * so the page still shows farm A when the switch is tapped; a write keyed on the drawn `farmId` would land on A.
     */
    @Test
    fun theFlipWritesOnTheFarmCurrentWhenTheWriteRuns() {
        val model = model(ArtisanFixtures.BERRY)
        assertFalse(model.until { it.farmId == farmA }.artisan)
        timed { store.selectFarm(farmB) }
        assertEquals("the page already showed farm B: the test would not tell the two reads apart", farmA,
            model.state.value.farmId)
        assertEquals(true, timed { model.flipArtisan() })
        assertEquals("Artisan did not land on the farm current at write time", "on", stored(farmB))
        assertNull("Artisan landed on the farm the page last showed", stored(farmA))
        assertTrue(model.until { it.farmId == farmB && it.artisan }.artisan)
    }

    /**
     * A sequential sanity check: two flips in a row end where they began, each returning what it wrote. It does not
     * prove the flip ignores the drawn value: the page's redraw runs on `Dispatchers.Default` and can land between the
     * two flips, so a `setToggle(!drawn)` flip can pass here; [theFlipReadsTheStoredValueNotTheDrawnOne] proves that.
     */
    @Test
    fun twoQuickFlipsEndWhereTheyBegan() {
        val model = model(ArtisanFixtures.BERRY)
        assertFalse(model.until { it.farmId == farmA }.artisan)
        val results = timed { listOf(model.flipArtisan(), model.flipArtisan()) }
        assertEquals("each flip returns what it wrote", listOf(true, false), results)
        assertNull("the second tap was lost", stored(farmA))
    }

    /**
     * The flip decides from the stored value, never the drawn one, with the drawn value stale by construction: farm B
     * has Artisan on, and B is selected while the main looper is paused, so the page still draws farm A's Artisan off
     * when the switch is tapped. The flip turns B's Artisan off (the stored value's opposite); a flip written as
     * `setToggle(!drawn)` would write "on" (recorded in the close-out).
     */
    @Test
    fun theFlipReadsTheStoredValueNotTheDrawnOne() {
        timed { SkillsProgress(store, farmB, emptyList()).setToggle(ProfessionToggle.ARTISAN, true) }
        val model = model(ArtisanFixtures.BERRY)
        assertFalse(model.until { it.farmId == farmA }.artisan)
        timed { store.selectFarm(farmB) }
        assertEquals("the page already showed farm B: the drawn value is not stale", farmA, model.state.value.farmId)
        assertFalse(model.state.value.artisan)
        assertEquals("the flip wrote the opposite of the drawn value", false, timed { model.flipArtisan() })
        assertNull(stored(farmB))
        assertNull(stored(farmA))
    }

    private fun rows(farmId: Long) = timed { withContext(room.io) { room.db.getTrackerProgressDao().allRows(farmId) } }
        .filterNot { it.isEmpty }

    private companion object {
        const val TIMEOUT = 10_000L
        const val LOAD_TIMEOUT = 60_000L
        const val SAM = "player-SAM"
        const val ANCIENT_FRUIT = "(O)454"
        val RECIPE_ORDER = listOf("keg:wine", "jar:jelly", "cask:wine")

        /** iOS `ArtisanFixtures.catalog`, with its Artisan 40% and Tiller 10% rows. */
        val CATALOG = FarmCalcCatalog(
            items = ArtisanFixtures.catalog.items.values.toList(),
            // iOS's fixture order (keg, jar, cask), which its row titles follow; `ArtisanFixtures` holds them by id.
            machineRecipes = ArtisanFixtures.catalog.machineRecipes.sortedBy { RECIPE_ORDER.indexOf(it.id) },
            professionModifiers = listOf(
                MachineFixture.profession(ModifierProfession.ARTISAN, 40, ModifierGroup.ARTISAN_GOODS),
                MachineFixture.profession(ModifierProfession.TILLER, 10, ModifierGroup.CROPS),
            ),
            growthModifierRows = emptyList(),
        )
        val TABLES = ArtisanTables(ArtisanFixtures.machines, CATALOG)
    }
}
