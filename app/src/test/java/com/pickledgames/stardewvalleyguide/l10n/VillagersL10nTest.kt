package com.pickledgames.stardewvalleyguide.l10n

import androidx.compose.ui.test.assertCountEquals
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailGifts
import com.pickledgames.stardewvalleyguide.villagers.Reaction
import com.pickledgames.stardewvalleyguide.shops.ShopStatus
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.calendar.CalendarTodosDue
import com.pickledgames.stardewvalleyguide.calendar.CalendarTodoSource
import com.pickledgames.stardewvalleyguide.calendar.CalendarTodo
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.calendar.CalendarEngine
import com.pickledgames.stardewvalleyguide.calendar.CalendarModel
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.calendar.FestivalDetailModel
import com.pickledgames.stardewvalleyguide.calendar.FestivalTables
import com.pickledgames.stardewvalleyguide.calendar.FestivalsListModel
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailViewModel
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDomain
import com.pickledgames.stardewvalleyguide.itemdetail.ItemStatus
import com.pickledgames.stardewvalleyguide.itemdetail.TablePrice
import com.pickledgames.stardewvalleyguide.map.MapLayer
import com.pickledgames.stardewvalleyguide.map.MapPlaces
import com.pickledgames.stardewvalleyguide.map.MapState
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.shops.CartItemsModel
import com.pickledgames.stardewvalleyguide.shops.ShopStockModel
import com.pickledgames.stardewvalleyguide.shops.ShopsCenter
import com.pickledgames.stardewvalleyguide.shops.ShopsListModel
import com.pickledgames.stardewvalleyguide.shops.ShopsTables
import com.pickledgames.stardewvalleyguide.shops.TravelingCartAlert
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.calendar.CalendarDaySheetMetric
import com.pickledgames.stardewvalleyguide.ui.calendar.CalendarScreen
import com.pickledgames.stardewvalleyguide.ui.calendar.CalendarScreenMetric
import com.pickledgames.stardewvalleyguide.ui.calendar.FestivalDetailMetric
import com.pickledgames.stardewvalleyguide.ui.calendar.FestivalDetailScreen
import com.pickledgames.stardewvalleyguide.ui.calendar.FestivalsListMetric
import com.pickledgames.stardewvalleyguide.ui.calendar.FestivalsListScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsRoutes
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ItemDetailScreen
import com.pickledgames.stardewvalleyguide.ui.map.MapScreen
import com.pickledgames.stardewvalleyguide.ui.map.MapScreenMetric
import com.pickledgames.stardewvalleyguide.ui.map.MapScreenStrings
import com.pickledgames.stardewvalleyguide.ui.map.rememberMapState
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shops.CartItemsScreen
import com.pickledgames.stardewvalleyguide.ui.shops.ShopStockMetric
import com.pickledgames.stardewvalleyguide.ui.shops.ShopStockScreen
import com.pickledgames.stardewvalleyguide.ui.shops.ShopsListMetric
import com.pickledgames.stardewvalleyguide.ui.shops.ShopsListScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.BirthdaysMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.BirthdaysScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.ChildrenScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.FriendshipEditorMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.FriendshipEditorScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.FriendshipMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.FriendshipScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.GiftsListMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.GiftsListScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.HeartEventMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.HeartEventScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.HeartEventsMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.HeartEventsScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.ScheduleMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.ScheduleScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailStrings
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerMapLink
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerRelationshipTags
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersDependencies
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridScreen
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-662 (group `villagers`): every screen of Villagers, the item page, the Calendar, the Map and Shops, in pseudo and
 * German; a German plural and positional case; a write in German stores what it stores in English; and the item page's
 * domain button, translated, opens the route it opens in English.
 *
 * The group `villagers-english` holds what iOS leaves English (weekday and season words in Shops, Birthdays, the
 * villager page and the item page); only those screens' sweeps name it, so the Calendar and the Schedule are not
 * excused.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h6000dp")
