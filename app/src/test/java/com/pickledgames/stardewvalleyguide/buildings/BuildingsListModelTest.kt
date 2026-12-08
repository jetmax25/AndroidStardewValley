package com.pickledgames.stardewvalleyguide.buildings

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Small tables over real item ids (Wood, Stone, Copper/Iron/Gold/Iridium Bar), so the item graph names them: iOS
 * `BuildingsFixtures` (`BuildingsFeatureTests/BuildingsTestBed.swift:14-75` at `034ccf35`). The coop chain (Coop → Big
 * Coop → Deluxe Coop), a Barn, the Island Obelisk, the house chain (Kitchen → Kids Room), the four pickaxe levels, the
 * pan's steel level (no copper row), and two renovations that need the Kids Room. Table order is not in-game order.
 */
internal object BuildingsFixtures {
    const val WOOD = "(O)388"
    const val STONE = "(O)390"
    const val COPPER_BAR = "(O)334"
    const val IRON_BAR = "(O)335"
    const val GOLD_BAR = "(O)336"
    const val IRIDIUM_BAR = "(O)337"

    fun material(id: String, quantity: Int) = BuildingMaterial(id, quantity)

    private fun building(
        id: String,
        name: String,
        gold: Int,
        materials: List<BuildingMaterial>,
        from: String? = null,
        category: BuildingCategory = BuildingCategory.FARM,
        builder: BuildingBuilder = BuildingBuilder.ROBIN,
        days: Int = 3,
        order: Int,
    ) = BuildingRow(id, name, builder, category, gold, materials, days, from, BuildingFootprint(6, 3), "$name summary.", order)

    val buildings: List<BuildingRow> = listOf(
        building("barn", "Barn", 6000, listOf(material(WOOD, 350), material(STONE, 150)), order = 1),
        building("bigCoop", "Big Coop", 10000, listOf(material(WOOD, 400), material(STONE, 150)), from = "coop", days = 2, order = 5),
        building("coop", "Coop", 4000, listOf(material(WOOD, 300), material(STONE, 100)), order = 4),
        building("deluxeCoop", "Deluxe Coop", 20000, listOf(material(WOOD, 500), material(STONE, 200)), from = "bigCoop", days = 2, order = 6),
        building("islandObelisk", "Island Obelisk", 1_000_000, listOf(material(IRIDIUM_BAR, 10)),
            category = BuildingCategory.MAGIC, builder = BuildingBuilder.WIZARD, days = 0, order = 30),
        building("kidsRoom", "Kids Room", 65000, listOf(material(WOOD, 100)), from = "kitchen", category = BuildingCategory.HOUSE, order = 21),
        building("kitchen", "Kitchen", 10000, listOf(material(WOOD, 450)), category = BuildingCategory.HOUSE, order = 20),
    )

    private fun tool(tool: String, level: ToolLevel, name: String, gold: Int, bar: String, order: Int) =
        ToolUpgradeRow("$tool.${level.raw}", tool, name, level, gold, bar, 5, 2, order)

    val toolUpgrades: List<ToolUpgradeRow> = listOf(
        tool("pan", ToolLevel.STEEL, "Steel Pan", 5000, IRON_BAR, 13),
        tool("pickaxe", ToolLevel.COPPER, "Copper Pickaxe", 2000, COPPER_BAR, 1),
        tool("pickaxe", ToolLevel.GOLD, "Gold Pickaxe", 10000, GOLD_BAR, 3),
        tool("pickaxe", ToolLevel.IRIDIUM, "Iridium Pickaxe", 25000, IRIDIUM_BAR, 4),
        tool("pickaxe", ToolLevel.STEEL, "Steel Pickaxe", 5000, IRON_BAR, 2),
    )

    val renovations: List<RenovationRow> = listOf(
        RenovationRow("removeCrib", "Remove Crib", 0, "kidsRoom", "No crib.", 2),
        RenovationRow("addAttic", "Add Attic", 100000, "kidsRoom", "An attic.", 1),
    )

    val tables = BuildingsTables(buildings, toolUpgrades, renovations)

    val COOP = UpgradeRef(UpgradeKind.BUILDING, "coop")
    val BIG_COOP = UpgradeRef(UpgradeKind.BUILDING, "bigCoop")
    val DELUXE_COOP = UpgradeRef(UpgradeKind.BUILDING, "deluxeCoop")
    val COPPER_PICKAXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.copper")
    val STEEL_PICKAXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.steel")
    val GOLD_PICKAXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.gold")
    val ADD_ATTIC = UpgradeRef(UpgradeKind.RENOVATION, "addAttic")

