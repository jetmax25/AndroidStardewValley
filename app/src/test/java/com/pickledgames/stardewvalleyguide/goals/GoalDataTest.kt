package com.pickledgames.stardewvalleyguide.goals

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.CcKey
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.itemdetail.ItemStatus
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCalculator
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCounting
import com.pickledgames.stardewvalleyguide.perfection.PerfectionData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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

/**
 * ASV-611: the data cases of iOS's `GoalPlannerWiringTests` and `GoalPlannerScreenWiringTests` at `034ccf35`, over the
 * bundled tables.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class GoalDataTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("goal-data-test", Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private suspend fun farm(
        season: Season = Season.SPRING,
        island: Boolean = false,
        remixed: Boolean = false,
        route: FarmRoute = FarmRoute.COMMUNITY_CENTER,
    ): StoredFarm {
        val id = room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(
            id,
            FarmContext.NEW_FARM_DEFAULT.copy(
                season = season, gingerIslandUnlocked = island, remixedBundles = remixed, route = route,
            ),
        )
        return store.farms().first().single { it.id == id }
    }

    private fun data(farm: StoredFarm, player: ChecklistPlayer = ChecklistPlayer.HOST) =
        GoalData(store, guideData, farm, player)

    private suspend fun plan(farm: StoredFarm, kind: GoalKind, today: FarmDate = FarmDate.of(farm.context)): GoalPlan =
        GoalPlanner.plan(Goal(kind), today, data(farm).requirements(kind), data(farm).milestones(kind))

    private fun GoalPlan.every(): List<GoalRequirement> =
        seasons.flatMap { it.items } + atRisk.map { it.requirement } + noKnownSource + locked

    /** The check-offs [block] makes: every `writes` report until it returns. */
    private fun reports(block: suspend () -> Unit): List<FarmWrite> = runBlocking {
        val seen = ArrayList<FarmWrite>()
        val job = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) { store.writes.collect { seen += it } }
        block()
        job.cancel()
        seen
    }

    private suspend fun done(farm: StoredFarm, domain: String, player: String = ProgressScope.HOST) =
        store.completedIds(farm.id, domain, player).first()

    // MARK: - Community Center

    @Test
    fun communityCenterRequirementsAreTheChecklistSlots() = runBlocking {
        val farm = farm()
        val slots = CommunityCenterSlots(store, guideData).checklistSlots(farm).first()
        val requirements = data(farm).requirements(GoalKind.COMMUNITY_CENTER)
        assertTrue(requirements.isNotEmpty())
        assertEquals(slots.map { "${it.bundleName}|${it.itemName}" }, requirements.map { it.id })
        assertTrue("a fresh farm has nothing done", requirements.none { it.isComplete })
        assertEquals(emptyList<GoalMilestone>(), data(farm).milestones(GoalKind.COMMUNITY_CENTER))

        val plan = plan(farm, GoalKind.COMMUNITY_CENTER)
        assertEquals(requirements.map { it.id }.toSet(), plan.every().map { it.id }.toSet())
        val unsourced = requirements.filter { it.seasons.isEmpty() && it.lockedReason == null }
        assertTrue(unsourced.isNotEmpty())
        assertEquals(unsourced.map { it.id }, plan.noKnownSource.map { it.id })
        assertTrue(plan.atRisk.none { it.requirement.seasons.isEmpty() })
    }

    /** As iOS: the slot names no item, so it has no seasons and keeps its own name (not its base item's). */
    @Test
    fun aQualityRowHasNoItemAndKeepsItsName() = runBlocking {
        val row = data(farm()).requirements(GoalKind.COMMUNITY_CENTER)
            .single { it.id == "Quality Crops Bundle|Parsnip High Quality" }
        assertEquals("Parsnip High Quality", row.title)
        assertNull(row.itemId)
        assertEquals(emptySet<Season>(), row.seasons)
    }

    @Test
    fun parsnipIsPlannedIntoSpring() = runBlocking {
        val spring = plan(farm(), GoalKind.COMMUNITY_CENTER).seasons.first()
        assertEquals("Spring, Year 1", spring.title)
        val parsnip = spring.items.single { it.id == "Spring Crops Bundle|Parsnip" }
        assertEquals("Parsnip", parsnip.title)
        assertEquals("(O)24", parsnip.itemId)
    }

    @Test
    fun aTickedBundleSlotIsAbsentFromThePlan() = runBlocking {
        val farm = farm()
        val id = "Spring Crops Bundle|Parsnip"
        assertTrue(plan(farm, GoalKind.COMMUNITY_CENTER).every().any { it.id == id })
        CommunityCenterSlots(store, guideData)
            .toggle(farm, CcKey(TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24"))
        assertFalse(plan(farm, GoalKind.COMMUNITY_CENTER).every().any { it.id == id })
        assertTrue(data(farm).requirements(GoalKind.COMMUNITY_CENTER).single { it.id == id }.isComplete)
    }

    @Test
    fun aRemixedFarmUsesTheRemixedBundlesAndReadingWritesNoCheckOff() = runBlocking {
        val standard = data(farm(Season.SUMMER)).requirements(GoalKind.COMMUNITY_CENTER).map { it.group }.toSet()
        assertTrue("Exotic Foraging Bundle" in standard)
        assertFalse("Wild Medicine Bundle" in standard)

        val farm = farm(Season.SUMMER, remixed = true)
        store.setText(farm.id, CommunityCenterSlots.CC_REMIX, "slot.craft-room-6", "wild-medicine-bundle")
        val seen = reports {
            val remixed = data(farm).requirements(GoalKind.COMMUNITY_CENTER).map { it.group }.toSet()
            assertTrue("$remixed", "Wild Medicine Bundle" in remixed)
            assertFalse("Exotic Foraging Bundle" in remixed)
        }
        assertEquals(emptyList<FarmWrite>(), seen)
    }

    @Test
    fun theJojaRouteHasNoBundleRequirements() = runBlocking {
        val farm = farm(route = FarmRoute.JOJA)
        assertEquals(emptyList<GoalRequirement>(), data(farm).requirements(GoalKind.COMMUNITY_CENTER))
    }

    @Test
    fun aPickNOfMBundleSaysAnyNOfMOnEachRow() = runBlocking {
        val requirements = data(farm()).requirements(GoalKind.COMMUNITY_CENTER)
        val exotic = requirements.filter { it.group == "Exotic Foraging Bundle" }
        assertEquals(9, exotic.size)
        assertTrue(exotic.all { it.groupNote == "any 5 of 9" })
        assertEquals("Exotic Foraging Bundle · any 5 of 9", exotic.first().groupText)
        val spring = requirements.filter { it.group == "Spring Crops Bundle" }
        assertEquals(4, spring.size)
        assertTrue(spring.all { it.groupNote == null })
    }

    @Test
    fun aRemixedRandomPickBundleUsesTheChecklistsWordingNotAnyNOfM() = runBlocking {
        val farm = farm(remixed = true)
        store.setText(farm.id, CommunityCenterSlots.CC_REMIX, "slot.pantry-1", "remixed-spring-crops-bundle")
        val rows = data(farm).requirements(GoalKind.COMMUNITY_CENTER).filter { it.group == "Spring Crops Bundle" }
        assertEquals(6, rows.size)
        assertTrue("${rows.map { it.groupNote }}", rows.all { it.groupNote == "The game uses 4 of these" })
    }

    @Test
    fun theMissingBundleIsLockedUntilTheCommunityCenterIsComplete() = runBlocking {
        val plan = plan(farm(), GoalKind.COMMUNITY_CENTER)
        val missing = plan.locked.filter { it.group == "The Missing Bundle" }
        assertTrue(missing.isNotEmpty())
        assertTrue(missing.all { it.lockedReason == "Needs: Community Center complete" })
        val planned = plan.seasons.flatMap { it.items } + plan.atRisk.map { it.requirement } + plan.noKnownSource
        assertTrue(planned.none { it.group == "The Missing Bundle" })
        assertTrue(plan.locked.all { it.group == "The Missing Bundle" })
    }

    // MARK: - Walnut room

    @Test
    fun theWalnutRoomGoalIsTheRowsNotYetFound() = runBlocking {
        val farm = farm(Season.FALL, island = true)
        val tables = IslandTables.of(guideData)
        tables.parrotUnlocks.forEach { store.setCompleted(farm.id, IslandDomains.PARROT_UNLOCKS, it.id, true) }
        val rows = tables.walnuts
        assertEquals(64, rows.size)
        assertEquals(130, rows.sumOf { it.count })
        val found = rows.sortedBy { it.inGameOrder }.take(3)
        found.forEach { store.setCompleted(farm.id, IslandDomains.WALNUTS, it.id, true) }

        val plan = plan(farm, GoalKind.WALNUT_ROOM)
        val open = plan.every()
        assertEquals(61, open.size)
        assertEquals(rows.map { it.id }.toSet() - found.map { it.id }.toSet(), open.map { it.id }.toSet())
        assertEquals(listOf("Fall, Year 1"), plan.seasons.map { it.title })
        assertEquals(emptyList<AtRiskRequirement>(), plan.atRisk)
        assertEquals(emptyList<GoalRequirement>(), plan.noKnownSource)
        assertTrue(open.all { it.group == "Golden Walnuts" })
        assertEquals(
            listOf(GoalMilestone("walnutsFound", "Walnuts found", found.sumOf { it.count }, 100)), plan.milestones,
        )
    }

    @Test
    fun theWalnutRoomGoalIsEmptyAtOneHundred() = runBlocking {
        val farm = farm(island = true)
        var total = 0
        for (row in IslandTables.of(guideData).walnuts) {
            if (total >= 100) break
            store.setCompleted(farm.id, IslandDomains.WALNUTS, row.id, true)
            total += row.count
        }
        assertEquals(emptyList<GoalRequirement>(), data(farm).requirements(GoalKind.WALNUT_ROOM))
        assertEquals(100, data(farm).milestones(GoalKind.WALNUT_ROOM).single().completed)
    }

    @Test
    fun lockedWalnutRowsAreNeverInTodaysBucket() = runBlocking {
        val farm = farm(Season.FALL, island = true)
        val tables = IslandTables.of(guideData)
        val west = tables.walnuts.filter { it.requiresUnlockId == "islandWest" }.map { it.id }.toSet()
        assertEquals(24, west.size)
        val unlockName = tables.parrotUnlocks.single { it.id == "islandWest" }.name
        val today = FarmDate(day = 1, season = Season.FALL, year = 1)

        val locked = plan(farm, GoalKind.WALNUT_ROOM)
        assertTrue(GoalPlanner.todayItems(locked, today).none { it.id in west })
        val lockedWest = locked.locked.filter { it.id in west }
        assertEquals(24, lockedWest.size)
        assertTrue(lockedWest.all { it.lockedReason == "Needs: $unlockName" })

        store.setCompleted(farm.id, IslandDomains.PARROT_UNLOCKS, "islandWest", true)
        val bought = GoalPlanner.todayItems(plan(farm, GoalKind.WALNUT_ROOM), today).map { it.id }.toSet()
        assertTrue(bought.containsAll(west))

        val noIsland = plan(farm(Season.FALL), GoalKind.WALNUT_ROOM)
        assertEquals(emptyList<SeasonBucket>(), noIsland.seasons)
        assertEquals(64, noIsland.locked.size)
        assertTrue(noIsland.locked.all { it.lockedReason == "Needs: Ginger Island" })
    }

    // MARK: - Perfection

    @Test
    fun perfectionSplitsItemsFromMilestones() = runBlocking {
        val farm = farm()
        val shipping = PerfectionTables(guideData).shippingCollection()
        val crafting = guideData.craftingRecipes().rows.filter { it.countsForPerfection }
        val dishes = PerfectionCounting.dishIds(guideData)
        val fish = PerfectionCounting.countedFishIds(guideData)
        val requirements = data(farm).requirements(GoalKind.PERFECTION)
        assertEquals(shipping.size + dishes.size + crafting.size + fish.size, requirements.size)
        assertEquals("shipping comes first, in the game's order", "produceShipped|${shipping.first().id}", requirements.first().id)

        val milestones = data(farm).milestones(GoalKind.PERFECTION)
        val summary = PerfectionCalculator(store, guideData, PerfectionData.load(guideData)).summary(farm).first()
        val items = setOf(
            PerfectionCategoryKind.PRODUCE_SHIPPED, PerfectionCategoryKind.COOKING_RECIPES,
            PerfectionCategoryKind.CRAFTING_RECIPES, PerfectionCategoryKind.FISH_CAUGHT,
        )
        assertEquals(
            summary.categories.filter { it.category.kind !in items && it.count != null }.map { it.category.kind.raw },
            milestones.map { it.id },
        )
        assertTrue(milestones.any { it.id == "obelisks" })
        assertFalse(milestones.any { it.id == "fishCaught" })
        assertEquals(130, milestones.single { it.id == "goldenWalnuts" }.total)

        val row = shipping.first()
        store.setCompleted(farm.id, PerfectionTrackers.SHIPPED, row.id, true)
        store.setCompleted(farm.id, TrackerDomains.FISH, "(O)128", true)
        val after = data(farm).requirements(GoalKind.PERFECTION)
        assertTrue(after.single { it.id == "produceShipped|${row.id}" }.isComplete)
        assertTrue(after.single { it.id == "fishCaught|Pufferfish" }.isComplete)
        assertEquals(2, after.count { it.isComplete })
    }

    // MARK: - Co-op

    /** A per-player domain reads the viewed farmhand's rows, never the host's. */
    @Test
    fun aViewedFarmhandsProgressIsTheirOwn() = runBlocking {
        val farm = farm()
        val player = CoopTestPlayers(store, preferences, room.scope()).farmhandViewed(farm.id, "farmhand")
        val (hosts, theirs) = PerfectionTables(guideData).shippingCollection()
        store.setCompleted(farm.id, PerfectionTrackers.SHIPPED, hosts.id, true)
        store.setCompleted(farm.id, PerfectionTrackers.SHIPPED, theirs.id, true, player.forWrite(farm.id))

        val done = data(farm, player).requirements(GoalKind.PERFECTION).filter { it.isComplete }.map { it.id }

        assertEquals(listOf("produceShipped|${theirs.id}"), done)
    }

    /** The milestone is only a flourish: a table that cannot be read for it must not lose the tick. */
    @Test
    fun aFailedMilestoneReadStillTicksTheSlot() = runBlocking {
        val farm = farm()
        val checkOff = GoalCheckOff(store, guideData, bundleRows = { throw java.io.IOException("no bundles") })
        val seen = reports { checkOff(farm, GoalKind.COMMUNITY_CENTER, "Spring Crops Bundle|Parsnip") }
        assertEquals(setOf("spring-crops-bundle.(O)24"), done(farm, TrackerDomains.CC_STANDARD))
        assertEquals(1, seen.size)
    }

    // MARK: - Edits and planning

    @Test
    fun goalEditsAndPlanningNeverCheckOff() = runBlocking {
        val farm = farm(island = true)
        val goals = GoalStore(store, farm.id)
        val seen = reports {
            val goal = goals.add(GoalKind.COMMUNITY_CENTER.raw, Season.WINTER, 1)!!
            goals.add(GoalKind.WALNUT_ROOM.raw, null, null)
            goals.update(goal.id, Season.FALL, 1)
            GoalKind.entries.forEach { plan(farm, it) }
            goals.remove(goal.id)
        }
        assertEquals(emptyList<FarmWrite>(), seen)
        assertEquals(emptySet<String>(), done(farm, GoalStore.DOMAIN))
        assertEquals(listOf("walnutRoom"), goals.all().map { it.kind })
    }

    @Test
    fun anUnknownStoredKindIsSkipped() = runBlocking {
        val farm = farm()
        store.setText(farm.id, GoalStore.DOMAIN, "x", """{"created":"2027-01-15T08:00:00Z","kind":"someFutureGoal"}""")
        store.setText(farm.id, GoalStore.DOMAIN, "index", """["x"]""")
        assertEquals(emptyList<GoalRecord>(), GoalStore(store, farm.id).all())
    }

    // MARK: - The box

    /** One box per row class, each writing its own domain for its own player, once. */
    @Test
    fun eachRowClassChecksOffItsOwnTracker() = runBlocking {
        val standard = farm(Season.SUMMER)
        val coop = CoopTestPlayers(store, preferences, room.scope())
        val player = coop.farmhandViewed(standard.id, "farmhand")
        val sam = player.forWrite(standard.id)
        assertFalse(sam == ProgressScope.HOST)
        val checkOff = GoalCheckOff(store, guideData, player)

        val shipped = PerfectionTables(guideData).shippingCollection().first()
        val dish = PerfectionCounting.dishIds(guideData).first()
        val recipe = guideData.craftingRecipes().rows.first { it.countsForPerfection }
        val walnut = IslandTables.of(guideData).walnuts.first()
        val seen = reports {
            checkOff(standard, GoalKind.COMMUNITY_CENTER, "Spring Crops Bundle|Parsnip")
            checkOff(standard, GoalKind.PERFECTION, "produceShipped|${shipped.id}")
            checkOff(standard, GoalKind.PERFECTION, "cookingRecipes|$dish")
            checkOff(standard, GoalKind.PERFECTION, "craftingRecipes|${recipe.id}")
            checkOff(standard, GoalKind.PERFECTION, "fishCaught|Pufferfish")
            checkOff(standard, GoalKind.WALNUT_ROOM, walnut.id)
        }

        assertEquals(setOf("spring-crops-bundle.(O)24"), done(standard, TrackerDomains.CC_STANDARD))
        assertEquals(setOf(shipped.id), done(standard, PerfectionTrackers.SHIPPED, sam))
        assertEquals(setOf(dish), done(standard, TrackerDomains.COOKED_DISHES, sam))
        assertEquals(setOf(recipe.id), done(standard, CraftingProgress.CRAFTING, sam))
        assertEquals(setOf("(O)128"), done(standard, TrackerDomains.FISH, sam))
        assertEquals(setOf(walnut.id), done(standard, IslandDomains.WALNUTS))
        for (domain in listOf(
            PerfectionTrackers.SHIPPED, TrackerDomains.COOKED_DISHES, CraftingProgress.CRAFTING, TrackerDomains.FISH,
        )) {
            assertEquals("$domain written for the host", emptySet<String>(), done(standard, domain))
        }
        assertEquals(6, seen.size)
        assertTrue(seen.all { it is FarmWrite.CheckOff && it.checked && it.changed })

        val again = reports {
            checkOff(standard, GoalKind.COMMUNITY_CENTER, "Spring Crops Bundle|Parsnip")
            checkOff(standard, GoalKind.PERFECTION, "produceShipped|${shipped.id}")
            checkOff(standard, GoalKind.PERFECTION, "fishCaught|Pufferfish")
            checkOff(standard, GoalKind.WALNUT_ROOM, walnut.id)
            checkOff(standard, GoalKind.WALNUT_ROOM, "not-a-walnut")
            checkOff(standard, GoalKind.PERFECTION, "produceShipped|not-a-row")
            checkOff(standard, GoalKind.PERFECTION, "cookingRecipes|999999")
            checkOff(standard, GoalKind.PERFECTION, "craftingRecipes|not-a-recipe")
            checkOff(standard, GoalKind.PERFECTION, "fishCaught|Nessie")
            checkOff(standard, GoalKind.PERFECTION, "obelisks|x")
            checkOff(standard, GoalKind.COMMUNITY_CENTER, "no bar")
            checkOff(standard, GoalKind.COMMUNITY_CENTER, "Spring Crops Bundle|Nothing")
        }
        assertEquals("done or unknown ids write nothing", emptyList<FarmWrite>(), again)
        assertEquals(setOf(shipped.id), done(standard, PerfectionTrackers.SHIPPED, sam))

        // A remixed-only row is stored in ccRemixed.
        val remixed = farm(remixed = true)
        store.setText(remixed.id, CommunityCenterSlots.CC_REMIX, "slot.craft-room-6", "wild-medicine-bundle")
        val slot = CommunityCenterSlots(store, guideData).checklistSlots(remixed).first()
            .first { it.bundleName == "Wild Medicine Bundle" }
        assertEquals(TrackerDomains.CC_REMIXED, slot.key.domain)
        checkOff(remixed, GoalKind.COMMUNITY_CENTER, "Wild Medicine Bundle|${slot.itemName}")
        assertEquals(setOf(slot.key.entityId), done(remixed, TrackerDomains.CC_REMIXED))
    }

    @Test
    fun aGoalCheckOffThatCompletesABundleIsAMilestone() = runBlocking {
        val farm = farm()
        val checkOff = GoalCheckOff(store, guideData)
        val names = data(farm).requirements(GoalKind.COMMUNITY_CENTER)
            .filter { it.group == "Spring Crops Bundle" }.map { it.id }
        assertEquals(4, names.size)
        val seen = reports { names.forEach { checkOff(farm, GoalKind.COMMUNITY_CENTER, it) } }
        assertEquals(
            listOf(false, false, false, true), seen.map { (it as FarmWrite.CheckOff).completedMilestone },
        )
    }

    // MARK: - ASV-603's three Community Center toggles (carried from its review)

    @Test
    fun theCommunityCenterScreensTogglesReportTheMilestone() = runBlocking {
        val bundle = guideData.bundles().rows.single { it.id == "spring-crops-bundle" }
        val keys = CommunityCenterSlots.recordKeys(bundle).map { CcKey(TrackerDomains.CC_STANDARD, it) }
        val rooms = CommunityCenterRooms(store, guideData)
        val slots = CommunityCenterSlots(store, guideData)
        val status = ItemStatus(store, guideData, ChecklistPlayer.HOST)
        val lastItemId = bundle.items.last().itemId!!

        val toggles: List<Pair<String, suspend (StoredFarm) -> Unit>> = listOf(
            "CommunityCenterRooms" to { farm ->
                val item = rooms.rooms(farm).first().flatMap { it.bundles }.flatMap { it.items }
                    .single { it.key == keys.last() }
                rooms.toggle(farm, item)
            },
            "CommunityCenterSlots" to { farm -> slots.toggle(farm, keys.last()) },
            "ItemStatus" to { farm ->
                val entry = status.entries(farm, lastItemId, ProgressScope.HOST).first().single { it.key.entityId == keys.last().entityId }
                status.toggle(entry)
            },
        )
        val silent = toggles.filterNot { (_, toggle) ->
            val farm = farm()
            keys.dropLast(1).forEach { store.setCompleted(farm.id, it.domain, it.entityId, true) }
            val seen = reports { toggle(farm) }
            seen.map { (it as FarmWrite.CheckOff).completedMilestone } == listOf(true)
        }
        assertEquals("toggles that reported no milestone", emptyList<String>(), silent.map { it.first })
    }
}
