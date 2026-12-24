package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.testing.WideWindows
import com.pickledgames.stardewvalleyguide.testing.enableTalkBack
import com.pickledgames.stardewvalleyguide.testing.talkBackOrder
import com.pickledgames.stardewvalleyguide.today.TodaySectionKind
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsListScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingListMetric
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingScreen
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewColumnsGrid
import com.pickledgames.stardewvalleyguide.ui.design.StardewTab
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.today.TodayBirthdays
import com.pickledgames.stardewvalleyguide.ui.today.TodayContent
import com.pickledgames.stardewvalleyguide.ui.today.TodayInSeason
import com.pickledgames.stardewvalleyguide.ui.today.TodaySectionActions
import com.pickledgames.stardewvalleyguide.ui.today.TodaySections
import com.pickledgames.stardewvalleyguide.ui.today.TodaySprite
import com.pickledgames.stardewvalleyguide.ui.today.todayDependencies
import com.pickledgames.stardewvalleyguide.ui.today.todayItemSprite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-672: the lists in columns on a tablet, beside the sidebar as the split shell draws them. Two goldens (the
 * Fishing and Achievements lists; Today's two columns are `SplitShellScreenshotTest`'s `split_today_tablet`) and a tick in a two-column list.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = WideWindows.TABLET)
class WideColumnsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun todayStandsInTwoColumns() {
        val (state, sprite) = settledToday()
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewShell(farmName = "Sunny Farm", startTab = ShellTab.Today, todayRoot = { SettledToday(state, sprite) })
            }
        }
        compose.waitForIdle()
        val birthdays = plank(TodayStrings.BIRTHDAYS_TODAY)
        val inSeason = plank(TodayStrings.IN_SEASON_NOW)
        assertEquals("the first two cards stand side by side", birthdays.top, inSeason.top)
        assertTrue(inSeason.left > birthdays.right - 24.dp)
    }

    /** Content wide enough for three columns: Today still has two (iOS), so a card is wider than a third of it. */
    @Test
    @Config(qualifiers = "w1600dp-h1000dp-xhdpi")
    fun todayNeverHasAThirdColumn() {
        val (state, sprite) = settledToday()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewShell(farmName = "Sunny Farm", startTab = ShellTab.Today, todayRoot = { SettledToday(state, sprite) })
            }
        }
        compose.waitForIdle()
        val card = plank(TodayStrings.BIRTHDAYS_TODAY)
        assertTrue("the card is ${card.right - card.left} wide", card.right - card.left > 600.dp)
    }

    /** Cards side by side are each read whole: the first line's two, then the second line's two sections. */
    @Test
    @Config(qualifiers = "w1194dp-h2000dp-xhdpi")
    fun talkBackReadsEachTodayCardWhole() {
        enableTalkBack()
        val (state, sprite) = settledToday()
        lateinit var host: View
        compose.setContent {
            host = LocalView.current
            StardewTheme(darkTheme = false, language = "en") {
                Box(Modifier.width(874.dp).fillMaxHeight()) { SettledToday(state, sprite) }
            }
        }
        compose.waitForIdle()
        val order = compose.talkBackOrder(host)
        fun at(label: String) = order.indexOfFirst { it.startsWith(label) }.also { assertTrue("$label in $order", it >= 0) }
        val birthdays = at(TodayStrings.BIRTHDAYS_TODAY)
        val lastGift = at("Stardrop Tea")
        val inSeason = at(TodayStrings.IN_SEASON_NOW)
        assertTrue("$order", birthdays < lastGift && lastGift < inSeason)
        val closures = at(TodayStrings.title(TodaySectionKind.SHOP_CLOSURES))
        val closed = at("Harvey")
        val everyone = at(TodayStrings.title(TodaySectionKind.WHERE_IS_EVERYONE))
        assertTrue("$order", inSeason < closures && closures < closed && closed < everyone)
    }

    /** "In season now" is one group too: in the first column it is read whole before the card beside it. */
    @Test
    fun talkBackReadsInSeasonWholeBeforeACardBesideIt() {
        enableTalkBack()
        val (state, sprite) = settledToday()
        lateinit var host: View
        compose.setContent {
            host = LocalView.current
            StardewTheme(darkTheme = false, language = "en") {
                Box(Modifier.width(874.dp).fillMaxHeight()) {
                    StardewColumnsGrid(inset = 0.dp, maximum = 2) {
                        TodayInSeason(state, {}, {}, {}, {}, {}, sprite)
                        TodayBirthdays(state, {}, {}, sprite)
                    }
                }
            }
        }
        compose.waitForIdle()
        val order = compose.talkBackOrder(host)
        val inSeason = order.indexOf(TodayStrings.IN_SEASON_NOW)
        val forage = order.indexOfFirst { it.startsWith(TodayStrings.FORAGE) }
        val birthdays = order.indexOf(TodayStrings.BIRTHDAYS_TODAY)
        assertTrue("$order", inSeason in 0 until forage && forage < birthdays)
    }

    private fun plank(title: String) =
        compose.onNodeWithContentDescription(title).getUnclippedBoundsInRoot()

    @Test fun fishing_tablet() {
        val (deps, _) = fishingDeps()
        showBesideSidebar(deps) { FishingScreen(deps, ShellTab.Checklists) }
        waitForRows()
        assertTwoColumns()
        compose.onRoot().captureRoboImage("src/test/screenshots/wide_fishing_tablet.png")
    }

    @Test fun achievements_tablet() {
        val (deps, _) = fishingDeps()
        showBesideSidebar(deps) { AchievementsListScreen(deps, ShellTab.Checklists) }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription("Achievements, 0 of 39")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        val rows = compose.onAllNodes(tagged("tracker.achievements.")).fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals("two columns", 2, rows.map { it.left }.distinct().size)
        compose.onRoot().captureRoboImage("src/test/screenshots/wide_achievements_tablet.png")
    }

    @Test
    fun aTickInTwoColumnsPersistsAndKeepsItsColumn_untilCompletedAreHidden() {
        val (deps, farmId) = fishingDeps()
        showBesideSidebar(deps) { FishingScreen(deps, ShellTab.Checklists) }
        waitForRows()
        assertTwoColumns()
        val names = rowNames()
        // An unticked row of the second column.
        val index = names.indices.first { it % 2 == 1 && "Mark done" in actions(rowNode(names[it])) }
        val second = names[index]
        val before = row(second)
        val done = runBlocking { deps.farmStore.completedIds(farmId, TrackerDomains.FISH).first() }
        check(rowNode(second), "Mark done")
        compose.waitUntil(TIMEOUT) {
            runBlocking { deps.farmStore.completedIds(farmId, TrackerDomains.FISH).first() }.size == done.size + 1
        }
        compose.waitUntil(TIMEOUT) { actions(rowNode(second)).contains("Mark not done") }
        compose.waitForIdle()
        assertEquals("a ticked row stays where it was", before, row(second))
        assertEquals(names, rowNames())

        val ticked = names.filter { "Mark not done" in actions(rowNode(it)) }
        assertTrue(second in ticked && ticked.size == 2)
        compose.onNodeWithContentDescription("Missing").performClick()
        compose.waitUntil(TIMEOUT) { second !in rowNames() }
        compose.waitForIdle()
        // Hidden rows leave, and the rest close up in the list's order, a line at a time.
        val left = names - ticked.toSet()
        assertEquals(left.take(4), rowNames().take(4))
        assertTwoColumns()
    }

    private fun tagged(prefix: String) = androidx.compose.ui.test.SemanticsMatcher("tag $prefix*") { node ->
        node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { null }
            ?.startsWith(prefix) == true
    }

    private fun rowNodes() = compose.onAllNodes(hasTestTag(FishingListMetric.ROW_TAG)).fetchSemanticsNodes()

    private fun rowNames(): List<String> = rowNodes().map {
        it.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].first()
    }

    private fun rowNode(name: String) = rowNodes().first {
        it.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].first() == name
    }

    private fun row(name: String) = rowNode(name).boundsInRoot

    private fun actions(node: androidx.compose.ui.semantics.SemanticsNode) =
        node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.CustomActions) { null }
            .orEmpty().map { it.label }

    private fun check(node: androidx.compose.ui.semantics.SemanticsNode, action: String) {
        val found = node.config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].first { it.label == action }
        compose.runOnUiThread { found.action() }
    }

    private fun waitForRows() {
        compose.waitUntil(TIMEOUT) { rowNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun assertTwoColumns() {
        val rows = rowNodes().map { it.boundsInRoot }
        assertEquals("two columns", 2, rows.map { it.left }.distinct().size)
        assertEquals(rows[0].top, rows[1].top)
    }

    private fun fishingDeps(): Pair<ChecklistsDependencies, Long> {
        val db = room.db
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val farmStore = FarmStore(
            db.getFarmDao(),
            db.getTrackerProgressDao(),
            context.getSharedPreferences("wide-columns-test", Context.MODE_PRIVATE),
            room.io,
        )
        val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = 1, season = "spring"))
        // Sardine, (O)131: a Spring fish, so one box is checked.
        runBlocking { farmStore.setCompleted(farmId, TrackerDomains.FISH, "(O)131", true) }
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        return deps to farmId
    }

    private fun showBesideSidebar(deps: ChecklistsDependencies, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) {
                    Row(Modifier.fillMaxSize().background(StardewTheme.colors.surfaceScreen)) {
                        StardewSidebar(
                            tabs = ShellTab.entries.map { StardewTab(trc("AppShell", it.title), it.key) },
                            selectedIndex = ShellTab.Checklists.ordinal,
                            onSelect = {},
                            width = ShellLayoutChooser.sidebarWidthDp(1194).dp,
                        )
                        Box(Modifier.weight(1f)) { content() }
                    }
                }
            }
        }
    }

    /** Today's settled state on Sunny, Summer 13 Year 1, and the host's sprite over the shipped item graph. */
    private fun settledToday(): Pair<TodayUiState, TodaySprite> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = room.db
        val preferences = context.getSharedPreferences("wide-columns-today", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val guide = GuideDataTestFiles.guideData()
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
        Dispatchers.setMain(UnconfinedTestDispatcher())
        // The view model is cleared when the state is read, so its collectors stop before the next test.
        val owner = ViewModelStore()
        try {
            return runBlocking {
                val id = db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
                store.updateContext(id, FarmContext(day = 13, season = Season.SUMMER, year = 1))
                val model = owned(owner, TodayViewModel(todayDependencies(store, guide, preferences) { null }))
                withTimeout(30_000) {
                    model.state.first { it.dateText.isNotEmpty() }
                    model.waitForLoad()
                    model.state.first { it.snapshot != null && it.inSeasonLoaded && !it.isLoading }
                }
                val state = model.state.value
                assertEquals(listOf("Alex"), state.birthdays)
                state to todayItemSprite(guide.itemGraph())
            }
        } finally {
            owner.clear()
            Dispatchers.resetMain()
        }
    }

    /** [model], owned by [store], so clearing the store clears it (`onCleared`, its scope cancelled). */
    private fun owned(store: ViewModelStore, model: TodayViewModel): TodayViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = model as T
        }
        return ViewModelProvider(store, factory)[TodayViewModel::class.java]
    }

    @Composable
    private fun SettledToday(state: TodayUiState, sprite: TodaySprite) {
        TodayContent(
            state = state,
            onNextDay = {},
            onOpenVillager = {},
            onOpenItem = {},
            onOpenCrops = {},
            onOpenFishing = {},
            onToggleForageExpanded = {},
            onToggleForage = {},
            sprite = sprite,
            sections = { TodaySections(state, TodaySectionActions(), sprite) },
        )
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
