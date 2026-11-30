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
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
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
     * (the ASV-169 flake, fixed in ASV-170).
     */
    @After
    fun closeDatabase() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        db.close()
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
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(VillagerDetailStrings.SEARCH_PLACEHOLDER).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(hasContentDescription(VillagerDetailStrings.notFound(name))).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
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

    private fun longPress(name: String) = compose.onNode(hasContentDescription(name) and hasClickAction()).performTouchInput { longClick() }

    private fun menuEntry() = compose.onNode(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY))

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
        compose.waitForIdle()
        pill("Loves").assertIsSelected()
        assertEquals(listOf("Loves +80"), planks())
        val shown = enabledGiftTiles()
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
        compose.onNode(hasSetTextAction()).performTextInput("pump")
        compose.waitForIdle()
        assertEquals(listOf("Pumpkin", "Golden Pumpkin"), enabledGiftTiles())

        compose.onNode(hasSetTextAction()).performTextInput("kinzzz")
        compose.waitForIdle()
        assertEquals(emptyList<String>(), enabledGiftTiles())
        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).performClick()
        compose.waitForIdle()
        assertEquals(loves("Abigail").size, enabledGiftTiles().size)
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
        compose.waitForIdle()
        assertEquals(loves("Abigail").size, enabledGiftTiles().size)
        assertNull(runBlocking { store.slots(farmId, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail").textValue })

        longPress("Amethyst")
        menuEntry().assertIsEnabled().performClick()
        compose.waitUntil(5_000) {
            runBlocking { store.slots(farmId, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail").textValue } == "$today"
        }
        compose.waitForIdle()

        // No tile offers it any more today, and the menu shows it dimmed.
        assertEquals(emptyList<String>(), enabledGiftTiles())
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
