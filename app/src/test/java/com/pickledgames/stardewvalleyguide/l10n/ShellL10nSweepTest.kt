package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import com.pickledgames.stardewvalleyguide.ui.assistant.AssistantTags
import com.pickledgames.stardewvalleyguide.ui.assistant.AskBubbleMetric
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.LocalProServices
import com.pickledgames.stardewvalleyguide.ui.pro.ProServices
import com.pickledgames.stardewvalleyguide.ui.shell.COMING_SOON_TAG
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterStore
import com.pickledgames.stardewvalleyguide.animals.RosterEntry
import com.pickledgames.stardewvalleyguide.crops.Planting
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCollection
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.notes.NotesStore
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.ui.crops.FruitTreePageMetric
import com.pickledgames.stardewvalleyguide.ui.crops.PlantingsMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRoutes
import com.pickledgames.stardewvalleyguide.ui.machines.ChainCalculatorMetric
import com.pickledgames.stardewvalleyguide.ui.map.MapScreenMetric
import com.pickledgames.stardewvalleyguide.ui.skills.SkillPageTags
import com.pickledgames.stardewvalleyguide.ui.villagers.HeartEventsMetric
import com.pickledgames.stardewvalleyguide.buildings.UpgradePlannerModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

/**
 * ASV-669: the whole shell, screen by screen: the Today tab's root aside (`ShellL10nTest` sweeps its states), every
 * hub, every [ShellTab.hubRows] row's screen and the fixture detail pages, in pseudo and in each of the six languages.
 *
 * Each screen is read only once something of its **body** is on screen: a bar title, a header, a search field are
 * drawn before the body loads. Two checks hold the markers to that: none may be in the bar title, and none may show while
 * the reads are held ([noMarkerShowsWhileAPageLoads]).
 * The words a screen may leave in English are named by that screen, so a translated word allowed on one page still
 * fails on another. They are guide data (never translated, D9) that is also a catalog key, or text iOS leaves English.
 *
 * Known limit, recorded in the ticket: guide words that are also catalog keys (seasons, skill names, "Community Center")
 * stay English in search rows, so search results are not walked here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class ShellL10nSweepTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    /**
     * One page: [route], its body marker and [allowed] (the English this page may show). The marker is [loaded] (words
     * only the loaded body shows, read after the pass's language is in, so `tr` gives the pass's words) or else [tag].
     * A [tag] matches by prefix, so a list's row prefix stands for "any row".
     * A [drawnWhole] page has nothing to load before its words; every other marker is proven absent while the page loads
     * ([noMarkerShowsWhileAPageLoads]).
     */
    private class Page(
        val route: String,
        val allowed: List<String>,
        val loaded: (() -> String)?,
        val tag: String? = null,
        val drawnWhole: Boolean = false,
    )

    private fun tagged(route: String, tag: String, allowed: List<String> = emptyList()) =
        Page(route, allowed, loaded = null, tag = tag)

    private fun page(route: String, loaded: String, allowed: List<String> = emptyList()) =
        Page(route, allowed, { loaded })

    private fun page(route: String, loaded: () -> String, allowed: List<String> = emptyList()) =
        Page(route, allowed, loaded)

    private val busy = AtomicInteger()

    private var farmId = 1L
    private var todoId = "held"
    private var noteId = "held"

    /**
     * A page that draws whole, with nothing to load (a menu, the new farm editor, a locked planner): the guard has
     * nothing to hold back.
     */
    private fun whole(route: String, loaded: () -> String, allowed: List<String> = emptyList()) =
        Page(route, allowed, loaded, drawnWhole = true)

    private fun whole(route: String, loaded: String) = whole(route, { loaded })

    private fun hubs(): List<Page> = ShellTab.entries.filter { it != ShellTab.Today }.map { tab ->
        Page(tab.rootRoute, emptyList(), loaded = null, tag = hubTestTag(tab), drawnWhole = true)
    }

    /** Every hub row, by its route: a new row with no entry here fails [everyHubRowHasItsPage]. */
    private fun rowPages(): Map<String, Page> = listOf(
        page("tab/Villagers/villagers", "Abigail"),
        page("tab/Villagers/gifts", "Large Milk", CATEGORIES),
        page("tab/Villagers/birthdays", "Kent", SEASONS + WEEKDAYS),
        page("tab/Villagers/events", "Abigail"),
        page("tab/Villagers/friendship", "Vincent"),
        page("tab/Checklists/communityCenter", "Prismatic Shard", SEASONS),
        page("tab/Checklists/museum", "Aquamarine"),
        page("tab/Checklists/quests", "Introductions"),
        page("tab/Checklists/secretNotes", "favourite things"),
        page("tab/Checklists/raccoon", "one of the first five"),
        page("tab/Checklists/fishing", "Anchovy", SEASONS),
        page("tab/Checklists/cooking", "Omelet"),
        whole("tab/Checklists/monsters", { tr("Monster list") }),
        page("tab/Checklists/crafting", "Wood Fence", listOf("Known from the start", "Chest", "Keg")),
        page("tab/Checklists/books", "Price Catalogue"),
        page("tab/Checklists/perfection", { tr("Perfection Categories") }),
        page("tab/Checklists/skills", { tr("Mastery") }, listOf("Farming", "Fishing", "Combat")),
        page("tab/Checklists/achievements", "Greenhorn", listOf("Artisan")),
        page("tab/Checklists/equipment", { tr("Compare weapons") }),
        // The farm type's name is a game name, English as iOS draws it (FarmSettingsView.swift:113, Farm.swift:31-37).
        page("tab/Farm/farmSettings", { tr("Remixed Bundles") }, SEASONS + "Community Center" + "Standard"),
        page("tab/Farm/farms", { "· " + tr("Current") }, listOf("Standard Farm")),
        whole("tab/Farm/saveImport", { tr("Where are my saves?") }),
        page("tab/Farm/crops", "Cactus Fruit", SEASONS),
        whole("tab/Farm/machines", { tr("Chain calculator") }),
        page("tab/Farm/animals", { tr("My animals") }),
        page("tab/Farm/buildings", "Barn"),
        page("tab/Farm/fishPonds", { tr("My ponds") }),
        page("tab/Farm/notes", { tr("Add to-do") }),
        whole("tab/Farm/goalPlanner", { tr("Unlock Pro") }),
        whole("tab/Farm/cropPlanner", { tr("Season Plan") }),
        tagged("tab/Explore/map", MapScreenMetric.SCROLL_TAG, CLOCK), // times as the game writes them, as iOS (MapFeature.swift:19)
        page("tab/Explore/island", { trc("IslandFeature", "Group by") }, listOf("Island East")),
        whole("tab/Explore/caveGuide", { tr("Secret areas") }),
        page("tab/Explore/calendar", "Egg Festival", SHORT_WEEKDAYS),
        page("tab/Explore/shops", "Adventurer's Guild", SEASONS + WEEKDAYS + CLOCK + listOf("The Mines", "Traveling Cart")),
        whole("tab/Explore/pro", "4,99 €"),
        page("tab/Explore/more", "pickledgamesinc@gmail.com", listOf("pickledgamesinc@gmail.com", "stardewvalleywiki.com")),
    ).associateBy { it.route }

    private fun encoded(value: String) = Uri.encode(value)

    private fun detailPages(): List<Page> {
        val villagers = "tab/Villagers"
        val checklists = "tab/Checklists"
        val farm = "tab/Farm"
        val explore = "tab/Explore"
        val bundle = encoded("Spring Crops Bundle")
        return listOf(
            page("$villagers/item/${encoded("(O)24")}", "Parsnip Soup", SEASONS),
            // The last part of the page to load; its time is the game's, as iOS writes it (MapFeature.swift:19).
            page("$villagers/villager/Abigail", { tr("Show on map (%@)", "9:00 AM") }, CLOCK + "Fall"),
            page("$villagers/villager/Abigail/schedule", "Pierre's General Store", SHORT_WEEKDAYS + CLOCK),
            tagged("$villagers/villager/Abigail/events", HeartEventsMetric.ROW_TAG),
            page("$villagers/children", "Newborn"),
            page("$villagers/friendship/Abigail", { tr("Dating") }),
            page("$villagers/event/1", "Salmon Dinner", listOf("Summer")),
            Page("$villagers/soon/named/Cooking", emptyList(), loaded = null, tag = COMING_SOON_TAG, drawnWhole = true),
            page("$checklists/bundle/$bundle", "Parsnip", SEASONS),
            page("$checklists/bundle-record/$bundle", "Parsnip", SEASONS),
            page("$checklists/communityCenter/shopping", "Daffodil"),
            page("$checklists/museum/${encoded("artifact:amphibian-fossil")}", "hind legs"),
            page("$checklists/museum/${encoded("lostbook:1")}", { tr("Lost Book") }),
            page("$checklists/fish/${encoded("(O)128")}", "Ginger Island Ocean", listOf("Summer", "PM", "floater", "Ocean", "not checked")),
            page("$checklists/dish/${encoded("(O)194")}", "Starter", listOf("not checked")),
            page("$checklists/crafting/${encoded("(BC)10")}", "Maple Syrup"),
            page("$checklists/crafting/materials", "Acorn"),
            page("$checklists/quest/a-dark-reagent", "void essence"),
            // On day 1 the default filters hide every order and trinket: the body is that line, under the counts.
            page("$checklists/quests/orders/town", { tr(NOTHING_MATCHES) }),
            page("$checklists/quests/orders/qi", { tr(NOTHING_MATCHES) }),
            page("$checklists/secretNote/note-1", "favourite things"),
            page("$checklists/book/animal-catalogue", "Marnie's shop"),
            page("$checklists/raccoon/1", "Clam"),
            page("$checklists/fishPonds/list/fish", "Lionfish"),
            page("$checklists/fishPonds/pond/pufferfish", "Frozen Geode"),
            page("$checklists/monsters/goals", "Green Slime"),
            page("$checklists/monsters/list", "Green Slime"),
            page("$checklists/skills/mastery", { tr("Claimed") }),
            page("$checklists/perfection/stardrops", "Mines floor 100"),
            page("$checklists/perfection/shipping", "Daffodil", SEASONS),
            page("$checklists/perfection/villagers", "Vincent"),
            page("$checklists/equipment/compare", "Rusty Sword"),
            // English as iOS draws it (FarmCreatorViewController.swift:116, Farm.swift:31-37).
            whole("$farm/farms/edit/-1", { tr("Submit") }, listOf("Standard")),
            tagged("$farm/crops/plantings", PlantingsMetric.rowTag(PLANTING)),
            page("$farm/crop/${encoded("(O)24")}", "3.75", SEASONS),
            page("$farm/crop/${encoded("(O)24")}/calculator", "Parsnip", SEASONS + "Keg"),
            page("$farm/machine/${encoded("(BC)12")}", "Coffee Bean", listOf("Keg")),
            page("$farm/machines/list", "Mayonnaise Machine", listOf("Keg")),
            tagged("$farm/machines/calculator", ChainCalculatorMetric.EMPTY_TAG),
            page("$farm/animals/roster", { tr("Add animal") }),
            page("$farm/animal/white-chicken", { tr("Products") }),
            page("$farm/animals/edit/new", "White Chicken"),
            page("$farm/upgrade/${encoded("building:coop")}", { tr("Built") }),
            page("$farm/buildings/planner", { UpgradePlannerModel.EMPTY_TEXT }),
            page("$farm/notes/notes", { tr("Add note") }, listOf(EDITED)),
            page("$farm/todo/new", { tr("Save") }),
            page("$farm/note/new", { tr("Save") }),
            whole("$farm/cropPlanner/seasonPlan", { tr("Unlock Pro") }),
            whole("$farm/cropPlanner/layout", { tr("Unlock Pro") }),
            page("$checklists/achievement/a-big-help", "Help Wanted"),
            page("$checklists/monster/green-slime", { tr("Where it spawns") }),
            tagged("$checklists/skill/farming", SkillPageTags.LEVEL, listOf("Farming")),
        ) + EquipmentCollection.entries.map {
            val route = EquipmentRoutes.list(it.raw)
            val anyRow = StardewTrackerListMetric.rowTag(it.listId, "")
            when (it) {
                EquipmentCollection.TRINKETS -> page(route, { tr(NOTHING_MATCHES) })
                EquipmentCollection.HATS -> tagged(route, anyRow, listOf("Artisan")) // a reward's achievement name
                else -> tagged(route, anyRow)
            }
        } + listOf(
            page(EquipmentRoutes.row("rusty-sword"), { tr("Where to find") }),
            page(EquipmentRoutes.item(ShellTab.Checklists, "(W)0"), { tr("Where to find") }),
            tagged("$farm/fruitTree/${encoded(TREE)}", FruitTreePageMetric.SCREEN_TAG, SEASONS),
            page("$farm/fruitTree/${encoded(TREE)}/item", "Apple"),
            page("$farm/animals/entry/$ENTRY", { tr("Products") }),
            page("$farm/animals/edit/$ENTRY", "Bessie"),
            page("$farm/farms/edit/$farmId", "Zyxwell", listOf("Standard")), // the same editor and type line
            page("$farm/todo/$todoId", "Water the crops"),
            page("$farm/note/$noteId", "Buy seeds"),
            page("$explore/festivals", "Flower Dance"),
            page("$explore/festival/luau", "Governor", listOf("9am–2pm", "Summer")),
            page("$explore/shop/carpenters-shop", "Robin", WEEKDAYS + CLOCK + "Calendar"),
            page("$explore/shops/cartItems", "Chef's Bundle"),
            whole("$explore/proSettings", { tr("Reminders") }),
            page("$explore/island/parrotUnlocks", "Island North", ISLAND_AREAS + listOf("Island Trader", "Volcano Dungeon")),
            page("$explore/island/trader", "Banana Pudding"),
            page("$explore/island/fieldOffice", "Frog"),
            page("$explore/island/journalScraps", "Opening entry"),
            page("$explore/caveGuide/mines", { tr("Next floors") }, listOf("Spring", "Geode")),
            page("$explore/caveGuide/floors", "Earth"),
            page("$explore/caveGuide/treasure", "Leather Boots", listOf("Slingshot")),
            page("$explore/caveGuide/finder", "Copper Ore"),
            page("$explore/caveGuide/prep", "Autumn's Bounty", listOf("Weapons", "Slingshot")),
            page("$explore/caveGuide/skull", "Cherry Bomb", SKULL_BREAKDOWN),
            page("$explore/caveGuide/volcano", "Copper Ore"),
            page("$explore/caveGuide/forge", "Artful"),
            page("$explore/caveGuide/secretAreas", "Quarry Mine", listOf("Skull Cavern", "Volcano Dungeon")),
            page("$explore/caveGuide/floor/mines/5", "Amethyst", listOf("Geode")),
        )
    }

    private fun pages(): List<Page> = hubs() + rowPages().values + detailPages()

    @Test
    fun everyHubRowHasItsPage() {
        val routes = ShellTab.entries.flatMap { tab -> tab.hubRows.indices.map { tab.hubRowRoute(it) } }
        assertEquals("name each new hub row's screen in rowPages", routes.toSet(), rowPages().keys)
    }

    @Test fun pseudo() = walk("pseudo")

    @Test fun spanish() = walk("es")

    @Test fun portuguese() = walk("pt-BR")

    @Test fun german() = walk("de")

    @Test fun french() = walk("fr")

    @Test fun chinese() = walk("zh-Hans")

    @Test fun japanese() = walk("ja")

    /** ASV-682: the chat the bubble opens over the shell, in pseudo and in German. */
    @Test
    fun theAssistantSheet_pseudo() = assistant(pseudo = true)

    @Test
    fun theAssistantSheet_german() = assistant(pseudo = false)

    private fun assistant(pseudo: Boolean) {
        if (pseudo) L10n.use("en", null) else L10nTestAssets.use("de")
        L10n.pseudo = pseudo
        L10n.clearMisses()
        compose.shell(GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), counted(Dispatchers.IO)), counted(room.io), room.db)
        compose.onNodeWithTag(AskBubbleMetric.TAG).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(AssistantTags.ROOT).assertExists()
        val sweep = L10nSweep(compose, "sweepshell", "component", "assistant", seeded = listOf(FARM))
        if (pseudo) sweep.assertAllTranslated() else sweep.assertNoMisses()
    }

    /**
     * The guard on the markers: with every read held (the guide data, the farm store and the database never get their
     * thread), no page's marker may be on screen. A marker that shows then is in the bar title, a header or a loading row, and the
     * sweep would read the page before its body. [Page.drawnWhole] pages load nothing and are not asked.
     *
     * The absence proves nothing on a page that composed nothing, so each page must also show it is up: by its bar
     * title, or, for the [NO_BAR_UNTIL_LOADED] details, by a read it asked for.
     */
    @Test
    fun noMarkerShowsWhileAPageLoads() {
        L10n.use("en", null)
        val asked = AtomicInteger()
        val held = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                asked.incrementAndGet()
            }
        }
        // A database whose queries never run: what a page reads from it stays unread, however fast the machine.
        val unread = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { asked.incrementAndGet() }
            .setTransactionExecutor { asked.incrementAndGet() }
            .build()
        val controller =
            compose.shell(GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), held), held, unread)
        val early = mutableListOf<String>()
        val notUp = mutableListOf<String>()
        for (page in pages().filterNot { it.drawnWhole }) {
            // Back on the start route and idle first, so a read of the page being left is not counted for this one.
            compose.runOnUiThread { controller().popBackStack(controller().graph.findStartDestination().id, false) }
            compose.waitForIdle()
            val before = asked.get()
            open(controller(), page)
            compose.waitForIdle()
            val up = if (page.route in NO_BAR_UNTIL_LOADED) asked.get() > before else barTitles().isNotEmpty()
            if (!up) notUp += page.route
            if (isLoaded(L10nSweep(compose), page)) early += page.route
        }
        assertEquals("these pages show no sign of being up, so their markers prove nothing", emptyList<String>(), notUp)
        assertEquals("these markers show before the body loads", emptyList<String>(), early)
    }

    /** Draws the shell once in [language] and reads every page; all the pages' faults are reported together. */
    private fun walk(language: String) {
        val pseudo = language == "pseudo"
        if (pseudo) L10n.use("en", null) else L10nTestAssets.use(language)
        L10n.pseudo = pseudo

        val guide = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), counted(Dispatchers.IO))
        val controller = compose.shell(guide, counted(room.io), room.db)

        val faults = mutableListOf<String>()
        for (page in pages()) {
            L10n.clearMisses()
            open(controller(), page)
            val sweep = L10nSweep(
                compose, "sweepshell", "component",
                seeded = listOf(FARM, "4,99 €", "Water the crops", "Buy seeds", "Bessie") + page.allowed,
            )
            try {
                compose.waitUntil(TIMEOUT) { isLoaded(sweep, page) }
                settle(sweep)
                // A bar title is up before the body is: a marker it holds proves nothing.
                page.loaded?.let { loaded ->
                    val marker = plain(loaded())
                    assertTrue("the marker \"$marker\" is in the bar title", barTitles().none { marker in plain(it) })
                }
                if (pseudo) sweep.assertAllTranslated() else sweep.assertNoMisses()
            } catch (fault: Throwable) {
                faults += "${page.route}: ${fault.message}${if (fault is AssertionError) "" else " " + sweep.texts().take(30)}"
            }
        }
        assertTrue(faults.joinToString("\n"), faults.isEmpty())
    }

    /** [inner], counting the work it has not finished in [busy]. */
    private fun counted(inner: CoroutineDispatcher) = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            busy.incrementAndGet()
            inner.dispatch(context) {
                try {
                    block.run()
                } finally {
                    busy.decrementAndGet()
                }
            }
        }
    }

    /**
     * Waits for the rest of the page: a part that loads after the marker (a map link, a second read) is read too. The
     * page has settled when no read is running and three looks in a row show the same words.
     */
    private fun settle(sweep: L10nSweep) {
        var last = emptyList<String>()
        var same = 0
        compose.waitUntil(TIMEOUT) {
            val now = sweep.texts()
            same = if (busy.get() == 0 && now == last) same + 1 else 0
            last = now
            same >= SETTLED
        }
    }

    /** The whole shell over one fixture farm, reading through [guide] and [io]; the result is its navigation. */
    private fun ComposeContentTestRule.shell(
        guide: GuideData,
        io: CoroutineDispatcher,
        db: StardewDatabase,
    ): () -> NavHostController {
        val preferences = context.getSharedPreferences("shell-sweep-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, io)
        db.getFarmDao().insertFarm(Farm(FARM, FarmType.Standard))
        // The held database reads nothing, so it needs no records: its pages are asked for by made-up ids.
        if (db === room.db) seed(store)
        val name = farmDisplayName(FARM)
        val environment =
            buildTestShellEnvironment(guide, store, FeedbackComposer(NoMail), MutableStateFlow(name), null, MutableStateFlow(ProgressScope.HOST))
        val pro = ProServices(FakeProPurchases(), MutableStateFlow(false))
        lateinit var controller: NavHostController
        setContent {
            controller = rememberNavController()
            StardewTheme(darkTheme = false) {
                WithShellEnvironment(environment) {
                    CompositionLocalProvider(LocalProServices provides pro) {
                        StardewShell(farmName = name, startTab = ShellTab.Today, navController = controller, todayRoot = {})
                    }
                }
            }
        }
        waitForIdle()
        return { controller }
    }

    /** One record of each kind the pages of existing records and the planting row need. */
    private fun seed(store: FarmStore) = runBlocking {
        farmId = checkNotNull(store.currentFarm().first()).id
        todoId = checkNotNull(TodoStore(store, farmId, today = { 12 }).add("Water the crops", dueDay = 3)).id
        noteId = checkNotNull(NotesStore(store, farmId, now = { Instant.parse("2026-01-05T12:00:00Z") }).add("Buy seeds")).id
        AnimalRosterStore(store).add(farmId, RosterEntry(ENTRY, RosterEntry.Kind.ANIMAL, "white-chicken", "Bessie", 1))
        PlantingsStore(store).add(
            farmId,
            Planting(
                id = PLANTING,
                cropItemId = "(O)24",
                plantedOn = Planting.PlantedOn(FarmDate(1, Season.SPRING, 1)),
                modifiers = Planting.Modifiers(null, agriculturist = false, paddyNearWater = false),
                location = FarmLocation.OUTDOOR.raw,
                quantity = 3,
            ),
        )
    }

    private fun open(controller: NavHostController, page: Page) = compose.runOnUiThread {
        controller.navigate(page.route) { popUpTo(controller.graph.findStartDestination().id) }
    }

    /** Whether [page]'s body is up. The pseudo pass's brackets are taken out, so a counted or formatted line matches. */
    private fun isLoaded(sweep: L10nSweep, page: Page): Boolean {
        val words = page.loaded?.invoke()?.let(::plain)
            ?: return compose.onAllNodes(hasTagPrefix(page.tag!!)).fetchSemanticsNodes().isNotEmpty()
        return sweep.texts().any { words in plain(it) }
    }

    private fun plain(text: String) = text.replace("⟦", "").replace("⟧", "")

    /**
     * What the bar says: the screen's topmost heading that is spoken as one string and has no text of its own
     * (`StardewBarTitle`; a plank lower down is built the same way, and is body).
     */
    private fun barTitles(): List<String> = compose
        .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .filter { it.config.getOrNull(SemanticsProperties.Text) == null }
        .minByOrNull { it.boundsInRoot.top }
        ?.config?.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private fun hasTagPrefix(prefix: String) = SemanticsMatcher("tag $prefix…") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    private companion object {
        const val TIMEOUT = 15_000L
        const val SETTLED = 3

        const val PLANTING = "P1"
        const val NOTHING_MATCHES = "Nothing matches these filters — clear filters?"

        /** The seeded note's date, a real date in the device's own format. */
        const val EDITED = "Jan 5, 2026"
        const val ENTRY = "E1"
        const val TREE = "(O)613"

        /** The details that draw no bar until their row is found, so a read they ask for is what shows they are up. */
        val NO_BAR_UNTIL_LOADED = setOf(
            "tab/Villagers/item/(O)24",
            "tab/Villagers/event/1",
            "tab/Checklists/museum/artifact%3Aamphibian-fossil",
            "tab/Checklists/museum/lostbook%3A1",
            "tab/Checklists/fish/(O)128",
            "tab/Checklists/dish/(O)194",
            "tab/Checklists/crafting/(BC)10",
            "tab/Checklists/quest/a-dark-reagent",
            "tab/Checklists/secretNote/note-1",
            "tab/Checklists/achievement/a-big-help",
            "tab/Farm/crop/(O)24",
            "tab/Farm/machine/(BC)12",
            "tab/Farm/animal/white-chicken",
            "tab/Farm/upgrade/building%3Acoop",
            "tab/Farm/fruitTree/(O)613",
            "tab/Farm/fruitTree/(O)613/item",
            "tab/Farm/animals/entry/E1",
            "tab/Explore/festival/luau",
            "tab/Explore/shop/carpenters-shop",
        )

        /** A farm name no screen's own words could be. */
        const val FARM = "Zyxwell"
        val SEASONS = listOf("Spring", "Summer", "Fall", "Winter")
        val WEEKDAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val CLOCK = listOf("AM", "PM")

        /** iOS shows the first three letters of the translated weekday: of a pseudo word, its bracket and two. */
        val SHORT_WEEKDAYS = listOf("⟦Mo", "⟦Tu", "⟦We", "⟦Th", "⟦Fr", "⟦Sa", "⟦Su")
        val CATEGORIES = listOf("Artifact", "Equipment", "Fertilizer", "Fish", "Mineral")
        val ISLAND_AREAS = listOf("Island East", "Island West", "Island North", "Island South", "Island Southeast")

        /** iOS leaves the run planner's breakdown English (SkullCavernRunPlanner.swift:97-117). */
        val SKULL_BREAKDOWN = listOf(
            "Staircases: 0 → 0 floors",
            "Explosives: 0 cherry bombs × 1 + 0 bombs × 2 + 0 mega bombs × 4 = 0 cherry-bomb equivalents",
            "0 ÷ 3 per floor (Ordinary luck) → 0 floors (rounded down)",
            "Estimate: 0 + 0 = floor 0",
            "Food (app heuristic, 1 serving per 10 floors): 0 recommended, 0 packed",
        )
    }
}
