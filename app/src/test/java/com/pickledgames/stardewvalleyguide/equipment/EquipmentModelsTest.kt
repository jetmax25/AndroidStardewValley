package com.pickledgames.stardewvalleyguide.equipment

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ASV-313: [EquipmentRootModel], [EquipmentListModel] and [EquipmentPageModel] over one [EquipmentScreenSource], the
 * committed tables and a Room in-memory [FarmStore]. Ports the list and page cases of iOS
 * `EquipmentViewModelTests.swift` (`034ccf35`, named per test; the catalog cases are ASV-312's `EquipmentCatalogTest`,
 * the comparison's ASV-314's). iOS runs on a five-weapon fixture, these on the bundled tables.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class EquipmentModelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmPreferences = context.getSharedPreferences("equipment-models-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), farmPreferences, Dispatchers.Unconfined)
    private val optionsPreferences = context.getSharedPreferences("equipment-models-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
    private val currentFarm = MutableStateFlow<Long?>(farmA)
    private val farm = MutableStateFlow(FarmContext.NEW_FARM_DEFAULT)
    private val scope = room.scope()

    private val guideData = GuideDataTestFiles.guideData()
    private val catalog = runBlocking { EquipmentCatalog.load(guideData) }

    @After
    fun close() {
        optionsPreferences.edit().clear().commit()
        farmPreferences.edit().clear().commit()
    }

    private fun source(catalog: EquipmentCatalog = this.catalog) =
        EquipmentScreenSource(catalog, currentFarm, { id, player -> EquipmentProgress(store, id, player) }, farm, scope)

    private fun list(collection: EquipmentCollection, source: EquipmentScreenSource = source()) =
        EquipmentListModel(collection, source, displayOptions, scope)

    private fun page(id: String, source: EquipmentScreenSource = source()) = EquipmentPageModel.of(id, source, scope)!!

    private fun <S> StateFlow<S>.await(predicate: (S) -> Boolean): S =
        runBlocking { withTimeout(10_000) { first(predicate) } }

    private fun EquipmentListModel.awaitState(predicate: (EquipmentListState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun EquipmentPageModel.awaitState(predicate: (EquipmentPageState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun EquipmentRootModel.awaitState(predicate: (EquipmentRootState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun owned(farmId: Long = farmA) = runBlocking { EquipmentProgress(store, farmId).ownedIds().first() }

    private fun setIsland(unlocked: Boolean) {
        farm.value = farm.value.copy(gingerIslandUnlocked = unlocked)
    }

    // Hats → achievements (gate G1)

    /** iOS `testAHatNamedByAnAchievementHasARewardRowThatRoutesToIt`. */
    @Test
    fun testAHatNamedByAnAchievementHasARewardRowThatRoutesToIt() {
        val cap = page("official-cap")
        assertEquals(listOf("Reward for: Ol' Mariner"), cap.rewards.map { it.title })
        val opened = mutableListOf<String>()
        cap.openAchievement = { opened += it }
        cap.open(cap.rewards.first())
        assertEquals(listOf("ol-mariner"), opened)
        assertEquals("Reward for: Ol' Mariner", list(EquipmentCollection.HATS).awaitState().row("official-cap")?.subtitle)
        assertEquals(emptySet<String>(), owned())
    }

    /**
     * iOS `testAHatNamedByTwoAchievementsHasTwoRows`: one row each, in the table's order. No bundled hat is named by two
     * achievements, so the achievements here are iOS's fixture pair over the bundled hats.
     */
    @Test
    fun testAHatNamedByTwoAchievementsHasTwoRows() {
        val tables = EquipmentTables(guideData)
        val graph = runBlocking { guideData.itemGraph() }
        val fixture = runBlocking {
            EquipmentCatalog(
                tables.weapons(), tables.rings(), tables.boots(), tables.hats(), tables.trinkets(),
                itemName = { graph.item(it)?.name },
                achievements = listOf(
                    EquipmentCatalog.AchievementHats("gourmet-chef", "Gourmet Chef", listOf("(H)35")),
                    EquipmentCatalog.AchievementHats("archer", "Sharpshooter", listOf("(H)35")),
                ),
            )
        }
        val cap = page("archers-cap", source(fixture))
        assertEquals(listOf("gourmet-chef", "archer"), cap.rewards.map { it.achievementId })
        assertEquals(listOf("Reward for: Gourmet Chef", "Reward for: Sharpshooter"), cap.rewards.map { it.title })
        val opened = mutableListOf<String>()
        cap.openAchievement = { opened += it }
        cap.open(cap.rewards[1])
        assertEquals(listOf("archer"), opened)
    }

    /** iOS `testAHatNamedByNoAchievementHasNoRow`: a hat named by none, a hat with no item id, and a weapon. */
    @Test
    fun testAHatNamedByNoAchievementHasNoRow() {
        assertEquals(emptyList<EquipmentRewardRow>(), page("arcane-hat").rewards)
        assertEquals(emptyList<EquipmentRewardRow>(), page("party-hat-red").rewards)
        val subtitle = list(EquipmentCollection.HATS).awaitState().row("arcane-hat")?.subtitle
        assertFalse(subtitle.orEmpty().startsWith("Reward for"))
        assertEquals("a weapon has a reward row", emptyList<EquipmentRewardRow>(), page("galaxy-sword").rewards)
    }

    // Opening (§5d row 9)

    /** iOS `testARowOpensItsItemThroughOpenItemAndARowWithNoItemItsPage`. */
    @Test
    fun testARowOpensItsItemThroughOpenItemAndARowWithNoItemItsPage() {
        val items = mutableListOf<String>()
        val pages = mutableListOf<String>()
        val weapons = list(EquipmentCollection.WEAPONS)
        weapons.openItem = { items += it }
        weapons.openDetail = { pages += it }
        weapons.open("galaxy-sword")
        assertEquals(listOf("(W)4"), items)
        val hats = list(EquipmentCollection.HATS)
        hats.openItem = { items += it }
        hats.openDetail = { pages += it }
        hats.open("party-hat-red")
        assertEquals(listOf("party-hat-red"), pages)
        assertEquals(listOf("(W)4"), items)
        assertEquals("Party Hat", hats.awaitState().row("party-hat-red")?.title)
        hats.open("galaxy-sword")
        hats.open("no-such-row")
        assertEquals("a row of another collection or no table opened something", listOf("party-hat-red"), pages)
        assertEquals(listOf("(W)4"), items)
    }

    /** iOS `testThePageStatesTheWeaponsStatsAndSources`, over the bundled Galaxy Sword. */
    @Test
    fun testThePageStatesTheWeaponsStatsAndSources() = runBlocking {
        val galaxy = page("galaxy-sword")
        assertEquals("Galaxy Sword", galaxy.title)
        assertEquals(
            listOf(
                "Sword · Level 13 · 60–80 damage", "Damage: 60–80", "Speed: +4", "Crit. chance: 2%", "Crit. power: 0",
                "Defense: 0", "Precision: 0",
            ),
            galaxy.facts,
        )
        assertEquals(listOf("The Desert (bring a Prismatic Shard to the Three Pillars)"), galaxy.sources)
        assertNull(EquipmentPageModel.of("no-such-row", source(), scope))
        assertTrue(galaxy.awaitState().isToggleable)
        assertNull(galaxy.awaitState().waitNote)
        galaxy.toggle()
        assertEquals("the page's box is not the list's flag", setOf("galaxy-sword"), owned())
        assertTrue(galaxy.awaitState { it.isOwned }.isOwned)
        assertEquals(true, list(EquipmentCollection.WEAPONS).awaitState().row("galaxy-sword")?.isCompleted)
    }

    @Test
    fun theStatsCardOfEachCollection() {
        val dark = page("dark-sword").facts
        assertEquals("Knockback: +5", dark[dark.size - 2])
        assertEquals("Vampiric (9%)", dark.last())
        assertEquals(listOf("Increases knockback by 10%."), page("amethyst-ring").facts)
        assertEquals(listOf("Defense: 6", "Immunity: 5"), page("cinderclown-shoes").facts)
        assertEquals(listOf("Re-forging changes: Level", "Best: 5"), page("fairy-box").facts)
        assertEquals(listOf("Re-forging changes: Color"), page("frog-egg").facts)
        assertEquals(emptyList<String>(), page("official-cap").facts)
        assertEquals("2.5%", WeaponComparison.percent(0.025))
        assertEquals("-1", WeaponComparison.signed(-1))
    }

    /** The item page's "Equipment details" (`equipment/item/<itemId>`): the row whose item it is; null for none. */
    @Test
    fun anItemOpensItsRowsPageAndAnItemWithNoRowNone() {
        assertEquals("galaxy-sword", EquipmentPageModel.ofItem("(W)4", source(), scope)?.rowId)
        assertEquals("cinderclown-shoes", EquipmentPageModel.ofItem("(O)853", source(), scope)?.rowId)
        assertNull(EquipmentPageModel.ofItem("(O)24", source(), scope))
    }

    // Doable now (gate G2, R28)

    /** Ticket criterion: a trinket page on a farm without Combat Mastery has the card and no Owned row. */
    @Test
    fun aTrinketPageWithoutCombatMasteryHasTheCardAndNoBox() = runBlocking {
        setIsland(true)
        val box = page("fairy-box")
        val state = box.awaitState()
        assertFalse(state.isToggleable)
        assertEquals("Trinkets drop once the Combat Mastery perk is claimed.", state.waitNote)
        box.toggle()
        assertEquals("a page without a box was ticked", emptySet<String>(), owned())

        store.setCompleted(farmA, EquipmentProgress.MASTERY_DOMAIN, EquipmentProgress.COMBAT_MASTERY_ID, true)
        val open = box.awaitState { it.isToggleable }
        assertNull(open.waitNote)
        box.toggle()
        assertEquals(setOf("fairy-box"), owned())
    }

    @Test
    fun anIslandOnlyPageSaysWhyItHasNoBox() {
        val cutlass = page("dragontooth-cutlass")
        assertEquals("Can be had once Ginger Island is unlocked.", cutlass.awaitState().waitNote)
        setIsland(true)
        assertNull(cutlass.awaitState { it.isToggleable }.waitNote)
    }

    /** Review of #155: a tap on a row the farm cannot have writes nothing (iOS `EquipmentViewModels.swift:105-109`). */
    @Test
    fun aTapOnARowTheFarmCannotHaveWritesNothing() = runBlocking {
        val weapons = list(EquipmentCollection.WEAPONS)
        assertFalse(weapons.awaitState().row("dragontooth-cutlass")!!.isToggleable)
        weapons.toggle("dragontooth-cutlass")
        assertEquals("a row the farm cannot have was ticked", emptySet<String>(), owned())
        val trinkets = list(EquipmentCollection.TRINKETS)
        trinkets.awaitState()
        trinkets.toggle("fairy-box")
        assertEquals(emptySet<String>(), owned())
        weapons.toggle("fairy-box")
        weapons.toggle("no-such-row")
        assertEquals("an id outside the collection was ticked", emptySet<String>(), owned())
        // Review of #166: a row of another collection that has a box (fairy-box has none, so it cannot pin the guard).
        assertTrue(list(EquipmentCollection.RINGS).awaitState().row("small-glow-ring")!!.isToggleable)
        weapons.toggle("small-glow-ring")
        assertEquals("the Weapons list ticked a ring", emptySet<String>(), owned())

        setIsland(true)
        weapons.awaitState { it.row("dragontooth-cutlass")!!.isToggleable }
        weapons.toggle("dragontooth-cutlass")
        assertEquals(setOf("dragontooth-cutlass"), owned())
    }

    /** Review of #155: "Relevant now" (on by default) hides the gated rows; an owned one stays. */
    @Test
    fun relevantNowHidesTheGatedRows() = runBlocking {
        val weapons = list(EquipmentCollection.WEAPONS)
        var state = weapons.awaitState()
        assertTrue(TrackerListState.relevantNow(state.options))
        assertTrue(state.rows.any { it.id == "dragontooth-cutlass" })
        assertFalse("Relevant now shows it", state.visibleRows.any { it.id == "dragontooth-cutlass" })
        assertTrue(state.visibleRows.any { it.id == "galaxy-sword" })
        assertTrue(state.sections.flatMap { it.rows }.none { it.id == "dragontooth-cutlass" })
        assertEquals(
            listOf("Swords", "Daggers", "Clubs", "Slingshots"),
            state.sections.map { it.title },
        )
        val trinkets = list(EquipmentCollection.TRINKETS).awaitState()
        assertEquals(emptyList<EquipmentRow>(), trinkets.visibleRows)
        assertEquals(ListEmptyState.NoMatches, trinkets.emptyState)

        weapons.menu.update { it.withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF) }
        state = weapons.awaitState { !TrackerListState.relevantNow(it.options) }
        assertTrue("Show all hides it", state.visibleRows.any { it.id == "dragontooth-cutlass" })
        weapons.menu.update { it.withExtra(TrackerListState.RELEVANT_NOW_EXTRA, null) }

        store.setCompleted(farmA, EquipmentProgress.DOMAIN, "dragontooth-cutlass", true)
        state = weapons.awaitState { s -> TrackerListState.relevantNow(s.options) && s.row("dragontooth-cutlass")!!.isCompleted }
        assertTrue("an owned row was hidden", state.visibleRows.any { it.id == "dragontooth-cutlass" })
    }

    /**
     * The write lock: an owned cutlass the farm can no longer have (island locked), two taps at once. Under the lock the
     * second reads the untick, finds no box and writes nothing: `{}`. Without it both read "owned, has a box" and the
     * second ticks it back: `{dragontooth-cutlass}`, a row the farm cannot have.
     */
    @Test
    fun aDoubleTapOnAnOwnedRowTheFarmCannotHaveUnticksItOnce() = runBlocking {
        store.setCompleted(farmA, EquipmentProgress.DOMAIN, "dragontooth-cutlass", true)
        val weapons = list(EquipmentCollection.WEAPONS)
        assertTrue(weapons.awaitState { it.row("dragontooth-cutlass")!!.isCompleted }.row("dragontooth-cutlass")!!.isToggleable)
        listOf(async { weapons.toggle("dragontooth-cutlass") }, async { weapons.toggle("dragontooth-cutlass") }).awaitAll()
        assertEquals(emptySet<String>(), owned())
        assertFalse(weapons.awaitState { !it.row("dragontooth-cutlass")!!.isCompleted }.row("dragontooth-cutlass")!!.isToggleable)
    }

    @Test
    fun withNoFarmNothingIsOwnedAndTheBoxWritesNothing() = runBlocking {
        currentFarm.value = null
        val weapons = list(EquipmentCollection.WEAPONS)
        assertEquals(0, weapons.awaitState().progress!!.numerator)
        weapons.toggle("galaxy-sword")
        page("galaxy-sword").toggle()
        assertEquals(emptySet<String>(), owned())
    }

    // The list

    @Test
    fun eachListHasItsFrozenIdPlaceholderAndPlank() {
        for (collection in EquipmentCollection.entries) {
            val model = list(collection)
            assertEquals("equipment.${collection.raw}", model.listId)
            assertEquals(collection.placeholder, model.placeholder)
            val plank = model.awaitState().progress!!
            assertEquals(collection.title, plank.title)
            assertEquals(0, plank.numerator)
        }
        assertEquals(62, list(EquipmentCollection.WEAPONS).awaitState().progress!!.denominator)
    }

    @Test
    fun theEmptyStateWayOutClearsTheSearchAndWritesNothing() {
        val rings = list(EquipmentCollection.RINGS)
        rings.search.value = "zzz"
        assertEquals(ListEmptyState.NoMatches, rings.awaitState { it.search == "zzz" }.emptyState)
        rings.resolve(ListEmptyState.NoMatches)
        assertEquals("", rings.search.value)
        assertEquals(emptySet<String>(), owned())
    }

    /**
     * Review of #166: a fresh farm's Trinkets list, no search: "Relevant now" hides every trinket (no Combat Mastery),
     * so "Nothing matches"; its way out is "Show all" (Relevant now off), after which the rows show and nothing is owned.
     */
    @Test
    fun aFreshFarmsTrinkets_showNothingMatches_andShowAllResolvesIt() {
        val trinkets = list(EquipmentCollection.TRINKETS)
        val before = trinkets.awaitState()
        assertEquals("", before.search)
        assertEquals(ListEmptyState.NoMatches, before.emptyState)
        assertEquals(emptyList<EquipmentRow>(), before.visibleRows)

        trinkets.resolve(ListEmptyState.NoMatches)
        val after = trinkets.awaitState { !TrackerListState.relevantNow(it.options) }
        assertNull(after.emptyState)
        assertEquals(8, after.visibleRows.size)
        assertTrue(after.visibleRows.any { it.id == "fairy-box" })
        assertEquals(emptySet<String>(), owned())
    }

    // The root

    /** iOS `testTheRootSaysOwnedOverTotalPerCollection`, through the root model. */
    @Test
    fun theRootListsTheCollectionsThenCompareWeapons() = runBlocking {
        val root = EquipmentRootModel(source(), scope)
        var rows = root.awaitState().rows
        assertEquals(listOf("Weapons", "Rings", "Boots", "Hats", "Trinkets", "Compare weapons"), rows.map { it.title })
        assertEquals(listOf("Weapons", "Rings", "Boots", "Hats", "Trinkets", "Compare weapons"), rows.map { it.key })
        assertEquals("0 / 62 owned", rows.first().subtitle)
        assertNull(rows.last().subtitle)
        list(EquipmentCollection.WEAPONS).toggle("galaxy-sword")
        rows = root.awaitState { it.rows.first().subtitle == "1 / 62 owned" }.rows
        assertEquals("0 / 29 owned", rows[1].subtitle)

        val opened = mutableListOf<EquipmentDestination>()
        root.openDestination = { opened += it }
        root.open(rows[3])
        root.open(rows.last())
        assertEquals(
            listOf(EquipmentDestination.Collection(EquipmentCollection.HATS), EquipmentDestination.Comparison),
            opened,
        )
    }

    // Farm switch

    /** iOS `testOwnedFlagsOnFarmAAreAbsentOnFarmB` through [EquipmentScreenSource.forCurrentFarm]: a switch re-reads. */
    @Test
    fun theSourceFollowsAFarmSwitchAndAContextEdit() = runBlocking {
        farmPreferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmA).commit()
        val source = EquipmentScreenSource.forCurrentFarm(catalog, store, scope)
        val rings = list(EquipmentCollection.RINGS, source)
        rings.awaitState()
        rings.toggle("small-glow-ring")
        assertTrue(rings.awaitState { it.row("small-glow-ring")!!.isCompleted }.row("small-glow-ring")!!.isCompleted)

        farmPreferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmB).commit()
        rings.awaitState { !it.row("small-glow-ring")!!.isCompleted }
        val page = EquipmentPageModel.of("small-glow-ring", source, scope)!!
        assertFalse(page.awaitState().isOwned)

        val weapons = list(EquipmentCollection.WEAPONS, source)
        assertFalse(weapons.awaitState().row("dragontooth-cutlass")!!.isToggleable)
        store.updateContext(farmB, FarmContext.NEW_FARM_DEFAULT.copy(gingerIslandUnlocked = true))
        assertNotNull(weapons.awaitState { it.row("dragontooth-cutlass")!!.isToggleable })

        farmPreferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmA).commit()
        assertTrue("farm A lost its flag", rings.awaitState { it.row("small-glow-ring")!!.isCompleted }.isLoaded)
        assertEquals(setOf("small-glow-ring"), owned(farmA))
        assertEquals(emptySet<String>(), owned(farmB))
    }

    /**
     * The shipped titles, placeholders, list ids and root-row keys of the five collections, pinned as literals (ASV-447,
     * BACKLOG 11.9.3, replacing a case that set each title by reflection): the root rows carry each collection's key and
     * title, then "Compare weapons". The keys are R51's own literals ([EquipmentCollection.key]); a renamed title, a
     * moved placeholder or a key built from something else fails here.
     */
    @Test
    fun theShippedCollectionTitles() {
        val shipped = listOf(
            listOf("weapons", "Weapons", "Search weapons", "equipment.weapons", "Weapons"),
            listOf("rings", "Rings", "Search rings", "equipment.rings", "Rings"),
            listOf("boots", "Boots", "Search boots", "equipment.boots", "Boots"),
            listOf("hats", "Hats", "Search hats", "equipment.hats", "Hats"),
            listOf("trinkets", "Trinkets", "Search trinkets", "equipment.trinkets", "Trinkets"),
        )
        assertEquals(
            shipped,
            EquipmentCollection.entries.map { listOf(it.raw, it.title, it.placeholder, it.listId, it.key) },
        )
        assertEquals(
            listOf(
                "Weapons" to "Weapons", "Rings" to "Rings", "Boots" to "Boots", "Hats" to "Hats",
                "Trinkets" to "Trinkets", "Compare weapons" to "Compare weapons",
            ),
            EquipmentRootModel.rows(catalog, emptySet()).map { it.key to it.title },
        )
        assertEquals("Compare weapons", CompareWeaponsModel.KEY)
    }

    /**
     * The A14 holder's source keeps one [EquipmentProgress] per farm id: a day change or a context edit on the same farm
     * keeps the instance (its reads and writes stay one), and a farm switch makes the new farm's.
     */
    @Test
    fun theSourceKeepsOneProgressPerFarmId() = runBlocking {
        farmPreferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmA).commit()
        val source = EquipmentScreenSource.forCurrentFarm(catalog, store, scope)
        val seen = CopyOnWriteArrayList<EquipmentProgress>()
        scope.launch { source.progress.collect { it?.let(seen::add) } }
        val first = withTimeout(10_000) { source.progress.first { it != null } }!!

        val dayBefore = store.currentFarm().first()!!.context.day
        store.advanceDay(farmA)
        withTimeout(10_000) { store.currentFarm().first { it!!.context.day != dayBefore } }
        store.updateContext(farmA, store.currentFarm().first()!!.context.copy(gingerIslandUnlocked = true))
        withTimeout(10_000) { source.states().first { it.gingerIslandUnlocked } }
        assertEquals("a day change or context edit made a new EquipmentProgress", listOf(first), seen.distinct())

        farmPreferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmB).commit()
        withTimeout(10_000) { source.progress.first { it != null && it !== first } }
        assertEquals(2, seen.distinct().size)
    }
}