    val rowCount: Int get() = buildings.size + toolUpgrades.size + renovations.size

    /** The bundled item graph, read once for the run: it names the materials. */
    val itemGraph: ItemGraph by lazy { runBlocking { withTimeout(60_000) { GuideDataTestFiles.guideData().itemGraph() } } }

    val catalog: BuildingsCatalog by lazy { BuildingsCatalog(tables) { itemGraph.item(it)?.name } }

    /** Every table bundled with the app. */
    val bundledCatalog: BuildingsCatalog by lazy {
        runBlocking { withTimeout(60_000) { BuildingsCatalog.load(GuideDataTestFiles.guideData()) } }
    }
}

/**
 * The store (farm A current), the device-wide list choices and what the pages asked the host to open: iOS
 * `BuildingsTestBed`. Every `runBlocking` is under [withTimeout].
 */
internal class BuildingsTestBed(private val room: RoomTestDb, name: String) {
    private val context: Context = ApplicationProvider.getApplicationContext()
    val preferences: SharedPreferences = context.getSharedPreferences("$name-farm", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences("$name-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    val displayOptions = ListDisplayOptionsStore(listPreferences)
    val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    val farm: Long = timed { store.createFarm("A", FarmType.Standard) }
    val opened = mutableListOf<String>()

    fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    fun reads(catalog: BuildingsCatalog = BuildingsFixtures.catalog, player: ChecklistPlayer = ChecklistPlayer.HOST) =
        BuildingsReads(catalog, store, player)

    fun list(catalog: BuildingsCatalog = BuildingsFixtures.catalog) =
        BuildingsListModel(reads(catalog), displayOptions, room.scope(Dispatchers.Default))

    fun page(ref: UpgradeRef, player: ChecklistPlayer = ChecklistPlayer.HOST): UpgradePageModel? =
        UpgradePageModel.of(ref, reads(player = player), room.scope(Dispatchers.Default)) { opened += it }

    fun planner() = UpgradePlannerModel(reads(), room.scope(Dispatchers.Default)) { opened += it }

    /** Adds or drops each target through its page's "In upgrade plan" (iOS `plan`). */
    fun plan(vararg refs: UpgradeRef) {
        for (ref in refs) timed { page(ref)!!.togglePlanned() }
    }

    fun setContext(change: (FarmContext) -> FarmContext) {
        timed { store.updateContext(farm, change) }
    }

    companion object {
        const val TIMEOUT = 10_000L
    }
}

/**
 * Waits for a value matching [predicate], idling the main looper meanwhile (a farm switch reaches `currentFarm()`
 * through a `SharedPreferences` listener on the paused main looper). Bounded: fails after ten seconds.
 */
internal fun <S> StateFlow<S>.awaitState(predicate: (S) -> Boolean): S {
    val end = System.currentTimeMillis() + BuildingsTestBed.TIMEOUT
    while (true) {
        shadowOf(Looper.getMainLooper()).idle()
        val current = value
        if (predicate(current)) return current
        check(System.currentTimeMillis() < end) { "timed out; last state: $current" }
        Thread.sleep(10)
    }
}

/**
 * ASV-470: [BuildingsListModel] over a Room [FarmStore] and [BuildingsFixtures]. Ports iOS `BuildingsListViewModelTests`
 * (`BuildingsFeatureTests/BuildingsListViewModelTests.swift` at `034ccf35`) by name; `testTheDetailStatesItsFacts` is
 * in [UpgradePageModelTest], the factory and search-provider cases are not this ticket's (its Decisions table).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BuildingsListModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val bed = BuildingsTestBed(room, "buildings-list-test")

    /** The boxes take `BuildingsProgress.lockFor` (process-wide, held across Room hops): wait (bounded) before the database closes. */
    @After
    fun waitForTheLock() {
        var polls = 0
        val lock = BuildingsProgress.lockFor(bed.farm, ProgressScope.HOST)
        while (lock.isLocked && polls++ < 500) Thread.sleep(10)
        assertFalse("the tool lock never freed", lock.isLocked)
    }

    private fun BuildingsListModel.until(check: (BuildingsListState) -> Boolean): BuildingsListState =
        state.awaitState { it.isLoaded && it.farmId != null && check(it) }

    private fun BuildingsListState.rowOf(ref: UpgradeRef): BuildingsRow = checkNotNull(row(ref)) { "no row ${ref.rowId}" }

    private fun BuildingsListModel.showAll() {
        menu.update { it.withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF) }
    }

