package com.pickledgames.stardewvalleyguide.l10n

import org.junit.Assert.assertNotEquals
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.coroutines.CoroutineContext
import com.pickledgames.stardewvalleyguide.planner.FarmLayoutModel
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import android.os.Looper
import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.runComposition
import androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasTextEqualTo
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.goals.GoalKind
import com.pickledgames.stardewvalleyguide.goals.GoalStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.pro.PurchaseEvent
import com.pickledgames.stardewvalleyguide.pro.PurchasesManagerTest
import com.pickledgames.stardewvalleyguide.pro.ProModel
import com.pickledgames.stardewvalleyguide.reminders.NotificationAccess
import com.pickledgames.stardewvalleyguide.reminders.ProSettingsModel
import com.pickledgames.stardewvalleyguide.reminders.ReminderAlarmReceiver
import com.pickledgames.stardewvalleyguide.reminders.ReminderFacts
import com.pickledgames.stardewvalleyguide.reminders.ReminderPreferences
import com.pickledgames.stardewvalleyguide.reminders.ReminderRequest
import com.pickledgames.stardewvalleyguide.reminders.ReminderScheduler
import com.pickledgames.stardewvalleyguide.reminders.ReminderSettings
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.farmDestinations
import com.pickledgames.stardewvalleyguide.ui.goals.GoalPlannerTags
import com.pickledgames.stardewvalleyguide.ui.planner.CropPlannerTags
import com.pickledgames.stardewvalleyguide.ui.planner.FarmLayoutTags
import com.pickledgames.stardewvalleyguide.ui.planner.PlannerRoutes
import com.pickledgames.stardewvalleyguide.ui.planner.SeasonPlanTags
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.ProScreen
import com.pickledgames.stardewvalleyguide.ui.reminders.ProSettingsScreen
import com.pickledgames.stardewvalleyguide.ui.reminders.ProSettingsTags
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import com.pickledgames.stardewvalleyguide.widgets.LiveWidget
import com.pickledgames.stardewvalleyguide.widgets.LocaleChangedReceiver
import com.pickledgames.stardewvalleyguide.widgets.PerfectionWidget
import com.pickledgames.stardewvalleyguide.widgets.SnapshotWidget
import com.pickledgames.stardewvalleyguide.widgets.WidgetKind
import com.pickledgames.stardewvalleyguide.widgets.WidgetRefresher
import com.pickledgames.stardewvalleyguide.widgets.WidgetSnapshot
import com.pickledgames.stardewvalleyguide.widgets.WidgetSnapshotStore
import com.pickledgames.stardewvalleyguide.widgets.widgetSnapshot
import com.pickledgames.stardewvalleyguide.planner.PlanText
import com.pickledgames.stardewvalleyguide.pro.ProAlert
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isRoot
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import com.pickledgames.stardewvalleyguide.planner.CoverageTool
import com.pickledgames.stardewvalleyguide.planner.CropGridItem
import com.pickledgames.stardewvalleyguide.planner.CropGridRecord
import com.pickledgames.stardewvalleyguide.planner.CropGridStore
import java.util.Locale
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.widgets.WidgetText
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Collections
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Sprint 8 surfaces (ASV-668; group `pro`): the paywall, the reminder settings and the planners in pseudo and
 * German, the widgets in German, a reminder posted after a language change, and the widgets' redraw on one.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class ProL10nTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("pro-l10n-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy {
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    }
    private val guide = GuideDataTestFiles.guideData()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val placed = WidgetRefresher.placed
    private val added = WidgetRefresher.onWidgetAdded
    private val redraw = WidgetRefresher.redrawWidgets
    private val scheduler = ReminderAlarmReceiver.scheduler

    @After
    fun restore() {
        scope.cancel()
        WidgetRefresher.placed = placed
        WidgetRefresher.onWidgetAdded = added
        WidgetRefresher.redrawWidgets = redraw
        ReminderAlarmReceiver.scheduler = scheduler
        SnapshotWidget.language.value = "en"
        SnapshotWidget.written = { WidgetSnapshotStore.lastWritten }
        preferences.edit().clear().commit()
    }

    /**
     * "Hazel" is the test's farm, and "4,99 €" the store's price. The planners' amounts keep iOS's "g" and the
     * reminder time is the device's clock text.
     */
    private val sweep by lazy { sweepOf("pro", "component") }

    private fun sweepOf(vararg groups: String) =
        L10nSweep(compose, *groups, seeded = listOf("Hazel", "4,99 €", "7:00 PM", "0g", "15g", "20g", "35g"))

    @Composable
    private fun Themed(content: @Composable () -> Unit) {
        StardewTheme(darkTheme = false) { content() }
    }

    // The paywall and the reminder settings

    @Test
    fun paywallAndItsAlerts() {
        for (isPro in listOf(false, true)) {
            sweep.screen { Themed { Paywall(FakeProPurchases(), isPro) } }
        }
        val events = listOf(
            PurchaseEvent.Purchased to ProAlert.Purchased,
            PurchaseEvent.Pending to ProAlert.Pending,
            PurchaseEvent.Failed(null) to ProAlert.PurchaseFailed,
            PurchaseEvent.Restored to ProAlert.Restored,
            PurchaseEvent.NothingToRestore to ProAlert.NothingToRestore,
            PurchaseEvent.RestoreFailed(null) to ProAlert.RestoreFailed,
        )
        for ((event, alert) in events) {
            var purchases = FakeProPurchases()
            sweep.screen(open = {
                compose.runOnUiThread { assertTrue(purchases.events.tryEmit(event)) }
                compose.waitUntil(TIMEOUT) { tr(alert.message) in sweep.texts() }
            }) {
                purchases = remember { FakeProPurchases() }
                Themed { Paywall(purchases, false) }
            }
        }
    }

    @Composable
    private fun Paywall(purchases: FakeProPurchases, isPro: Boolean) {
        val model = remember(purchases) { ProModel(purchases, MutableStateFlow(isPro), scope) }
        ProScreen(model, onPurchase = {})
    }

    @Test
    fun reminderSettings() {
        ReminderPreferences(preferences).save(ReminderSettings(isEnabled = true, minutesAfterMidnight = 19 * 60))
        val refused = object : NotificationAccess {
            override fun needsRequest() = false
            override fun allowed() = false
        }
        for (isPro in listOf(true, false)) {
            sweep.screen {
                Themed {
                    val model = remember {
                        ProSettingsModel(ReminderPreferences(preferences), MutableStateFlow(isPro), refused) {}
                            .also { it.onPermissionResult(false) }
                    }
                    ProSettingsScreen(model, onShowPaywall = {})
                }
            }
        }
    }

    // The planners

    private val farmId by lazy { room.db.getFarmDao().insertFarm(Farm("Hazel", FarmType.Standard)) }

    /** A planner route over the test's farm, hosted as the Farm tab hosts it. */
    @Composable
    private fun Planner(route: String, isPro: Boolean = true) {
        val environment = remember {
            val coop = CoopTestPlayers(store, preferences, room.scope())
            liveShellEnvironment(guide, store, FeedbackComposer(NoMail), room.scope(), coop.coop)
        }
        val deps = remember {
            FarmDependencies(
                guideData = guide,
                farmStore = store,
                push = {},
                openItem = {},
                listDisplayOptions = ListDisplayOptionsStore(preferences),
                sprite = { SpriteResolver.resolve(context, it) },
                isPro = MutableStateFlow(isPro),
                onShowPaywall = {},
            )
        }
        Themed {
            CompositionLocalProvider(LocalShellEnvironment provides environment) {
                val nav = rememberNavController()
                NavHost(nav, startDestination = "home") {
                    composable("home") {}
                    farmDestinations(ShellTab.Farm) { deps }
                }
                LaunchedEffect(Unit) { nav.navigate(route) }
            }
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    /** A menu is a window of its own. */
    private fun openMenu(tag: String) {
        click(tag)
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(isRoot()).fetchSemanticsNodes().size > 1 }
    }

    private fun click(tag: String) {
        waitFor(hasTestTag(tag))
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test
    fun cropPlannerAndLockedPlanners() {
        check(farmId > 0)
        val crop = "tab/Farm/cropPlanner"
        sweep.screen(open = { waitFor(hasTestTag(CropPlannerTags.LAYOUT)) }) { Planner(crop) }
        for (route in listOf(PlannerRoutes.seasonPlan(ShellTab.Farm), PlannerRoutes.layout(ShellTab.Farm))) {
            // The lock is the body; the bar's title draws before it.
            sweep.screen(open = { waitFor(hasContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true)) }) {
                Planner(route, isPro = false)
            }
        }
    }

    @Test
    fun seasonPlanWithItsEditorMenusAndDialog() {
        check(farmId > 0)
        val route = PlannerRoutes.seasonPlan(ShellTab.Farm)
        sweep.screen(open = { waitFor(hasTestTag(SeasonPlanTags.EMPTY)) }) { Planner(route) }
        sweep.screen(open = {
            click(SeasonPlanTags.ADD_PLANTING)
            waitFor(hasTestTag(SeasonPlanTags.ADD))
        }) { Planner(route) }
        for (menu in listOf(SeasonPlanTags.SEASON, SeasonPlanTags.QUALITY)) {
            sweep.screen(open = { openMenu(menu) }) { Planner(route) }
        }
        for (menu in listOf(SeasonPlanTags.FERTILIZER, SeasonPlanTags.REPLANT)) {
            sweep.screen(open = {
                click(SeasonPlanTags.ADD_PLANTING)
                openMenu(menu)
            }) { Planner(route) }
        }
        // A plan with a line, committed, and its remove question.
        val add = {
            click(SeasonPlanTags.ADD_PLANTING)
            click(SeasonPlanTags.ADD)
            waitFor(hasTestTag(SeasonPlanTags.line(0)))
        }
        sweep.screen(open = {
            add()
            click(SeasonPlanTags.line(0))
            compose.waitUntil(TIMEOUT) { PlanText.CANCEL_TITLE in sweep.texts() }
        }) { Planner(route) }
        sweep.screen(open = {
            add()
            click(SeasonPlanTags.COMMIT)
            waitFor(hasTestTag(SeasonPlanTags.COMMITTED))
        }) { Planner(route) }
    }

    @Test
    fun farmLayoutWithItsMenuToolsAndDialog() {
        check(farmId > 0)
        val route = PlannerRoutes.layout(ShellTab.Farm)
        val loaded = { waitFor(hasTestTag(FarmLayoutTags.GRID)) }
        sweep.screen(open = loaded) { Planner(route) }
        sweep.screen(open = { openMenu(FarmLayoutTags.TOOL) }) { Planner(route) }
        // The grid's own action opens the prompt, as TalkBack reaches it.
        val openPrompt = {
            loaded()
            val grid = compose.onNodeWithTag(FarmLayoutTags.GRID).fetchSemanticsNode()
            compose.runOnUiThread { grid.config[SemanticsActions.CustomActions].first().action() }
            waitFor(hasTestTag(FarmLayoutTags.PROMPT))
        }
        sweep.screen(open = openPrompt) { Planner(route) }
        // The first pass places the tool; the later ones read it from the farm.
        var placedOnce = false
        sweep.screen(open = {
            loaded()
            if (!placedOnce) {
                openPrompt()
                compose.onNodeWithTag(FarmLayoutTags.CONFIRM).performClick()
            }
            placedOnce = true
            waitFor(hasTestTag(FarmLayoutTags.CLEAR))
        }) { Planner(route) }
        sweep.screen(open = {
            click(FarmLayoutTags.CLEAR)
            waitFor(hasTestTag(FarmLayoutTags.PROMPT))
        }) { Planner(route) }
    }

    @Test
    fun goalPlanner() {
        // Season names stay English here only, as iOS.
        val goals = sweepOf("pro", "pro-goals", "component")
        val route = "tab/Farm/goalPlanner"
        check(farmId > 0)
        goals.screen(open = { waitFor(hasTestTag(GoalPlannerTags.START)) }) { Planner(route) }
        runBlocking { GoalStore(store, farmId).add(GoalKind.COMMUNITY_CENTER.raw, Season.WINTER, 1) }
        goals.screen(open = { waitFor(hasTestTag(GoalPlannerTags.REMOVE)) }) { Planner(route) }
        for (menu in listOf(GoalPlannerTags.PICKER, GoalPlannerTags.SEASON)) {
            goals.screen(open = {
                waitFor(hasTestTag(GoalPlannerTags.REMOVE))
                openMenu(menu)
            }) { Planner(route) }
        }
    }

    /** The plans of the two goals with no deadline: their section titles, group names and row subtitles. */
    @Test
    fun goalPlannerPerfectionAndWalnutRoom() {
        val goals = sweepOf("pro", "pro-goals", "component")
        val route = "tab/Farm/goalPlanner"
        check(farmId > 0)
        val stored = GoalStore(store, farmId)
        for (kind in listOf(GoalKind.PERFECTION, GoalKind.WALNUT_ROOM)) {
            runBlocking {
                stored.goals().first().forEach { stored.remove(it.id) }
                stored.add(kind.raw, null, null)
            }
            goals.screen(open = { waitFor(hasTestTag(GoalPlannerTags.REMOVE)) }) { Planner(route) }
        }
    }

    // What the planners store

    /**
     * A goal added and checked off, "Commit to farm" and a layout saved in German write what the same taps write in
     * English.
     */
    @Test
    fun plannerWritesInGermanStoreWhatEnglishStores() {
        var generation by mutableStateOf(0)
        var route by mutableStateOf<String?>(null)
        compose.setContent {
            key(generation) { route?.let { Planner(it) } }
        }

        fun show(next: String) {
            compose.runOnUiThread {
                route = next
                generation++
            }
            compose.waitForIdle()
        }

        /** Every stored row of [id], without the ids and times made new on each write. */
        fun rows(id: Long): List<String> = room.db.getTrackerProgressDao().allRows(id)
            .map { "${it.domain}|${it.entityId}|${it.playerId}|${it.completed}|${it.intValue}|${it.textValue}" }
            .map { it.replace(UUID, "<id>").replace(TIME, "<time>") }
            .sorted()

        fun write(language: String): List<String> {
            if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language)
            val id = runBlocking { store.createFarm(language, FarmType.Standard).also { store.selectFarm(it) } }

            fun await(changed: List<String>) = compose.waitUntil(TIMEOUT) { rows(id) != changed }

            show("tab/Farm/goalPlanner")
            var before = rows(id)
            click(GoalPlannerTags.START)
            await(before)
            waitFor(hasTestTag(GoalPlannerTags.REMOVE))
            val box = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
            waitFor(box)
            before = rows(id)
            compose.onAllNodes(box, useUnmergedTree = true)[0].performSemanticsAction(SemanticsActions.OnClick)
            await(before)

            show(PlannerRoutes.seasonPlan(ShellTab.Farm))
            click(SeasonPlanTags.ADD_PLANTING)
            click(SeasonPlanTags.ADD)
            waitFor(hasTestTag(SeasonPlanTags.line(0)))
            before = rows(id)
            click(SeasonPlanTags.COMMIT)
            await(before)
            waitFor(hasTestTag(SeasonPlanTags.COMMITTED))

            show(PlannerRoutes.layout(ShellTab.Farm))
            waitFor(hasTestTag(FarmLayoutTags.GRID))
            before = rows(id)
            val grid = compose.onNodeWithTag(FarmLayoutTags.GRID).fetchSemanticsNode()
            compose.runOnUiThread { grid.config[SemanticsActions.CustomActions].first().action() }
            waitFor(hasTestTag(FarmLayoutTags.PROMPT))
            compose.onNodeWithTag(FarmLayoutTags.CONFIRM).performClick()
            await(before)
            compose.waitForIdle()
            return rows(id)
        }

        val english = write("en")
        val german = write("de")

        assertTrue(english.toString(), english.size >= 4)
        assertEquals(english, german)
    }

    /** The models outlive the screen's redraw: their rows are made again in the new language. */
    @Test
    fun plannerRowsFollowALanguageChange() {
        runBlocking {
            CropGridStore(store).save(
                farmId, CropGridRecord(15, 15, listOf(CropGridItem(CoverageTool.IRIDIUM_SPRINKLER.kind, 3, 3))),
            )
        }
        val english = context.resources.configuration
        var configuration by mutableStateOf(english)
        var route by mutableStateOf(PlannerRoutes.layout(ShellTab.Farm))
        compose.setContent {
            CompositionLocalProvider(LocalConfiguration provides configuration) {
                key(route) { Planner(route) }
            }
        }

        fun says(words: String) = compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription(words, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }

        fun switch(language: String) {
            if (language == "de") L10nTestAssets.use("de") else L10n.use("en", null)
            compose.runOnUiThread {
                configuration = Configuration(english).apply { setLocale(Locale.forLanguageTag(language)) }
            }
        }

        says("Iridium Sprinkler, waters")
        switch("de")
        says("Iridium Sprinkler, bewässert")

        switch("en")
        compose.runOnUiThread { route = PlannerRoutes.seasonPlan(ShellTab.Farm) }
        click(SeasonPlanTags.ADD_PLANTING)
        click(SeasonPlanTags.ADD)
        says("Planted Spring 1")
        switch("de")
        says("Gepflanzt")
    }

    /** A large layout is counted off the caller's thread; the same language again must not count it again. */
    @Test
    fun aLayoutIsCountedAgainOnlyForAnotherLanguage() {
        val tasks = ArrayDeque<Runnable>()
        val compute = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                tasks += block
            }
        }
        val grid = CropGridStore(store)
        val items = (0 until 30).map { CropGridItem(CoverageTool.DELUXE_SCARECROW.kind, it, it) }
        runBlocking { grid.save(farmId, CropGridRecord(30, 30, items)) }
        val farm = runBlocking { store.farms().first().single { it.id == farmId } }
        val model = FarmLayoutModel(flowOf(farm), MutableStateFlow(true), {}, grid, scope, compute)

        fun finishCounting() {
            compose.waitUntil(TIMEOUT) {
                while (tasks.isNotEmpty()) tasks.removeFirst().run()
                shadowOf(Looper.getMainLooper()).idle()
                model.state.value.isLoaded && !model.state.value.isCounting
            }
        }
        finishCounting()
        val english = model.state.value.rows.first().title

        model.retranslate()
        assertFalse("the same language: no recount", model.state.value.isCounting)
        L10nTestAssets.use("de")
        model.retranslate()
        assertTrue("another language: a recount", model.state.value.isCounting)
        finishCounting()
        // The tool's game name stays English; the sentence around it is German.
        val german = model.state.value.rows.first().title
        assertNotEquals(english, german)
        assertFalse(german, "protects" in german)
        assertTrue(german, "schützt" in german)
        assertTrue(model.state.value.rows.first().subtitle, "Spalte" in model.state.value.rows.first().subtitle)
    }

    // Widgets

    @Test
    fun widgetsDrawGermanWithNoMiss() {
        L10nTestAssets.use("de")
        L10n.clearMisses()
        val out = WidgetSnapshot.VillagerLocation("Sam", "Not out yet", "sam", null)
        widget(WidgetKind.BIRTHDAYS, null) {
            shows("Öffne SV Guide, um dieses Widget einzurichten.")
        }
        widget(WidgetKind.BIRTHDAYS, widgetSnapshot()) {
            shows("Geburtstage", "Liebt Fiddlehead Risotto")
        }
        widget(WidgetKind.BIRTHDAYS, widgetSnapshot(birthdays = emptyList())) { shows("Heute keine Geburtstage.") }
        widget(WidgetKind.LOCATOR, widgetSnapshot(villagers = listOf(out))) {
            shows("Wo sind alle", "Noch nicht da", "Spring 4, Jahr 2 · um 1:00 PM (in „Heute“ gesetzt) · Plan bei Sonne")
        }
        widget(WidgetKind.LOCATOR, widgetSnapshot(villagers = emptyList())) {
            shows("Noch keine Dorfbewohner zum Anzeigen.")
        }
        widget(WidgetKind.LOCATOR, widgetSnapshot(isPro = false)) {
            shows("Pro", "Schalte Pro frei, um dieses Widget zu sehen.")
        }
        widget(WidgetKind.PERFECTION, widgetSnapshot()) { shows("Perfektion", "42 %") }
        widget(WidgetKind.PERFECTION, widgetSnapshot(percent = null)) { shows("Noch nicht erfasst") }
        assertEquals(emptySet<String>(), L10n.misses)
    }

    private fun widget(kind: WidgetKind, seed: WidgetSnapshot?, check: GlanceAppWidgetUnitTest.() -> Unit) =
        runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
            setContext(context)
            provideComposable { LiveWidget(kind, seed, MutableStateFlow(null), MutableStateFlow(true)) }
            check()
        }

    private fun GlanceAppWidgetUnitTest.shows(vararg texts: String) =
        texts.forEach { onNode(hasTextEqualTo(it)).assertExists() }

    /**
     * A placed widget's live session draws the new language, with no new write.
     *
     * The session has one thread, as a placed widget's has the main thread (Glance's `SessionWorker`). Glance draws a
     * frame only when its watcher of `Recomposer.currentState` sees the recomposer leave idle and come back; on several
     * threads a whole recomposition can pass before the watcher runs, and its frame is never drawn.
     */
    @OptIn(ExperimentalGlanceApi::class, ExperimentalCoroutinesApi::class)
    @Test
    fun aRunningWidgetIsRedrawnInTheNewLanguage() = runBlocking {
        WidgetSnapshotStore.create(context).write(widgetSnapshot(percent = null, isPro = true))
        context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(com.pickledgames.stardewvalleyguide.pro.ProEntitlement.KEY, true).commit()
        val drawn = Channel<List<String>>(Channel.UNLIMITED)
        val session = launch(Dispatchers.Default.limitedParallelism(1)) {
            PerfectionWidget().runComposition(context, sizes = listOf(DpSize(250.dp, 200.dp)))
                .collect { drawn.send(texts(it.apply(context, FrameLayout(context)))) }
        }
        try {
            withTimeout(60.seconds) {
                var texts = drawn.receive()
                while (texts.isEmpty()) texts = drawn.receive()
                assertEquals(listOf("Perfection", "Not tracked yet"), texts)
                L10nTestAssets.use("de")
                SnapshotWidget.language.value = "de"
                while (texts == listOf("Perfection", "Not tracked yet")) texts = drawn.receive()
                assertEquals(listOf("Perfektion", "Noch nicht erfasst"), texts)
            }
        } finally {
            session.cancel()
        }
    }

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString()).filter { it.isNotEmpty() }
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    /** The snapshot keeps facts and iOS's English; the words are made when a widget draws it. */
    @Test
    fun theSnapshotWrittenInGermanStoresEnglishAndDrawsGerman() = runBlocking {
        check(farmId > 0)
        preferences.edit().putInt(TodayViewModel.SLIDER_TIME_KEY, 600).commit()
        L10nTestAssets.use("de")
        val snapshots = WidgetSnapshotStore.create(context)
        WidgetRefresher(
            store = store,
            guideData = guide,
            coop = CoopPlayers(store, ActivePlayerPreference(preferences), scope),
            sliderPreferences = { preferences },
            isPro = { true },
            snapshots = snapshots,
            isPlaced = { true },
            redraw = {},
        ).refresh()

        val stored = checkNotNull(snapshots.read())
        assertEquals("Spring 1, Year 1", stored.dateLabel)
        assertTrue(stored.locator.villagers.any { it.location == "Not out yet" })
        val drawn = WidgetText.render(stored)
        assertEquals("Spring 1, Jahr 1", drawn.dateLabel)
        assertTrue(drawn.locator.villagers.any { it.location == "Noch nicht da" })
    }

    // Reminders

    @Test
    fun aReminderScheduledInEnglishIsPostedInTheLanguageAtDelivery() {
        val app = context as Application
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val zone = ZoneId.of("America/New_York")
        var now = Instant.parse("2026-11-17T01:00:00Z")
        ReminderAlarmReceiver.scheduler = { ReminderScheduler(it, { now }, { zone }) }
        ReminderScheduler(context, { now }, { zone }).replace(
            listOf(ReminderRequest(ReminderFacts.TravelingCart(2))),
            LocalDateTime.of(2026, 11, 17, 19, 0),
        )

        L10nTestAssets.use("de")
        L10n.clearMisses()
        now = Instant.parse("2026-11-18T00:00:00Z")
        val alarms = context.getSystemService(AlarmManager::class.java)
        shadowOf(alarms).scheduledAlarms.toList().forEach { alarms.cancel(it.operation!!) }
        ReminderAlarmReceiver().onReceive(context, Intent(context, ReminderAlarmReceiver::class.java))

        val notifications = context.getSystemService(NotificationManager::class.java)
        val cart = shadowOf(notifications).getNotification("reminder.travelingCart", 0)
        assertEquals("Reisewagen", cart.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(
            "Reisewagen morgen – 2 Bündel-Gegenstände, die dir fehlen, evtl. im Angebot",
            cart.extras.getString(Notification.EXTRA_TEXT),
        )
        assertEquals("Erinnerungen", notifications.getNotificationChannel(cart.channelId).name.toString())
        assertEquals(emptySet<String>(), L10n.misses)
    }

    /** Android keeps a channel's name until it is created again: a language change renames the one that exists. */
    @Test
    @Config(application = PurchasesManagerTest.NoAdsSdkApp::class)
    fun aLanguageChangeRenamesTheReminderChannelThatExists() {
        val app = ApplicationProvider.getApplicationContext<StardewApp>()
        val notifications = app.getSystemService(NotificationManager::class.java)
        fun name(): String? {
            app.channelRename?.join(10_000)
            return notifications.getNotificationChannel(ReminderScheduler.CHANNEL_ID)?.name?.toString()
        }
        L10n.install(app)
        record()

        RuntimeEnvironment.setQualifiers("+de")
        app.onConfigurationChanged(app.resources.configuration)
        assertNull("no channel is made where none was", name())

        RuntimeEnvironment.setQualifiers("+en")
        app.onConfigurationChanged(app.resources.configuration)
        ReminderScheduler.createChannel(app)
        assertEquals("Reminders", name())
        RuntimeEnvironment.setQualifiers("+de")
        app.onConfigurationChanged(app.resources.configuration)
        assertEquals("Erinnerungen", name())

        // The locale receiver installs the language before the application hears of the change.
        RuntimeEnvironment.setQualifiers("+fr")
        L10n.install(app)
        app.onConfigurationChanged(app.resources.configuration)
        assertEquals(tr("Reminders"), name())
        assertNotEquals("Erinnerungen", name())
    }

    /** A process started after the change (the killed app) renames it as it starts. */
    @Test
    @Config(application = PurchasesManagerTest.NoAdsSdkApp::class)
    fun aProcessStartedAfterALanguageChangeRenamesTheReminderChannel() {
        val app = ApplicationProvider.getApplicationContext<StardewApp>()
        val notifications = app.getSystemService(NotificationManager::class.java)
        fun name() = notifications.getNotificationChannel(ReminderScheduler.CHANNEL_ID)?.name?.toString()
        ReminderScheduler.createChannel(app)
        assertEquals("Reminders", name())

        RuntimeEnvironment.setQualifiers("+de")
        app.onCreate()
        app.channelRename?.join(10_000)

        assertEquals("Erinnerungen", name())
    }

    @Test
    @Config(application = PurchasesManagerTest.NoAdsSdkApp::class)
    fun aFailedChannelRenameDoesNotCrashTheApp() {
        val app = ApplicationProvider.getApplicationContext<StardewApp>()
        ReminderScheduler.createChannel(app)
        app.channelRename?.join(10_000)
        val broken = object : L10n.Source {
            override fun read(path: String): String? = error("unreadable: $path")

            override fun overlays(): List<String> = emptyList()
        }
        val uncaught = CopyOnWriteArrayList<String>()
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, _ -> uncaught += thread.name }
        try {
            RuntimeEnvironment.setQualifiers("+de")
            L10n.install("de", broken)
            app.onCreate()
            val rename = checkNotNull(app.channelRename)
            rename.join(10_000)
            assertFalse(rename.isAlive)
            assertFalse(uncaught.toString(), "channel-rename" in uncaught)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
    }

    /** The name waits for the catalog, so a start must not wait for the name. */
    @Test
    @Config(application = PurchasesManagerTest.NoAdsSdkApp::class)
    fun aStartDoesNotWaitForTheCatalogToRenameTheChannel() {
        val app = ApplicationProvider.getApplicationContext<StardewApp>()
        ReminderScheduler.createChannel(app)
        app.channelRename?.join(10_000)
        val release = CountDownLatch(1)
        val read = AtomicBoolean()
        val held = object : L10n.Source {
            override fun read(path: String): String? {
                release.await(10, TimeUnit.SECONDS)
                read.set(true)
                return null
            }

            override fun overlays(): List<String> = emptyList()
        }
        RuntimeEnvironment.setQualifiers("+de")
        // Already German and still loading, so the start's own install keeps it.
        L10n.install("de", held)
        try {
            app.onCreate()
            assertFalse("the start waited for the catalog", read.get())
        } finally {
            release.countDown()
            app.channelRename?.join(10_000)
        }
    }

    /** The manifest sends the system's language broadcast to the widgets' receiver. */
    @Test
    fun theLocaleReceiverIsRegisteredForTheLanguageBroadcast() {
        val intent = Intent(Intent.ACTION_LOCALE_CHANGED).setPackage(context.packageName)
        val receivers = context.packageManager.queryBroadcastReceivers(intent, 0).map { it.activityInfo.name }
        assertTrue(receivers.toString(), LocaleChangedReceiver::class.java.name in receivers)
    }

    // The redraw on a language change

    private val calls: MutableList<String> = Collections.synchronizedList(ArrayList())
    private var redrawn = CountDownLatch(1)

    private fun record() {
        WidgetRefresher.placed = { true }
        WidgetRefresher.onWidgetAdded = { calls += "refresh ${L10n.language}" }
        WidgetRefresher.redrawWidgets = {
            calls += "updateAll ${SnapshotWidget.language.value}"
            redrawn.countDown()
        }
    }

    private fun assertRefreshedThenRedrawn() {
        assertTrue("redrawn", redrawn.await(20, TimeUnit.SECONDS))
        assertEquals(listOf("refresh de", "updateAll de"), calls)
    }

    @Test
    fun theLocaleBroadcastRefreshesThenRedraws() {
        record()
        RuntimeEnvironment.setQualifiers("+de")
        LocaleChangedReceiver().onReceive(context, Intent(Intent.ACTION_LOCALE_CHANGED))
        assertRefreshedThenRedrawn()
    }

    @Test
    @Config(application = PurchasesManagerTest.NoAdsSdkApp::class)
    fun aConfigurationChangeOfTheLanguageRefreshesThenRedraws() {
        val app = ApplicationProvider.getApplicationContext<StardewApp>()
        L10n.install(app)
        record()
        // Another change, not of the language: nothing.
        RuntimeEnvironment.setQualifiers("+night")
        app.onConfigurationChanged(app.resources.configuration)
        assertEquals(emptyList<String>(), calls)

        RuntimeEnvironment.setQualifiers("+de")
        app.onConfigurationChanged(app.resources.configuration)
        assertRefreshedThenRedrawn()
    }

    private companion object {
        const val TIMEOUT = 20_000L
        val UUID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        val TIME = Regex("\\d{4}-\\d{2}-\\d{2}T[0-9:.]+Z?")
    }
}
