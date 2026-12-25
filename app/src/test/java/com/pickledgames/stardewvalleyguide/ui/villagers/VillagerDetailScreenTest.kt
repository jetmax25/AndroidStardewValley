package com.pickledgames.stardewvalleyguide.ui.villagers

import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import kotlinx.coroutines.CompletableDeferred
import androidx.compose.runtime.produceState
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import android.app.Application
import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileForm
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.Gift
import com.pickledgames.stardewvalleyguide.villagers.GiftsModel
import com.pickledgames.stardewvalleyguide.villagers.Reaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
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

    /** Whether the screen is composed; [closeScreen] takes it away first. */
    private var composed by mutableStateOf(true)

    /** Hosts [content] while [composed], so teardown can dispose it (and its store collectors) before the database closes. */
    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    /**
     * Disposes the screen, which cancels its `FriendshipProgress` / `FarmStore` collectors, after waiting for the art
     * (a face still decoding would leave [StardewArtCache] busy for later tests). [RoomTestDb] then drains Room's
     * thread and closes the database (A15): closing it under a live collector or a pending gift write failed a run with
     * "connection pool has been closed" (the ASV-169 and ASV-178 flakes).
     */
    @After
    fun closeScreen() {
        compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    /** Whether the test made a farm, so [show] knows the Friendship card is coming. */
    private var hasFarm = false

    /** A farm on [context]'s day, the current one (the first farm). */
    private fun farm(context: FarmContext = FarmContext(season = Season.SUMMER, day = 5)): Long = runBlocking {
        hasFarm = true
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard)).also { store.updateContext(it, context) }
    }

    /** The page's "Show on map" hook (ASV-524), read when the page is composed ([remount] after a change). */
    private var mapHook by mutableStateOf<(suspend (String) -> VillagerMapLink?)?>(null)

    /** Disposes the page, runs [change], and composes it again: a new visit, which asks the hook again. */
    private fun remount(change: () -> Unit) {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        change()
        compose.runOnIdle { composed = true }
        compose.waitForIdle()
    }

    private fun show(name: String) {
        setScreen {
            val hook = mapHook
            val deps = remember(hook) {
                VillagersDependencies(
                    farmStore = store,
                    guideData = guideData,
                    listDisplayOptions = listOptions,
                    sprite = { 0 },
                    openItem = { opened += it },
                    showOnMap = hook,
                )
            }
            StardewTheme(darkTheme = false, language = "en") {
                VillagerDetailScreen(name, deps, onOpenSchedule = { schedules++ }, onOpenEvents = { events++ }, onOpenChildren = {})
            }
        }
        // The tables are read (the search field, or the not-found message) and the store's first farm has reached the bar
        // ("Abigail, Test Farm"; "Abigail, Unnamed Farm" with none): from then on a gift's availability is settled.
        compose.waitUntil(WAIT_MS) {
            val read = compose.onAllNodesWithText(VillagerDetailStrings.SEARCH_PLACEHOLDER).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(hasContentDescription(VillagerDetailStrings.notFound(name))).fetchSemanticsNodes().isNotEmpty()
            read && compose.onAllNodes(isHeading() and hasContentDescription("$name, ", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
        // With a farm, the Friendship card is inserted above the gifts once its three Room flows have emitted, which can be
        // after the farm line. Until then the page is not settled: a long press started before it lands is torn by the
        // tile moving ~270 px down under the finger, and the menu never opens (the ASV-178 Kent flake). So wait for it.
        val found = compose.onAllNodesWithText(VillagerDetailStrings.SEARCH_PLACEHOLDER).fetchSemanticsNodes().isNotEmpty()
        if (hasFarm && found) {
            compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasTestTag(VillagerRelationshipTags.HEARTS)).fetchSemanticsNodes().isNotEmpty() }
        }
        compose.waitForIdle()
    }

    /** Waits (up to [WAIT_MS]) for [condition] and returns either way, so the `assertEquals` after it reports expected and actual. */
    private fun settle(condition: () -> Boolean) {
        try {
            compose.waitUntil(WAIT_MS, condition)
        } catch (_: ComposeTimeoutException) {
            // The assertion that follows fails with the values.
        }
    }

    /**
     * Waits (up to [WAIT_MS]) until the gift tiles carrying an enabled "Gave as gift today" satisfy [condition], then returns them:
     * the farm's "can gift today" fact and a search or pill change reach the tiles a frame or a query later.
     */
    private fun awaitGiftTiles(condition: (List<String>) -> Boolean): List<String> {
        settle { condition(enabledGiftTiles()) }
        return enabledGiftTiles()
    }

    /** Waits (up to [WAIT_MS]) until the reaction planks shown are [expected], then asserts them. */
    private fun awaitPlanks(expected: List<String>) {
        settle { planks() == expected }
        assertEquals(expected, planks())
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

    /**
     * Long-presses [name]'s tile on a settled page ([show] waited for everything inserted above the gifts) and waits (up
     * to [WAIT_MS]) for its menu's "Gave as gift today" entry. The tile is scrolled into view first; `longClick()` holds for the
     * long-press timeout plus 100 ms. Pressed once, never retried: a menu that does not open fails, naming where the tile
     * was before and after the press and what a tap would have opened.
     */
    private fun longPress(name: String) {
        val tile = compose.onNode(hasContentDescription(name) and hasClickAction())
        tile.performScrollTo()
        compose.waitForIdle()
        val before = tile.fetchSemanticsNode().boundsInRoot
        tile.performTouchInput { longClick() }
        try {
            compose.waitUntil(WAIT_MS) {
                compose.onAllNodes(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY)).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (_: ComposeTimeoutException) {
            fail("No menu after long-pressing $name: tile at $before, then ${tile.fetchSemanticsNode().boundsInRoot}; opened $opened")
        }
    }

    private fun menuEntry() = compose.onNode(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY))

    /** Waits (up to [WAIT_MS]) until the menu is gone, so the next long press opens a fresh one. */
    private fun awaitMenuClosed() {
        settle {
            compose.onAllNodes(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY)).fetchSemanticsNodes().isEmpty()
        }
    }

    /** Picks [reaction]'s pill and waits for its plank alone and one of its tiles on screen. */
    private fun showOnly(reaction: Reaction) {
        pill(VillagerDetailGifts.pillTitle(reaction)).performClick()
        awaitPlanks(listOf(reaction.plankTitle))
        val names = gifts.gifts("Abigail")[reaction].orEmpty().map { it.itemName }
        assertTrue("$reaction", names.isNotEmpty())
        val shown = { names.any { compose.onAllNodes(hasContentDescription(it)).fetchSemanticsNodes().isNotEmpty() } }
        settle(shown)
        assertTrue("$reaction", shown())
    }

    private fun loves(name: String): List<String> = gifts.gifts(name)[Reaction.LOVE].orEmpty().map { it.itemName }

    /** ASV-702: "Sort & filter" on the villager page redraws her gifts A–Z and saves the choice. */
    @Test
    fun choosingAToZ_reordersTheGiftTiles_andIsSaved() {
        farm()
        show("Abigail")
        showOnly(Reaction.LOVE)
        fun names(sort: ListSort) = gifts.gifts("Abigail", sort)[Reaction.LOVE].orEmpty().map { it.itemName }
        assertNotEquals(names(ListSort.IN_GAME), names(ListSort.ALPHABETICAL))
        assertEquals(names(ListSort.IN_GAME), awaitGiftTiles { it == names(ListSort.IN_GAME) })

        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true)
            .performScrollTo().performClick()
        compose.onNode(
            hasContentDescription(ListDisplayOptionsMenu.ALPHABETICAL_TITLE, substring = true) and
                hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()

        assertEquals(names(ListSort.ALPHABETICAL), awaitGiftTiles { it == names(ListSort.ALPHABETICAL) })
        assertEquals(ListSort.ALPHABETICAL, listOptions.options(VillagerDetailMetric.GIFTS_LIST_ID).sort)
    }

    private companion object {
        /**
         * Every wait's wall-clock limit. `waitUntil` returns as soon as its condition holds, so this only bounds a failure;
         * 5 s was too short on a shared machine at load average ~150, where reading the tables alone took longer.
         */
        const val WAIT_MS = 20_000L

        /** How long a read that must not come is given to appear. */
        const val GRACE_MS = 1_500L
    }

    /**
     * ASV-693 E2: "Show on map" and the Friendship and Marriage rows arrive above the gifts after a restore; the scroll
     * comes back to the same gifts.
     */
    @Test
    @Config(qualifiers = "w410dp-h600dp-xhdpi")
    fun theScrollSurvivesARestoreWhoseRowsArriveAboveIt() {
        farm()
        var gate = CompletableDeferred<Unit>().apply { complete(Unit) }
        val restoration = StateRestorationTester(compose)
        val deps = VillagersDependencies(
            farmStore = store, guideData = guideData, listDisplayOptions = listOptions, sprite = { 0 }, openItem = {},
            showOnMap = {
                gate.await()
                VillagerMapLink("Show on map (9:00 AM)") {}
            },
        )
        restoration.setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    VillagerDetailScreen("Abigail", deps, onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = {})
                }
            }
        }
        fun exists(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        // The last gift plank drawn, found by scrolling, stands for the player's place.
        compose.waitUntil(WAIT_MS) { exists(VillagerDetailMetric.SHOW_ON_MAP_TAG) && exists(VillagerRelationshipTags.HEARTS) }
        compose.waitForIdle()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(8)
        compose.waitForIdle()
        fun drawn() = compose.onAllNodes(isHeading()).fetchSemanticsNodes()
            .map { it.boundsInRoot.top to it.config.getOrNull(SemanticsProperties.ContentDescription) }
        val before = drawn()

        gate = CompletableDeferred()
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        compose.runOnIdle { gate.complete(Unit) }
        settle { drawn() == before }

        assertEquals(before, drawn())
    }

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

    /** BACKLOG 10.5.2: at the accessibility text sizes Schedule and Events stand one under the other. */
    @Test
    @Config(qualifiers = "w360dp-h4000dp-xhdpi", fontScale = 2f)
    fun atTheAccessibilityTextSizesScheduleAndEventsStack() {
        farm()
        show("Abigail")
        fun bounds(text: String) = compose.onNode(hasText(text, substring = true) and hasClickAction()).getUnclippedBoundsInRoot()
        val schedule = compose.onNode(hasContentDescription(VillagerDetailStrings.SCHEDULE) and hasClickAction())
            .getUnclippedBoundsInRoot()
        val events = bounds("Events (")
        assertTrue("$events under $schedule", events.top >= schedule.bottom)
        assertEquals(events.left, schedule.left)
    }

    /** BACKLOG 10.5.2: the reaction pills never leave one alone on a line. */
    @Test
    @Config(qualifiers = "w360dp-h4000dp-xhdpi", fontScale = 2f)
    fun atLargeTextNoGiftPillStandsAlone() {
        farm()
        show("Abigail")
        val pills = compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasContentDescription(VillagerDetailStrings.GIFTS)) and isSelectable())
            .fetchSemanticsNodes()
        val lines = pills.groupBy { it.boundsInRoot.top }.toSortedMap().values.map { it.size }
        assertTrue("$lines", lines.size > 1 && lines.last() > 1)
    }

    /** ASV-345: a marriage candidate's header carries the heart badge (iOS `VillagerDetailViewController.swift:86`). */
    @Test
    fun aMarriageCandidate_hasTheCanBeMarriedBadge() {
        show("Abigail")
        assertEquals(1, compose.onAllNodes(hasContentDescription(VillagerDetailStrings.CAN_BE_MARRIED)).fetchSemanticsNodes().size)
    }

    @Test
    fun aVillagerWhoCannotMarry_hasNoBadge() {
        show("Pierre")
        assertEquals(0, compose.onAllNodes(hasContentDescription(VillagerDetailStrings.CAN_BE_MARRIED)).fetchSemanticsNodes().size)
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
        assertEquals(loves("Abigail").size, awaitGiftTiles { it.size == loves("Abigail").size }.size)
        compose.onNode(hasSetTextAction()).performTextInput("pump")
        assertEquals(listOf("Pumpkin", "Golden Pumpkin"), awaitGiftTiles { it.size == 2 })

        compose.onNode(hasSetTextAction()).performTextInput("kinzzz")
        settle { compose.onAllNodesWithText(StardewComponentStrings.NO_MATCHES).fetchSemanticsNodes().isNotEmpty() }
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

        runBlocking { FriendshipProgress(store, farmId) { ProgressScope.HOST }.setSpouse("Abigail") }
        compose.waitUntil(WAIT_MS) {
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
        // Before the gift, every taste's tiles offer it (ASV-350: so the "none offers it" checks below are not empty
        // by accident).
        for (reaction in Reaction.entries) {
            showOnly(reaction)
            assertTrue("$reaction", awaitGiftTiles { it.isNotEmpty() }.isNotEmpty())
        }
        pill("Loves").performClick()
        awaitPlanks(listOf("Loves +80"))
        assertEquals(loves("Abigail").size, awaitGiftTiles { it.size == loves("Abigail").size }.size)
        assertNull(runBlocking { store.slots(farmId, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail").textValue })

        longPress("Amethyst")
        menuEntry().assertIsEnabled().performClick()
        compose.waitUntil(WAIT_MS) {
            runBlocking { store.slots(farmId, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail").textValue } == "$today"
        }

        // No tile offers it any more today (once the stamp has reached the screen), and the menu shows it dimmed.
        assertEquals(emptyList<String>(), awaitGiftTiles { it.isEmpty() })
        awaitMenuClosed()
        assertTrue(compose.onAllNodes(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY)).fetchSemanticsNodes().isEmpty())
        longPress("Pumpkin")
        menuEntry().assertIsNotEnabled().performClick()
        compose.waitForIdle()
        assertEquals("$today", runBlocking { store.slots(farmId, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail").textValue })
        awaitMenuClosed()

        // ASV-350 (backlog 10.3.4, #92): every taste's tiles, not the Loves alone, stop offering it that day.
        for (reaction in Reaction.entries) {
            showOnly(reaction)
            assertEquals("$reaction", emptyList<String>(), awaitGiftTiles { it.isEmpty() })
        }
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

    /**
     * ASV-171 review: a gift tile draws its item's `Items.json` `spriteKey`, as the item detail does (iOS
     * `ItemSpriteLookup.sprite(id:name:)`), never its name: "Coffee Bean" by name resolves to another picture.
     */
    @Test
    fun aGiftTile_drawsItsItemsSpriteKey_notItsName() {
        val graph = runBlocking { guideData.itemGraph() }
        val key = graph.item("(O)433")?.spriteKey
        assertNotNull(key)
        val gift = Gift("Abigail.Coffee Bean", "Coffee Bean", "Seed", Reaction.DISLIKE, "Abigail")

        val tile = giftTile(gift, { graph.itemNamed(it)?.id }, graph, openItem = {}, enabled = false, logGift = {})

        assertEquals(StardewTileForm.Name("Coffee Bean", sprite = key), tile.form)
        assertNotEquals(SpriteResolver.find(context, "Coffee Bean"), SpriteResolver.find(context, key))
    }

    /**
     * ASV-524, iOS `VillagersFeatureTests.testShowOnMapIsShownOnlyWithALinkAndNamesItsTime`: the hook is asked for the
     * villager; its link is a row of its own under the Events button, read and spoken by its title, at least 44 dp tall,
     * and one tap opens it once. A null link or a null hook draws no row.
     */
    @Test
    fun showOnMapIsShownOnlyWithALinkAndNamesItsTime() {
        val asked = mutableListOf<String>()
        var openCount = 0
        mapHook = { name ->
            asked += name
            VillagerMapLink("Show on map (9:00 AM)") { openCount++ }
        }
        show("Abigail")
        val tag = VillagerDetailMetric.SHOW_ON_MAP_TAG
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf("Abigail"), asked)
        val row = compose.onNode(hasTestTag(tag))
        row.assert(hasText("Show on map (9:00 AM)"))
        row.assert(hasClickAction())
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        // Spoken by its title alone: the merged node's words are the title, with no other label.
        val node = row.fetchSemanticsNode()
        assertEquals(listOf("Show on map (9:00 AM)"), node.config[SemanticsProperties.Text].map { it.text })
        assertNull(node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null })
        row.assertHeightIsAtLeast(44.dp)
        val eventsBottom = compose.onNode(hasText("Events (", substring = true) and hasClickAction())
            .fetchSemanticsNode().boundsInRoot.bottom
        assertTrue("the row is under the Events button", node.boundsInRoot.top >= eventsBottom)

        row.performClick()
        compose.waitForIdle()
        assertEquals(1, openCount)

        remount {
            mapHook = { name ->
                asked += name
                null
            }
        }
        compose.waitUntil(WAIT_MS) { asked.size == 2 }
        compose.waitForIdle()
        assertEquals(listOf("Abigail", "Abigail"), asked)
        assertEquals("a null link: no row", 0, compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size)

        remount { mapHook = null }
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasContentDescription(VillagerDetailStrings.SCHEDULE)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        assertEquals("a null hook: no row", 0, compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size)
        assertEquals(1, openCount)
    }

    /**
     * ASV-524, DECISIONS A13: the link is asked once per villager and farm id: a day change on the same farm keeps it
     * (not asked again), a switch to another farm asks again. The hook gets the villager's table id.
     */
    @Test
    fun showOnMapIsAskedOncePerFarmId() {
        val farmA = farm()
        val asked = mutableListOf<String>()
        mapHook = { villagerId ->
            asked += villagerId
            VillagerMapLink("Show on map (9:00 AM)") {}
        }
        show("Abigail")
        compose.waitUntil(WAIT_MS) { asked.size == 1 }
        assertEquals(listOf("Abigail"), asked)

        runBlocking { store.updateContext(farmA, FarmContext(season = Season.SUMMER, day = 6)) }
        try {
            compose.waitUntil(GRACE_MS) { asked.size > 1 }
        } catch (_: ComposeTimeoutException) {
            // Not asked again, as expected.
        }
        assertEquals("a day change on the same farm asks nothing", 1, asked.size)

        val farmB = runBlocking {
            db.getFarmDao().insertFarm(Farm("B", FarmType.Standard)).also {
                store.updateContext(it, FarmContext(season = Season.SPRING, day = 1))
                store.selectFarm(it)
            }
        }
        assertNotEquals(farmA, farmB)
        compose.waitUntil(WAIT_MS) { asked.size == 2 }
        compose.waitForIdle()
        assertEquals("a farm switch asks again", listOf("Abigail", "Abigail"), asked)
    }

    @Test
    fun aNameTheTableLacks_saysSo() {
        show("Mr. Qi")
        compose.onNode(hasContentDescription("No villager named Mr. Qi")).assertExists()
    }
}