    private fun relevantNowOff(state: BuildingsListState) = !TrackerListState.relevantNow(state.options)

    @Test
    fun theListIdAndPlaceholderAreFixed() {
        assertEquals("buildings", BuildingsListModel.LIST_ID)
        assertEquals("Search buildings", BuildingsListModel.PLACEHOLDER)
        assertEquals("Buildings", BuildingsListModel.SCREEN_TITLE)
        assertEquals("Upgrade planner", BuildingsListModel.PLANNER_ROW_TITLE)
        val model = bed.list()
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        assertEquals("the list saves under another id", ListSort.ALPHABETICAL,
            bed.displayOptions.options("buildings", ListDisplayOptions()).sort)
    }

    /**
     * Three sections in this order whatever the sort; each table in its own in-game order; the house upgrades sit with
     * the renovations; the subtitle names the gold and the materials by the item graph's names.
     */
    @Test
    fun threeSectionsInTheirOrderWithEachRowsCost() {
        val model = bed.list()
        model.showAll()
        val state = model.until(::relevantNowOff)
        val sections = state.sections
        assertEquals(listOf("Buildings", "Tool upgrades", "House & renovations"), sections.map { it.title })
        assertEquals(listOf("Barn", "Coop", "Big Coop", "Deluxe Coop", "Island Obelisk"), sections[0].rows.map { it.title })
        assertEquals(listOf("Copper Pickaxe", "Steel Pickaxe", "Gold Pickaxe", "Iridium Pickaxe", "Steel Pan"),
            sections[1].rows.map { it.title })
        assertEquals(listOf("Kitchen", "Kids Room", "Add Attic", "Remove Crib"), sections[2].rows.map { it.title })
        assertEquals("4,000g · Wood × 300, Stone × 100", state.rowOf(BuildingsFixtures.COOP).subtitle)
        assertEquals("2,000g · Copper Bar × 5", state.rowOf(BuildingsFixtures.COPPER_PICKAXE).subtitle)
        assertEquals("Free", state.rowOf(UpgradeRef(UpgradeKind.RENOVATION, "removeCrib")).subtitle)
        assertEquals(BuildingsFixtures.rowCount, state.rows.size)

        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        val sorted = model.until { it.options.sort == ListSort.ALPHABETICAL }.sections
        assertEquals("a section moved with the sort", listOf("Buildings", "Tool upgrades", "House & renovations"),
            sorted.map { it.title })
        assertEquals(listOf("Barn", "Big Coop", "Coop", "Deluxe Coop", "Island Obelisk"), sorted[0].rows.map { it.title })
    }

    /** AC: Big Coop is not relevant-now while Coop is incomplete, and becomes relevant once Coop is ticked. */
    @Test
    fun bigCoopBecomesRelevantOnceCoopIsTicked() {
        val model = bed.list()
        val before = model.until { true }
        assertEquals(false, before.rowOf(BuildingsFixtures.BIG_COOP).relevantNow)
        assertFalse("Relevant now (the default) shows Big Coop", before.visibleRows.any { it.ref == BuildingsFixtures.BIG_COOP })
        assertNull("a base building has no prerequisite", before.rowOf(BuildingsFixtures.COOP).relevantNow)
        bed.timed { model.toggle(BuildingsFixtures.COOP.rowId) }
        val after = model.until { it.rowOf(BuildingsFixtures.COOP).isCompleted }
        assertEquals(true, after.rowOf(BuildingsFixtures.BIG_COOP).relevantNow)
        assertTrue(after.visibleRows.any { it.ref == BuildingsFixtures.BIG_COOP })
        assertEquals("Deluxe Coop waits for Big Coop", false, after.rowOf(BuildingsFixtures.DELUXE_COOP).relevantNow)
        model.showAll()
        assertTrue("Show all hides a row",
            model.until(::relevantNowOff).visibleRows.any { it.ref == BuildingsFixtures.DELUXE_COOP })
    }

