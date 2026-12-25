package com.pickledgames.stardewvalleyguide.ui.extras

import androidx.compose.ui.geometry.Offset
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.extras.BookDetailModel
import com.pickledgames.stardewvalleyguide.extras.BooksCatalog
import com.pickledgames.stardewvalleyguide.extras.BooksListModel
import com.pickledgames.stardewvalleyguide.extras.ExtrasProgress
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.reflect.KClass

/**
 * ASV-259: the Books list ([BooksListScreen]) and a book's page ([BookDetailScreen]) in the shell, opened from the
 * Checklists hub, over the real `Books.json` and an in-memory Room. Routes are asserted with
 * [ShellNavigator.currentRoute]; planks by what TalkBack reads; a box's state by the row's `selected`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class BooksScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("books-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController
    private var farmId: Long = 0

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell on the Checklists tab, the hub's "Books" row tapped, the plank drawn. */
    private fun openFromTheHub() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(store, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(ExtrasScreenStrings.BOOKS) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitFor(ALL_PLANK)
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    private fun bookRow(id: String) = compose.onNodeWithTag(StardewTrackerListMetric.rowTag(BooksListModel.LIST_ID, id))

    private fun top(label: String): Float =
        compose.onNode(hasContentDescription(label)).fetchSemanticsNode().boundsInRoot.top

    /**
     * A box's state as TalkBack reads it: "Done" or "Not done" (a row is `selected` only when ticked); null while no
     * node has [tag], so a wait can poll it.
     */
    private fun state(tag: String): String? =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

    private fun assertState(tag: String, expected: String) = assertEquals(tag, expected, state(tag))

    private fun isRead(id: String): Boolean = runBlocking { id in ExtrasProgress(store, farmId).readIds().first() }

    // Criteria

    @Test
    fun thePlankCountsEveryBook_andThePowerSectionComesBeforeTheSkillSection() {
        openFromTheHub()
        assertEquals("tab/Checklists/books", route())
        assertTrue(shows(ALL_PLANK))
        assertTrue(top(BooksCatalog.POWER_SECTION) < top(BooksCatalog.SKILL_SECTION))
        assertTrue(top(BooksCatalog.POWER_SECTION) < compose.onNodeWithTag(rowTag(PRICE_CATALOGUE)).fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun aRow_opensItsItem_whoseBooksDetailsOpensThePage_andReadThereTicksTheListsBoxAfterBack() {
        // "Relevant now" (on by default) hides a read book; off, the list keeps it and shows its box ticked.
        ListDisplayOptionsStore(context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE))
            .save(
                ListDisplayOptions().withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF),
                BooksListModel.LIST_ID,
            )
        openFromTheHub()
        assertState(rowTag(PRICE_CATALOGUE), NOT_DONE)

        bookRow(PRICE_CATALOGUE).performScrollTo().performClick()
        waitForRoute("tab/Checklists/item/(UNSOURCED)PriceCatalogue")

        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(BOOKS_DETAILS).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(BOOKS_DETAILS).performScrollTo().performClick()
        waitForRoute("tab/Checklists/book/price-catalogue")
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(BookDetailTags.READ)).fetchSemanticsNodes().isNotEmpty()
        }
        assertState(BookDetailTags.READ, NOT_DONE)
        assertTrue(shows("${BookDetailModel.READ_TITLE}, ${BookDetailModel.POWER_BOOK}"))

        compose.onNodeWithTag(BookDetailTags.READ).performClick()
        compose.waitUntil(TIMEOUT) { isRead(PRICE_CATALOGUE) }
        compose.waitUntil(TIMEOUT) { state(BookDetailTags.READ) == DONE }
        assertEquals("tab/Checklists/book/price-catalogue", route())

        back()
        waitForRoute("tab/Checklists/item/(UNSOURCED)PriceCatalogue")
        back()
        waitForRoute("tab/Checklists/books")
        waitFor("Books, 1 of 26")
        assertState(rowTag(PRICE_CATALOGUE), DONE)
    }

    @Test
    fun theListAndAPageAboveIt_shareTheGroupsOneHolder() {
        openFromTheHub()
        val group = compose.runOnIdle { nav.getBackStackEntry(ExtrasRoutes.booksGroup) }
        val listHolder = compose.runOnIdle { holderIn(group) }
        assertNotNull(listHolder)
        compose.runOnUiThread { ShellNavigator(nav).push(ExtrasRoutes.book(ShellTab.Checklists, PRICE_CATALOGUE)) }
        waitForRoute("tab/Checklists/book/price-catalogue")
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(BookDetailTags.READ)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(group, compose.runOnIdle { nav.getBackStackEntry(ExtrasRoutes.booksGroup) })
        // The page made no holder of its own: it reads the list's, the same instance.
        assertSame(listHolder, compose.runOnIdle { holderIn(nav.getBackStackEntry(ExtrasRoutes.booksGroup)) })
        assertNull(compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })
    }

    /**
     * Opened above the list, the page reads the group's holder; popping the whole group while the page is on top (the
     * tab's root), reselecting the tab mid-fade and redrawing the fading page (a read flag written mid-fade) ends on the
     * root with the group gone, and nothing throws (as #140's quest-page test; review of PR #142).
     *
     * A smoke test of the pop in the real shell: it asserts where the tab ends, not how often the page reads the group's
     * entry, since the shell builds its own [ChecklistsDependencies.backStackEntry] and gives a test no seam to count
     * through (ASV-444, BACKLOG 11.9.3). The fix (the page reads the entry once and never after it is destroyed) is
     * pinned by [aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain].
     */
    @Test
    fun openedFromTheList_thenTheGroupPopped_endsOnTheRootWithTheGroupGone() {
        openFromTheHub()
        compose.runOnUiThread { ShellNavigator(nav).push(ExtrasRoutes.book(ShellTab.Checklists, PRICE_CATALOGUE)) }
        waitForRoute("tab/Checklists/book/price-catalogue")
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(BookDetailTags.READ)).fetchSemanticsNodes().isNotEmpty() }

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { nav.popBackStack(ShellTab.Checklists.rootRoute, inclusive = false) }
        compose.mainClock.advanceTimeBy(FRAME)
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.mainClock.advanceTimeBy(FRAME)
        // A write while the page fades out: the page recomposes with its group's entry already popped.
        runBlocking { ExtrasProgress(store, farmId).toggleRead(PRICE_CATALOGUE) }
        compose.waitUntil(TIMEOUT) { isRead(PRICE_CATALOGUE) }
        repeat(FADE_FRAMES) { compose.mainClock.advanceTimeBy(FRAME) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEquals(ShellTab.Checklists.rootRoute, route())
        assertNull(compose.runOnIdle { ShellNavigator(nav).backStackEntry(ExtrasRoutes.booksGroup) })
    }

    /**
     * The fix itself, pinned without Navigation's timing: the page reads its group's ViewModel store once, on first
     * composition, and never again however often it redraws, so a group entry destroyed under a fading page (whose
     * store Navigation then refuses with a throw) is never touched. Here the "entry" throws on any later read.
     */
    @Test
    fun aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain() {
        val group = DestroyableOwner()
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            backStackEntry = { route -> if (route == ExtrasRoutes.booksGroup) group else null },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { BookDetailScreen(deps, PRICE_CATALOGUE) } }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(BookDetailTags.READ)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, group.reads)
        group.destroyed = true

        compose.onNodeWithTag(BookDetailTags.READ).performClick()
        compose.waitUntil(TIMEOUT) { state(BookDetailTags.READ) == DONE }
        compose.onNodeWithTag(BookDetailTags.READ).performClick()
        compose.waitUntil(TIMEOUT) { state(BookDetailTags.READ) == NOT_DONE }

        assertEquals(1, group.reads)
    }

    /** A group entry stand-in: counts reads of its store and, once [destroyed], throws as Navigation does. */
    private class DestroyableOwner : ViewModelStoreOwner {
        private val store = ViewModelStore()
        var reads = 0
        var destroyed = false
        override val viewModelStore: ViewModelStore
            get() {
                check(!destroyed) { "You cannot access the NavBackStackEntry's ViewModels after it is destroyed" }
                reads += 1
                return store
            }
    }

    /** The books holder already in [owner]'s ViewModel store, or null: never creates one. */
    private fun holderIn(owner: ViewModelStoreOwner): BooksSourceHolder? =
        runCatching {
            ViewModelProvider.create(owner.viewModelStore, NoNewHolder)[BooksSourceHolder.KEY, BooksSourceHolder::class]
        }.getOrNull()

    /** A factory that refuses to create: reading through it finds only a holder already stored. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no books holder in this store")
    }

    @Test
    fun theSkillPill_countsTheSkillBooksAlone() {
        openFromTheHub()
        compose.onNode(
            hasContentDescription(BooksListModel.SKILL_TITLE) and hasClickAction() and
                hasAnyAncestor(hasContentDescription(BooksListModel.KIND_TITLE)),
        ).performClick()
        waitFor("Books, 0 of 7")
        assertTrue(!shows(BooksCatalog.POWER_SECTION))
        assertTrue(shows(BooksCatalog.SKILL_SECTION))
    }

    @Test
    fun aBookPage_onAnotherTab_readsAndWritesWithoutTheList() {
        openFromTheHub()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(ExtrasRoutes.book(ShellTab.Explore, PRICE_CATALOGUE)) }
        waitForRoute("tab/Explore/book/price-catalogue")
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(BookDetailTags.READ)).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(compose.onAllNodes(hasTestTag(BookDetailTags.BOOKSELLER)).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag(BookDetailTags.READ).performClick()
        compose.waitUntil(TIMEOUT) { isRead(PRICE_CATALOGUE) }
    }

    private fun rowTag(id: String) = StardewTrackerListMetric.rowTag(BooksListModel.LIST_ID, id)

    /** ASV-702: a book's box on the list ticks it read without opening it, and ticks it off again. */
    @Test
    fun aBooksBox_onTheList_marksItRead_andUnread() {
        ListDisplayOptionsStore(context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE))
            .save(
                ListDisplayOptions().withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF),
                BooksListModel.LIST_ID,
            )
        openFromTheHub()

        tapRowBox(rowTag(PRICE_CATALOGUE))

        compose.waitUntil(TIMEOUT) { isRead(PRICE_CATALOGUE) }
        waitFor("Books, 1 of 26")
        compose.waitUntil(TIMEOUT) { state(rowTag(PRICE_CATALOGUE)) == DONE }
        assertEquals("tab/Checklists/books", route())

        tapRowBox(rowTag(PRICE_CATALOGUE))
        compose.waitUntil(TIMEOUT) { !isRead(PRICE_CATALOGUE) }
        waitFor(ALL_PLANK)
    }

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapRowBox(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val FRAME = 16L
        const val FADE_FRAMES = 60
        const val PRICE_CATALOGUE = "price-catalogue"
        const val ALL_PLANK = "Books, 0 of 26"
        const val BOOKS_DETAILS = "Books details"
        const val DONE = "Done"
        const val NOT_DONE = "Not done"
    }
}
