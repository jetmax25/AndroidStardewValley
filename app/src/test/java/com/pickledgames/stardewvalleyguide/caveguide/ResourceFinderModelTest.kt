package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.monsters.MonsterDrop
import com.pickledgames.stardewvalleyguide.monsters.MonsterDropCondition
import com.pickledgames.stardewvalleyguide.monsters.MonsterRow
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.withTimeout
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
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ASV-567: [ResourceFinderModel] over a Room [FarmStore] and [MinesFixtures] (or the bundled tables where a figure
 * is the shipped content's). Ports the seven finder cases of iOS `MinesFinderPrepScreenTests`
 * (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesFinderPrepScreenTests.swift:100-261` at `034ccf35`) by
 * name, with its fixture monsters and names (`:31-81`). `testTheDeepLinkOpensTheFinderOnTheItem` is not ported: iOS's
 * AppShell never calls `makeResourceFinder(itemId:)`. iOS sets the field and calls `reload()`; here the field and the
 * pick are the screen's inputs ([ResourceFinderModel.setSearch], [ResourceFinderModel.select]) and the state follows
 * the store's flow, so each step waits for the next emitted state.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ResourceFinderModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("resource-finder-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm: Long = timed { store.createFarm("A", FarmType.Standard) }

    /** The items the header asked the host to open, in order (iOS `opened`). */
    private val opened: MutableList<String> = CopyOnWriteArrayList()

    /** The monsters the drop names asked the host to show, in order (iOS `shown`). */
    private val shown: MutableList<String> = CopyOnWriteArrayList()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun finder(
        tables: CaveGuideTables = fixtureTables(),
        showsMonsters: Boolean = true,
        scope: CoroutineScope = room.scope(Dispatchers.Default),
        initialSearch: String = "",
        initialSelection: String? = null,
    ) = ResourceFinderModel(
        tables = tables,
        store = store,
        farmId = farm,
        scope = scope,
        openItem = { opened += it },
        showMonster = if (showsMonsters) ({ shown += it }) else null,
        initialSearch = initialSearch,
        initialSelection = initialSelection,
    )

    /** Waits (bounded) until the loaded state satisfies [predicate], and returns it. */
    private fun ResourceFinderModel.await(
        message: String = "",
        predicate: (ResourceFinderState) -> Boolean = { true },
    ): ResourceFinderState {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val value = state.value
            if (value.isLoaded && predicate(value)) return value
            if (System.currentTimeMillis() >= end) fail("$message: $value")
            Thread.sleep(10)
        }
    }

    /** iOS `finder.search = text`: the field changes, then the state shows it. */
    private fun ResourceFinderModel.type(text: String): ResourceFinderState {
        setSearch(text)
        return await("search $text") { it.search == text }
    }

    /** iOS `finder.select(id)`: the pick, then the state shows its selection. */
    private fun ResourceFinderModel.pick(itemId: String): ResourceFinderModel.Selection {
        select(itemId)
        return checkNotNull(await("select $itemId") { it.selection?.itemId == itemId }.selection)
    }

    /** iOS `store.setValue(.mines, id: "deepestFloor", floor)`: the persisted names, as literals. */
    private fun storeDeepestFloor(floor: Int) = timed { store.setValue(farm, "mines", "deepestFloor", floor) }

    // AC1: "gold", Gold Ore's ore-node range and its reachability (real tables)

    @Test
    fun searchingGoldShowsGoldOreAndGoldOresOreNodeRangeFollowsTheDeepestFloor() {
        val goldOre = "(O)384"
        val goldBar = "(O)336"
        val firstGoldFloor = REAL.mines.floors.filter { goldOre in it.ores }.minOfOrNull { it.floor }
        assertNotNull("ASV-560 records a first gold floor", firstGoldFloor)
        firstGoldFloor!!
        val finder = finder(tables = REAL)
        assertTrue("an empty field shows no results", finder.await().results.isEmpty())

        val searched = finder.type("gold")
        assertTrue(searched.showsResults)
        val shownNames = searched.results.map { it.name }
        assertTrue("results: $shownNames", shownNames.contains("Gold Ore"))
        val goldBarHasHits = MinesResourceIndex(REAL.mines.floors, REAL.monsters).hits(goldBar).isNotEmpty()
        assertEquals("Gold Bar is listed exactly when it has a hit", goldBarHasHits, shownNames.contains("Gold Bar"))
        // iOS SVG-498 (verify-ui r1 F10): read off the shipped tables rather than the index under test. No Mines floor
        // lists Gold Bar as ore, gem, geode, forage or chest, but Mines monsters drop it on the normal (not Dangerous)
        // lists (Dust Sprite 0.1%, Shadow Brute and Shadow Shaman 1%, Squid Kid 5%): an item only monsters drop stays
        // searchable.
        assertTrue("Mines monsters drop Gold Bar: $shownNames", shownNames.contains("Gold Bar"))
        assertTrue(searched.results.all { it.name.contains("gold", ignoreCase = true) })

        storeDeepestFloor(firstGoldFloor - 1)
        finder.select(goldOre)
        val elevator = REAL.mines.floors.filter { it.isElevatorStop && it.floor <= firstGoldFloor }.maxOf { it.floor }
        val before = finder.await("not yet at the first gold floor") { s ->
            s.selection?.itemId == goldOre &&
                s.selection?.floors?.firstOrNull { it.kind == MinesResourceIndex.Kind.ORE_NODE }?.statusText ==
                "Reach floor $firstGoldFloor first"
        }
        assertFalse("picking an item replaces the results with its floors", before.showsResults)
        val selection = checkNotNull(before.selection)
        assertEquals("Gold Ore", selection.name)
        val ore = checkNotNull(selection.floors.firstOrNull { it.kind == MinesResourceIndex.Kind.ORE_NODE })
        assertEquals("Ore node", ore.title)
        assertTrue(ore.floorsText, ore.floorsText.startsWith("Floors $firstGoldFloor–"))
        assertEquals("Reach floor $firstGoldFloor first", ore.statusText)
        assertEquals("Nearest elevator: floor $elevator", ore.elevatorText)
        assertTrue("ghosts drop Gold Ore in the Mines", selection.showsMonsterDrops)

        storeDeepestFloor(firstGoldFloor)
        val at = finder.await("at the first gold floor") { s ->
            val status = s.selection?.floors?.firstOrNull { it.kind == MinesResourceIndex.Kind.ORE_NODE }?.statusText
            status != null && status != ore.statusText
        }
        assertEquals(
            "Reachable now",
            at.selection?.floors?.firstOrNull { it.kind == MinesResourceIndex.Kind.ORE_NODE }?.statusText,
        )
    }

    /** Every hit kind but monster drops has its own "Best floors" line, by lowest floor. */
    @Test
    fun eachHitKindHasItsOwnBestFloorsLine() {
        val item = "(O)66"
        fun floor(
            number: Int,
            ores: List<String> = emptyList(),
            gems: List<String> = emptyList(),
            geodes: List<String> = emptyList(),
            forage: List<String> = emptyList(),
            treasure: String? = null,
        ) = MineFloor(
            id = "floor-$number", floor = number, band = MineBand.EARTH, subTheme = null,
            isElevatorStop = number % 5 == 0,
            ores = ores, gems = gems, geodes = geodes, forage = forage, monsterIds = emptyList(),
            dangerousMonsterIds = emptyList(), possibleSpecialFloors = emptyList(),
            treasure = treasure?.let { MineTreasure(it, null) }, note = null,
        )
        val floors = listOf(
            floor(1, ores = listOf(item)), floor(2, gems = listOf(item)), floor(3, geodes = listOf(item)),
            floor(4, forage = listOf(item)), floor(5), floor(10, treasure = item),
        )
        storeDeepestFloor(3)
        val finder = finder(tables = fixtureTables(floors = floors))
        finder.select(item)
        val lines = checkNotNull(
            finder.await { s ->
                s.selection?.itemId == item && s.selection?.floors?.firstOrNull()?.statusText == "Reachable now"
            }.selection,
        ).floors
        assertEquals(listOf("Ore node", "Gem node", "Geode", "Forage", "Treasure chest"), lines.map { it.title })
        assertEquals(listOf("Floor 1", "Floor 2", "Floor 3", "Floor 4", "Floor 10"), lines.map { it.floorsText })
        assertEquals(
            listOf("Reachable now", "Reachable now", "Reachable now", "Reach floor 4 first", "Reach floor 10 first"),
            lines.map { it.statusText },
        )
        assertEquals("Floor 10 · Reach floor 10 first · Nearest elevator: floor 10", lines.last().subtitle)
        assertEquals("Nearest elevator: the entrance", lines.first().elevatorText)
        assertEquals(false, finder.state.value.selection?.showsMonsterDrops)
    }

    // AC2: the monster-drop section

    @Test
    fun monsterDropsListExactlyTheDroppingMonstersAndHideWhenNoneDo() {
        val finder = finder()
        val selection = finder.pick(SLIME_GOO)
        assertEquals(listOf("Normal Frozen", "Normal Lava"), selection.drops.map { it.monsterName })
        assertTrue(selection.showsMonsterDrops)
        assertTrue("Slime is on no floor", selection.floors.isEmpty())
        assertEquals("Floors 41–49, 51–59, 61–69, 71–79 · 20%", selection.drops.first().subtitle)
        assertEquals("0.5%", selection.drops.last().chanceText)

        finder.showMonster(selection.drops.first().monsterId)
        assertEquals(listOf("normal-frozen"), shown.toList())

        val copper = finder.pick(MinesFixtures.COPPER)
        assertEquals(emptyList<ResourceFinderModel.DropLine>(), copper.drops)
        assertEquals("no monster drops Copper Ore: the section is hidden", false, copper.showsMonsterDrops)
    }

    // AC3: quick chips

    @Test
    fun quickChipsShowOnlyItemsWithAHit() {
        val finder = finder()
        // Of the eight chip items only copper, iron and quartz are in the fixture's floors.
        assertEquals(listOf("Copper Ore", "Iron Ore", "Quartz"), finder.await().chips.map { it.name })
        assertEquals(8, ResourceFinderModel.CHIP_ITEM_IDS.size)

        val real = finder(tables = REAL)
        val chips = real.await().chips
        assertEquals(
            "every chip item has a hit in the shipped tables (Coal from monster drops)",
            listOf("Copper Ore", "Iron Ore", "Gold Ore", "Coal", "Quartz", "Amethyst", "Frozen Tear", "Diamond"),
            chips.map { it.name },
        )

        assertEquals("Gold Ore", real.pick(chips.first { it.name == "Gold Ore" }.itemId).name)
    }

    // Gate AC: Dangerous mode rebuilds the index

    @Test
    fun togglingDangerousModeRebuildsTheIndex() {
        val finder = finder()
        val normal = finder.pick(SLIME_GOO)
        assertEquals(listOf("Normal Frozen", "Normal Lava"), normal.drops.map { it.monsterName })
        assertEquals("Floors 41–49, 51–59, 61–69, 71–79", normal.drops.first().floorsText)

        // The switch lives on the Mines home; the finder follows the store (no reload call).
        val home = MinesHomeModel(fixtureTables(), store, farm, room.scope(Dispatchers.Default), openItem = {})
        timed { home.setDangerousMode(true) }
        val dangerous = finder.await("the finder did not follow the switch") { it.dangerousMode }
        assertEquals(listOf("Dangerous Earth"), dangerous.selection?.drops?.map { it.monsterName })
        assertEquals("Floors 1–9, 11–19, 21–29, 31–39", dangerous.selection?.drops?.first()?.floorsText)

        timed { home.setDangerousMode(false) }
        val back = finder.await("the finder did not follow the switch back") { !it.dangerousMode }
        assertEquals(listOf("Normal Frozen", "Normal Lava"), back.selection?.drops?.map { it.monsterName })
    }

    // Gate AC: conditional drops carry their note

    @Test
    fun aConditionalDropShowsItsNoteAndAnUnconditionalOneNone() {
        val finder = finder()
        val quest = finder.pick(ECTOPLASM).drops.first()
        assertEquals("Only while the quest \"A Curious Substance\" is active", quest.conditionNote)
        assertEquals(
            "Floors 41–49, 51–59, 61–69, 71–79 · 9.5% · Only while the quest \"A Curious Substance\" is active",
            quest.subtitle,
        )
        assertEquals(emptyList<String>(), finder.pick(SLIME_GOO).drops.mapNotNull { it.conditionNote })

        // The shipped tables: Ectoplasm on a ghost carries iOS SVG-494's note; Gold Ore from one does not.
        val real = finder(tables = REAL)
        val ghost = checkNotNull(real.pick(ECTOPLASM).drops.firstOrNull { it.monsterId == "ghost" })
        assertEquals("Only while the quest \"A Curious Substance\" is active", ghost.conditionNote)
        assertTrue(ghost.subtitle.endsWith("· Only while the quest \"A Curious Substance\" is active"))
        val gold = checkNotNull(real.pick("(O)384").drops.firstOrNull { it.monsterId == "ghost" })
        assertNull(gold.conditionNote)
        assertFalse(gold.subtitle.contains("Only"))
    }

    // Finder: header, typing

    @Test
    fun theHeaderOpensTheItemAndTypingClearsThePick() {
        val finder = finder()
        finder.openItem(finder.pick(MinesFixtures.IRON).itemId)
        assertEquals(listOf(MinesFixtures.IRON), opened.toList())
        val typed = finder.type("zzz")
        assertNull(typed.selection)
        assertNull("typing cleared the pick the screen saves", typed.selectedItemId)
        assertEquals("No results for “zzz”", typed.noResultsMessage)
        val cleared = finder.type("")
        assertNull(cleared.noResultsMessage)
        assertFalse(cleared.showsResults)
    }

    // Android-only

    /**
     * LANES rule 6: until the farm's Mines rows are read the state is not loaded and lists nothing (the screen draws
     * its header alone); once read, the screen's saved field and pick come back as it gave them.
     */
    @Test
    fun theStateIsNotLoadedUntilTheFarmIsReadAndRestoresTheSavedInputs() {
        val held = CoroutineScope(StandardTestDispatcher())
        try {
            val waiting = finder(scope = held, initialSearch = "ore", initialSelection = MinesFixtures.IRON).state.value
            assertFalse(waiting.isLoaded)
            assertEquals(emptyList<ResourceFinderModel.Chip>(), waiting.chips)
            assertEquals(emptyList<MinesResourceIndex.Item>(), waiting.results)
            assertNull(waiting.selection)
            val searching = finder(scope = held, initialSearch = "ore").state.value
            assertFalse("results drawn before the farm is read", searching.showsResults)
        } finally {
            held.cancel()
        }

        val model = finder(initialSearch = "ore", initialSelection = MinesFixtures.IRON)
        val restored = model.await()
        assertEquals("ore", restored.search)
        assertEquals(MinesFixtures.IRON, restored.selectedItemId)
        assertEquals("Iron Ore", restored.selection?.name)
        assertEquals(listOf("Copper Ore", "Iron Ore"), restored.results.map { it.name })
        assertFalse("a pick hides the results", restored.showsResults)
        assertEquals("Resource finder", ResourceFinderModel.SCREEN_NAME)
        assertEquals("I need…", ResourceFinderModel.PLACEHOLDER)

        // iOS `guard search != oldValue`: the same search again keeps the restored pick.
        model.setSearch("ore")
        // A second, visible change of the field: the state then carries both inputs.
        model.setSearch("ore ")
        val same = model.await("the field never showed the second change") { it.search == "ore " }
        assertEquals("the same search cleared the pick", MinesFixtures.IRON, same.selectedItemId)
    }

    /** Android's (review of #361): the search compares trimmed, as iOS's `StardewListSearch.text`; "gold " is "gold". */
    @Test
    fun aTrailingSpaceIsTheSameSearchAndKeepsThePick() {
        val finder = finder()
        finder.type("gold")
        finder.pick(MinesFixtures.IRON)
        val spaced = finder.type("gold ")
        assertEquals("a trailing space cleared the pick", MinesFixtures.IRON, spaced.selectedItemId)
        assertEquals("Iron Ore", spaced.selection?.name)
    }

    /** Android's (review of #361): only a non-empty field clears the pick. */
    @Test
    fun onlyANonEmptyFieldClearsThePick() {
        val finder = finder()
        finder.pick(MinesFixtures.IRON)
        assertEquals(MinesFixtures.IRON, finder.type("").selectedItemId)
        assertEquals(MinesFixtures.IRON, finder.type("  ").selectedItemId)
        assertNull("a non-empty field did not clear the pick", finder.type("x").selectedItemId)
        finder.pick(MinesFixtures.IRON)
        assertEquals("emptying the field cleared the pick", MinesFixtures.IRON, finder.type("").selectedItemId)
    }

    /** Without `showMonster`, drop names are plain text and a tap does nothing (iOS's optional `showMonster`). */
    @Test
    fun withoutShowMonsterDropNamesDoNotOpen() {
        val finder = finder(showsMonsters = false)
        val drops = finder.pick(SLIME_GOO).drops
        assertEquals(listOf(false, false), drops.map { it.opens })
        assertFalse(finder.monstersOpen)
        finder.showMonster("normal-frozen")
        assertEquals(emptyList<String>(), shown.toList())
        assertEquals(listOf(true, true), finder(showsMonsters = true).pick(SLIME_GOO).drops.map { it.opens })
    }

    @Test
    fun percentIsPrintfG() {
        assertEquals("12%", ResourceFinderModel.percent(12.0))
        assertEquals("0.5%", ResourceFinderModel.percent(0.5))
        assertEquals("9.5%", ResourceFinderModel.percent(9.5))
        assertEquals("0.1%", ResourceFinderModel.percent(0.1))
        assertEquals("33.3333%", ResourceFinderModel.percent(33.333333))
        // C's `%g` past the plain range, and a tie in the exact binary value rounded half-even as printf does.
        assertEquals("1e-05%", ResourceFinderModel.percent(0.00001))
        assertEquals("1.23457e+06%", ResourceFinderModel.percent(1234567.0))
        assertEquals("1.23456e+06%", ResourceFinderModel.percent(1234565.0))
        assertEquals("100%", ResourceFinderModel.percent(100.0))
        assertEquals("0%", ResourceFinderModel.percent(0.0))
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** Dropped by monsters only, never found on a floor. */
        const val SLIME_GOO = "(O)766"

        /** Dropped on a quest only (iOS SVG-494's shape). */
        const val ECTOPLASM = "(O)875"

        val REAL: CaveGuideTables by lazy { runBlocking { CaveGuideTables.of(GuideDataTestFiles.guideData()) } }

        /** iOS `MinesFinderPrepScreenTests.names`. */
        val NAMES: List<Pair<String, String>> = listOf(
            MinesFixtures.COPPER to "Copper Ore", MinesFixtures.IRON to "Iron Ore", MinesFixtures.QUARTZ to "Quartz",
            "(O)384" to "Gold Ore", "(O)382" to "Coal", "(O)66" to "Amethyst", "(O)84" to "Frozen Tear",
            "(O)72" to "Diamond", SLIME_GOO to "Slime", ECTOPLASM to "Ectoplasm", "(O)1" to "Bread", "(O)2" to "Salad",
            "(O)3" to "Cherry Bomb",
        )

        fun monster(id: String, name: String, drops: List<MonsterDrop> = emptyList()) = MonsterRow(
            id = id, name = name, inGameOrder = 0, hp = 1, damage = 1, xp = 1, description = "",
            eradicationGroupId = null, locations = emptyList(), drops = drops,
        )

        /**
         * iOS `MinesFinderPrepScreenTests.monsters`. Normal floors: the frozen and lava monsters drop Slime; the frozen
         * one also drops Ectoplasm on a quest. Dangerous floors: only the earth monster drops Slime.
         */
        val MONSTERS: List<MonsterRow> = listOf(
            monster("normal-earth", "Normal Earth"),
            monster(
                "normal-frozen", "Normal Frozen",
                drops = listOf(
                    MonsterDrop(itemId = SLIME_GOO, chancePercent = 20.0),
                    MonsterDrop(
                        itemId = ECTOPLASM, chancePercent = 9.5, condition = MonsterDropCondition.QUEST,
                        conditionNote = "Only while the quest \"A Curious Substance\" is active",
                    ),
                ),
            ),
            monster("normal-lava", "Normal Lava", drops = listOf(MonsterDrop(itemId = SLIME_GOO, chancePercent = 0.5))),
            monster(
                "dangerous-earth", "Dangerous Earth",
                drops = listOf(MonsterDrop(itemId = SLIME_GOO, chancePercent = 50.0)),
            ),
            monster("dangerous-frozen", "Dangerous Frozen"),
            monster("dangerous-lava", "Dangerous Lava"),
        )

        fun fixtureTables(floors: List<MineFloor> = MinesFixtures.floors): CaveGuideTables = CaveGuideTables(
            mines = MinesTables(floors, MinesFixtures.guild, prep = emptyList(), rules = MinesFixtures.rules),
            caveAreas = CaveAreaTables(
                skullCavernRules = null, qiFloorTargets = emptyList(), skullCavernPlannerConstants = null,
                volcanoFloors = emptyList(), volcanoDwarfShop = emptyList(), forgeEnchantments = emptyList(),
                caveSecretAreas = emptyList(),
            ),
            monsters = MONSTERS,
            items = ItemGraph(
                NAMES.map { (id, name) ->
                    ItemRow(id, name, null, null, QualityPrices(null, null, null, null), emptyList(), emptyList())
                },
                giftTastes = emptyList(), bundles = emptyList(), recipes = emptyList(), museum = emptyList(),
            ),
        )
    }
}
