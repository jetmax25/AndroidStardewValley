package com.pickledgames.stardewvalleyguide.itemdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.BundleItem
import com.pickledgames.stardewvalleyguide.guidedata.BundleReward
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.GiftTasteRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.ItemSource
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.guidedata.RecipeIngredient
import com.pickledgames.stardewvalleyguide.guidedata.RecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.StatRow
import com.pickledgames.stardewvalleyguide.guidedata.TimeRange
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * ASV-129: ports iOS `ItemDetailViewModelTests.swift` (`034ccf35`) by name, except map and UIKit hosting
 * (S7); ASV-133 adds status and the domain row; ASV-430 the to-do button. Every expected string is a literal, never the view model's own
 * expression. The fake graph is a real [ItemGraph] over hand-made rows.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ItemDetailViewModelTest {

    private val id = "(O)1"
    private val noPrices = QualityPrices(null, null, null, null)

    private fun item(
        sources: List<ItemSource> = emptyList(),
        category: String? = "Fish",
        spriteKey: String? = "Sprite",
        prices: QualityPrices = QualityPrices(10, null, 15, null),
    ) = ItemRow(id, "Test Fish", category, spriteKey, prices, sources, emptyList())

    private fun other(id: String, name: String) = ItemRow(id, name, null, null, noPrices, emptyList(), emptyList())

    private fun source(kind: String, detail: String?, seasons: List<String>, times: List<TimeRange>? = null, weather: String? = null) =
        ItemSource(kind, detail, seasons, times, weather)

    private val springAndFall = listOf(
        source("forage", "Spring spot", listOf("spring")),
        source("fish", "Fall lake", listOf("fall")),
    )

    private fun graph(
        item: ItemRow?,
        others: List<ItemRow> = emptyList(),
        tastes: List<GiftTasteRow> = emptyList(),
        bundles: List<BundleRow> = emptyList(),
        recipes: List<RecipeRow> = emptyList(),
    ) = ItemGraph(listOfNotNull(item) + others, tastes, bundles, recipes, emptyList())

    private val context = MutableStateFlow(FarmContext(season = Season.FALL))

    private fun viewModel(
        graph: ItemGraph,
        season: Season = Season.FALL,
        tablePrice: (String) -> Int? = { null },
        itemId: String = id,
    ): ItemDetailViewModel {
        context.value = FarmContext(season = season)
        return ItemDetailViewModel(itemId, context, loadGraph = { graph }, tablePrice = { tablePrice(it) })
    }

    private val ItemDetailViewModel.now: ItemDetailState get() = state.value

    private fun setSeason(season: Season) {
        context.value = context.value.copy(season = season)
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // How to get it now

    @Test
    fun listsOnlyThisSeasonsSourceThenBothWithShowAllSeasons() {
        val model = viewModel(graph(item(sources = springAndFall)))

        assertEquals(listOf("Fishing: Fall lake"), model.now.sources.map { it.title })
        assertTrue(model.now.canShowAllSeasons)
        assertNull(model.now.notInSeasonMessage)

        model.setShowAllSeasons(true)
        assertEquals(listOf("Forage: Spring spot", "Fishing: Fall lake"), model.now.sources.map { it.title })
    }

    @Test
    fun outOfSeasonNamesTheSeasonsItIsAvailableIn() {
        val model = viewModel(graph(item(sources = springAndFall)), season = Season.WINTER)

        assertEquals(emptyList<ItemSourceRow>(), model.now.sources)
        assertEquals("Not in season in Winter. In season: Spring and Fall.", model.now.notInSeasonMessage)
        assertNull(model.now.noSourcesMessage)
        assertTrue(model.now.canShowAllSeasons)
    }

    @Test
    fun aSourceWithNoSeasonsIsAvailableAllYearAndHasNoToggle() {
        val model = viewModel(graph(item(sources = listOf(source("museum-find", "Panning", emptyList())))), season = Season.WINTER)

        assertEquals(listOf(ItemSourceRow("Found: Panning", "All seasons")), model.now.sources)
        assertNull(model.now.notInSeasonMessage)
        assertFalse(model.now.canShowAllSeasons)
    }

    @Test
    fun aSourceNamingAnotherItemLinksToIt() {
        val g = graph(item(sources = listOf(source("grow", "Parsnip Seeds", emptyList()))), others = listOf(other("(O)472", "Parsnip Seeds")))
        val model = viewModel(g)

        assertEquals(listOf(ItemSourceRow("Grow: Parsnip Seeds", "All seasons", "(O)472")), model.now.sources)
    }

    /** Coffee Bean grows from Coffee Bean. */
    @Test
    fun aSourceNamingThisItemIsText() {
        val model = viewModel(graph(item(sources = listOf(source("grow", "Test Fish", emptyList())))))

        assertEquals(listOf(ItemSourceRow("Grow: Test Fish", "All seasons")), model.now.sources)
    }

    @Test
    fun aSourceWithARateOrAPlaceIsText() {
        val g = graph(
            item(sources = listOf(source("museum-find", "Omni Geode (0.4%)", emptyList()), source("museum-find", "Panning", emptyList()))),
            others = listOf(other("(O)749", "Omni Geode")),
        )
        val model = viewModel(g)

        assertEquals(listOf(null, null), model.now.sources.map { it.itemId })
    }

    @Test
    fun sourceConditionsShowHoursPastMidnightAndWeather() {
        val s = source("fish", "Ocean", listOf("fall"), listOf(TimeRange(6, 11), TimeRange(12, 26)), "rainy")
        val model = viewModel(graph(item(sources = listOf(s))))

        assertEquals("Fall · 6am to 11am · 12pm to 2am · Rainy", model.now.sources.first().conditions)
    }

    @Test
    fun anyWeatherIsNotShown() {
        val model = viewModel(graph(item(sources = listOf(source("fish", null, listOf("fall"), weather = "any")))))

        assertEquals(listOf(ItemSourceRow("Fishing", "Fall")), model.now.sources)
    }

    @Test
    fun anItemWithNoSourcesSaysSoRatherThanOutOfSeason() {
        val model = viewModel(graph(item()), season = Season.WINTER)

        assertEquals("No source listed in the guide yet.", model.now.noSourcesMessage)
        assertNull(model.now.notInSeasonMessage)
        assertFalse(model.now.canShowAllSeasons)
    }

    // Header

    @Test
    fun showsOnlyQualitiesThatHaveAPrice() {
        val model = viewModel(graph(item()))

        assertEquals(listOf(SellPrice("Regular", "10g"), SellPrice("Gold", "15g")), model.now.sellPrices)
        assertNull(model.now.sellPriceMissingMessage)
    }

    @Test
    fun missingCategoryPriceAndSpriteAreSaidNotBlank() {
        val model = viewModel(graph(item(category = null, spriteKey = null, prices = noPrices)))

        assertEquals("Category not listed", model.now.category)
        assertEquals("Sell price not listed", model.now.sellPriceMissingMessage)
        assertEquals(emptyList<SellPrice>(), model.now.sellPrices)
        assertNull(model.now.spriteKey)
    }

    @Test
    fun aTablePriceShowsAsRegularWhenTheItemHasNoneOfItsOwn() {
        val model = viewModel(graph(item(prices = noPrices)), tablePrice = { if (it == id) 35 else null })

        assertEquals(listOf(SellPrice("Regular", "35g")), model.now.sellPrices)
        assertNull(model.now.sellPriceMissingMessage)
    }

    @Test
    fun aTablePriceIsIgnoredWhenAnyOwnPriceExists() {
        val model = viewModel(graph(item(prices = QualityPrices(null, null, null, 90))), tablePrice = { 35 })

        assertEquals(listOf(SellPrice("Iridium", "90g")), model.now.sellPrices)
    }

    @Test
    fun noOwnPriceAndNoTablePriceStillSaysSo() {
        val model = viewModel(graph(item(prices = noPrices)), tablePrice = { null })

        assertEquals(emptyList<SellPrice>(), model.now.sellPrices)
        assertEquals("Sell price not listed", model.now.sellPriceMissingMessage)
    }

    /** Android: an unknown id also has no sections (the screen shows "This item isn't in the guide."). */
    @Test
    fun anIDWithNoItemIsNamedPlainly() {
        val model = viewModel(graph(null))

        assertTrue(model.now.loaded)
        assertNull(model.now.item)
        assertEquals("Item", model.now.title)
        assertNoSections(model.now)
    }

    // The shipped tables' gaps

    @Test
    fun friedEggRendersItsEmptySectionsHonestly() {
        val model = realViewModel("(O)194")

        assertEquals("Fried Egg", model.now.title)
        assertEquals("Cooked Dish", model.now.category)
        assertEquals("Recipes.json stats.price", listOf(SellPrice("Regular", "35g")), model.now.sellPrices)
        assertNull(model.now.sellPriceMissingMessage)
        assertEquals("No source listed in the guide yet.", model.now.noSourcesMessage)
        assertEquals(emptyList<ItemSourceRow>(), model.now.sources)
    }

    /**
     * iOS names Apple (`(O)613`), but the pinned `Items.json` gives Apple its own prices (100g…200g), so this uses
     * Topaz Node, which has no price in `Items.json`, `Recipes.json` or `Museum.json`.
     */
    @Test
    fun anItemWithNoPriceInAnyTableSaysSo() {
        val model = realViewModel("(O)10")

        assertEquals("Topaz Node", model.now.title)
        assertEquals(emptyList<SellPrice>(), model.now.sellPrices)
        assertEquals("Sell price not listed", model.now.sellPriceMissingMessage)
    }

    @Test
    fun anItemWithNullCategoryAndNullSprite() {
        val model = realViewModel("(O)10")

        assertEquals("Topaz Node", model.now.title)
        assertEquals("Category not listed", model.now.category)
        assertNull(model.now.spriteKey)
    }

    // Loved by, needed for

    @Test
    fun lovedByListsOnlyLoveNotLike() {
        val tastes = listOf(
            GiftTasteRow("t1", "Abigail", id, "Test Fish", "love"),
            GiftTasteRow("t2", "Sam", id, "Test Fish", "like"),
            GiftTasteRow("t3", "Leah", id, "Test Fish", "love"),
        )
        val model = viewModel(graph(item(), tastes = tastes))

        assertEquals(listOf("Abigail", "Leah"), model.now.lovedBy)
    }

    @Test
    fun neededForGroupsByKindInOrderAndShowsNoEmptyGroup() {
        val g = graph(item(), recipes = listOf(recipe("r", "Sashimi", 1)), bundles = listOf(bundle("b", "River Fish Bundle", 3)))
        val model = viewModel(g)

        assertEquals(
            listOf(
                NeededForGroup("Bundles", listOf(NeededForRow("River Fish Bundle × 3", null))),
                NeededForGroup("Recipes", listOf(NeededForRow("Sashimi", null))),
            ),
            model.now.neededFor,
        )
    }

    /** A recipe's owner id is its dish's item id, so the row opens that dish. A bundle's is not, and stays text. */
    @Test
    fun aNeededForRowOpensTheItemItsOwnerIs() {
        val g = graph(
            item(), others = listOf(other("(O)227", "Risotto")),
            recipes = listOf(recipe("(O)227", "Risotto", 2)), bundles = listOf(bundle("b", "River Fish Bundle", 1)),
        )
        val model = viewModel(g)

        assertEquals(
            listOf(
                NeededForGroup("Bundles", listOf(NeededForRow("River Fish Bundle", null))),
                NeededForGroup("Recipes", listOf(NeededForRow("Risotto × 2", "(O)227"))),
            ),
            model.now.neededFor,
        )
    }

    // Report

    @Test
    fun reportNamesTheItem() {
        assertEquals("Item: Test Fish", viewModel(graph(item())).now.reportContext)
    }

    // Reloading

    @Test
    fun aSeasonChangeReloadsTheSources() {
        val model = viewModel(graph(item(sources = springAndFall)))
        assertNull(model.now.notInSeasonMessage)

        setSeason(Season.WINTER)

        assertEquals("Not in season in Winter. In season: Spring and Fall.", model.now.notInSeasonMessage)
        setSeason(Season.SPRING)
        assertEquals(listOf("Forage: Spring spot"), model.now.sources.map { it.title })
    }

    @Test
    fun aGoneScreenStopsListening() {
        val store = ViewModelStore()
        val model = owned(store, viewModel(graph(item(sources = springAndFall))))
        assertEquals(1, context.subscriptionCount.value)

        store.clear()
        setSeason(Season.WINTER)

        assertEquals(0, context.subscriptionCount.value)
        assertEquals(Season.FALL, model.now.season)
    }

    // Android: loading and cancellation

    @Test
    fun aScreenLeftWhileLoadingCancelsQuietly() {
        val never = CompletableDeferred<ItemGraph>()
        var cancelled = false
        val load: suspend () -> ItemGraph = {
            try {
                never.await()
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            }
        }
        val store = ViewModelStore()
        val model = owned(store, ItemDetailViewModel(id, context, loadGraph = load, tablePrice = { null }))
        assertFalse(model.now.loaded)

        store.clear()

        assertTrue(cancelled)
        assertFalse(model.now.loaded)
    }

    @Test
    fun aTableThatFailsToLoadReadsAsAnUnknownItem() {
        val model = ItemDetailViewModel(id, context, loadGraph = { error("corrupt table") }, tablePrice = { null })

        assertTrue(model.now.loaded)
        assertEquals("Item", model.now.title)
        assertNoSections(model.now)
    }

    @Test
    fun aFarmReadThatFailsBeforeAnySeasonUsesANewFarmsSeason() {
        val failing = kotlinx.coroutines.flow.flow<FarmContext> { error("database closed") }
        val model = ItemDetailViewModel(id, failing, loadGraph = { graph(item(sources = springAndFall)) }, tablePrice = { null })

        assertEquals(Season.SPRING, model.now.season)
        assertEquals(listOf("Forage: Spring spot"), model.now.sources.map { it.title })
    }

    // Your status and the domain row (ASV-133; iOS `toggle`, `domainDetailTitle`)

    private val caughtKey = ItemStatusKey(1, "fish", id, "")

    /**
     * ASV-540 (iOS `openFindingDetail`, `AppShellCoordinator.swift:2362-2376`, and `domainDetailTitle`,
     * `ItemDetailViewModel.swift:245-248` at `034ccf35`): a domain name the caller gives titles the button, over the
     * item's own; with none the item keeps [ItemDomain]'s. Over the shipped tables, through the app's [domainLookup].
     */
    @Test
    fun aGivenDomainName_titlesTheButton_overTheItemsOwnDomain() = runBlocking {
        suspend fun title(itemId: String, given: String?): String? {
            val model = ItemDetailViewModel(
                itemId, context, loadGraph = { realGraph }, tablePrice = { null },
                domainName = ItemDetailViewModel.domainLookup(realData, given),
            )
            return withTimeout(30_000) { model.state.first { it.loaded } }.domainDetailTitle
        }
        val cherry = "(O)638"
        val pufferfish = "(O)128"

        assertNull("Cherry has no domain of its own", title(cherry, null))
        assertEquals("Crops details", title(cherry, "Crops"))
        assertEquals("Fishing details", title(pufferfish, null))
        assertEquals("Crops details", title(pufferfish, "Crops"))
        assertNull("no item, no button", title("(O)no-such-item", "Crops"))
    }

    @Test
    fun statusRowsAndTheDomainTitleReachTheState() {
        val rows = listOf(ItemStatusEntry("Caught", false, caughtKey))
        val model = ItemDetailViewModel(
            id, context, loadGraph = { graph(item()) }, tablePrice = { null },
            status = flowOf(rows), domainName = { "Fishing" },
        )

        assertEquals(rows, model.now.status)
        assertEquals("Fishing details", model.now.domainDetailTitle)
    }

    @Test
    fun noDomainHidesTheButton() {
        assertNull(viewModel(graph(item())).now.domainDetailTitle)
    }

    @Test
    fun aToggleWritesOnceThenReReadsEvenFromASourceThatDoesNotNotify() {
        var done = false
        var reads = 0
        val toggled = mutableListOf<ItemStatusEntry>()
        val source = flow {
            reads++
            emit(listOf(ItemStatusEntry("Caught", done, caughtKey)))
        }
        val model = ItemDetailViewModel(
            id, context, loadGraph = { graph(item()) }, tablePrice = { null },
            status = source, toggleStatus = { toggled += it; done = !done },
        )
        assertEquals(1, reads)

        model.toggle(model.now.status.single())

        assertEquals(listOf(ItemStatusEntry("Caught", false, caughtKey)), toggled)
        assertEquals(2, reads)
        assertTrue(model.now.status.single().isDone)
    }

    @Test
    fun aStatusReadThatFailsShowsNoRowsAndTheRestOfTheItem() {
        val model = ItemDetailViewModel(
            id, context, loadGraph = { graph(item()) }, tablePrice = { null },
            status = flow { error("database closed") },
        )

        assertTrue(model.now.loaded)
        assertEquals("Test Fish", model.now.title)
        assertEquals(emptyList<ItemStatusEntry>(), model.now.status)
    }

    @Test
    fun aToggleThatFailsChangesNothingAndReReads() {
        var reads = 0
        val model = ItemDetailViewModel(
            id, context, loadGraph = { graph(item()) }, tablePrice = { null },
            status = flow { reads++; emit(listOf(ItemStatusEntry("Caught", false, caughtKey))) },
            toggleStatus = { error("disk full") },
        )

        model.toggle(model.now.status.single())

        assertEquals(2, reads)
        assertFalse(model.now.status.single().isDone)
    }

    @Test
    fun aDomainLookupThatFailsHidesOnlyTheButton() {
        val model = ItemDetailViewModel(
            id, context, loadGraph = { graph(item()) }, tablePrice = { null }, domainName = { error("corrupt table") },
        )

        assertEquals("Test Fish", model.now.title)
        assertNull(model.now.domainDetailTitle)
    }

    @Test
    fun aScreenLeftWhileStatusIsReadingCancelsItsRead() {
        val never = CompletableDeferred<List<ItemStatusEntry>>()
        var cancelled = false
        val source = flow {
            try {
                emit(never.await())
            } catch (e: CancellationException) {
                cancelled = true
                throw e
            }
        }
        val store = ViewModelStore()
        val model = owned(store, ItemDetailViewModel(id, context, loadGraph = { graph(item()) }, tablePrice = { null }, status = source))
        assertFalse(model.now.loaded)

        store.clear()

        assertTrue(cancelled)
        assertFalse(model.now.loaded)
    }

    // Add to to-do (ASV-430; iOS `addToTodoTitle`, `addToTodo`, `isOnTodoList`)

    private fun todoModel(link: Flow<TodoLink?>, itemId: String = id) =
        ItemDetailViewModel(itemId, context, loadGraph = { graph(item()) }, tablePrice = { null }, todoLink = link)

    @Test
    fun testAddToTodoAppearsOnlyWithALinkAddsTheItemAndReadsAdded() = runBlocking {
        context.value = FarmContext(season = Season.FALL)
        val without = ItemDetailViewModel(id, context, loadGraph = { graph(item()) }, tablePrice = { null })
        assertNull(without.now.addToTodoTitle)

        val added = mutableListOf<String>()
        val stored = mutableSetOf<String>()
        val link = TodoLink.withoutDueDay(isAdded = { "(O)1" in stored }, add = { id, title -> added += "$id $title"; stored += id })
        val with = todoModel(flowOf(link))
        assertEquals("Add to to-do", with.now.addToTodoTitle)
        with.addToTodo()
        assertEquals(listOf("(O)1 Test Fish"), added)
        assertEquals("Added", with.now.addToTodoTitle)
        with.addToTodo()
        assertEquals("the second tap goes to the host, which dedupes", 2, added.size)
        assertEquals(setOf("(O)1"), stored)

        val reopened = todoModel(flowOf(link))
        assertEquals("a reopened screen forgot the open to-do", "Added", reopened.now.addToTodoTitle)
        stored.clear()
        // iOS `reload`: a farm emission (here a day's season change) re-reads the link.
        setSeason(Season.WINTER)
        assertEquals("reload did not re-read the link", "Add to to-do", reopened.now.addToTodoTitle)
    }

    /** R12: an `(UNSOURCED)` id is designed to change, so it never gets the button, even with a link. */
    @Test
    fun testAddToTodoIsHiddenForAnUnsourcedID() = runBlocking {
        var added = 0
        val link = TodoLink.withoutDueDay(isAdded = { false }, add = { _, _ -> added++ })
        val unsourced = ItemRow("(UNSOURCED)Goby", "Goby", "Fish", null, noPrices, emptyList(), emptyList())
        context.value = FarmContext(season = Season.FALL)
        val model = ItemDetailViewModel(
            "(UNSOURCED)Goby", context, loadGraph = { ItemGraph(listOf(unsourced), emptyList(), emptyList(), emptyList(), emptyList()) },
            tablePrice = { null }, todoLink = flowOf(link),
        )
        assertEquals("Goby", model.now.title)
        assertNull(model.now.addToTodoTitle)
        model.addToTodo()
        assertEquals(0, added)
    }

    /** iOS `addToTodoLink(for:)` is nil for an id the graph does not know. */
    @Test
    fun anUnknownIdHasNoButtonAndAddsNothing() = runBlocking {
        var added = 0
        val link = TodoLink.withoutDueDay(isAdded = { false }, add = { _, _ -> added++ })
        val model = todoModel(flowOf(link), itemId = "(O)no-such-item")
        assertTrue(model.now.loaded)
        assertNull(model.now.addToTodoTitle)
        model.addToTodo()
        assertEquals(0, added)
    }

    /** A farm switch hands the model the new farm's link: the title re-reads from it and the add goes to it. */
    @Test
    fun aNewLinkIsReReadAndTakesTheNextAdd() = runBlocking {
        val farmA = mutableListOf<String>()
        val farmB = mutableListOf<String>()
        val links = MutableStateFlow<TodoLink?>(
            TodoLink.withoutDueDay(isAdded = { farmA.isNotEmpty() }, add = { id, _ -> farmA += id }),
        )
        val model = todoModel(links)
        model.addToTodo()
        assertEquals("Added", model.now.addToTodoTitle)

        links.value = TodoLink.withoutDueDay(isAdded = { farmB.isNotEmpty() }, add = { id, _ -> farmB += id })
        assertEquals("Add to to-do", model.now.addToTodoTitle)
        model.addToTodo()
        assertEquals(listOf("(O)1"), farmA)
        assertEquals(listOf("(O)1"), farmB)

        links.value = null
        assertNull("no farm, no link", model.now.addToTodoTitle)
    }

    @Test
    fun aLinkReadOrAddThatFailsChangesNothing() = runBlocking {
        val reading = todoModel(flowOf(TodoLink.withoutDueDay(isAdded = { error("closed") }, add = { _, _ -> })))
        assertEquals("Add to to-do", reading.now.addToTodoTitle)

        val adding = todoModel(flowOf(TodoLink.withoutDueDay(isAdded = { false }, add = { _, _ -> error("disk full") })))
        adding.addToTodo()
        assertEquals("Add to to-do", adding.now.addToTodoTitle)
        assertEquals("Test Fish", adding.now.title)
    }

    // Real data (ticket acceptance criteria)

    @Test
    fun parsnipInSummer() {
        val model = realViewModel("(O)24", Season.SUMMER)

        assertEquals(
            listOf(SellPrice("Regular", "35g"), SellPrice("Silver", "43g"), SellPrice("Gold", "52g"), SellPrice("Iridium", "70g")),
            model.now.sellPrices,
        )
        assertEquals("Not in season in Summer. In season: Spring.", model.now.notInSeasonMessage)
        model.setShowAllSeasons(true)
        val grow = model.now.sources.single { it.title == "Grow: Parsnip Seeds" }
        assertEquals("(O)472", grow.itemId)
        assertEquals(
            listOf(
                NeededForGroup("Bundles", listOf(NeededForRow("Spring Crops Bundle", null))),
                NeededForGroup("Recipes", listOf(NeededForRow("Parsnip Soup", "(O)199"), NeededForRow("Farmer's Lunch", "(O)240"))),
            ),
            model.now.neededFor,
        )
        assertEquals(listOf("Pam"), model.now.lovedBy)
        assertEquals("Item: Parsnip", model.now.reportContext)
    }

    @Test
    fun coffeeBeanGrowsFromItselfWithoutALink() {
        val model = realViewModel("(O)433")
        model.setShowAllSeasons(true)

        val grow = model.now.sources.single { it.title == "Grow: Coffee Bean" }
        assertNull(grow.itemId)
    }

    @Test
    fun anUnknownRealIdHasNoSections() {
        val model = realViewModel("(O)no-such-item")

        assertEquals("Item", model.now.title)
        assertNoSections(model.now)
    }

    /** The app's wiring reads the tables off the main thread and still lands the same state. */
    @Test
    fun guideDataLoadsOffTheCallingThread() = runBlocking {
        val data = GuideDataTestFiles.guideData()
        context.value = FarmContext(season = Season.SPRING)
        val model = ItemDetailViewModel("(O)194", context, { data.itemGraph() }, { id -> TablePrice.load(data)(id) })

        val loaded = withTimeout(30_000) { model.state.first { it.loaded } }
        assertEquals(listOf(SellPrice("Regular", "35g")), loaded.sellPrices)
    }

    // Helpers

    private fun realViewModel(id: String, season: Season = Season.SPRING): ItemDetailViewModel {
        context.value = FarmContext(season = season)
        return ItemDetailViewModel(id, context, loadGraph = { realGraph }, tablePrice = { realTablePrice(it) })
    }

    private fun assertNoSections(state: ItemDetailState) {
        assertEquals(emptyList<SellPrice>(), state.sellPrices)
        assertNull(state.sellPriceMissingMessage)
        assertEquals(emptyList<ItemSourceRow>(), state.sources)
        assertFalse(state.canShowAllSeasons)
        assertNull(state.noSourcesMessage)
        assertNull(state.notInSeasonMessage)
        assertEquals(emptyList<String>(), state.lovedBy)
        assertEquals(emptyList<NeededForGroup>(), state.neededFor)
        assertEquals("Item: Item", state.reportContext)
    }

    private fun owned(store: ViewModelStore, model: ItemDetailViewModel): ItemDetailViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = model as T
        }
        return ViewModelProvider(store, factory)[ItemDetailViewModel::class.java]
    }

    private fun recipe(id: String, name: String, count: Int) =
        RecipeRow(id, name, "cooking", 0, listOf(RecipeIngredient("Test Fish", this.id, count)), emptyList(), null, StatRow(null, null, null))

    private fun bundle(id: String, name: String, quantity: Int) = BundleRow(
        id, name, "Fish Tank", "", "standard", 1, null,
        listOf(BundleItem("Test Fish", this.id, quantity, null, null, emptyList(), emptyList(), false)),
        BundleReward("", null, 1),
    )

    companion object {
        private val realData = GuideDataTestFiles.guideData()
        private val realGraph: ItemGraph by lazy { runBlocking { realData.itemGraph() } }
        private val realTablePrice: TablePrice by lazy { runBlocking { TablePrice.load(realData) } }
    }
}