class VillagersL10nTest {

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("villagers-l10n-test", Context.MODE_PRIVATE)
    private val store by lazy {
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    }
    private lateinit var listOptions: ListDisplayOptionsStore
    private var composed by mutableStateOf(true)

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
        val options = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        options.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(options)
    }

    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    /** One sweep a test: [L10nSweep] sets the content of the rule once. */
    private var sweeper: L10nSweep? = null

    private fun sweep(english: Boolean = false, vararg also: String): L10nSweep = sweeper ?: L10nSweep(
        compose,
        *(if (english) arrayOf("villagers", "villagers-english", "villagers-dates", "component") else arrayOf("villagers", "component")),
        *also,
        seeded = listOf(FARM, "Test", "Nobody", TODO_TITLE),
    ).also { sweeper = it }

    /** Spring 5, Year 1 (the cart is in town), Haley the spouse and Abigail at 8 hearts. */
    private fun farm(day: Int = 5, season: Season = Season.SPRING): Long = runBlocking {
        val id = room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, FarmContext(season = season, day = day))
        FriendshipProgress(store, id) { ProgressScope.HOST }.setSpouse("Haley")
        FriendshipProgress(store, id) { ProgressScope.HOST }.setHearts(8, "Abigail")
        id
    }

    private fun deps() = VillagersDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = listOptions,
        sprite = { 0 },
        openItem = {},
        showOnMap = { VillagerMapLink(MapPlaces.VILLAGER_MAP_LINK_TITLE) {} },
        feedback = FeedbackComposer(NoMail),
        farmName = kotlinx.coroutines.flow.MutableStateFlow(FARM),
    )

    @Composable
    private fun Page(content: @Composable () -> Unit) {
        StardewTheme(darkTheme = false) { if (composed) content() }
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForTag(tag: String) = waitFor(hasTestTag(tag))

    private fun waitForWords(words: String) =
        waitFor(hasText(words, substring = true).or(hasContentDescription(words, substring = true)))

    private fun click(matcher: SemanticsMatcher) {
        compose.onAllNodes(matcher and hasClickAction()).onFirst().performClick()
        compose.waitForIdle()
    }

    private fun openSheet() {
        waitForWords(StardewComponentStrings.SORT_AND_FILTER)
        click(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true))
    }

    // Villagers

    @Test
    fun villagerGrid() {
        farm()
        sweep().screen(open = { waitForTag(VillagersGridMetric.TILE_TAG) }) {
            Page { VillagersGridScreen(deps(), onOpenVillager = {}) }
        }
    }

    @Test
    fun villagerDetail() {
        farm()
        for (name in listOf("Abigail", "Haley", "Krobus")) {
            sweep(english = true).screen(open = { waitForTag(VillagerRelationshipTags.HEARTS) }) {
                Page { VillagerDetailScreen(name, deps(), {}, {}, {}) }
            }
        }
    }

    @Test
    fun villagerNotFound() {
        sweep().screen(open = { waitForWords(VillagerDetailStrings.notFound("Nobody")) }) { Page { VillagerDetailScreen("Nobody", deps(), {}, {}, {}) } }
    }

    @Test
    fun schedule() {
        farm(day = 3, season = Season.SUMMER)
        sweep().screen(open = { waitForTag(ScheduleMetric.LIST_TAG) }) { Page { ScheduleScreen("Abigail", deps()) } }
        sweep().screen(open = { waitForTag(ScheduleMetric.LIST_TAG); openSheet() }) {
            Page { ScheduleScreen("Abigail", deps()) }
        }
    }

    @Test
    fun heartEvents() {
        farm()
        for (villager in listOf(null, "Abigail")) {
            sweep(english = true).screen(open = { waitForTag(HeartEventsMetric.ROW_TAG) }) {
                Page { HeartEventsScreen(deps(), onOpenEvent = {}, villagerName = villager) }
            }
        }
        sweep(english = true).screen(open = { waitForTag(HeartEventsMetric.ROW_TAG); openSheet() }) {
            Page { HeartEventsScreen(deps(), onOpenEvent = {}) }
        }
        sweep(english = true).screen(open = { waitForTag(HeartEventMetric.TOGGLE_TAG) }) {
            Page { HeartEventScreen("135", deps(), onOpenEvent = {}) }
        }
    }

    @Test
    fun friendshipAndEditor() {
        farm(day = 14)
        sweep().screen(open = { waitForTag(FriendshipMetric.rowTag("Abigail")) }) {
            Page { FriendshipScreen(deps(), onOpenVillager = {}) }
        }
        sweep().screen(open = { waitForTag(FriendshipMetric.rowTag("Abigail")); openSheet() }) {
            Page { FriendshipScreen(deps(), onOpenVillager = {}) }
        }
        sweep().screen(open = { waitForTag(FriendshipEditorMetric.GIFTS_TAG) }) {
            Page { FriendshipEditorScreen("Abigail", deps(), onOpenVillager = {}) }
        }
    }

    @Test
    fun gifts() {
        sweep(english = true, "villagers-names").screen(open = { waitForTag(GiftsListMetric.LIST_TAG) }) { Page { GiftsListScreen(deps()) } }
        sweep(english = true, "villagers-names").screen(open = { waitForTag(GiftsListMetric.LIST_TAG); openSheet() }) { Page { GiftsListScreen(deps()) } }
    }

    @Test
    fun birthdays() {
        farm()
        sweep(english = true).screen(open = { waitForTag(BirthdaysMetric.dayTag(1)) }) {
            Page { BirthdaysScreen(deps(), onOpenVillager = {}) }
        }
    }

    @Test
    fun children() {
        farm()
        sweep().screen(open = { waitForTag(VillagerRelationshipTags.childStage("waiting")) }) {
            Page { ChildrenScreen(deps()) }
        }
    }

    // The item page

    private fun itemModel(id: String, farmId: Long): ItemDetailViewModel {
        val farm = runBlocking { store.farms().first().single { it.id == farmId } }
        val status = ItemStatus(store, guideData, ChecklistPlayer.HOST)
        return ItemDetailViewModel(
            id,
            flowOf(farm.context),
            loadGraph = { guideData.itemGraph() },
            tablePrice = { TablePrice.load(guideData)(it) },
            status = status.entries(farm, id, ProgressScope.HOST),
            toggleStatus = status::toggle,
            domainName = { ItemDomain(guideData).name(it) },
        )
    }

    @Test
    fun itemPage() {
        val id = farm(season = Season.SUMMER)
        // Parsnip (out of season, "Loved by", "Needed for"), Pufferfish (status), a fried egg and an unknown id.
        for ((item, words) in listOf<Pair<String, () -> String>>(
            "(O)24" to { ItemDetailStrings.NEEDED_FOR },
            "(O)128" to { ItemDetailStrings.YOUR_STATUS },
            "(O)194" to { ItemDetailStrings.NEEDED_FOR },
            "(O)74" to { ItemDetailStrings.LOVED_BY },
            "(O)does-not-exist" to { ItemDetailStrings.NOT_IN_GUIDE },
        )) {
            sweep(english = true).screen(open = { waitForWords(words()) }) {
                Page { ItemDetailScreen(remember { itemModel(item, id) }, FeedbackComposer(NoMail), onOpenItem = {}) }
            }
        }
    }

    /** BACKLOG 9.1.5: the button's words are German, its identity stays English, so it opens the same page. */
    @Test
    fun theDomainButton_isTranslated_andOpensTheSameRoute() {
        val id = farm()
        var tapped: String? = null
        var viewModel by mutableStateOf(itemModel("(O)128", id))
        compose.setContent {
            Page {
                ItemDetailScreen(viewModel, FeedbackComposer(NoMail), onOpenItem = {}, onOpenDomain = { tapped = it })
            }
        }
        fun routeAfterTapping(words: String): String? {
            tapped = null
            waitForWords(words)
            compose.onAllNodes((hasText(words) or hasContentDescription(words)) and hasClickAction()).onFirst()
                .performScrollTo().performClick()
            compose.waitForIdle()
            return ChecklistsRoutes.domainRoute(ShellTab.Explore, checkNotNull(tapped) { "nothing opened" }, "(O)128")
        }

        val english = routeAfterTapping("Fishing details")
        assertTrue("$english", english != null)

        L10nTestAssets.use("de")
        val german = ItemDetailStrings.domainLabel("Fishing details")
        assertNotEquals("Fishing details", german)
        compose.runOnUiThread { viewModel = itemModel("(O)128", id) }

        assertEquals(english, routeAfterTapping(german))
        assertEquals("Fishing details", tapped)
    }

    // The Calendar

    private fun calendarModel(todos: CalendarTodosDue? = null): CalendarModel = runBlocking {
        val tables = CalendarTables(guideData)
        val items = guideData.itemGraph()
        CalendarModel(
            engine = CalendarEngine.from(guideData),
            festivals = FestivalTables.load(guideData),
            shopClosures = tables.shopClosures(),
            recurringEvents = tables.recurringEvents(),
            itemName = { id -> items.item(id)?.name },
            farm = if (todos == null) flowOf(null) else store.currentFarm(),
            displayOptions = listOptions,
            scope = room.scope(),
            todos = { todos?.let { CalendarTodoSource(flowOf(it)) } },
        )
    }

    @Test
    fun calendarAndItsDaySheet() {
        var model: CalendarModel? = null
        val content: @Composable () -> Unit = {
            Page { CalendarScreen(remember { calendarModel().also { model = it } }, farmName = FARM, coop = null) }
        }
        sweep().screen(open = { waitForTag(CalendarScreenMetric.GRID_TAG) }, content = content)
        sweep().screen(open = { waitForTag(CalendarScreenMetric.GRID_TAG); openSheet() }, content = content)
        sweep().screen(
            open = {
                waitForTag(CalendarScreenMetric.GRID_TAG)
                compose.runOnUiThread { checkNotNull(model).showNextSeason() }
                compose.waitForIdle()
            },
            content = content,
        )
        // Spring 7 (the Queen of Sauce, the cart), Spring 13 (the Egg Festival), Spring 4 (a birthday).
        for (day in listOf(7, 13, 4)) {
            sweep().screen(
                open = {
                    waitForTag(CalendarScreenMetric.GRID_TAG)
                    compose.runOnUiThread { checkNotNull(model).select(day) }
                    waitForTag(CalendarDaySheetMetric.SHEET_TAG)
                },
                content = content,
            )
        }
    }

    /** The handle's TalkBack actions. The sweep excuses Material's "Dismiss bottom sheet", so they are named here. */
    @Test
    fun theDaySheetsHandle_speaksGerman() {
        L10nTestAssets.use("de")
        val model = calendarModel()
        compose.setContent { Page { CalendarScreen(model, farmName = FARM, coop = null) } }
        waitForTag(CalendarScreenMetric.GRID_TAG)
        compose.runOnUiThread { model.select(7) }
        waitForTag(CalendarDaySheetMetric.HANDLE_TAG)
        compose.waitForIdle()

        fun labels(): List<String> {
            val config = compose.onAllNodes(hasTestTag(CalendarDaySheetMetric.HANDLE_TAG)).fetchSemanticsNodes().single().config
            return listOfNotNull(
                config.getOrNull(SemanticsActions.Dismiss)?.label,
                config.getOrNull(SemanticsActions.Expand)?.label,
                config.getOrNull(SemanticsActions.Collapse)?.label,
            )
        }
        assertEquals(listOf("Unteres Blatt schließen", "Unteres Blatt ausklappen"), labels())
        compose.onAllNodes(hasTestTag(CalendarDaySheetMetric.HANDLE_TAG)).onFirst().performClick()
        compose.waitUntil(TIMEOUT) { "Unteres Blatt einklappen" in labels() }
        assertEquals(listOf("Unteres Blatt schließen", "Unteres Blatt einklappen"), labels())
    }

    @Test
    fun festivalsAndTheirPages() {
        farm()
        val list: @Composable () -> Unit = {
            Page {
                val model = remember {
                    FestivalsListModel(runBlocking { FestivalTables.load(guideData) }, flowOf(null), listOptions, room.scope())
                }
                FestivalsListScreen(model, farmName = FARM, search = "", onSearchChange = {})
            }
        }
        val festivalRow = FestivalsListMetric.rowTag("egg-festival")
        sweep().screen(open = { waitForTag(festivalRow) }, content = list)
        sweep().screen(open = { waitForTag(festivalRow); openSheet() }, content = list)
        for ((festival, have) in listOf("luau" to 0, "egg-festival" to 0, "desert-festival" to 100, "stardew-valley-fair" to 0)) {
            sweep().screen(open = { waitForTag(FestivalDetailMetric.ROOT_TAG) }) {
                Page {
                    val model = remember {
                        runBlocking {
                            val tables = FestivalTables.load(guideData)
                            val items = guideData.itemGraph()
                            checkNotNull(
                                FestivalDetailModel.of(
                                    festival, tables, store, ChecklistPlayer.HOST,
                                    { items.item(it)?.name }, room.scope(),
                                ),
                            )
                        }
                    }
                    FestivalDetailScreen(model, farmName = FARM, onToggle = {}, prizeShopHave = have)
                }
            }
        }
    }

    // The Map

    @Test
    fun mapAndItsPills() {
        farm(day = 3, season = Season.SUMMER)
        val map: @Composable () -> Unit = {
            Page {
                val inputs = remember { runBlocking { checkNotNull(MapPlaces(guideData, store, ChecklistPlayer.HOST).inputs()) } }
                val state = rememberMapState(inputs, null)
                LaunchedEffect(state) { state.setLayers(setOf(MapLayer.VILLAGERS, MapLayer.FORAGE)) }
                MapScreen(state, inputs.pins, MapScreenMetric.IMAGE_NAME)
            }
        }
        val loaded = { waitForTag(MapScreenMetric.SCROLL_TAG) }
        sweep().screen(open = loaded, content = map)
        // Each pill row or menu of the bar, opened.
        sweep().screen(
            open = {
                loaded()
                click(hasContentDescription(MapScreenStrings.menuTitle(MapState.TIME_TITLE, "9:00 AM")))
            },
            content = map,
        )
    }

    // Shops

    private fun center() = ShopsCenter(CommunityCenterRooms(store, guideData))

    @Test
    fun shopsList() {
        farm()
        val list: @Composable () -> Unit = {
            Page {
                val model = remember {
                    runBlocking {
                        val tables = ShopsTables.load(guideData)
                        val graph = guideData.itemGraph()
                        ShopsListModel.of(tables, { graph.item(it)?.name }, store, center(), listOptions, room.scope())
                    }
                }
                ShopsListScreen(model, farmName = FARM, search = "", onSearchChange = {})
            }
        }
        sweep(english = true, "villagers-names").screen(open = { waitForTag(ShopsListMetric.CART_ITEMS_TAG) }, content = list)
        sweep(english = true, "villagers-names").screen(open = { waitForTag(ShopsListMetric.CART_ITEMS_TAG); openSheet() }, content = list)
    }

    @Test
    fun aShop() {
        farm()
        for (shopId in listOf("pierres-general-store", "carpenters-shop", "the-stardrop-saloon", "traveling-cart")) {
            val shop: @Composable () -> Unit = {
                Page {
                    val model = remember {
                        runBlocking {
                            val tables = ShopsTables.load(guideData)
                            val graph = guideData.itemGraph()
                            ShopStockModel.of(
                                shopId = shopId,
                                tables = tables,
                                itemName = { graph.item(it)?.name },
                                store = store,
                                center = center(),
                                displayOptions = listOptions,
                                scope = room.scope(),
                            )
                        }
                    }
                    if (model != null) ShopStockScreen(model, farmName = FARM)
                }
            }
            sweep(english = true, "villagers-names").screen(open = { waitForTag(ShopStockMetric.FACTS_TAG) }, content = shop)
        }
    }

    @Test
    fun theCartsItems() {
        farm()
        sweep(english = true).screen(open = { waitForWords(com.pickledgames.stardewvalleyguide.ui.shops.ShopsStrings.CART_ITEMS_TITLE) }) {
            Page {
                val graph = remember { runBlocking { guideData.itemGraph() } }
                val model = remember { CartItemsModel.of({ graph.itemNamed(it)?.id }, store, center(), room.scope()) }
                val state by model.state.collectAsState()
                if (state.isLoaded) CartItemsScreen(state, graph, onOpen = {})
            }
        }
    }

    // Words only a state of the farm or a tap shows

    /** The pill's words are what says which reaction was tapped: a German tap keeps that reaction's gifts only. */
    @Test
    fun aGermanPillTapKeepsThatReactionsGifts() {
        farm()
        L10nTestAssets.use("de")
        compose.setContent { Page { VillagerDetailScreen("Abigail", deps(), {}, {}, {}) } }
        waitForWords(Reaction.LOVE.plankTitle)

        click(hasContentDescription(VillagerDetailGifts.pillTitle(Reaction.LIKE)))

        waitForWords(Reaction.LIKE.plankTitle)
        compose.onAllNodes(hasText(Reaction.LOVE.plankTitle), useUnmergedTree = true).assertCountEquals(0)
    }

    /** One farm day for each reason a shop can be closed: the status line says it in the app's language. */
    @Test
    fun everyReasonAShopIsClosed() {
        farm()
        val tables = runBlocking { ShopsTables.load(guideData) }
        val cases = LinkedHashMap<String, ClosedCase>()
        for (cc in listOf(false, true)) for (shop in tables.shops) for (season in Season.entries) for (day in 1..28) {
            for (time in listOf(900, 2500)) {
                val date = FarmDate(day, season, 1)
                val kind = tables.hours.status(shop, tables.closures, date.weekday, time, date, cc).kind
                if (kind is ShopStatus.Kind.Closed) {
                    cases.getOrPut(kind.reason.javaClass.simpleName) {
                        ClosedCase(shop.id, FarmContext(season = season, day = day), time, cc)
                    }
                }
            }
        }
        assertEquals(
            setOf("DayOff", "Festival", "Dated", "AfterHours", "OutOfSeason", "ClosedForGood"),
            cases.keys,
        )
        val stored = runBlocking { checkNotNull(store.currentFarm().first()) }
        for (case in cases.values) {
            sweep(english = true, "villagers-names").screen(open = { waitForTag(ShopStockMetric.FACTS_TAG) }) {
                Page {
                    val model = remember {
                        val graph = runBlocking { guideData.itemGraph() }
                        checkNotNull(
                            ShopStockModel.of(
                                shopId = case.shopId,
                                time = case.time,
                                tables = tables,
                                itemName = { graph.item(it)?.name },
                                farm = flowOf(stored.copy(context = case.context)),
                                ccRestored = { flowOf(case.ccRestored) },
                                displayOptions = listOptions,
                                scope = room.scope(),
                            ),
                        )
                    }
                    ShopStockScreen(model, farmName = FARM)
                }
            }
        }
    }

    /** "Open" heads the hours line as an adjective, not as iOS's verb of the same spelling (German "öffnen"). */
    @Test
    fun theHoursLineIsNotTheVerb() {
        val tables = runBlocking { ShopsTables.load(guideData) }
        val shop = checkNotNull(tables.shop("pierres-general-store"))
        val date = FarmDate(5, Season.SPRING, 1)
        L10nTestAssets.use("de")

        val status = tables.hours.status(shop, tables.closures, date.weekday, 900, date, false)
        val facts = ShopStockModel.facts(shop, tables, 900, status)

        assertTrue(facts, "Geöffnet: " in facts)
        assertTrue(facts, "öffnen" !in facts)
    }

    private class ClosedCase(val shopId: String, val context: FarmContext, val time: Int, val ccRestored: Boolean)

    /** A to-do due on the day, in the day sheet. */
    @Test
    fun aToDoInTheCalendar() {
        farm()
        sweep().screen(
            open = {
                waitForTag(CalendarScreenMetric.GRID_TAG)
                waitForWords(tr("To-do: %@", TODO_TITLE))
            },
        ) {
            Page {
                val model = remember {
                    calendarModel(todos = { _, _, _ -> listOf(CalendarTodo("1", TODO_TITLE)) }).also { it.select(5) }
                }
                CalendarScreen(model, farmName = FARM, coop = null)
            }
        }
    }

    // German

    @Test
    fun germanPlurals_andPositionalArguments() {
        L10nTestAssets.use("de")
        val none = alert(0).text
        val one = alert(1).text
        val three = alert(3).text
        assertTrue(one, "1 " in one && "open bundle" !in one)
        assertTrue(three, "3 " in three && "open bundle" !in three)
        assertNotEquals(one.replace("1", "3"), three)
        assertNotEquals(none, one)
        // Two arguments, each in its own place.
        val hearts = com.pickledgames.stardewvalleyguide.villagers.HeartEventsModel.heartsOf(3, 10)
        assertTrue(hearts, hearts.indexOf("3") in 0 until hearts.indexOf("10") && "Hearts" !in hearts)
    }

    private fun alert(count: Int) = TravelingCartAlert(List(count) { TravelingCartAlert.Item("Melon", "Bundle $it") }, false)

    /** A write made in German stores the rows the same taps store in English. */
    @Test
    fun aWriteInGerman_storesWhatEnglishStores() {
        var farmId = 0L
        var page by mutableStateOf("editor")
        var generation by mutableStateOf(0)
        compose.setContent {
            androidx.compose.runtime.key(generation) {
                Page {
                    val deps = remember { deps() }
                    if (page == "editor") {
                        FriendshipEditorScreen("Abigail", deps, onOpenVillager = {})
                    } else {
                        HeartEventScreen("135", deps, onOpenEvent = {})
                    }
                }
            }
        }
        fun rowsAfterTheTaps(): List<String> {
            farmId = runBlocking { room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard)) }
            preferences.edit().putLong(com.pickledgames.stardewvalleyguide.repositories.FarmRepository.SELECTED_FARM_ID, farmId).commit()
            compose.runOnUiThread { page = "editor"; generation++ }
            waitForTag(FriendshipEditorMetric.DATING_TAG)
            compose.onAllNodes(hasTestTag(FriendshipEditorMetric.DATING_TAG)).onFirst().performClick()
            compose.waitUntil(TIMEOUT) { room.db.getTrackerProgressDao().allRows(farmId).isNotEmpty() }
            compose.runOnUiThread { page = "event"; generation++ }
            waitForTag(HeartEventMetric.TOGGLE_TAG)
            compose.onAllNodes(hasTestTag(HeartEventMetric.TOGGLE_TAG)).onFirst().performClick()
            compose.waitUntil(TIMEOUT) { room.db.getTrackerProgressDao().allRows(farmId).size >= 2 }
            compose.waitForIdle()
            return room.db.getTrackerProgressDao().allRows(farmId)
                .map { "${it.domain}|${it.entityId}|${it.intValue}|${it.textValue}|${it.playerId}" }
                .sorted()
        }

        val english = rowsAfterTheTaps()
        L10nTestAssets.use("de")
        val german = rowsAfterTheTaps()

        assertEquals(2, english.size)
        assertEquals(english, german)
    }

    private object NoMail : FeedbackEnvironment {
        override fun startActivity(intent: Intent) = Unit
        override fun copyToClipboard(text: String) = Unit
    }

    private companion object {
        const val FARM = "Test Farm"
        const val TODO_TITLE = "Water the crops"
        const val TIMEOUT = 10_000L
    }
}