    /** The tool's lower level and a renovation's house upgrade are prerequisites too; a later tier counts as built. */
    @Test
    fun toolLevelsAndRenovationsWaitForTheirPrerequisite() {
        val model = bed.list()
        val before = model.until { true }
        assertNull(before.rowOf(BuildingsFixtures.COPPER_PICKAXE).relevantNow)
        assertEquals(false, before.rowOf(BuildingsFixtures.STEEL_PICKAXE).relevantNow)
        assertNull("the pan has no copper row", before.rowOf(UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pan.steel")).relevantNow)
        bed.timed { model.toggle(BuildingsFixtures.COPPER_PICKAXE.rowId) }
        val copper = model.until { it.rowOf(BuildingsFixtures.COPPER_PICKAXE).isCompleted }
        assertEquals(true, copper.rowOf(BuildingsFixtures.STEEL_PICKAXE).relevantNow)
        assertEquals(false, copper.rowOf(BuildingsFixtures.GOLD_PICKAXE).relevantNow)

        val kidsRoom = UpgradeRef(UpgradeKind.BUILDING, "kidsRoom")
        assertEquals("a renovation before the Kids Room", false, copper.rowOf(BuildingsFixtures.ADD_ATTIC).relevantNow)
        assertEquals("the Kids Room before the Kitchen", false, copper.rowOf(kidsRoom).relevantNow)
        bed.timed { model.toggle("building:kidsRoom") }
        val built = model.until { it.rowOf(kidsRoom).isCompleted }
        assertEquals(true, built.rowOf(BuildingsFixtures.ADD_ATTIC).relevantNow)
        val kitchen = built.rowOf(UpgradeRef(UpgradeKind.BUILDING, "kitchen"))
        assertTrue("the Kids Room implies the Kitchen", kitchen.isCompleted)
        assertFalse("the Kitchen under a ticked Kids Room draws a box", kitchen.isToggleable)
        assertEquals("Upgraded", kitchen.badge)
    }

    /** Game rule: the Island Obelisk can be built only once Ginger Island is open. */
    @Test
    fun theIslandObeliskWaitsForGingerIsland() {
        val model = bed.list()
        val obelisk = UpgradeRef(UpgradeKind.BUILDING, "islandObelisk")
        assertEquals(false, model.until { true }.rowOf(obelisk).relevantNow)
        bed.setContext { it.copy(gingerIslandUnlocked = true) }
        assertEquals("the list did not follow the farm's island", true,
            model.until { it.rowOf(obelisk).relevantNow == true }.rowOf(obelisk).relevantNow)
    }

    /** The search reads titles and subtitles; the plank counts every row whatever is shown. */
    @Test
    fun searchAndProgress() {
        val model = bed.list()
        model.search.value = "pickaxe"
        assertEquals("relevant now hides the later levels", listOf("Copper Pickaxe"),
            model.until { it.search == "pickaxe" }.visibleRows.map { it.title })
        model.search.value = "copper bar"
        assertEquals(listOf("Copper Pickaxe"), model.until { it.search == "copper bar" }.visibleRows.map { it.title })
        bed.timed { model.toggle(BuildingsFixtures.COOP.rowId) }
        val progress = model.until { it.rowOf(BuildingsFixtures.COOP).isCompleted }.progress
        assertEquals(StardewPlankForm.Progress("Built", null, numerator = 1, denominator = BuildingsFixtures.rowCount), progress)
        assertEquals(progress, TrackerListRules.progress(model.state.value.rows, BuildingsListModel.PROGRESS_TITLE))
    }

    /** The bundled tables: 26 buildings, 23 tool levels, 9 renovations, every row's materials named by the item graph. */
    @Test
    fun theBundledTablesMakeEveryRowAndNameEveryMaterial() {
        val model = bed.list(BuildingsFixtures.bundledCatalog)
        model.showAll()
        val state = model.until(::relevantNowOff)
        assertEquals(26 + 23 + 9, state.rows.size)
        assertEquals("row ids collide", state.rows.size, state.rows.map { it.id }.toSet().size)
        assertEquals(listOf("Buildings", "Tool upgrades", "House & renovations"), state.sections.map { it.title })
        assertEquals("4,000g · Wood × 300, Stone × 100", state.rowOf(UpgradeRef(UpgradeKind.BUILDING, "coop")).subtitle)
        assertFalse("a material shows its raw id", state.rows.any { it.subtitle?.contains("(O)") == true })
        assertTrue(state.rows.any { it.title == "Deluxe Barn" })
    }
}
