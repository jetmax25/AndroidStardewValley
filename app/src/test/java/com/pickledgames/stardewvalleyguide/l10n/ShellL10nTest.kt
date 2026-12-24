package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.goals.GoalStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.search.DrawnText
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.SearchResults as Results
import com.pickledgames.stardewvalleyguide.search.SearchState
import com.pickledgames.stardewvalleyguide.search.SearchStrings
import com.pickledgames.stardewvalleyguide.search.providers.SearchProviders
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.today.TodayBirthday
import com.pickledgames.stardewvalleyguide.today.TodayForageRow
import com.pickledgames.stardewvalleyguide.today.TodayGift
import com.pickledgames.stardewvalleyguide.today.TodayItemRef
import com.pickledgames.stardewvalleyguide.today.TodaySnapshot
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitcherPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.search.GlobalSearchField
import com.pickledgames.stardewvalleyguide.ui.search.SearchResults
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.today.TodayContent
import com.pickledgames.stardewvalleyguide.ui.today.TodaySectionActions
import com.pickledgames.stardewvalleyguide.ui.today.TodaySections
import com.pickledgames.stardewvalleyguide.ui.today.TodaySectionsFixtures
import com.pickledgames.stardewvalleyguide.ui.today.TodaySpriteByName
import com.pickledgames.stardewvalleyguide.ui.today.todayDependencies
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The shell, the hubs, Coming soon, global search and Today, in pseudo and German (ASV-661; group `shell`). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h6000dp")
class ShellL10nTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guide = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("shell-l10n-test", Context.MODE_PRIVATE)
    private val store by lazy {
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    }

    /**
     * "Sunny" and "Robin" are the test's players and farm, "S" and "R" their initials, and the to-do titles, the query
     * and the fixture's "Town Square" are its own. The rest is guide data that is also a catalog key ("Farming",
     * "Known from the start") and gold amounts, whose "g" iOS leaves as it is (`BuildingsText.swift:8`).
     */
    private val sweep by lazy { sweepWith() }

    /** For the screens that draw a season in English, as iOS does: they name the sweep-only `shell-seasons`. */
    private val seasonSweep by lazy { sweepWith("shell-seasons") }

    private fun sweepWith(vararg sweepOnly: String) =
        L10nSweep(
            compose, "shell", "component", *sweepOnly,
            seeded = listOf(
                "Sunny", "Robin", "Hazel Farm", "S", "R", "Water the crops", "Buy Parsnip Seeds", "zzqq", "Town Square",
                "Farming", "Known from the start", "2,000g", "6,000g", "10,000g",
            ),
        )

    private val entities: List<SearchEntity> by lazy {
        runBlocking { SearchProviders.all(guide).flatMap { it.searchEntities() } }
    }

    @Composable
    private fun Themed(content: @Composable () -> Unit) {
        StardewTheme(darkTheme = false) { content() }
    }

    // The sweeps

    @Test
    fun tabStripAndHubs() {
        for (tab in ShellTab.entries.filter { it != ShellTab.Today }) {
            sweep.screen {
                Themed { StardewShell(farmName = farmDisplayName("Sunny"), startTab = tab, todayRoot = {}) }
            }
        }
    }

    @Test
    fun comingSoon() {
        for (feature in listOf("Crafting", "Quests", "Secret Notes", "Cooking")) {
            sweep.screen { Themed { ComingSoonScreen(feature) } }
        }
    }

    /** One entity of every kind and of every shape of drawn words, in two screens so every row is composed. */
    private fun sampled(): List<SearchEntity> = entities.distinctBy { entity ->
        listOf(entity.kind, entity.drawnTitle?.javaClass, shape(entity.drawnSubtitle), entity.drawnSubtitle == null)
    }

    private fun shape(text: DrawnText?): Any? = when (text) {
        is DrawnText.Key -> text.key
        is DrawnText.Joined -> text.parts.map { if (it is DrawnText) shape(it) else null }
        is DrawnText.Hearts -> text.hearts == 1
        null -> null
    }

    private fun results(shown: List<SearchEntity>) = SearchState.Results(
        Results(shown.groupBy { it.kind }.map { (kind, rows) -> Results.Group(kind, rows) }),
    )

    @Test
    fun searchResultsOfEveryKind() {
        val shown = sampled()
        assertEquals(SearchKind.entries.toSet(), shown.map { it.kind }.toSet())
        for (half in shown.chunked((shown.size + 1) / 2)) {
            seasonSweep.screen { Themed { SearchResults(results(half), onOpen = {}) } }
        }
    }

    @Test
    fun searchMessagesAndField() {
        sweep.screen { Themed { SearchResults(SearchState.Prompt, onOpen = {}) } }
        sweep.screen { Themed { SearchResults(SearchState.NoMatch("zzqq"), onOpen = {}) } }
        sweep.screen { Themed { GlobalSearchField("", onQueryChange = {}, onFocused = {}) } }
        sweep.screen { Themed { GlobalSearchField("zzqq", onQueryChange = {}, onFocused = {}) } }
    }

    /** The hub with its search up: "Cancel" in the bar and the prompt. */
    @Test
    fun aHubWithItsSearchUp() {
        val environment = shellTestEnvironment(guide, store)
        sweep.screen(
            open = {
                compose.onNode(hasSetTextAction()).performClick()
                compose.waitForIdle()
            },
        ) {
            Themed {
                WithShellEnvironment(environment) {
                    StardewShell(farmName = null, startTab = ShellTab.Explore, todayRoot = {})
                }
            }
        }
    }

    @Composable
    private fun Today(state: TodayUiState, coop: CoopChrome? = null) {
        Themed {
            TodayContent(
                state = state,
                onNextDay = {},
                onOpenVillager = {},
                onOpenItem = {},
                onOpenCrops = {},
                onOpenFishing = {},
                onToggleForageExpanded = {},
                onToggleForage = {},
                coop = coop,
                sections = { TodaySections(state, TodaySectionActions(), TodaySpriteByName) },
            )
        }
    }

    @Test
    fun todayWithEverySection() {
        seasonSweep.screen {
            val players = listOf(StardewSwitcherPlayer("", "Sunny"), StardewSwitcherPlayer("b", "Robin"))
            Today(
                TodaySectionsFixtures.allKinds().copy(isForageExpanded = true),
                coop = CoopChrome.Switcher(players, "", onSelect = {}),
            )
        }
        seasonSweep.screen { Today(TodaySectionsFixtures.allKinds(cartCount = 1), coop = CoopChrome.SharedBadge) }
    }

    private fun birthdayState(): TodayUiState {
        val date = FarmDate.of(FarmContext(day = 13, season = Season.SUMMER))
        val gifts = listOf(
            TodayGift(TodayItemRef("(O)201", "Complete Breakfast"), inSeason = true),
            TodayGift(TodayItemRef("(O)212", "Salmon Dinner"), inSeason = false),
        )
        return TodayUiState(
            farmName = "Hazel Farm",
            dateText = TodayStrings.dateText(date),
            birthdayRows = listOf(TodayBirthday("Alex", "Alex", gifts, canGiftToday = true)),
            inSeasonLoaded = true,
            forage = listOf(TodayForageRow("(O)18", "Daffodil")),
            snapshot = TodaySnapshot(date, 900, emptyList()),
        )
    }

    @Test
    fun todayBirthdaysAndPlaceholders() {
        seasonSweep.screen { Today(birthdayState()) }
        seasonSweep.screen { Today(TodayUiState()) }
        seasonSweep.screen { Today(birthdayState().copy(birthdayRows = emptyList())) }
        seasonSweep.screen {
            Today(birthdayState().copy(snapshot = null, birthdayRows = emptyList(), dayFailed = true, inSeasonFailed = true))
        }
    }

    // German

    @Test
    fun germanPluralsAndPositions() {
        L10nTestAssets.use("de")
        // The season stays English, as on iOS; the weekday and the order of the words are German.
        assertEquals(
            "Spring 7, Jahr 1 · Sonntag",
            TodayStrings.dateText(FarmDate.of(FarmContext(day = 7, season = Season.SPRING, year = 1))),
        )
        assertEquals("Alex liebt es · hat Saison", TodayStrings.gift(TodayGift(TodayItemRef("a", "b"), true), "Alex"))
        assertEquals("noch 1 Tag", TodayStrings.daysLeft(TodaySectionsFixtures.GEORGE))
        assertEquals("noch 5 Tage", TodayStrings.daysLeft(TodaySectionsFixtures.GEORGE.copy(daysLeft = 5)))
        assertEquals("Plan bei Sonne um 9:00 AM", TodayStrings.time(900))
        assertEquals("Abigail: 1 Herz", DrawnText.Hearts("Abigail", 1).draw())
        assertEquals("Abigail: 4 Herzen", DrawnText.Hearts("Abigail", 4).draw())
        assertEquals("Gemeinschaftszentrum · Spring Crops Bundle", TodaySectionsFixtures.GOALS.first().subtitle)
        fun drawn(id: String) = entities.single { it.id == id }.shownSubtitle
        assertEquals("Sommer 11", drawn("festival:luau"))
        assertEquals("Spezialauftrag (Stadt) · " + town().subtitle!!.substringAfter("· "), drawn(town().id))
        assertEquals("Geschenke", trc("AppShell", ShellTab.Villagers.hubRows[1].title))
        assertEquals("Gegenstand", SearchStrings.singular(SearchKind.ITEM))
        assertEquals("Laden", SearchStrings.singular(SearchKind.SHOP))
        assertTrue(L10n.misses.isEmpty())
    }

    private fun town() = entities.first { it.kind == SearchKind.QUEST && it.subtitle!!.startsWith("Town special order") }

    private fun waitFor(text: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasContentDescription(text, substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun shell(start: ShellTab): () -> String? {
        lateinit var controller: NavHostController
        val environment = shellTestEnvironment(guide, store)
        compose.setContent {
            controller = rememberNavController()
            Themed {
                WithShellEnvironment(environment) {
                    StardewShell(farmName = null, startTab = start, navController = controller, todayRoot = {})
                }
            }
        }
        val navigator by lazy { ShellNavigator(controller) }
        return { compose.runOnIdle { navigator.currentRoute() } }
    }

    @Test
    fun germanTabs_andAHubRowStillOpensItsRoute() {
        L10nTestAssets.use("de")
        val route = shell(ShellTab.Today)
        for (title in listOf("Heute", "Dorfbewohner", "Checklisten", "Farm", "Erkunden")) {
            compose.onNode(hasContentDescription(title)).assertExists()
        }
        compose.onNode(hasContentDescription("Dorfbewohner")).performClick()
        compose.waitForIdle()
        compose.onNode(hasText("Geschenke") and hasTestTag(hubTestTag(ShellTab.Villagers)).not(), useUnmergedTree = true)
            .performClick()
        assertEquals("tab/Villagers/gifts", route())
    }

    /** What search matches and routes on: nothing of it follows the language. */
    private fun index(language: String): List<List<Any?>> = runBlocking {
        if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language)
        SearchProviders.all(guide).flatMap { it.searchEntities() }.map { listOf(it.id, it.title, it.subtitle, it.keywords) }
    }

    @Test
    fun anEnglishQueryFindsItsRowsInGerman_andOpensOne() {
        assertEquals(index("en"), index("de"))
        val route = shell(ShellTab.Explore)
        compose.onNode(hasSetTextAction()).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("heart event abigail")
        waitFor("Abigail: 2 Herzen")
        compose.onNode(hasContentDescription("Abigail: 2 Herzen", substring = true)).performClick()
        val expected = entities.first { it.kind == SearchKind.HEART_EVENT && it.title == "Abigail: 2 hearts" }
        assertEquals("tab/Explore/event/${expected.id.removePrefix("heartEvent:")}", route())
    }

    // Writes

    /** The same farm, checked off from Today's boxes in [language]: its rows, without ids and times. */
    private fun rowsAfterCheckOffs(language: String): List<String> = runBlocking {
        if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language)
        val id = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        store.updateContext(id, FarmContext(day = 7, season = Season.SPRING, year = 1))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
        val todo = TodoStore(store, id, today = { 6 }).add("Water the crops", dueDay = 6)!!
        GoalStore(store, id).add("communityCenter", null, null)!!
        val dependencies = todayDependencies(store, guide, preferences, isPro = flowOf(true)) { null }
        val farm = store.currentFarm().first()!!
        val day = dependencies.loadDay(FarmDate.of(farm.context), "").snapshot(900)
        dependencies.toggleTodo(todo.id)
        // The bundle goal's first item, then a forage box of another item.
        val goal = day.goalItems.first()
        dependencies.toggleGoalItem(goal.goalKind, goal.id)
        val forage = guide.itemGraph().allItems.filter { item -> item.sources.any { it.kind == "forage" } }
            .map { it.id }
        val box = dependencies.forageCheckOffs(farm, forage).values.filterNotNull().first { !it.isDone }
        box.toggle()
        val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F-]{27}")
        val time = Regex("\\d{4}-\\d\\d-\\d\\dT[0-9:]+Z")
        room.db.getTrackerProgressDao().allRows(id).map { row ->
            listOf(row.domain, row.entityId, row.playerId, row.completed, row.intValue, row.textValue)
                .joinToString("|").replace(uuid, "uuid").replace(time, "time")
        }.sorted()
    }

    @Test
    fun checkOffsMadeInGermanWriteTheSameRowsAsInEnglish() {
        val english = rowsAfterCheckOffs("en")
        val german = rowsAfterCheckOffs("de")
        assertTrue(english.toString(), english.count { "true" in it } >= 3)
        assertEquals(english, german)
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
