package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isHeading
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterListModel
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.SearchProviders
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.robolectric.annotation.GraphicsMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-212 (and ASV-265: Details inside the row, the standard record from search): the bundle screen ([BundleScreen]) over the real `Bundles.json` / `BundleSlots.json`, the item graph and an
 * in-memory Room: the ticket's criteria in the shell where a route is asserted (with [ShellNavigator.currentRoute]),
 * the rest on the screen alone with its item opens recorded.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class BundleScreenTest {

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
        context.getSharedPreferences("cc-bundle-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var listOptions: ListDisplayOptionsStore
    private lateinit var nav: NavHostController
    private var farmId: Long = 0
    private val opened = mutableListOf<String>()

    @Before
    fun setUp() {
        // The shell's screens read the app's own options file (ListDisplayOptionsStore.create).
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell on [startTab] with [route] pushed on it. */
    private fun showShell(startTab: ShellTab, route: String? = null) {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, startTab = startTab, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        if (route != null) compose.runOnUiThread { navigator().push(route) }
    }

    /** The screen alone for bundle [name], its item opens recorded. */
    private fun show(name: String = SPRING_CROPS) {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = { opened += it },
            push = {},
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { BundleScreen(deps, ShellTab.Checklists, name) }
            }
        }
        waitForRows()
    }

    private fun waitForRows() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(BundleScreenMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    // Reading the screen

    /** The item rows' TalkBack labels, top to bottom ("Parsnip, Spring, Traveling Merchant"). */
    private fun rows(): List<String> = compose.onAllNodesWithTag(BundleScreenMetric.ROW_TAG).fetchSemanticsNodes().map {
        it.config[SemanticsProperties.ContentDescription].single()
    }

    private fun labelStartsWith(label: String) = SemanticsMatcher("label starts with $label") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()?.let {
            it == label || it.startsWith("$label, ")
        } == true
    }

    private fun row(label: String): SemanticsNodeInteraction =
        compose.onNode(hasTestTag(BundleScreenMetric.ROW_TAG) and labelStartsWith(label))

    /** The row's TalkBack custom actions' names, in order. */
    private fun actions(label: String): List<String> =
        row(label).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    /** Runs the row's TalkBack custom action "Details". */
    private fun detailsAction(label: String) {
        compose.runOnIdle {
            row(label).fetchSemanticsNode().config[SemanticsActions.CustomActions]
                .single { it.label == CommunityCenterStrings.DETAILS }.action()
        }
    }

    /**
     * Taps the row's "Details" button: inside the glass at the trailing end (ASV-265), at least 44 dp wide, after the
     * row's padding. The button has no node of its own (the row is the one stop), so the tap is by position.
     */
    private fun tapDetails(label: String) {
        row(label).performTouchInput {
            click(Offset(width - (StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx(), centerY))
        }
    }

    private fun rowsWithDetails(): Int = compose.onAllNodesWithTag(BundleScreenMetric.ROW_TAG).fetchSemanticsNodes().count { node ->
        node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label == CommunityCenterStrings.DETAILS }
    }

    /** Taps a row's box, at its leading end (its padding, then the 44 dp box). */
    private fun tapBox(label: String) {
        row(label).performTouchInput {
            click(Offset((StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx(), centerY))
        }
    }

    private fun isChecked(label: String): Boolean =
        row(label).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true

    private fun parsnipStored(): Boolean = db.getTrackerProgressDao().allRows(farmId).any {
        it.domain == TrackerDomains.CC_STANDARD && it.entityId == PARSNIP_KEY && it.completed
    }

    /** Whether [text] is drawn, as a text or as a node's TalkBack label (a centred row clears its text's semantics). */
    private fun hasText(text: String): Boolean =
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodes(hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    // Ticket criteria

    @Test
    fun springCrops_listsItsFourRows_andParsnipIsTaggedSpring() {
        val table = runBlocking { guideData.bundles().rows.single { it.id == "spring-crops-bundle" } }
        assertEquals(4, table.items.size)
        show()

        assertEquals(table.items.map { it.name }.sorted(), rows().map { it.substringBefore(", ") }.sorted())
        // In-game order: Parsnip (24), Green Bean (188), Cauliflower (190), Potato (192).
        assertEquals(listOf("Parsnip", "Green Bean", "Cauliflower", "Potato"), rows().map { it.substringBefore(", ") })
        assertEquals("Parsnip, Spring, Traveling Merchant", rows().first())
        compose.onNodeWithContentDescription("$SPRING_CROPS, Test Farm").assertExists()
        compose.onNodeWithContentDescription("$SPRING_CROPS, 0 of 4").assertExists()
        // Every Spring Crops row has an item: four rows with Details.
        assertEquals(4, rowsWithDetails())
    }

    @Test
    fun parsnipsTags_areTheSpringArtThenTheCart() {
        val parsnip = runBlocking {
            val farm = farmStore.currentFarm().first()!!
            CommunityCenterRooms(farmStore, guideData).rooms(farm).first().flatMap { it.bundles }
                .single { it.bundleId == "spring-crops-bundle" }.items.single { it.name == "Parsnip" }
        }
        val tags = BundleScreenMetric.tags(parsnip)
        assertEquals(listOf("Spring", BundleScreenMetric.TRAVELING_CART_ART), tags.map { it.icon })
        assertEquals(listOf("Spring", "Traveling Merchant"), tags.map { it.spokenLabel })
        assertTrue(tags.all { it.text.isEmpty() })
    }

    @Test
    fun aRowTap_andItsBox_bothToggleParsnipsStandardKey() {
        show()

        row("Parsnip").performClick()
        compose.waitUntil(TIMEOUT) { parsnipStored() }
        compose.waitUntil(TIMEOUT) { isChecked("Parsnip") }
        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals("ccStandard", stored.domain)
        assertEquals("spring-crops-bundle.(O)24", stored.entityId)
        compose.onNodeWithContentDescription("$SPRING_CROPS, 1 of 4").assertExists()

        tapBox("Parsnip")
        compose.waitUntil(TIMEOUT) { !parsnipStored() }
        compose.waitUntil(TIMEOUT) { !isChecked("Parsnip") }

        tapBox("Parsnip")
        compose.waitUntil(TIMEOUT) { parsnipStored() }
        assertTrue(opened.isEmpty())
    }

    @Test
    fun parsnipsDetails_opensItsItem_onTheSameTab() {
        showShell(ShellTab.Checklists, CommunityCenterRoutes.bundle(ShellTab.Checklists, SPRING_CROPS))
        waitForRows()
        assertEquals("tab/Checklists/bundle/$SPRING_CROPS", route())

        tapDetails("Parsnip")

        compose.waitUntil(TIMEOUT) { route() == "tab/Checklists/item/(O)24" }
        assertFalse(parsnipStored())
    }

    /** BACKLOG 11.8.6: a long title in the bar is cut to one line, as iOS's navigation bar. */
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    @Config(qualifiers = "w180dp-h4000dp")
    fun aLongBarTitleIsOneLine() {
        show()
        val bar = compose.onNode(hasContentDescription("$SPRING_CROPS, Test Farm") and isHeading()).getUnclippedBoundsInRoot()
        // One title line over the farm line; a wrapped title adds a line of the section header's size.
        assertTrue("${bar.bottom - bar.top}", bar.bottom - bar.top < 60.dp)
    }

    @Test
    fun aVaultMoneyRow_hasNoDetails() {
        show("2,500 Bundle")

        assertEquals(listOf("2,500g, Spring, Summer, Fall, Winter"), rows())
        assertEquals(0, rowsWithDetails())
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actions("2,500g"))
    }

    @Test
    fun theSearchResult_springCropsBundle_fromExplore_opensThisScreenOnExplore() {
        val entity = runBlocking {
            SearchProviders.all(guideData).flatMap { it.searchEntities() }.single { it.id == "bundle:spring-crops-bundle" }
        }
        assertEquals(SearchKind.BUNDLE, entity.kind)
        showShell(ShellTab.Explore)
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()

        compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Explore, navigator()) }
        waitForRows()

        // The route's argument, decoded; the pushed route is URL-encoded. ASV-265: the standard record's route.
        assertEquals("tab/Explore/bundle-record/$SPRING_CROPS", route())
        assertEquals(
            "tab/Explore/bundle-record/Spring%20Crops%20Bundle",
            CommunityCenterRoutes.standardBundle(ShellTab.Explore, SPRING_CROPS),
        )
        compose.onNodeWithContentDescription("$SPRING_CROPS, 0 of 4").assertExists()
        // Details stays on Explore.
        tapDetails("Parsnip")
        compose.waitUntil(TIMEOUT) { route() == "tab/Explore/item/(O)24" }
    }

    @Test
    fun anUnknownName_showsTheCommunityCenterScreen() {
        showShell(ShellTab.Checklists, CommunityCenterRoutes.bundle(ShellTab.Checklists, "Nope"))
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(CommunityCenterListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
        }

        assertEquals("tab/Checklists/bundle/Nope", route())
        compose.onNodeWithTag(CommunityCenterListMetric.SHOPPING_TAG).assertExists()
        compose.onNodeWithContentDescription("${CommunityCenterStrings.TITLE}, Test Farm").assertExists()
        assertTrue(compose.onAllNodesWithTag(BundleScreenMetric.ROW_TAG).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun anUnknownBundleOnExplore_shoppingRowOpensTheShoppingListOnExplore() {
        // ASV-443 (BACKLOG 11.1.3): the fallback list hosted on Explore pushes the shopping list on Explore, as iOS
        // pushes on the stack the page was opened from (`CommunityCenterListViewController.swift:154-158` with
        // `AppShellCoordinator.swift:2237-2244`).
        showShell(ShellTab.Explore)
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        compose.runOnUiThread { navigator().push(CommunityCenterRoutes.bundle(ShellTab.Explore, "Nope")) }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(CommunityCenterListMetric.SHOPPING_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("tab/Explore/bundle/Nope", route())

        compose.onNodeWithTag(CommunityCenterListMetric.SHOPPING_TAG).performClick()

        assertEquals("tab/Explore/communityCenter/shopping", route())
        assertEquals("tab/Explore/communityCenter/shopping", CommunityCenterRoutes.shopping(ShellTab.Explore))
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(ShoppingListMetric.LINE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        // The Checklists hub keeps its own path.
        assertEquals(CommunityCenterRoutes.shopping, CommunityCenterRoutes.shopping(ShellTab.Checklists))
    }

    // The rest

    @Test
    fun aQualityRow_opensItsBaseItem_butChecksOffItsOwnSlot() {
        show("Quality Crops Bundle")

        tapDetails("Parsnip High Quality ×5")
        assertEquals(listOf("(O)24"), opened)

        row("Parsnip High Quality ×5").performClick()
        compose.waitUntil(TIMEOUT) { db.getTrackerProgressDao().allRows(farmId).isNotEmpty() }
        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals(TrackerDomains.CC_STANDARD, stored.domain)
        assertTrue(stored.entityId, stored.entityId.startsWith("quality-crops-bundle."))
        assertFalse(parsnipStored())
    }

    @Test
    fun aSearchThatLeavesNothing_saysNoResults_withNoWayOut() {
        show()

        compose.onNode(hasSetTextAction()).performTextInput("zzz")
        compose.waitUntil(TIMEOUT) { hasText("No results for “zzz”") }

        assertTrue(rows().isEmpty())
        compose.onNodeWithTag(BundleScreenMetric.NO_RESULTS_TAG).assertExists()
        assertFalse(compose.onNodeWithTag(BundleScreenMetric.NO_RESULTS_TAG).fetchSemanticsNode().config.contains(SemanticsActions.OnClick))
        // No empty-state button, and the plank stays.
        ListEmptyState.entries.forEach { assertFalse(it.message, hasText(it.message)) }
        compose.onNodeWithContentDescription("$SPRING_CROPS, 0 of 4").assertExists()
    }

    @Test
    fun aSearch_keepsTheRowsWhoseNameMatches_notTheBundlesName() {
        show()

        compose.onNode(hasSetTextAction()).performTextInput("bean")
        compose.waitUntil(TIMEOUT) { rows().size == 1 }
        assertEquals("Green Bean", rows().single().substringBefore(", "))

        // The bundle's own name keeps nothing whole here.
        compose.onNode(hasSetTextAction()).performTextInput(" spring crops")
        compose.waitUntil(TIMEOUT) { hasText("No results for “bean spring crops”") }
    }

    @Test
    fun missingWithEveryRowDone_showsAllDone_andItsTapShowsCompletedAgain() {
        runBlocking {
            listOf("(O)24", "(O)188", "(O)190", "(O)192").forEach {
                farmStore.setCompleted(farmId, TrackerDomains.CC_STANDARD, "spring-crops-bundle.$it", true)
            }
        }
        listOptions.save(ListDisplayOptions(showCompleted = false), CommunityCenterListModel.LIST_ID)
        val deps = ChecklistsDependencies(farmStore, guideData, listOptions, { 0 }, {}, {})
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { BundleScreen(deps, ShellTab.Checklists, SPRING_CROPS) } }
        }
        compose.waitUntil(TIMEOUT) { hasText(ListEmptyState.AllDone.message) }

        compose.onNodeWithContentDescription("$SPRING_CROPS, 4 of 4").assertExists()
        compose.onAllNodesWithText(ListEmptyState.AllDone.message).onFirst().performClick()

        waitForRows()
        assertEquals(4, rows().size)
        assertTrue(listOptions.options(CommunityCenterListModel.LIST_ID).showCompleted)
    }

    @Test
    fun theSeasonPill_isSavedUnderTheListsId() {
        show()

        compose.onNode(
            hasContentDescription(Season.SUMMER.displayName) and hasClickAction() and
                !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
                hasAnyAncestor(hasContentDescription(CommunityCenterListModel.SEASON_SECTION_TITLE)),
        ).performClick()
        compose.waitUntil(TIMEOUT) { hasText(ListEmptyState.NoMatches.message) }

        assertEquals(
            Season.SUMMER.raw,
            listOptions.options(CommunityCenterListModel.LIST_ID).extras[CommunityCenterListModel.SEASON_EXTRA],
        )
    }

    @Test
    fun aRemixedSpringCrops_saysTheGameUsesFourOfItsSix() {
        runBlocking { farmStore.updateContext(farmId, FarmContext(remixedBundles = true)) }
        show()

        assertEquals(6, rows().size)
        assertTrue(hasText(CommunityCenterStrings.pickNote(4)))
        compose.onNodeWithContentDescription("$SPRING_CROPS, 0 of 4").assertExists()
    }

    // ASV-265: Details inside the row's glass

    /** ASV-689 (BACKLOG 15.28): a finger that moved past touch slop and lifts on Details opens nothing. */
    @Test
    fun aSwipeThatEndsOnDetails_opensNoItem_andTheNextTapDoes() {
        show()

        row("Parsnip").performTouchInput {
            down(Offset(width - (StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx(), centerY))
            moveBy(Offset(-viewConfiguration.touchSlop * 1.2f, 0f))
            up()
        }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), opened)

        tapDetails("Parsnip")
        compose.waitForIdle()
        assertEquals(1, opened.size)
    }

    @Test
    fun aRow_isOneTalkBackStop_withMarkDoneThenDetails_andNoDetailsNodeOfItsOwn() {
        show()

        assertEquals(listOf(StardewComponentStrings.MARK_DONE, CommunityCenterStrings.DETAILS), actions("Parsnip"))
        assertEquals("Parsnip, Spring, Traveling Merchant", rows().first())
        // The button is drawn inside the row, which clears its children's semantics: the row has no child node, and no
        // node says "Details" (the old "Details for Parsnip" stop is gone).
        assertTrue(row("Parsnip").fetchSemanticsNode().children.isEmpty())
        assertTrue(compose.onAllNodesWithText(CommunityCenterStrings.DETAILS).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(hasContentDescription("Details for Parsnip")).fetchSemanticsNodes().isEmpty())
        assertEquals(4, compose.onAllNodesWithTag(BundleScreenMetric.ROW_TAG).fetchSemanticsNodes().size)
    }

    @Test
    fun theDetailsAction_andTheDetailsTap_openTheItem_withoutCheckingItOff() {
        show()

        detailsAction("Parsnip")
        assertEquals(listOf("(O)24"), opened)

        tapDetails("Green Bean")
        compose.waitForIdle()
        assertEquals(listOf("(O)24", "(O)188"), opened)
        assertTrue(db.getTrackerProgressDao().allRows(farmId).isEmpty())
        assertFalse(isChecked("Green Bean"))
    }

    @Test
    fun onARemixedFarm_theSearchResult_opensTheStandardRecord_whileTheListsRouteOpensTheRemixedBundle() {
        runBlocking { farmStore.updateContext(farmId, FarmContext(remixedBundles = true)) }
        val entity = runBlocking {
            SearchProviders.all(guideData).flatMap { it.searchEntities() }.single { it.id == "bundle:spring-crops-bundle" }
        }
        showShell(ShellTab.Checklists)

        compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Checklists, navigator()) }
        waitForRows()

        // iOS `makeBundleDetail(name:)`: the service's record, four items, no pick note.
        assertEquals("tab/Checklists/bundle-record/$SPRING_CROPS", route())
        assertEquals(listOf("Parsnip", "Green Bean", "Cauliflower", "Potato"), rows().map { it.substringBefore(", ") })
        assertFalse(hasText(CommunityCenterStrings.pickNote(4)))
        row("Parsnip").performClick()
        compose.waitUntil(TIMEOUT) { parsnipStored() }

        // The list's route on the same farm: the remixed Spring Crops, six items.
        compose.runOnUiThread { navigator().push(CommunityCenterRoutes.bundle(ShellTab.Checklists, SPRING_CROPS)) }
        compose.waitUntil(TIMEOUT) { route() == "tab/Checklists/bundle/$SPRING_CROPS" }
        compose.waitUntil(TIMEOUT) { rows().size == 6 }
        assertTrue(hasText(CommunityCenterStrings.pickNote(4)))
    }

    @Test
    fun aStandardBundle_hasNoPickNote() {
        show()
        assertFalse(hasText(CommunityCenterStrings.pickNote(4)))
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SPRING_CROPS = "Spring Crops Bundle"
        const val PARSNIP_KEY = "spring-crops-bundle.(O)24"
    }
}
