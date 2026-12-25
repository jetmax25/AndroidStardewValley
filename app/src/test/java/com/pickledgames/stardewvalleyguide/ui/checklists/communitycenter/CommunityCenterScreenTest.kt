package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcBundle
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterListModel
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.io.ByteArrayInputStream
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-211: the Community Center list ([CommunityCenterScreen]) over the real `Bundles.json` / `BundleSlots.json`, the
 * item graph and an in-memory Room, opened from the Checklists hub in the shell for the ticket's criteria (every route
 * asserted with [ShellNavigator.currentRoute]), and on its own for the rest. Also the ports of iOS
 * `CommunityCenterRemixTests` (`034ccf35`) that ASV-202 left to the list. The window is tall enough that every row and
 * plank is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h40000dp")
class CommunityCenterScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("cc-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val cc = CommunityCenterRooms(farmStore, guideData)
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var listOptions: ListDisplayOptionsStore
    private lateinit var nav: NavHostController
    private var farmId: Long = 0
    private val pushed = mutableListOf<String>()

    @Before
    fun setUp() {
        // The shell's screens read the app's own options file (ListDisplayOptionsStore.create).
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell, on the Checklists tab, with the hub's "Community Center" row tapped. */
    private fun openFromTheHub() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(CommunityCenterStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForRows()
    }

    /** The screen alone, its pushes recorded, over [tables] (the real ones unless a test swaps a file). */
    private fun show(tables: GuideData = guideData) {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = tables,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = { pushed += it },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { CommunityCenterScreen(deps, ShellTab.Checklists) }
            }
        }
        waitForRows()
    }

    private fun waitForRows() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(CommunityCenterListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun remix() = runBlocking { farmStore.updateContext(farmId, FarmContext(remixedBundles = true)) }

    private fun farm(): StoredFarm = runBlocking { farmStore.currentFarm().first()!! }

    private fun bundles(): List<CcBundle> = runBlocking { cc.rooms(farm()).first().flatMap { it.bundles } }

    private fun bundle(bundleId: String): CcBundle = bundles().single { it.bundleId == bundleId }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    /** The item rows' labels, top to bottom. */
    private fun rows(): List<String> = compose.onAllNodesWithTag(CommunityCenterListMetric.ROW_TAG).fetchSemanticsNodes().map {
        it.config[SemanticsProperties.ContentDescription].single()
    }

    private fun row(label: String): SemanticsNodeInteraction =
        compose.onNode(hasTestTag(CommunityCenterListMetric.ROW_TAG) and hasContentDescription(label))

    /** Whether a plank reading [label] ("Spring Crops Bundle, 1 of 4") is drawn. */
    private fun hasPlank(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    /** The "Change" button under slot [slotId]'s plank. */
    private fun change(slotId: String) = compose.onNode(
        hasContentDescription(CommunityCenterStrings.CHANGE) and
            (hasTestTag(CommunityCenterListMetric.changeTag(slotId)) or
                hasAnyAncestor(hasTestTag(CommunityCenterListMetric.changeTag(slotId)))),
    )

    /** An inline pill of the header (never the sheet's), by its row's words and its own. */
    private fun pill(row: String, words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
            hasAnyAncestor(hasContentDescription(row)),
    )

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(label: String) {
        row(label).performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    // Ticket criteria

    /** ASV-693 E2: a restore draws the header alone until the rooms are read again; the scroll comes back with them. */
    @Test
    @Config(qualifiers = "w411dp-h500dp")
    fun theScrollSurvivesARestoreWhoseRoomsArriveLate() {
        val rooms = runBlocking {
            farmStore.ensureFirstFarm()
            val farm = checkNotNull(farmStore.currentFarm().first())
            CommunityCenterRooms(farmStore, guideData).rooms(farm).first()
        }
        var gate = CompletableDeferred<Unit>().apply { complete(Unit) }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val loaded by produceState<List<CcRoom>?>(null) {
                gate.await()
                value = rooms
            }
            StardewTheme(darkTheme = false, language = "en") {
                CommunityCenterList(
                    rooms = loaded, isRemixed = false, changeOptions = { emptyList() }, store = listOptions,
                    farmName = null, sprite = { null }, onToggle = {}, onChoose = { _, _ -> }, onOpen = {}, onOpenShopping = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(12)
        compose.waitForIdle()
        fun drawn() = compose.onAllNodesWithTag(CommunityCenterListMetric.ROW_TAG).fetchSemanticsNodes()
            .map { it.boundsInRoot.top to it.config.getOrNull(SemanticsProperties.ContentDescription) }
        val before = drawn()
        assertTrue("no rows", before.isNotEmpty())

        gate = CompletableDeferred()
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertTrue("the rooms were not held back", drawn().isEmpty())
        compose.runOnIdle { gate.complete(Unit) }
        compose.waitForIdle()

        assertEquals(before, drawn())
    }

    @Test
    fun theHubsCommunityCenterRow_opensIt() {
        openFromTheHub()

        // ASV-530: `openFromTheHub` waits only for any row; wait for each node asserted here.
        compose.waitUntil(TIMEOUT) { route() == "tab/Checklists/communityCenter" }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription("${CommunityCenterStrings.TITLE}, Test Farm")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil(TIMEOUT) { hasPlank("Spring Crops Bundle, 0 of 4") }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(CommunityCenterListMetric.SHOPPING_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        // The waits say "at least one"; these say "exactly one", so a doubled bar or shopping row still fails.
        compose.onNodeWithContentDescription("${CommunityCenterStrings.TITLE}, Test Farm").assertExists()
        compose.onNodeWithTag(CommunityCenterListMetric.SHOPPING_TAG).assertExists()
        // Standard shows no Remixed line and no "Change".
        compose.onNodeWithTag(CommunityCenterListMetric.REMIXED_TAG).assertDoesNotExist()
        compose.onNodeWithText(CommunityCenterStrings.CHANGE).assertDoesNotExist()
    }

    @Test
    fun tickingParsnip_storesItsStandardKey_andThePlankReadsOneOfFour() {
        openFromTheHub()
        val needed = runBlocking { guideData.bundles().rows.single { it.id == "spring-crops-bundle" }.needed }
        assertEquals(4, needed)

        tapBox("Parsnip")
        compose.waitUntil(TIMEOUT) { hasPlank("Spring Crops Bundle, 1 of $needed") }

        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals("ccStandard", stored.domain)
        assertEquals(TrackerDomains.CC_STANDARD, stored.domain)
        assertEquals("spring-crops-bundle.(O)24", stored.entityId)
        assertTrue(stored.completed)
        // The box checked off in place: the list is still up.
        assertEquals("tab/Checklists/communityCenter", route())
    }

    @Test
    fun theSpringPill_hidesASummerOnlyRow() {
        openFromTheHub()
        assertTrue(rows().contains("Melon"))

        pill(CommunityCenterListModel.SEASON_SECTION_TITLE, Season.SPRING.displayName).performClick()
        compose.waitForIdle()

        pill(CommunityCenterListModel.SEASON_SECTION_TITLE, Season.SPRING.displayName).assertIsSelected()
        assertFalse(rows().contains("Melon"))
        assertTrue(rows().contains("Parsnip"))
        assertEquals("spring", listOptions.options(CommunityCenterListModel.LIST_ID).extras[CommunityCenterListModel.SEASON_EXTRA])
    }

    @Test
    fun missing_hidesAFinishedBundle() {
        runBlocking { bundle("spring-crops-bundle").items.forEach { cc.toggle(farm(), it) } }
        openFromTheHub()
        compose.waitUntil(TIMEOUT) { hasPlank("Spring Crops Bundle, 4 of 4") }

        pill(ListDisplayOptionsMenu.COMPLETED_TITLE, ListDisplayOptionsMenu.MISSING_PILL_TITLE).performClick()
        compose.waitForIdle()

        assertFalse(hasPlank("Spring Crops Bundle, 4 of 4"))
        assertTrue(hasPlank("Summer Crops Bundle, 0 of 4"))
        assertFalse(rows().contains("Parsnip"))
    }

    @Test
    fun aRemixedFarm_showsTheLine_andChangeOnBulletinBoard1ChoosesSpiritsEve() {
        remix()
        openFromTheHub()

        compose.onNodeWithTag(CommunityCenterListMetric.REMIXED_TAG).assertExists()
        compose.onNodeWithText(CommunityCenterStrings.REMIXED_LINE).assertExists()
        val change = change("bulletin-board-1")
        change.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Chef's Bundle"))
        assertTrue(hasPlank("Chef's Bundle, 0 of 6"))

        change.performClick()
        compose.waitForIdle()
        val expected = runBlocking { cc.changeOptions(farm(), "bulletin-board-1") }.map { it.name }
        assertTrue(expected.size > 1)
        for (name in expected) {
            val option = compose.onNodeWithText(name)
            if (name == "Chef's Bundle") option.assertIsSelected() else option.assertIsNotSelected()
        }
        compose.onNodeWithText("Spirit's Eve Bundle").performClick()
        compose.waitUntil(TIMEOUT) { hasPlank("Spirit's Eve Bundle, 0 of 3") }

        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals("ccRemix", stored.domain)
        assertEquals(CommunityCenterSlots.CC_REMIX, stored.domain)
        assertEquals("slot.bulletin-board-1", stored.entityId)
        assertEquals("spirits-eve-bundle", stored.textValue)
        // Bulletin Board 1 now holds Spirit's Eve (Chef's may move to a sibling slot whose default it was not).
        change("bulletin-board-1")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Spirit's Eve Bundle"))
        assertTrue(rows().contains("Jack-O-Lantern"))
    }

    /**
     * ASV-334: Remixed needs the setting and a non-empty slot table (iOS: no slots is the Standard set). With
     * `BundleSlots.json` empty a Remixed farm shows the standard bundles, without the Remixed line or a "Change".
     *
     * ASV-444: the absence is read only once the standard plank has drawn, and by the button's content description (its
     * text is cleared from the tree, so a text lookup never finds it); [aRemixedFarmWithSlots_showsChange] pins that the
     * same lookup finds the buttons on a farm that has them.
     */
    @Test
    fun aRemixedFarmWithAnEmptySlotTable_showsTheStandardBundles_andNoPicker() {
        remix()
        show(emptySlotTable())
        compose.waitUntil(TIMEOUT) { hasPlank("Spring Crops Bundle, 0 of 4") }
        compose.waitForIdle()

        assertTrue(rows().contains("Parsnip"))
        compose.onNodeWithTag(CommunityCenterListMetric.REMIXED_TAG).assertDoesNotExist()
        compose.onNodeWithText(CommunityCenterStrings.REMIXED_LINE).assertDoesNotExist()
        assertEquals(0, changeButtons())
    }

    /** The control for the case above: a Remixed farm over the real slot table draws a "Change" per slot. */
    @Test
    fun aRemixedFarmWithSlots_showsChange() {
        remix()
        show()
        compose.waitUntil(TIMEOUT) { changeButtons() > 0 }

        compose.onNodeWithTag(CommunityCenterListMetric.REMIXED_TAG).assertExists()
        assertTrue(changeButtons() > 0)
    }

    /** How many "Change" buttons are drawn, by what TalkBack reads (the button clears its text's semantics). */
    private fun changeButtons(): Int =
        compose.onAllNodes(hasContentDescription(CommunityCenterStrings.CHANGE)).fetchSemanticsNodes().size

    /** The real tables with `BundleSlots.json`'s rows emptied. */
    private fun emptySlotTable(): GuideData {
        val dir = GuideDataTestFiles.assetsDir
        val text = JSONObject(File(dir, "BundleSlots.json").readText()).put("rows", JSONArray()).toString()
        return GuideData(GuideDataSource { path ->
            if (path == "BundleSlots.json") ByteArrayInputStream(text.toByteArray()) else File(dir, path).inputStream()
        })
    }

    @Test
    fun aRowTap_opensItsBundle() {
        openFromTheHub()

        row("Parsnip").performClick()

        assertEquals("tab/Checklists/bundle/Spring Crops Bundle", route())
        assertTrue(db.getTrackerProgressDao().allRows(farmId).isEmpty())
    }

    // Beyond the criteria

    @Test
    fun theShoppingRow_opensTheShoppingList() {
        openFromTheHub()

        compose.onNodeWithTag(CommunityCenterListMetric.SHOPPING_TAG).performClick()

        assertEquals("tab/Checklists/communityCenter/shopping", route())
    }

    @Test
    fun aRemixedOnlyBundleWithMoreItemsThanTheGameDraws_saysSoUnderItsRows() {
        remix()
        show()
        val crops = bundle("remixed-spring-crops-bundle")
        assertEquals(4, crops.itemPickCount)
        assertEquals(6, crops.items.size)

        val shown = bundles().count { it.itemPickCount == 4 }
        assertEquals(shown, compose.onAllNodesWithText("The game uses 4 of these").fetchSemanticsNodes().size)
        assertTrue(shown > 1)
        assertEquals("The game uses 4 of these", CommunityCenterStrings.pickNote(4))
    }

    @Test
    fun aSearchThatLeavesNothing_drawsOneNoMatchesRow_andItsTapClearsTheSearch() {
        show()
        val all = rows().size
        compose.onNode(hasSetTextAction()).performTextInput("zzzz")
        compose.waitForIdle()

        assertEquals(emptyList<String>(), rows())
        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).performClick()
        compose.waitForIdle()
        assertEquals(all, rows().size)
        assertEquals(emptyList<String>(), pushed)
    }

    @Test
    fun aSearchKeepsAMatchingBundleWhole_elseItsMatchingRows() {
        show()
        compose.onNode(hasSetTextAction()).performTextInput("Spring Crops")
        compose.waitForIdle()
        assertEquals(listOf("Parsnip", "Green Bean", "Cauliflower", "Potato"), rows())

        compose.onNode(hasSetTextAction()).performTextReplacement("Parsnip")
        compose.waitForIdle()
        assertTrue(rows().isNotEmpty())
        assertTrue(rows().toString(), rows().all { it.startsWith("Parsnip") })
    }

    @Test
    fun aMoneyRowDrawsTheGoldCoin_andAnItemItsSpriteKey() = runBlocking {
        val graph = guideData.itemGraph()
        val money = bundle("2500-bundle").items.single()
        assertEquals("2,500g", money.name)
        assertEquals(CommunityCenterListMetric.GOLD_ART, CommunityCenterListMetric.sprite(money, graph))
        val parsnip = bundle("spring-crops-bundle").items.single { it.name == "Parsnip" }
        assertEquals(graph.item("(O)24")!!.spriteKey, CommunityCenterListMetric.sprite(parsnip, graph))
        // Before the graph loads a row with an item draws the blank frame, never its name.
        assertNull(CommunityCenterListMetric.sprite(parsnip, null))
        // A quality row draws its base item (iOS `bundleItemIDForName`).
        val ancient = bundle("the-missing-bundle").items.single { it.name == "Ancient Fruit (Gold Quality)" }
        // ASV-264: the row carries its base item, resolved once by the rooms.
        assertEquals("(O)454", ancient.itemId)
        assertEquals(graph.itemNamed("Ancient Fruit")!!.spriteKey, CommunityCenterListMetric.sprite(ancient, graph))
    }

    @Test
    fun anItemWithNoSpriteKey_drawsTheBlankFrame_neverItsName() = runBlocking {
        remix()
        val graph = guideData.itemGraph()
        val carrot = bundle("remixed-spring-crops-bundle").items.single { it.name == "Carrot" }
        assertEquals("(UNSOURCED)Carrot", carrot.itemId)
        assertNull(graph.item(carrot.itemId!!)!!.spriteKey)
        assertNull(CommunityCenterListMetric.sprite(carrot, graph))
    }

    /** ASV-702: A–Z, chosen in the sheet, redraws a bundle's rows by name and is saved. */
    @Test
    fun choosingAToZ_inTheSheet_reordersABundlesRows_andIsSaved() {
        show()
        // The first bundle on screen holding any of them is Spring Crops; its four rows are together.
        val four = setOf("Parsnip", "Green Bean", "Cauliflower", "Potato")
        fun springCrops() = rows().map { it.substringBefore(",") }.let { names -> names.drop(names.indexOfFirst { it in four }).take(4) }
        assertEquals(listOf("Parsnip", "Green Bean", "Cauliflower", "Potato"), springCrops())

        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.waitForIdle()
        compose.onNode(
            hasContentDescription(ListDisplayOptionsMenu.ALPHABETICAL_TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()

        compose.waitUntil(TIMEOUT) { springCrops() == listOf("Cauliflower", "Green Bean", "Parsnip", "Potato") }
        assertEquals(ListSort.ALPHABETICAL, listOptions.options(CommunityCenterListModel.LIST_ID).sort)
    }

    // iOS CommunityCenterRemixTests ports (list level, left by ASV-202)

    /** iOS `testAToZDiffersFromInGameOrderOnARemixedOnlyBundle`, on the real remixed Spring Crops bundle. */
    @Test
    fun aToZDiffersFromInGameOrderOnARemixedOnlyBundle() {
        remix()
        val model = CommunityCenterListModel()
        val crops = bundle("remixed-spring-crops-bundle")
        model.apply(ListDisplayOptions(sort = ListSort.IN_GAME))
        val inGame = model.visibleItems(crops).map { it.name }
        model.apply(ListDisplayOptions(sort = ListSort.ALPHABETICAL))
        val aToZ = model.visibleItems(crops).map { it.name }

        // By the rows' own ids (24, 188, 190, 192, 250); Carrot has no graph number and goes last.
        assertEquals(listOf("Parsnip", "Green Bean", "Cauliflower", "Potato", "Kale", "Carrot"), inGame)
        assertEquals(listOf("Carrot", "Cauliflower", "Green Bean", "Kale", "Parsnip", "Potato"), aToZ)
    }

    /**
     * iOS `testHideCompletedHidesACompletedRemixedOnlyBundleAndShowingBringsItBack`: the rooms flattened to bundles, as
     * the list's [CommunityCenterListModel.sections] / `emptyState` read them.
     */
    @Test
    fun hideCompletedHidesACompletedRemixedOnlyBundleAndShowingBringsItBack() {
        remix()
        val model = CommunityCenterListModel()
        runBlocking { bundle("remixed-spring-crops-bundle").items.forEach { cc.toggle(farm(), it) } }
        val rooms = runBlocking { cc.rooms(farm()).first() }
        val done = rooms.flatMap { it.bundles }.single { it.bundleId == "remixed-spring-crops-bundle" }
        val open = rooms.flatMap { it.bundles }.single { it.bundleId == "remixed-summer-crops-bundle" }
        assertTrue(done.isCompleted)

        model.apply(ListDisplayOptions(showCompleted = false))
        assertTrue(model.visibleItems(done).isEmpty())
        assertEquals("an open bundle stays", 5, model.visibleItems(open).size)
        assertTrue(model.sections(rooms).none { it.bundle.id == done.id })
        assertNull(model.emptyState(rooms.flatMap { it.bundles }))

        model.apply(ListDisplayOptions(showCompleted = true))
        assertEquals(6, model.visibleItems(done).size)
        assertTrue(model.sections(rooms).any { it.bundle.id == done.id })
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
