package com.pickledgames.stardewvalleyguide.animals

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.buildings.UpgradeKind
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farmcalc.BestUse
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.ProfitCalculator
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.AnimalSearchProvider
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-466: [AnimalDetailModel] over a Room [FarmStore], the bundled tables and FarmCalc: every case of iOS
 * `AnimalDetailTests` (`Packages/AnimalsFeature/Tests/AnimalsFeatureTests/AnimalDetailTests.swift:25-128` at
 * `034ccf35`) by name with iOS's assertions, the Artisan half of `AnimalsWiringTests
 * .testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot` (`AppShellTests/AnimalsWiringTests.swift:73`), and
 * ASV-497's viewed-player case for the page's flip.
 *
 * iOS's check-off hook is the completion flags. The model's state follows the store asynchronously, so each check waits
 * for the state it expects ([until]). Every `runBlocking` is under a timeout. Collectors run in [RoomTestDb]'s scopes,
 * which the rule cancels before it closes the database (A15); [waitForTheLocks] holds the test until no Artisan write
 * ([SkillsProgress.lockFor]) and no roster write ([AnimalRosterStore.lockFor]) still holds its lock.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AnimalDetailModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val book: AnimalsBook = timed { AnimalsBook.load(guideData) }
    private val catalog: FarmCalcCatalog = timed { FarmCalcCatalog.load(guideData) }
    private val preferences = context.getSharedPreferences("animal-detail-model-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listOptions = context.getSharedPreferences("animal-detail-model-test-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** Tracker writes through [store] ([FarmStore] reads its clock once per write). */
    private val writes = AtomicInteger(0)
    private val store = FarmStore(
        room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io,
        clock = { writes.incrementAndGet(); System.currentTimeMillis() },
    )
    private val roster = AnimalRosterStore(store)
    private val farm: Long = timed { store.createFarm("Pelican", FarmType.Standard) }.also {
        timed { store.selectFarm(it) }
        shadowOf(Looper.getMainLooper()).idle()
    }
    private val opened = mutableListOf<String>()
    private val buildingsShown = mutableListOf<UpgradeRef>()

    @After
    fun waitForTheLocks() {
        timed {
            listOf(ProgressScope.HOST, SAM).forEach { SkillsProgress.lockFor(farm, it).withLock { } }
            AnimalRosterStore.lockFor(farm).withLock { }
        }
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun detail(
        typeId: String,
        kind: RosterEntry.Kind = RosterEntry.Kind.ANIMAL,
        entryId: String? = null,
        withBuildings: Boolean = false,
        player: ChecklistPlayer = ChecklistPlayer.HOST,
    ): AnimalDetailModel? = AnimalDetailModel.of(
        kind, typeId, entryId, book, catalog, store, player, room.scope(Dispatchers.Default),
        openItem = { opened += it },
        showBuilding = if (withBuildings) { ref -> buildingsShown += ref } else null,
    )

    private fun animal(typeId: String, withBuildings: Boolean = false): AnimalDetailModel =
        checkNotNull(detail(typeId, withBuildings = withBuildings)) { "no page for $typeId" }

    /** The model's state once [check] holds; fails with [message] and the last state after [TIMEOUT]. */
    private fun AnimalDetailModel.until(message: String = "", check: (AnimalDetailState) -> Boolean): AnimalDetailState =
        runBlocking { withTimeoutOrNull(TIMEOUT) { state.first { it.isLoaded && check(it) } } }
            ?: run { fail("$message; last state: ${state.value}"); throw AssertionError() }

    private fun artisanText(player: String): String? =
        timed { store.slots(farm, SkillsDomains.PROFESSION_TOGGLES, "artisan", player).textValue }

    /** Every completion flag on the farm, any domain and player: iOS's check-off hook. */
    private fun checkOffs(): List<String> = rows().filter { it.completed }.map { "${it.domain}/${it.entityId}" }

    /** Every tracker row of the farm, as (domain, entity, player, completed, int, text). */
    private fun rows() = timed {
        withContext(room.io) { room.db.getTrackerProgressDao().allRows(farm) }
    }.map { Row(it.domain, it.entityId, it.playerId, it.completed, it.intValue, it.textValue) }

    private data class Row(
        val domain: String, val entityId: String, val playerId: String, val completed: Boolean, val intValue: Int?,
        val textValue: String?,
    )

    @Test
    fun productRowsMatchFarmCalcForEveryProductAndQuality() {
        var checked = 0
        for (animal in book.animals) {
            val model = animal(animal.id)
            val products = model.until(animal.name) { true }.products
            assertEquals(animal.name, animal.products.map { it.itemId }, products.map { it.itemId })
            for ((product, row) in animal.products.zip(products)) {
                for (value in row.values) {
                    val item = checkNotNull(catalog.items[product.itemId]) { "${product.itemId} not in Items" }
                    assertEquals(
                        "${row.name} ${value.quality}",
                        ProfitCalculator.rawValue(item, value.quality, tiller = false, catalog = catalog), value.raw,
                    )
                    val best = BestUse.rank(product.itemId, value.quality, artisan = false, tiller = false, catalog = catalog)
                        .firstOrNull { !it.isRaw }?.best
                    assertEquals("${row.name} ${value.quality}", best?.value, value.processed)
                    checked += 1
                }
            }
        }
        assertEquals(book.animals.sumOf { it.products.size } * 4, checked)
    }

    /**
     * Wiki figures: an Egg sells for 50g (normal) and 100g (iridium); a Mayonnaise Machine makes it Mayonnaise worth
     * 190g, 266g with Artisan (+40%).
     */
    @Test
    fun theEggShowsItsRawPricesAndMayonnaiseWithAndWithoutArtisan() {
        val model = animal("white-chicken")
        val egg = model.until { it.products.isNotEmpty() }.products.first()
        assertEquals("Egg", egg.name)
        assertEquals("Every day", egg.subtitle)
        assertEquals(listOf(50, 62, 75, 100), egg.values.map { it.raw })
        val normal = egg.values.first()
        assertEquals(190.0, normal.processed)
        assertEquals("Mayonnaise", normal.processedName)
        assertEquals("Mayonnaise Machine", normal.machineName)
        assertEquals("Normal: raw 50g · Mayonnaise 190g (Mayonnaise Machine, 3 hours)", normal.text)

        assertEquals(true, timed { model.flipArtisan() })
        model.until("Artisan did not raise the Mayonnaise") { it.artisan && it.products.first().values.first().processed == 266.0 }
        assertEquals("Artisan is not the farm's one setting", "on", artisanText(ProgressScope.HOST))
        assertEquals("Artisan reached the check-off hook", emptyList<String>(), checkOffs())
        assertTrue("another screen does not see the farm's Artisan", animal("white-chicken").until { true }.artisan)
    }

    @Test
    fun aQualityWithNoRawPriceSaysSoWithoutAGain() {
        val value = AnimalProductValue(
            quality = CropQuality.GOLD, raw = null, processed = 285.0, processedName = "Mayonnaise",
            machineName = "Mayonnaise Machine", processedDays = 0.1125,
        )
        assertEquals("Gold: no raw price · Mayonnaise 285g (Mayonnaise Machine, 3 hours)", value.text)
        assertEquals(
            "Normal: raw 20g",
            AnimalProductValue(CropQuality.NORMAL, raw = 20, processed = null, processedName = null, machineName = null, processedDays = null).text,
        )
    }

    @Test
    fun theBuildingOpensThroughShowBuildingWhenGivenAndIsPlainTextOtherwise() {
        val linked = animal("duck", withBuildings = true)
        assertEquals("Lives in: Big Coop", linked.buildingTitle)
        assertTrue(linked.buildingIsLink)
        linked.openBuilding()
        assertEquals(listOf(UpgradeRef(UpgradeKind.BUILDING, "bigCoop")), buildingsShown)
        assertEquals("the Buildings row the page opens", "building:bigCoop", linked.buildingRef?.rowId)

        val plain = animal("duck")
        assertFalse("a nil showBuilding still draws a link", plain.buildingIsLink)
        plain.openBuilding()
        assertEquals(listOf(UpgradeRef(UpgradeKind.BUILDING, "bigCoop")), buildingsShown)
    }

    @Test
    fun aProductOpensItsItemAndTheFactsAreTheTables() {
        val model = animal("sheep")
        val wool = model.until { it.products.isNotEmpty() }.products.first()
        assertEquals("Every 3 days · Shears", wool.subtitle)
        model.open(wool)
        assertEquals(listOf("(O)440"), opened)
        assertEquals("Grown in 4 days · Marnie sells it for 8000g", model.factsText)
        assertEquals("Born grown", animal("dinosaur").factsText)
        assertNull(detail("nope"))
    }

    @Test
    fun anEntrysDetailIsTitledByItsNameAndRemovingItIsAnEdit() {
        val hen = RosterEntry(RosterEntry.newId(), RosterEntry.Kind.ANIMAL, "white-chicken", "Clucky", 1)
        timed { roster.add(farm, hen) }
        val chores = AnimalChoresModel(store, book, ListDisplayOptionsStore(listOptions), room.scope(Dispatchers.Default))
        assertEquals(true, timed { chores.toggle(AnimalChore.Pet.id(hen.id)) })
        val model = checkNotNull(detail(hen.typeId, entryId = hen.id))
        assertEquals("Clucky", model.until { it.title.isNotEmpty() }.title)
        var left = 0
        var edits = 0
        model.onRemoved = { left += 1 }
        model.openEditor = { edits += 1 }
        model.edit()
        assertEquals(1, edits)
        val before = checkOffs()
        timed { model.remove() }
        assertEquals(1, left)
        assertEquals(emptyList<RosterEntry>(), timed { roster.entries(farm).first() })
        assertEquals("removing from the detail reported a check-off", before, checkOffs())
        val gone = model.until { it.isRemoved }
        assertEquals("the page lost its title when its entry went", "Clucky", gone.title)
    }

    /** An entry removed elsewhere (My animals, another page) marks the page removed; its title stays (iOS `reload()`). */
    @Test
    fun anEntryRemovedElsewhereMarksThePageRemovedAndKeepsItsTitle() {
        val hen = RosterEntry(RosterEntry.newId(), RosterEntry.Kind.ANIMAL, "white-chicken", "Clucky", 1)
        timed { roster.add(farm, hen) }
        val model = checkNotNull(detail(hen.typeId, entryId = hen.id))
        var left = 0
        model.onRemoved = { left += 1 }
        model.until { it.title == "Clucky" && !it.isRemoved }
        timed { roster.remove(farm, hen.id) }
        val gone = model.until("a removal elsewhere did not reach the page") { it.isRemoved }
        assertEquals("Clucky", gone.title)
        assertEquals("the page's own remove ran", 0, left)
    }

    @Test
    fun aPetHasNoProductsOrBuilding() {
        val model = checkNotNull(detail("cat", kind = RosterEntry.Kind.PET))
        val state = model.until { true }
        assertEquals("Cat", state.title)
        assertEquals(emptyList<AnimalProductRow>(), state.products)
        assertNull(model.buildingTitle)
        assertFalse(model.buildingIsLink)
    }

    // Search (R14)

    @Test
    fun everyFarmAnimalIsAnAnimalResultWithItsBuildingAndNoItem() {
        val entities = timed { AnimalSearchProvider(guideData).searchEntities() }
        assertEquals(book.animals.size, entities.size)
        assertEquals(14, entities.size)
        assertTrue(entities.all { it.kind == SearchKind.ANIMAL && it.itemId == null && it.id.startsWith("animal:") })
        val cow = entities.firstOrNull { it.title == "White Cow" }
        assertEquals("animal:white-cow", cow?.id)
        assertEquals("Barn", cow?.subtitle)
        assertEquals("white-cow", AnimalSearchProvider.animalId(fromEntityId = "animal:white-cow"))
        assertNull(AnimalSearchProvider.animalId(fromEntityId = "machine:(BC)12"))
        // SVG-233: order only — later kinds append after animal.
        val kinds = SearchKind.entries
        assertEquals("animal is appended right after machine", kinds.indexOf(SearchKind.MACHINE) + 1, kinds.indexOf(SearchKind.ANIMAL))
        // The page a result opens (ASV-468 routes it): the type alone, titled by the type.
        val page = checkNotNull(detail(checkNotNull(AnimalSearchProvider.animalId(cow!!.id))))
        assertEquals("White Cow", page.until { true }.title)
    }

    // Artisan (AnimalsWiringTests.swift:73, the Artisan half; ASV-497)

    /** Artisan is one raw text write: only `professionToggles/artisan` changes, and no completion flag is set. */
    @Test
    fun artisanIsOneRawWriteAndNotACompletion() {
        val model = animal("white-chicken")
        model.until { true }
        val before = rows()
        val writesBefore = writes.get()
        assertEquals(true, timed { model.flipArtisan() })
        assertEquals("not one write", writesBefore + 1, writes.get())
        val changed = (rows() - before.toSet())
        assertEquals(
            listOf(Row(SkillsDomains.PROFESSION_TOGGLES, "artisan", ProgressScope.HOST, false, null, "on")),
            changed,
        )
        assertTrue("a row went", rows().containsAll(before))
        assertEquals("Artisan reached the check-off hook", emptyList<String>(), checkOffs())
    }

    /**
     * ASV-497's case for the page: a model built while the host is viewed, then Sam viewed; the flip lands on Sam's
     * `professionToggles/artisan` row and the host's stays unset, and the page then reads Sam's Artisan. A
     * [SkillsProgress] built once at construction with the build-time player would write the host's row.
     */
    @Test
    fun artisanFlipsForThePlayerViewedAtTheTap() {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        timed { coop.addPlayer(farm, PlayerRecord(id = SAM, name = "Sam")) }
        val model = checkNotNull(detail("white-chicken", player = ChecklistPlayer(coop)))
        assertEquals(ProgressScope.HOST, model.until { it.farmId == farm }.playerId)

        assertTrue(timed { coop.setViewedPlayer(farm, SAM) })
        assertEquals(true, timed { model.flipArtisan() })
        assertEquals("on", artisanText(SAM))
        assertNull("the flip wrote the build-time player", artisanText(ProgressScope.HOST))
        model.until("the page does not read Sam's Artisan") { it.playerId == SAM && it.artisan }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SAM = "player-SAM"
    }
}
