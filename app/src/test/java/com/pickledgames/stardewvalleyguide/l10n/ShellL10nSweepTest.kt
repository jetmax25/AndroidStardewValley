package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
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
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-669: the whole shell, screen by screen: the Today tab's root aside (`ShellL10nTest` sweeps its states), every
 * hub, every [ShellTab.hubRows] row's screen and the fixture detail pages, in pseudo and in each of the six languages.
 *
 * Each screen is read only once something of its **body** is on screen (a bar title is drawn before the body loads).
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
    private val guide = GuideDataTestFiles.guideData()

    /**
     * One page: [route], [loaded] (words only its body shows, read after the pass's language is in, so `tr` gives the
     * pass's words) and [allowed] (the English this page may show). A hub and a placeholder load nothing: they are
     * drawn whole, and [tag] says they are up.
     */
    private class Page(val route: String, val allowed: List<String>, val loaded: (() -> String)?, val tag: String? = null)

    private fun page(route: String, loaded: String, allowed: List<String> = emptyList()) =
        Page(route, allowed, { loaded })

    private fun page(route: String, loaded: () -> String, allowed: List<String> = emptyList()) =
        Page(route, allowed, loaded)

    private fun hubs(): List<Page> = ShellTab.entries.filter { it != ShellTab.Today }.map { tab ->
        Page(tab.rootRoute, emptyList(), loaded = null, tag = hubTestTag(tab))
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
        page("tab/Checklists/monsters", { tr("Monster list") }),
        page("tab/Checklists/crafting", "Wood Fence", listOf("Known from the start", "Chest", "Keg")),
        page("tab/Checklists/books", "Price Catalogue"),
        page("tab/Checklists/perfection", { tr("Perfection Categories") }),
        page("tab/Checklists/skills", { tr("Mastery") }, listOf("Farming", "Fishing", "Combat")),
        page("tab/Checklists/achievements", "Greenhorn", listOf("Artisan")),
        page("tab/Checklists/equipment", { tr("Compare weapons") }),
        page("tab/Farm/farmSettings", { tr("Remixed Bundles") }, SEASONS + "Community Center"),
        page("tab/Farm/farms", { tr("Add New Farm") }, listOf("Standard Farm")),
        page("tab/Farm/saveImport", { tr("Where are my saves?") }),
        page("tab/Farm/crops", "Cactus Fruit", SEASONS),
        page("tab/Farm/machines", { tr("Chain calculator") }),
        page("tab/Farm/animals", { tr("My animals") }),
        page("tab/Farm/buildings", "Barn"),
        page("tab/Farm/fishPonds", { tr("My ponds") }),
        page("tab/Farm/notes", { tr("Add to-do") }),
        page("tab/Farm/goalPlanner", { tr("Unlock Pro") }),
        page("tab/Farm/cropPlanner", { tr("Season Plan") }),
        page("tab/Explore/map", { tr("Map") }),
        page("tab/Explore/island", { trc("IslandFeature", "Group by") }, listOf("Island East")),
        page("tab/Explore/caveGuide", { tr("Secret areas") }),
        page("tab/Explore/calendar", "Egg Festival", SHORT_WEEKDAYS),
        page("tab/Explore/shops", "Adventurer's Guild", SEASONS + WEEKDAYS + CLOCK + listOf("The Mines", "Traveling Cart")),
        page("tab/Explore/pro", "4,99 €"),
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
            page("$villagers/villager/Abigail", { tr("Schedule") }, listOf("Fall")),
            page("$villagers/villager/Abigail/schedule", "Pierre's General Store", SHORT_WEEKDAYS + CLOCK),
            page("$villagers/villager/Abigail/events", { tr("Show all") }),
            page("$villagers/children", "Newborn"),
            page("$villagers/friendship/Abigail", { tr("Dating") }),
            page("$villagers/event/1", "Salmon Dinner", listOf("Summer")),
            Page("$villagers/soon/named/Cooking", emptyList(), loaded = null, tag = COMING_SOON_TAG),
            page("$checklists/bundle/$bundle", "Parsnip", SEASONS),
            page("$checklists/bundle-record/$bundle", "Parsnip", SEASONS),
            page("$checklists/communityCenter/shopping", "Daffodil"),
            page("$checklists/museum/${encoded("artifact:amphibian-fossil")}", "hind legs"),
            page("$checklists/museum/${encoded("lostbook:1")}", { tr("Lost Book") }),
            page("$checklists/fish/${encoded("(O)128")}", "Ginger Island Ocean", listOf("Summer", "PM", "floater", "Ocean", "not checked")),
            page("$checklists/dish/${encoded("(O)194")}", "Egg", listOf("not checked")),
            page("$checklists/crafting/${encoded("(BC)10")}", "Maple Syrup"),
            page("$checklists/crafting/materials", "Acorn"),
            page("$checklists/quest/a-dark-reagent", "void essence"),
            page("$checklists/quests/orders/town", { tr("Town special orders") }),
            page("$checklists/quests/orders/qi", { tr("Qi special orders") }),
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
            page("$farm/farms/edit/-1", { tr("Submit") }),
            page("$farm/crops/plantings", { tr("My plantings") }),
            page("$farm/crop/${encoded("(O)24")}", "3.75", SEASONS),
            page("$farm/crop/${encoded("(O)24")}/calculator", "Parsnip", SEASONS + "Keg"),
            page("$farm/machine/${encoded("(BC)12")}", "Coffee Bean", listOf("Keg")),
            page("$farm/machines/list", "Mayonnaise Machine", listOf("Keg")),
            page("$farm/machines/calculator", { tr("Item to process…") }),
            page("$farm/animals/roster", { tr("Add animal") }),
            page("$farm/animal/white-chicken", "White Chicken"),
            page("$farm/animals/edit/new", "White Chicken"),
            page("$farm/upgrade/${encoded("building:coop")}", { tr("Built") }),
            page("$farm/buildings/planner", { tr("Upgrade planner") }),
            page("$farm/notes/notes", { tr("Add note") }),
            page("$farm/todo/new", { tr("Save") }),
            page("$farm/note/new", { tr("Save") }),
            page("$farm/cropPlanner/seasonPlan", { tr("Unlock Pro") }),
            page("$farm/cropPlanner/layout", { tr("Unlock Pro") }),
            page("$explore/festivals", "Flower Dance"),
            page("$explore/festival/luau", "Governor", listOf("9am–2pm", "Summer")),
            page("$explore/shop/carpenters-shop", "Robin", WEEKDAYS + CLOCK + "Calendar"),
            page("$explore/shops/cartItems", "Chef's Bundle"),
            page("$explore/proSettings", { tr("Reminders") }),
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

    /** Draws the shell once in [language] and reads every page; all the pages' faults are reported together. */
    private fun walk(language: String) {
        val pseudo = language == "pseudo"
        if (pseudo) L10n.use("en", null) else L10nTestAssets.use(language)
        L10n.pseudo = pseudo

        val preferences = context.getSharedPreferences("shell-sweep-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        val environment = shellTestEnvironment(guide, store)
        val pro = ProServices(FakeProPurchases(), MutableStateFlow(false))
        lateinit var controller: NavHostController
        compose.setContent {
            controller = rememberNavController()
            StardewTheme(darkTheme = false) {
                WithShellEnvironment(environment) {
                    CompositionLocalProvider(LocalProServices provides pro) {
                        StardewShell(
                            farmName = farmDisplayName("Sunny"),
                            startTab = ShellTab.Today,
                            navController = controller,
                            todayRoot = {},
                        )
                    }
                }
            }
        }
        compose.waitForIdle()

        val faults = mutableListOf<String>()
        for (page in pages()) {
            L10n.clearMisses()
            compose.runOnUiThread {
                controller.navigate(page.route) { popUpTo(controller.graph.findStartDestination().id) }
            }
            val sweep = L10nSweep(
                compose, "sweepshell", "component",
                seeded = listOf("Sunny", "4,99 €") + page.allowed,
            )
            try {
                compose.waitUntil(TIMEOUT) { isLoaded(sweep, page) }
                compose.waitForIdle()
                if (pseudo) sweep.assertAllTranslated() else sweep.assertNoMisses()
            } catch (fault: Throwable) {
                faults += "${page.route}: ${fault.message}${if (fault is AssertionError) "" else " " + sweep.texts().take(30)}"
            }
        }
        assertTrue(faults.joinToString("\n"), faults.isEmpty())
    }

    /** Whether [page]'s body is up. The pseudo pass's brackets are taken out, so a counted or formatted line matches. */
    private fun isLoaded(sweep: L10nSweep, page: Page): Boolean {
        val words = page.loaded?.invoke()?.replace("⟦", "")?.replace("⟧", "")
            ?: return compose.onAllNodes(hasTestTag(page.tag!!)).fetchSemanticsNodes().isNotEmpty()
        return sweep.texts().any { words in it.replace("⟦", "").replace("⟧", "") }
    }

    private companion object {
        const val TIMEOUT = 15_000L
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
