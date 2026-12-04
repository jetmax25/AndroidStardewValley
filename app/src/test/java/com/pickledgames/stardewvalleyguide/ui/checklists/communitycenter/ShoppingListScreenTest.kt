package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleShoppingList
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleShoppingListBuilder
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingLine
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingList
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingSourceGroup
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
 * ASV-214: "What can I fill this season" ([ShoppingListScreen]) over the real `Bundles.json`, the item graph and an
 * in-memory Room: the ticket's criteria in the shell where a route is asserted (with [ShellNavigator.currentRoute]),
 * the rest on the screen alone with its item opens recorded.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class ShoppingListScreenTest {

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
        context.getSharedPreferences("cc-shopping-test", Context.MODE_PRIVATE),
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
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        // A new farm: Spring, Standard bundles, nothing checked off.
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell on the Checklists tab with [route] pushed on it. */
    private fun showShell(route: String) {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, startTab = ShellTab.Checklists, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread { navigator().push(route) }
    }

    /** The screen alone, its item opens recorded. */
    private fun show() {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = { opened += it },
            push = {},
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { ShoppingListScreen(deps) } }
        }
        waitForLines()
    }

    private fun waitForLines() {
        compose.waitUntil(TIMEOUT) { lines().isNotEmpty() }
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    // Reading the screen

    /** The lines' TalkBack labels, top to bottom ("Parsnip, For Spring Crops Bundle"). */
    private fun lines(): List<String> = compose.onAllNodesWithTag(ShoppingListMetric.LINE_TAG).fetchSemanticsNodes().map {
        it.config[SemanticsProperties.ContentDescription].single()
    }

    private fun titles(): List<String> = lines().map { it.substringBefore(", ") }

    private fun labelStartsWith(label: String) = SemanticsMatcher("label starts with $label") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()?.startsWith("$label, ") == true
    }

    private fun line(title: String): SemanticsNodeInteraction {
        val matcher = hasTestTag(ShoppingListMetric.LINE_TAG) and labelStartsWith(title)
        // Scrolled into view: the lazy list composes only what fits.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(matcher)
        return compose.onNode(matcher)
    }

    private fun label(title: String): String =
        line(title).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    /** The out-of-season toggle row, scrolled into view (the in-season lines are taller than the window). */
    private fun toggle(): SemanticsNodeInteraction {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(ShoppingListMetric.TOGGLE_TAG))
        return compose.onNodeWithTag(ShoppingListMetric.TOGGLE_TAG)
    }

    private fun toggleLabel(): String =
        toggle().fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    private fun hasText(text: String): Boolean =
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodes(hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    /** The planks and the lines, top to bottom, as drawn: a plank by its title, a line by its title. */
    private fun drawn(): List<String> = compose.onAllNodes(
        hasTestTag(ShoppingListMetric.LINE_TAG) or SemanticsMatcher("heading") { it.config.contains(SemanticsProperties.Heading) },
    ).fetchSemanticsNodes().mapNotNull { node ->
        val label = node.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull() ?: return@mapNotNull null
        if (node.config.contains(SemanticsProperties.Heading)) "# $label" else label.substringBefore(", ")
    }

    /** The lines drawn under the plank [title], before the next plank. */
    private fun under(title: String): List<String> =
        drawn().dropWhile { it != "# $title" }.drop(1).takeWhile { !it.startsWith("# ") }

    // Ticket criteria

    @Test
    fun theCommunityCenterShoppingRow_pushesThisScreen() {
        showShell(ChecklistsHubRoute.CommunityCenter.route)
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(CommunityCenterListMetric.SHOPPING_TAG).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithTag(CommunityCenterListMetric.SHOPPING_TAG).performClick()
        waitForLines()

        assertEquals("tab/Checklists/communityCenter/shopping", route())
        compose.onNodeWithContentDescription("${CommunityCenterStrings.SHOPPING_TITLE}, Test Farm").assertExists()
    }

    @Test
    fun aNewSpringFarm_showsParsnipUnderCrops() {
        show()

        assertTrue(drawn().toString(), "Parsnip" in under("Crops"))
        assertFalse("Parsnip" in under("Forage"))
        assertEquals("Parsnip, For Spring Crops Bundle", label("Parsnip"))
    }

    @Test
    fun outOfSeason_startsCollapsed_andItsRowExpandsIt() {
        show()
        val label = toggleLabel()
        assertTrue(label, label.startsWith("Show ") && label.endsWith(" out-of-season items"))
        val count = label.removePrefix("Show ").substringBefore(" ").toInt()
        assertTrue(count > 0)
        // Melon (Summer Crops) is out of season in Spring: not drawn while collapsed.
        assertFalse(titles().contains("Melon"))

        toggle().performClick()
        compose.waitUntil(TIMEOUT) { toggleLabel() == "Hide $count out-of-season items" }
        assertEquals("Melon, For Summer Crops Bundle\nNext in Summer\n${BundleShoppingList.TRAVELING_CART_LINE}", label("Melon"))

        toggle().performClick()
        compose.waitUntil(TIMEOUT) { toggleLabel() == label }
        assertFalse(titles().contains("Melon"))
    }

    @Test
    fun tappingParsnip_opensItsItem_onThisTab() {
        showShell(CommunityCenterRoutes.shopping)
        waitForLines()

        line("Parsnip").performClick()

        compose.waitUntil(TIMEOUT) { route() == "tab/Checklists/item/(O)24" }
    }

    @Test
    fun tickingParsnipOnTheBundleScreen_andComingBack_dropsIt() {
        showShell(CommunityCenterRoutes.shopping)
        waitForLines()
        assertTrue(titles().contains("Parsnip"))

        compose.runOnUiThread { navigator().push(CommunityCenterRoutes.bundle(ShellTab.Checklists, SPRING_CROPS)) }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(BundleScreenMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(
            hasTestTag(BundleScreenMetric.ROW_TAG) and SemanticsMatcher("Parsnip") { node ->
                node.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()
                    ?.startsWith("Parsnip, Spring") == true
            },
        ).performClick()
        compose.waitUntil(TIMEOUT) { db.getTrackerProgressDao().allRows(farmId).any { it.completed } }

        compose.runOnUiThread { nav.popBackStack() }
        compose.waitUntil(TIMEOUT) { route() == "tab/Checklists/communityCenter/shopping" }
        waitForLines()
        compose.waitUntil(TIMEOUT) { !titles().contains("Parsnip") }
        // The quality line is another slot, still open.
        assertTrue(titles().contains("Parsnip High Quality ×5"))
    }

    // The rest

    @Test
    fun aQualityLine_opensItsBaseItem() {
        show()
        line("Parsnip High Quality ×5").performClick()
        assertEquals(listOf("(O)24"), opened)
    }

    @Test
    fun aMoneyLine_hasNoTap() {
        show()
        // The Vault's bundles are in every season: Other.
        val money = line("2,500g").fetchSemanticsNode().config
        assertFalse(money.contains(SemanticsActions.OnClick))
        line("Parsnip").fetchSemanticsNode().config.let { assertTrue(it.contains(SemanticsActions.OnClick)) }
    }

    @Test
    fun aSearch_matchesTheBundleName_andNothingMatchedClearsOnTap() {
        show()

        compose.onNode(hasSetTextAction()).performTextInput("spring crops")
        compose.waitUntil(TIMEOUT) { !titles().contains("Parsnip High Quality ×5") }
        assertTrue(titles().contains("Parsnip"))

        compose.onNode(hasSetTextAction()).performTextInput("zzz")
        compose.waitUntil(TIMEOUT) { hasText(ListEmptyState.NoMatches.message) }
        assertTrue(lines().isEmpty())

        compose.onAllNodesWithText(ListEmptyState.NoMatches.message).onFirst().performClick()
        waitForLines()
        assertTrue(titles().contains("Parsnip"))
    }

    @Test
    fun aWinterFarm_movesParsnipOutOfSeason_withItsNextSeason() {
        runBlocking { farmStore.updateContext(farmId, FarmContext(season = Season.WINTER)) }
        show()

        assertFalse(titles().contains("Parsnip"))
        toggle().performClick()
        assertEquals(
            "Parsnip, For Spring Crops Bundle\nNext in Spring\n${BundleShoppingList.TRAVELING_CART_LINE}",
            label("Parsnip"),
        )
    }

    // The note header and the collapsed row (backlog 9.2.5): a farm with nothing left in season

    /** A new Spring farm's real list with every in-season line filled: only the out-of-season lines are left. */
    private fun nothingInSeason(): ShoppingList = runBlocking {
        val farm = farmStore.farms().first().single { it.id == farmId }
        val rooms = CommunityCenterRooms(farmStore, guideData).rooms(farm).first()
        BundleShoppingListBuilder.of(guideData).build(rooms, Season.SPRING).copy(inSeason = emptyList())
    }

    /** [ShoppingListContent] over [list], with no farm line and no sprites. */
    private fun showContent(list: ShoppingList) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                ShoppingListContent(list = list, store = listOptions, farmName = null, sprite = { null }, onOpen = {})
            }
        }
        compose.waitForIdle()
    }

    /** The note header's words (its text, merged), or null when no note is drawn. */
    private fun noteText(): String? =
        compose.onAllNodesWithTag(ShoppingListMetric.NOTE_TAG).fetchSemanticsNodes().singleOrNull()?.let { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.joinToString()
                ?: node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        }

    @Test
    fun nothingLeftInSeason_showsTheNoteHeader_andTheCollapsedShowRow() {
        val list = nothingInSeason()
        val count = list.outOfSeason.size
        assertTrue(count > 1)
        showContent(list)

        assertEquals(BundleShoppingList.NOTHING_THIS_SEASON, noteText())
        assertEquals("Show $count out-of-season items", toggleLabel())
        assertTrue(drawn().toString(), "# ${BundleShoppingList.OUT_OF_SEASON_TITLE}" in drawn())
        assertTrue("collapsed: no line drawn", lines().isEmpty())

        toggle().performClick()
        compose.waitUntil(TIMEOUT) { toggleLabel() == "Hide $count out-of-season items" }
        assertTrue(lines().isNotEmpty())
    }

    @Test
    fun everyBundleFilled_showsTheOtherNote_andNoShowRow() {
        showContent(ShoppingList(inSeason = emptyList(), outOfSeason = emptyList()))

        assertEquals(BundleShoppingList.NOTHING_AT_ALL, noteText())
        assertTrue(compose.onAllNodesWithTag(ShoppingListMetric.TOGGLE_TAG).fetchSemanticsNodes().isEmpty())
        assertTrue(lines().isEmpty())
    }

    @Test
    fun aSearch_showsNoNote() {
        showContent(nothingInSeason())
        compose.onNode(hasSetTextAction()).performTextInput("summer")
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithTag(ShoppingListMetric.NOTE_TAG).fetchSemanticsNodes().isEmpty())
        assertTrue(toggleLabel().startsWith("Show "))
    }

    // The sprite (ASV-338 review): a money line draws the gold coin, with or without the item graph.

    @Test
    fun aMoneyLine_drawsTheGoldCoin() {
        val money = ShoppingLine(
            id = "2,500g|any", name = "2,500g", itemId = null, quantity = 1, minQuality = null,
            bundles = listOf("2,500g Bundle"), seasons = emptyList(), travelingMerchant = false,
            group = ShoppingSourceGroup.OTHER, isInSeason = true, nextSeason = null,
        )
        val graph = runBlocking { guideData.itemGraph() }
        assertEquals(CommunityCenterListMetric.GOLD_ART, ShoppingListMetric.sprite(money, graph))
        assertEquals(CommunityCenterListMetric.GOLD_ART, ShoppingListMetric.sprite(money, null))
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SPRING_CROPS = "Spring Crops Bundle"
    }
}
