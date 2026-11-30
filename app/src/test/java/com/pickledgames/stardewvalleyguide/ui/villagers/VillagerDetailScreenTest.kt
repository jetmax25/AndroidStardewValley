package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import android.app.Application
import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.GiftsModel
import com.pickledgames.stardewvalleyguide.villagers.Reaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-169: the villager page over the shipped tables and a Room in-memory farm. Abigail's header and Events count, the
 * reaction pills and the gift search, a tile opening its item, and "Gave as gift today" writing one `friendshipGifts`
 * stamp. Tall enough that every gift tile of one reaction is composed. Mirrors iOS `VillagersFeatureTests`,
 * `GiftGridGaveGiftTests` and `GiftGridEmptyStateTests` at `034ccf35`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h4000dp-xhdpi")
class VillagerDetailScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    /** Room's queries and writes run here, one at a time, so teardown can wait for the last one (see [closeDatabase]). */
    private val roomThread = Executors.newSingleThreadExecutor()
    private val roomTasks = AtomicInteger(0)
    private val roomExecutor = Executor { task -> roomTasks.incrementAndGet(); roomThread.execute(task) }
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryExecutor(roomExecutor)
        .setTransactionExecutor(roomExecutor)
        .build()
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("villager-detail-test", Context.MODE_PRIVATE),
        Dispatchers.Unconfined,
    )
    private lateinit var listOptions: ListDisplayOptionsStore
    private val opened = mutableListOf<String>()
    private var schedules = 0
    private var events = 0
    private val gifts: GiftsModel = runBlocking { GiftsModel.load(guideData) }

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
    }

    /** Whether the screen is composed; [closeDatabase] takes it away first. */
    private var composed by mutableStateOf(true)

    /** Hosts [content] while [composed], so teardown can dispose it (and its store collectors) before the database closes. */
    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    /**
     * Disposes the screen, which cancels its `FriendshipProgress` / `FarmStore` collectors, waits for the UI to settle,
     * then closes the database: closing it under a live collector failed a run with "connection pool has been closed"
     * (the ASV-169 flake). Disposing alone was not enough (ASV-178, the ASV-172 fix for `VillagerRelationshipCardTest`):
     * a query or the gift write (`launchEdit` runs to the end) could still be on Room's thread when the database closed,
     * and a face still decoding would leave [StardewArtCache] busy for later tests. So it first waits for the art, and
     * after disposing it waits until Room's thread has run everything handed to it and the UI has nothing left to hand it.
     */
    @After
    fun closeDatabase() {
        compose.waitUntil(10_000) { StardewArtCache.isIdle }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        do {
            val handed = roomTasks.get()
            roomThread.submit {}.get()
            compose.waitForIdle()
        } while (roomTasks.get() != handed)
        db.close()
        roomThread.shutdown()
    }

    /** A farm on [context]'s day, the current one (the first farm). */
    private fun farm(context: FarmContext = FarmContext(season = Season.SUMMER, day = 5)): Long = runBlocking {
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard)).also { store.updateContext(it, context) }
    }

    private fun show(name: String) {
        val deps = VillagersDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { 0 },
            openItem = { opened += it },
        )
        setScreen {
            StardewTheme(darkTheme = false, language = "en") {
                VillagerDetailScreen(name, deps, onOpenSchedule = { schedules++ }, onOpenEvents = { events++ }, onOpenChildren = {})
            }
        }
        // The tables are read (the search field, or the not-found message) and the store's first farm has reached the bar
        // ("Abigail, Test Farm"; "Abigail, Unnamed Farm" with none): from then on a gift's availability is settled.
        compose.waitUntil(5_000) {
            val read = compose.onAllNodesWithText(VillagerDetailStrings.SEARCH_PLACEHOLDER).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(hasContentDescription(VillagerDetailStrings.notFound(name))).fetchSemanticsNodes().isNotEmpty()
            read && compose.onAllNodes(isHeading() and hasContentDescription("$name, ", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    /**
     * Waits (up to 5 s) until the gift tiles carrying an enabled "Gave as gift today" satisfy [condition], then returns them:
     * the farm's "can gift today" fact and a search or pill change reach the tiles a frame or a query later.
     */
    private fun awaitGiftTiles(condition: (List<String>) -> Boolean): List<String> {
        compose.waitUntil(5_000) { condition(enabledGiftTiles()) }
        return enabledGiftTiles()
    }

    /** Waits (up to 5 s) until the reaction planks shown are [expected]. */
    private fun awaitPlanks(expected: List<String>) {
        compose.waitUntil(5_000) { planks() == expected }
    }

    /** Gift tiles carrying an enabled "Gave as gift today" (every tile while a gift can be logged), by name. */
    private fun enabledGiftTiles(): List<String> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)).fetchSemanticsNodes().map {
            it.config[SemanticsProperties.ContentDescription].single()
        }

    /** The reaction planks shown, by their spoken label. */
    private fun planks(): List<String> =
        compose.onAllNodes(isHeading() and SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ContentDescription].single() }
            .filter { label -> Reaction.entries.any { label == it.plankTitle } }

    private fun pill(words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and hasAnyAncestor(hasContentDescription(VillagerDetailStrings.GIFTS)),
    )

    /** Long-presses [name]'s tile and waits (up to 5 s) for its menu's "Gave as gift today" entry to show. */
    private fun longPress(name: String) {
        compose.onNode(hasContentDescription(name) and hasClickAction()).performTouchInput { longClick() }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun menuEntry() = compose.onNode(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY))

    /** Waits (up to 5 s) until the menu is gone, so the next long press opens a fresh one. */
    private fun awaitMenuClosed() {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun loves(name: String): List<String> = gifts.gifts(name)[Reaction.LOVE].orEmpty().map { it.itemName }

    @Test
    fun abigail_showsHerPortraitHeader_birthday_andAllReactions_onAll() {
        farm()
        show("Abigail")
        compose.onNodeWithText("Fall 13").assertExists()
        compose.onNode(hasText("Abigail") and isHeading()).assertExists()
        pill(VillagerDetailStrings.ALL).assertIsSelected()
        // Every reaction has a run; the window composes the first planks of the lazy list.
        val runs = VillagerDetailGifts.runs(gifts.gifts("Abigail"), StardewListSearch(), only = null)
        assertEquals(Reaction.entries, runs.map { it.first })
        assertEquals(listOf("Loves +80", "Likes +45"), planks().take(2))
        // The bar: the name over the farm's display name.
        compose.onNode(hasContentDescription("Abigail, Test Farm") and isHeading()).assertExists()
    }

    @Test
    fun thePills_areAllThenTheFiveReactions_andLovesShowsOnlyLoves_amethystAmongThem() {
        farm()
        show("Abigail")
        for (words in listOf("All", "Loves", "Likes", "Neutral", "Dislikes", "Hates")) pill(words).assertExists()
        pill("Loves").performClick()
        awaitPlanks(listOf("Loves +80"))
        pill("Loves").assertIsSelected()
        val shown = awaitGiftTiles { it.size == loves("Abigail").size }
        assertEquals(loves("Abigail").toSet(), shown.toSet())
        assertEquals(loves("Abigail").size, shown.size)
        assertTrue("Amethyst" in shown)
        // A like (Quartz) is not drawn.
        assertTrue(gifts.gifts("Abigail")[Reaction.LIKE].orEmpty().any { it.itemName == "Quartz" })
        assertTrue(compose.onAllNodes(hasContentDescription("Quartz")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun withLovesOn_searchingPump_narrowsToPumpkinAndGoldenPumpkin_andANoMatchSearchClearsFromItsRow() {
        farm()
        show("Abigail")
        pill("Loves").performClick()
        awaitPlanks(listOf("Loves +80"))
        awaitGiftTiles { it.size == loves("Abigail").size }
        compose.onNode(hasSetTextAction()).performTextInput("pump")
        assertEquals(listOf("Pumpkin", "Golden Pumpkin"), awaitGiftTiles { it.size == 2 })

        compose.onNode(hasSetTextAction()).performTextInput("kinzzz")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(StardewComponentStrings.NO_MATCHES).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(emptyList<String>(), enabledGiftTiles())
        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).performClick()
        assertEquals(loves("Abigail").size, awaitGiftTiles { it.size == loves("Abigail").size }.size)
    }

    @Test
    fun events_countsTheVillagersEvents_lessTheSpouseOnlyOnes_untilSheIsTheSpouse() {
        val farmId = farm()
        val row = runBlocking { guideData.villagers().rows.first { it.name == "Abigail" } }
        val spouseOnly = row.events.count { it.spouseOnly }
        assertTrue(spouseOnly > 0)
        show("Abigail")
        compose.onNodeWithText(VillagerDetailStrings.events(row.events.size - spouseOnly)).assertExists().performClick()
        assertEquals(1, events)

        runBlocking { FriendshipProgress(store, farmId).setSpouse("Abigail") }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(VillagerDetailStrings.events(row.events.size)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(VillagerDetailStrings.SCHEDULE).performClick()
        assertEquals(1, schedules)
    }

    @Test
    fun aTileTap_opensItsItem() {
        show("Abigail")
        compose.onNode(hasContentDescription("Amethyst") and hasClickAction()).performClick()
        assertEquals(listOf("(O)66"), opened)
    }

    @Test
    fun gaveAsGiftToday_writesTodaysStamp_thenIsDisabledOnEveryTileThatDay() {
        val context = FarmContext(season = Season.SUMMER, day = 5)
        val farmId = farm(context)
        val today = FarmDate.of(context).absoluteDay
        show("Abigail")
        pill("Loves").performClick()
        awaitPlanks(listOf("Loves +80"))
        assertEquals(loves("Abigail").size, awaitGiftTiles { it.size == loves("Abigail").size }.size)
        assertNull(runBlocking { store.slots(farmId, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail").textValue })

        longPress("Amethyst")
        menuEntry().assertIsEnabled().performClick()
        compose.waitUntil(5_000) {
            runBlocking { store.slots(farmId, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail").textValue } == "$today"
        }

        // No tile offers it any more today (once the stamp has reached the screen), and the menu shows it dimmed.
        assertEquals(emptyList<String>(), awaitGiftTiles { it.isEmpty() })
        awaitMenuClosed()
        longPress("Pumpkin")
        menuEntry().assertIsNotEnabled().performClick()
        compose.waitForIdle()
        assertEquals("$today", runBlocking { store.slots(farmId, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail").textValue })
    }

    @Test
    fun gaveAsGiftToday_isDisabledForKent_inYearOne() {
        farm(FarmContext(season = Season.SUMMER, day = 5, year = 1))
        show("Kent")
        compose.onNodeWithText("Spring 4").assertExists()
        assertEquals(emptyList<String>(), enabledGiftTiles())
        val love = loves("Kent").first()
        longPress(love)
        menuEntry().assertIsNotEnabled()
    }

    @Test
    fun gaveAsGiftToday_isDisabledWithNoFarm() {
        show("Abigail")
        compose.onNodeWithText("Fall 13").assertExists()
        assertEquals(emptyList<String>(), enabledGiftTiles())
        compose.onNode(hasContentDescription("Abigail, Unnamed Farm") and isHeading()).assertExists()
    }

    @Test
    fun aNameTheTableLacks_saysSo() {
        show("Mr. Qi")
        compose.onNode(hasContentDescription("No villager named Mr. Qi")).assertExists()
    }
}
