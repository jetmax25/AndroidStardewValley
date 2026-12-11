package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.monsters.MonsterRow
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ASV-564: [MinesHomeModel] over a Room [FarmStore] and [MinesFixtures] (or the bundled tables where a figure is the
 * shipped content's). Ports iOS `MinesScreenTests` (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/
 * MinesScreenTests.swift` at `034ccf35`) by name: the stepper and elevator picker, the real tables at 37, the
 * Dangerous switch, the gear card, the closed banner, the item and monster actions, and the model half of
 * `testANextFloorRowIsOneElementWithACustomActionPerIconAndMonster` (the rendered half is ASV-569's). iOS switches the
 * store's farm and reloads; the model is keyed on its farm id, so farm 2 is a model of its own. The browse rows' titles
 * (the title half of `testTheFourBrowseRowsOpenTheirOwnScreens`) and the two quick steps are Android's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MinesHomeModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("mines-home-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm: Long = timed { store.createFarm("A", FarmType.Standard) }

    /** The items the rows asked the host to open, in order (iOS `opened`). */
    private val opened: MutableList<String> = CopyOnWriteArrayList()

    /** The monsters the rows asked the host to show, in order (iOS `shown`). */
    private val shown: MutableList<String> = CopyOnWriteArrayList()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun model(
        tables: CaveGuideTables = fixtureTables(),
        farmId: Long = farm,
        showsMonsters: Boolean = true,
    ) = MinesHomeModel(
        tables = tables,
        store = store,
        farmId = farmId,
        scope = room.scope(Dispatchers.Default),
        openItem = { opened += it },
        showMonster = if (showsMonsters) ({ shown += it }) else null,
    )

    /** Waits (bounded) until [actual] of the loaded state equals [expected], then asserts it. */
    private fun <T> MinesHomeModel.assertEventually(expected: T, message: String = "", actual: (MinesHomeState) -> T) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val value = state.value
            if ((value.isLoaded && actual(value) == expected) || System.currentTimeMillis() >= end) break
            Thread.sleep(10)
        }
        assertTrue("$message: never loaded", state.value.isLoaded)
        assertEquals(message, expected, actual(state.value))
    }

    /** Writes [floor] and waits until the state shows it (iOS `setDeepestFloor` then `reload`). */
    private fun MinesHomeModel.setFloor(floor: Int) {
        timed { setDeepestFloor(floor) }
        assertEventually(MinesState.clamp(floor), "deepest floor") { it.deepestFloor }
    }

    private fun storedFloor(farmId: Long = farm): Int? =
        timed { store.slots(farmId, CaveGuideDomains.MINES, MinesProgress.DEEPEST_FLOOR_ID).intValue }

    // AC1: stepper, elevator picker, next elevator, per farm

    @Test
    fun theStepperAndElevatorPickerWriteTheFarmsDeepestFloorAndTheTextFollows() {
        val model = model()
        model.assertEventually("Next elevator: floor 5 — 5 floors to go") { it.nextElevatorText }

        timed {
            model.jumpToElevator(35)
            model.stepUp()
            model.stepUp()
        }
        model.assertEventually(37) { it.deepestFloor }
        assertEquals("the stepper did not write the store", 37, storedFloor())
        val at37 = model.state.value
        assertEquals("Next elevator: floor 40 — 3 floors to go", at37.nextElevatorText)
        assertEquals("37 / 120", at37.progressText)
        assertEquals(35, at37.elevatorStart)
        model.setFloor(39)
        // iOS SVG-538 gate N4: the plural key's one form.
        assertEquals("Next elevator: floor 40 — 1 floor to go", model.state.value.nextElevatorText)
        model.setFloor(37)

        timed { model.stepDown() }
        model.assertEventually(36) { it.deepestFloor }
        assertEquals(36, storedFloor())
        timed { model.stepUp() }
        model.assertEventually(37) { it.deepestFloor }

        timed { model.jumpToElevator(120) }
        model.assertEventually("Bottom reached") { it.nextElevatorText }
        assertEquals("the picker did not write the store", 120, storedFloor())
        timed { model.stepUp() }
        assertEquals("the stepper went past the bottom", 120, storedFloor())
        model.assertEventually(120, "the stepper went past the bottom") { it.deepestFloor }

        model.setFloor(37)
        // A new screen on the same farm reads it back; farm 2 has its own; farm 1 is intact.
        model().assertEventually("Next elevator: floor 40 — 3 floors to go") { it.nextElevatorText }
        val farm2 = timed { store.createFarm("B", FarmType.Standard) }
        val model2 = model(farmId = farm2)
        model2.assertEventually(0, "farm 1's floor leaked to farm 2") { it.deepestFloor }
        assertEquals("Next elevator: floor 5 — 5 floors to go", model2.state.value.nextElevatorText)
        model2.setFloor(12)
        assertEquals(12, storedFloor(farm2))
        model().assertEventually(37, "farm 1 lost its floor") { it.deepestFloor }
        assertEquals(37, model.state.value.deepestFloor)
    }

    /** Android's: two steps written back to back each step from the stored floor, not from the floor last drawn. */
    @Test
    fun twoQuickStepsStepTwice() {
        val model = model()
        model.setFloor(10)
        timed {
            model.stepUp()
            model.stepUp()
        }
        assertEquals(12, storedFloor())
        model.assertEventually(12) { it.deepestFloor }
        timed {
            model.stepDown()
            model.stepDown()
            model.stepDown()
        }
        assertEquals(9, storedFloor())
    }

    /** The exit demo's figures on the shipped tables: 37 → floors 36–40, entering the frozen band. */
    @Test
    fun at37TheRealTablesShowFloors36To40AndTheNewAreaWarning() {
        val model = model(tables = REAL)
        model.setFloor(37)
        val state = model.state.value
        assertEquals(listOf("Floor 36", "Floor 37", "Floor 38", "Floor 39", "Floor 40"), state.upcoming.map { it.title })
        assertEquals("New area ahead: Frozen from floor 40", state.newAreaWarning)
        assertEquals("Copper Ore", state.upcoming.first().icons.first { it.kind == MinesFloorRow.ItemIcon.Kind.ORE }.name)
        assertTrue(state.upcoming.first().monstersText?.startsWith("Monsters: ") == true)
        // Floor 36 carries amethyst, topaz, a geode and an omni geode: gem and geode icons and their actions.
        val floor36 = state.upcoming.first()
        val gems = floor36.icons.filter { it.kind == MinesFloorRow.ItemIcon.Kind.GEM }
        val geodes = floor36.icons.filter { it.kind == MinesFloorRow.ItemIcon.Kind.GEODE }
        assertFalse("floor 36 shows no gem icon", gems.isEmpty())
        assertFalse("floor 36 shows no geode icon", geodes.isEmpty())
        val actionNames = floor36.actions.map { it.name }
        for (icon in gems + geodes) {
            assertTrue("no Open action for ${icon.name}", "Open ${icon.name}" in actionNames)
        }
        assertTrue(gems.any { it.name == "Amethyst" } && gems.any { it.name == "Topaz" })
        model.setFloor(42)
        assertEquals("41–45 stay frozen", null, model.state.value.newAreaWarning)
    }

    @Test
    fun theDangerousSwitchPersistsAndSwapsTheMonsters() {
        val model = model()
        model.setFloor(1)
        assertEquals(listOf("Normal Earth"), model.state.value.upcoming.first().monsters.map { it.name })
        timed { model.setDangerousMode(true) }
        model.assertEventually(listOf("Dangerous Earth")) { it.upcoming.first().monsters.map { m -> m.name } }
        assertEquals(
            "true",
            timed { store.slots(farm, CaveGuideDomains.MINES, MinesProgress.DANGEROUS_MODE_ID).textValue },
        )
        assertTrue(model.state.value.dangerousMode)
    }

    @Test
    fun theGearCardShowsTheBestBuyNowAndTheNextUnlock() {
        // iOS `names: { $0.rawValue }`: an empty item graph, so every name is the raw id.
        val model = model(tables = fixtureTables(items = emptyList()))
        model.setFloor(37)
        val weapon = model.state.value.gear.first()
        assertEquals("Weapon: (G)mid-sword", weapon.title)
        assertEquals("the line's item is the best buy now, not the next unlock", "(G)mid-sword", weapon.itemId)
        assertEquals("Next unlocks at floor 45: (G)deep-sword", weapon.subtitle)
        assertEquals(
            "weapon, boots, ring",
            listOf(GuildShopCategory.WEAPON, GuildShopCategory.BOOTS, GuildShopCategory.RING),
            model.state.value.gear.map { it.category },
        )
        model.setFloor(120)
        assertEquals("Nothing more to unlock", model.state.value.gear.first().subtitle)
    }

    // Closed banner (the simulator AC's model half)

    @Test
    fun theClosedBannerShowsBeforeTheOpenDateOnly() {
        timed { store.updateContext(farm) { it.copy(season = Season.SPRING, day = 4, year = 1) } }
        val model = model()
        model.assertEventually("The Mines open on Spring 5, Year 1") { it.closedBanner }
        // Android's: each model reads its own farm's date. Farm 2, past the open date, shows no banner; farm 1's stays.
        val farm2 = timed { store.createFarm("B", FarmType.Standard) }
        timed { store.updateContext(farm2) { it.copy(season = Season.SUMMER, day = 1, year = 1) } }
        model(farmId = farm2).assertEventually(null, "farm 2 read another farm's date") { it.closedBanner }
        model.assertEventually("The Mines open on Spring 5, Year 1", "farm 1 read farm 2's date") { it.closedBanner }
        timed { store.advanceDay(farm) }
        model.assertEventually(null, "the banner stayed after the open date (the model follows the day advance)") {
            it.closedBanner
        }
    }

    // AC4: icons open the item, monster names call showMonster

    @Test
    fun anOreIconOpensItsItemAndAMonsterNameCallsShowMonster() {
        val model = model()
        model.setFloor(1)
        val row = model.state.value.upcoming.first()
        val ore = checkNotNull(row.actions.firstOrNull { it.name == "Open Copper Ore" })
        model.perform(ore)
        assertEquals(listOf(MinesFixtures.COPPER), opened.toList())
        val monster = checkNotNull(row.actions.firstOrNull { it.name == "Show Normal Earth" })
        model.perform(monster)
        assertEquals(listOf("normal-earth"), shown.toList())
    }

    @Test
    fun withoutShowMonsterMonsterNamesArePlainText() {
        val model = model(showsMonsters = false)
        model.setFloor(1)
        val row = model.state.value.upcoming.first()
        assertFalse(row.monstersOpen)
        assertFalse(model.monstersOpen)
        assertEquals("no Show action without showMonster", listOf("Open Copper Ore"), row.actions.map { it.name })
        assertEquals("Monsters: Normal Earth", row.monstersText)
        model.showMonster("normal-earth")
        assertEquals(emptyList<String>(), shown.toList())
    }

    /** The model half of iOS `testANextFloorRowIsOneElementWithACustomActionPerIconAndMonster`. */
    @Test
    fun aNextFloorRowCarriesAnActionPerIconAndMonster() {
        val model = model()
        model.setFloor(9)
        val row = model.state.value.upcoming.first()
        assertEquals(6, row.floor)
        val reward = checkNotNull(model.state.value.upcoming.firstOrNull { it.floor == 10 })
        assertEquals("a treasure marker is an item action", listOf("Open (T)10"), reward.actions.map { it.name })
        assertEquals(listOf("Open Copper Ore", "Show Normal Earth"), row.actions.map { it.name })
        assertEquals(
            "Floor 6, Earth · Theme 0 · Reached, Ores: Copper Ore, Monsters: Normal Earth",
            row.accessibilityLabel,
        )
    }

    /** The title half of iOS `testTheFourBrowseRowsOpenTheirOwnScreens` (the pushes are ASV-569's). */
    @Test
    fun theFourBrowseRowsAreTheirScreensTitles() {
        assertEquals(
            listOf("Floor browser", "Treasure", "Resource finder", "Prep checklist"),
            MinesHomeModel.BROWSE_ROWS.map { it.title },
        )
        assertEquals(
            listOf(
                MinesHomeModel.Destination.FLOOR_BROWSER, MinesHomeModel.Destination.TREASURE,
                MinesHomeModel.Destination.RESOURCE_FINDER, MinesHomeModel.Destination.PREP,
            ),
            MinesHomeModel.BROWSE_ROWS.map { it.destination },
        )
        assertEquals("The Mines", MinesHomeModel.SCREEN_NAME)
        assertNotNull(model().state)
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val REAL: CaveGuideTables by lazy { runBlocking { CaveGuideTables.of(GuideDataTestFiles.guideData()) } }

        /** iOS `MinesScreenTests.names`. */
        val NAMES: List<Pair<String, String>> = listOf(
            MinesFixtures.COPPER to "Copper Ore", MinesFixtures.IRON to "Iron Ore", MinesFixtures.QUARTZ to "Quartz",
        )

        /** iOS `MinesScreenTests.monsters`: a normal and a dangerous monster per band. */
        val MONSTERS: List<MonsterRow> = listOf("earth", "frozen", "lava").flatMap { band ->
            val name = band.replaceFirstChar { it.uppercaseChar() }
            listOf("normal-$band" to "Normal $name", "dangerous-$band" to "Dangerous $name").map { (id, monster) ->
                MonsterRow(
                    id = id, name = monster, inGameOrder = 0, hp = 1, damage = 1, xp = 1, description = "",
                    eradicationGroupId = null, locations = emptyList(), drops = emptyList(),
                )
            }
        }

        fun fixtureTables(items: List<Pair<String, String>> = NAMES): CaveGuideTables = CaveGuideTables(
            mines = MinesTables(MinesFixtures.floors, MinesFixtures.guild, prep = emptyList(), rules = MinesFixtures.rules),
            caveAreas = CaveAreaTables(
                skullCavernRules = null, qiFloorTargets = emptyList(), skullCavernPlannerConstants = null,
                volcanoFloors = emptyList(), volcanoDwarfShop = emptyList(), forgeEnchantments = emptyList(),
                caveSecretAreas = emptyList(),
            ),
            monsters = MONSTERS,
            items = ItemGraph(
                items.map { (id, name) ->
                    ItemRow(id, name, null, null, QualityPrices(null, null, null, null), emptyList(), emptyList())
                },
                giftTastes = emptyList(), bundles = emptyList(), recipes = emptyList(), museum = emptyList(),
            ),
        )
    }
}
