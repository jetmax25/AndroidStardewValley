package com.pickledgames.stardewvalleyguide.l10n

import androidx.compose.runtime.remember
import androidx.lifecycle.SavedStateHandle
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDependencies
import com.pickledgames.stardewvalleyguide.feedback.FeedbackFormModel
import com.pickledgames.stardewvalleyguide.feedback.FeedbackRequest
import com.pickledgames.stardewvalleyguide.feedback.FeedbackResult
import com.pickledgames.stardewvalleyguide.more.UsageTrackingSetting
import com.pickledgames.stardewvalleyguide.skills.SkillsText
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCatalog
import com.pickledgames.stardewvalleyguide.equipment.EquipmentTables
import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCollection
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.more.FontStyleSetting
import com.pickledgames.stardewvalleyguide.more.MoreModel
import com.pickledgames.stardewvalleyguide.more.PrivacyOptionsPresenting
import com.pickledgames.stardewvalleyguide.more.SoundEffectsSetting
import com.pickledgames.stardewvalleyguide.perfection.ShippingListModel
import com.pickledgames.stardewvalleyguide.perfection.StardropsListModel
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.skills.MasteryListModel
import com.pickledgames.stardewvalleyguide.skills.SkillsData
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementDetailScreen
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsListScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.ui.equipment.CompareWeaponsScreen
import com.pickledgames.stardewvalleyguide.ui.equipment.CompareWeaponsTags
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentListScreen
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentPageScreen
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentPageTarget
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRootScreen
import com.pickledgames.stardewvalleyguide.ui.feedback.FeedbackForm
import com.pickledgames.stardewvalleyguide.ui.monsters.KillGoalsScreen
import com.pickledgames.stardewvalleyguide.ui.monsters.KillGoalsTags
import com.pickledgames.stardewvalleyguide.ui.monsters.MonsterDetailScreen
import com.pickledgames.stardewvalleyguide.ui.monsters.MonsterListScreen
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRootScreen
import com.pickledgames.stardewvalleyguide.ui.more.MoreScreen
import com.pickledgames.stardewvalleyguide.ui.perfection.PerfectionScreen
import com.pickledgames.stardewvalleyguide.ui.perfection.ShippingListScreen
import com.pickledgames.stardewvalleyguide.ui.perfection.StardropsListScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.skills.MasteryListScreen
import com.pickledgames.stardewvalleyguide.ui.skills.SkillPageScreen
import com.pickledgames.stardewvalleyguide.ui.skills.SkillPageTags
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRootScreen
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.usage.UsageSnapshot
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Skills, Perfection, Achievements, Equipment, Monsters, More and feedback in pseudo and German (ASV-665; group `progress`). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h6000dp")
@OptIn(ExperimentalTestApi::class)
class ProgressL10nTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val farmStore by lazy {
        FarmStore(
            room.db.getFarmDao(),
            room.db.getTrackerProgressDao(),
            context.getSharedPreferences("progress-l10n-test", Context.MODE_PRIVATE),
            room.io,
        )
    }
    private val guideData = GuideDataTestFiles.guideData()

    /** The allow files of this test's sweeps: a test adds a sweep-only one before its first screen. */
    private val allowFiles = mutableListOf("progress", "component")

    /** "Test" is the farm, "T" its initial. */
    private val sweep by lazy {
        L10nSweep(compose, *allowFiles.toTypedArray(), seeded = listOf("Test", "Test Farm", "Test-Farm", "T"))
    }

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        // Every row, not only what the farm can do today: each row's words are swept.
        val options = ListDisplayOptionsStore(
            context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
        )
        val everyRow = ListDisplayOptions().withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF)
        for (listId in EquipmentCollection.entries.map { it.listId } +
            listOf(StardropsListModel.LIST_ID, ShippingListModel.LIST_ID, MasteryListModel.LIST_ID)
        ) {
            options.save(everyRow, listId)
        }
        room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = 1, season = "spring"))
    }

    // Skills, Perfection, Achievements

    @Test
    fun skills() {
        val deps = deps()
        screen(deps, waitFor = { hasTextNow("Farming") }) { SkillsRootScreen(deps) }
        screen(deps, waitFor = { hasTag(SkillPageTags.LEVEL) }) { SkillPageScreen(deps, ShellTab.Checklists, "farming") }
        screen(deps, waitFor = { hasTextNow("Combat Mastery") }) { MasteryListScreen(deps) }

        // At level 10 with a level 5 profession: both headings, the cards' words and the respec line.
        runBlocking {
            val progress = SkillsProgress(farmStore, farmId(), SkillsData.load(guideData).professions)
            progress.setLevel("farming", SkillsProgress.MAX_LEVEL)
            progress.choose("tiller")
        }
        screen(deps, waitFor = { hasTextNow(tr("Level 10 profession")) && hasTextNow(tr("Chosen")) }) {
            SkillPageScreen(deps, ShellTab.Checklists, "farming")
        }
    }

    @Test
    fun perfection() {
        val deps = deps()
        screen(deps, waitFor = { hasTextNow(tr("Next best step")) }) { PerfectionScreen(deps) }
        screen(deps, waitFor = { hasTextNow("Parsnip") }) { ShippingListScreen(deps) }
        screen(deps, waitFor = { hasTextNow("Krobus") }) { StardropsListScreen(deps) }
    }

    @Test
    fun achievements() {
        allowFiles += "progress-names"
        val deps = deps()
        screen(deps, waitFor = { hasTextNow("Greenhorn") }) { AchievementsListScreen(deps, ShellTab.Checklists) }
        screen(deps, waitFor = { hasTextNow(tr("Requirement")) }) {
            AchievementDetailScreen(deps, ShellTab.Checklists, "gourmet-chef")
        }
    }

    @Test
    fun aComputedAchievement() {
        runBlocking {
            guideData.museum().rows
                .filter { row -> MuseumCategory.fromRaw(row.kind).let { it != null && it != MuseumCategory.LOST_BOOK } }
                .take(40)
                .forEach { farmStore.setCompleted(farmId(), TrackerDomains.MUSEUM, it.id, true) }
        }
        val deps = deps()
        screen(deps, waitFor = { hasTextNow(tr("Computed from your checklists")) }) {
            AchievementDetailScreen(deps, ShellTab.Checklists, "treasure-trove")
        }
    }

    // Equipment

    @Test
    fun equipmentRootAndLists() {
        allowFiles += listOf("progress-names", "progress-island")
        val deps = deps()
        screen(deps, waitFor = { hasTextNow(tr("Weapons")) }) { EquipmentRootScreen(deps) }
        for (collection in EquipmentCollection.entries) {
            screen(deps, waitFor = { hasRow(collection.listId) }) { EquipmentListScreen(deps, collection) }
        }
    }

    @Test
    fun equipmentPages() {
        val deps = deps()
        // The bar names the entry before its page has loaded: wait for the page's own plank.
        for (id in listOf("rusty-sword", "sneakers", "parrot-egg", "cowboy-hat")) {
            screen(deps, waitFor = { hasTextNow(tr("Where to find")) }) {
                EquipmentPageScreen(deps, ShellTab.Checklists, EquipmentPageTarget.Row(id))
            }
        }
    }

    @Test
    fun compareWeapons() {
        allowFiles += "progress-names"
        val deps = deps()
        screen(deps, waitFor = { hasTextNow("Rusty Sword") }) { CompareWeaponsScreen(deps) }
        screen(
            deps,
            waitFor = { hasTextNow("Rusty Sword") },
            then = {
                for (id in listOf("rusty-sword", "steel-smallsword")) {
                    compose.onNodeWithTag(CompareWeaponsTags.pick(id)).performClick()
                    compose.waitForIdle()
                }
                compose.waitUntil(TIMEOUT) { hasTextNow(tr("Comparing")) }
            },
        ) { CompareWeaponsScreen(deps) }
    }

    /** Without `progress-names`: the slingshot's summary is the translated kind, which only this sweep can catch. */
    @Test
    fun aSlingshotPage_andAnIslandOnlyPage() {
        val deps = deps()
        screen(deps, waitFor = { hasTextNow(tr("Where to find")) }) {
            EquipmentPageScreen(deps, ShellTab.Checklists, EquipmentPageTarget.Row("master-slingshot"))
        }
        screen(deps, waitFor = { hasTextNow(tr("Can be had once Ginger Island is unlocked.")) }) {
            EquipmentPageScreen(deps, ShellTab.Checklists, EquipmentPageTarget.Row("dragontooth-club"))
        }
    }

    /** "Level" is a guide word, so a sweep excuses "Level 3" left in English: the two lines are read here. */
    @Test
    fun levelLinesAreGerman() {
        L10nTestAssets.use("de")
        val sword = runBlocking { EquipmentTables(guideData).weapons() }.first { it.id == "rusty-sword" }
        assertEquals("Stufe ${sword.level}", EquipmentCatalog.summary(sword).split(" · ")[1])
        assertEquals("Stufe 3 · Noch kein Beruf", SkillsText.summary(3, emptyList()))
    }

    // Monsters

    @Test
    fun monsters() {
        val deps = deps()
        screen(deps, waitFor = { hasTextNow(tr("Kill goals")) }) { MonstersRootScreen(deps) }
        screen(deps, waitFor = { hasTextNow("Slimes") }) { KillGoalsScreen(deps) }
        screen(
            deps,
            waitFor = { hasTextNow("Slimes") },
            then = {
                compose.onNodeWithTag(KillGoalsTags.setKills("slimes"), useUnmergedTree = true)
                    .performSemanticsAction(SemanticsActions.OnClick)
                compose.waitUntil(TIMEOUT) { hasTextNow(tr("Set")) }
            },
        ) { KillGoalsScreen(deps) }
        screen(deps, waitFor = { hasTextNow("Green Slime") }) { MonsterListScreen(deps) }
        screen(deps, waitFor = { hasTextNow(tr("Where it spawns")) }) { MonsterDetailScreen(deps, "green-slime") }
    }

    // More and feedback

    @Test
    fun moreAndItsAlerts() {
        val feedback = composer()
        screen(deps(), waitFor = { hasTextNow(tr("Send Feedback")) }) { MoreScreen(more(feedback)) }
        val report = composer()
        screen(
            deps(),
            waitFor = { hasTextNow(tr("Report Missing/Incorrect Info")) },
            then = {
                click(tr("Privacy Options"))
                compose.waitUntil(TIMEOUT) { hasTextNow(tr("Privacy Options Unavailable")) }
            },
        ) { MoreScreen(more(report)) }
    }

    /** ASV-715: the form empty, with a report, after each failure, and sent. */
    @Test
    fun theFeedbackForm() {
        for (tracking in listOf(true, false)) {
            val dependencies = feedbackDependencies(FeedbackResult.SENT, tracking)
            for (request in FeedbackKind.entries.map { FeedbackRequest(it, "Parsnip") }) {
                screen(deps(), waitFor = { hasTextNow(tr("Send")) }) {
                    FeedbackForm(remember { FeedbackFormModel(SavedStateHandle()).apply { open(request) } }, dependencies) {}
                }
            }
        }
        screen(deps(), waitFor = { hasTextNow("1234-5678") }) {
            val model = remember { FeedbackFormModel(SavedStateHandle(mapOf("feedback.sentReference" to "1234-5678"))) }
            FeedbackForm(model, feedbackDependencies(FeedbackResult.SENT, tracking = true)) {}
        }
        for (result in FeedbackResult.entries - FeedbackResult.SENT) {
            val dependencies = feedbackDependencies(result, tracking = true)
            var model: FeedbackFormModel? = null
            screen(
                deps(),
                waitFor = { hasTextNow(tr("Send")) },
                then = {
                    compose.runOnUiThread {
                        model!!.message = "42"
                        model!!.send(dependencies)
                    }
                    compose.waitUntil(TIMEOUT) { model!!.phase == FeedbackFormModel.Phase.FAILED }
                },
            ) {
                FeedbackForm(remember { FeedbackFormModel(SavedStateHandle()).also { model = it } }, dependencies) {}
            }
        }
    }

    private fun feedbackDependencies(result: FeedbackResult, tracking: Boolean) = FeedbackDependencies(
        sender = { result },
        diagnostics = { FeedbackDiagnostics("1", "2", "3") },
        language = { L10n.language },
        usage = { UsageSnapshot(emptyMap(), emptyList()).takeIf { tracking } },
        farmData = { ByteArray(0) },
    )

    @Test
    fun loadFailedRows() {
        val screens: List<Triple<String, () -> String, @Composable (ChecklistsDependencies) -> Unit>> = listOf(
            Triple("Skills", { tr("Skills could not be loaded.") }, { SkillsRootScreen(it) }),
            Triple("PerfectionCategories", { tr("Perfection could not be loaded.") }, { PerfectionScreen(it) }),
            // With no item table the tables still load, but the category counts fail. The page also reads the item
            // graph itself, to link the next step: that read must not crash it.
            Triple("Items", { tr("Perfection could not be loaded.") }, { PerfectionScreen(it) }),
            Triple("Achievements", { tr("Achievements could not be loaded.") }, {
                AchievementsListScreen(it, ShellTab.Checklists)
            }),
            Triple("Weapons", { tr("Equipment could not be loaded.") }, { EquipmentRootScreen(it) }),
            Triple("Monsters", { tr("Monsters could not be loaded.") }, { MonstersRootScreen(it) }),
        )
        val environment = shellTestEnvironment(guideData, farmStore)
        for ((table, message, content) in screens) {
            val broken = deps(throwingOn(table))
            sweep.screen(open = { compose.waitUntil(TIMEOUT) { hasTextNow(message()) } }) {
                StardewTheme(darkTheme = false) { WithShellEnvironment(environment) { content(broken) } }
            }
        }
    }

    /** The bundled tables, except [table], whose every read throws. */
    private fun throwingOn(table: String) = GuideData(GuideDataSource { path ->
        if (path.substringAfterLast('/').substringBeforeLast('.') == table) throw IOException("unreadable: $path")
        File(GuideDataTestFiles.assetsDir, path).inputStream()
    })

    // Positional arguments, French More, and writes

    @Test
    fun germanKillGoal_readsItsArgumentsInPlace() {
        runBlocking { EradicationProgress(farmStore, farmId()).setKills("slimes", 120) }
        val deps = deps()
        L10nTestAssets.use("de")
        draw(deps) { KillGoalsScreen(deps) }
        compose.waitUntil(TIMEOUT) { spoken().any { it.startsWith("Slimes, 120 / 1000 Kills, Belohnung: ") } }
        assertTrue(spoken().none { "kills, Reward" in it })
        assertTrue(spoken().any { it.startsWith("Monster: ") || ", Monster: " in it })
        assertEquals("Noch 3 für +10 %", tr("%@ left for +%@%%", 3, 10))
    }

    /** No German sentence of this group reorders its arguments; Japanese "%@ of %@ claimed" does. */
    @Test
    fun japaneseMasteryRow_putsTheTotalFirst() {
        val deps = deps()
        L10nTestAssets.use("ja")
        draw(deps) { SkillsRootScreen(deps) }
        compose.waitUntil(TIMEOUT) { hasTextNow("5中0受け取り済み") }
    }

    @Test
    fun frenchMoreIsTranslated() {
        val feedback = composer()
        L10nTestAssets.use("fr")
        draw(deps()) { MoreScreen(more(feedback)) }
        compose.waitUntil(TIMEOUT) { hasTextNow("Envoyer un avis") }

        val drawn = sweep.texts()
        for (french in listOf("Contacter le développeur", "Confidentialité", "Effets sonores", "Envoyer un avis")) {
            assertTrue("$french in $drawn", drawn.any { french in it })
        }
        for (english in listOf("Contact the Developer", "Sound effects", "Send Feedback", "Feature tracking")) {
            assertTrue("$english in $drawn", drawn.none { english in it })
        }
        assertTrue(
            "$drawn",
            drawn.any { it.startsWith("Les retours sont envoyés depuis l'app") },
        )
    }

    @Test
    fun aCheckOffInGermanWritesTheRowsEnglishWrites() {
        val english = checkOffAndRead("en")
        room.db.openHelper.writableDatabase.execSQL("DELETE FROM $TABLE")
        val german = checkOffAndRead("de")
        assertTrue("nothing written", english.isNotEmpty())
        assertEquals(english, german)
    }

    private var drawn: (@Composable () -> Unit)? = null
    private val drawnState = androidx.compose.runtime.mutableStateOf(0)
    private var isDrawing = false

    /** Draws [content] outside the sweep, a new composition each call, in the language set now. */
    private fun draw(deps: ChecklistsDependencies, content: @Composable () -> Unit) {
        val environment = shellTestEnvironment(deps.guideData, farmStore)
        compose.runOnUiThread {
            drawn = {
                StardewTheme(darkTheme = false) { WithShellEnvironment(environment) { content() } }
            }
            drawnState.value++
        }
        if (!isDrawing) {
            isDrawing = true
            compose.setContent {
                androidx.compose.runtime.key(drawnState.value) {
                    val owner = androidx.compose.runtime.remember {
                        object : androidx.lifecycle.ViewModelStoreOwner {
                            override val viewModelStore = androidx.lifecycle.ViewModelStore()
                        }
                    }
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner provides owner,
                    ) { drawn?.invoke() }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun checkOffAndRead(language: String): List<String> {
        if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language)
        val deps = deps()
        draw(deps) { KillGoalsScreen(deps) }
        compose.waitUntil(TIMEOUT) { hasTextNow("Slimes") }
        compose.onNodeWithTag(KillGoalsTags.goal("slimes"))
            .performCustomAccessibilityActionWithLabel(tr("Add 10"))
        compose.waitUntil(TIMEOUT) { rows().isNotEmpty() }

        draw(deps) { StardropsListScreen(deps) }
        val cannoli = StardewTrackerListMetric.rowTag(StardropsListModel.LIST_ID, "old-master-cannoli")
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(cannoli).fetchSemanticsNodes().isNotEmpty() }
        val before = rows().size
        compose.onNodeWithTag(cannoli).performClick()
        compose.waitUntil(TIMEOUT) { rows().size > before }
        return rows()
    }

    /** Every stored progress row, without its row id or time. */
    private fun rows(): List<String> {
        val out = mutableListOf<String>()
        room.db.openHelper.readableDatabase.query("SELECT * FROM $TABLE").use { cursor ->
            while (cursor.moveToNext()) {
                out += (0 until cursor.columnCount)
                    .filterNot { cursor.getColumnName(it).let { name -> name == "id" || name == "uuid" || name.endsWith("At") } }
                    .joinToString("|") { "${cursor.getColumnName(it)}=${cursor.getString(it)}" }
            }
        }
        return out.sorted()
    }

    private fun farmId(): Long = runBlocking { farmStore.currentFarm().first()!!.id.toLong() }

    private fun deps(data: GuideData = guideData): ChecklistsDependencies = ChecklistsDependencies(
        farmStore = farmStore,
        guideData = data,
        listDisplayOptions = ListDisplayOptionsStore(
            context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
        ),
        sprite = { SpriteResolver.resolve(context, it) },
        openItem = {},
        push = {},
    )

    private fun screen(
        deps: ChecklistsDependencies,
        waitFor: () -> Boolean,
        then: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        val environment = shellTestEnvironment(deps.guideData, farmStore)
        sweep.screen(
            open = {
                compose.waitUntil(TIMEOUT) { waitFor() }
                then()
            },
        ) {
            StardewTheme(darkTheme = false) { WithShellEnvironment(environment) { content() } }
        }
    }

    private fun composer(): FeedbackComposer = FeedbackComposer()

    @Composable
    private fun more(feedback: FeedbackComposer): MoreModel = androidx.compose.runtime.remember(feedback) {
        val settings = AppSettings.create(context)
        MoreModel(
            soundEffects = SoundEffectsSetting(settings.isMuted, settings::setMuted),
            fontStyle = FontStyleSetting(settings.fontStyle, settings::setFontStyle),
            proSettings = {},
            attributions = emptyList(),
            diagnostics = FeedbackDiagnostics::current,
            openUrl = {},
            sendFeedback = { kind -> feedback.present(kind) },
            privacyOptions = object : PrivacyOptionsPresenting {
                override val isRequired = true
                override fun present(activity: Activity, completion: (Throwable?) -> Unit) =
                    completion(IllegalStateException("offline"))
            },
            usageTracking = UsageTrackingSetting(settings.isTrackingUsage, settings::setTrackingUsage),
        )
    }

    private fun hasTextNow(vararg texts: String): Boolean = texts.any { text ->
        compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodesWithContentDescription(text, substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
    }

    private fun hasTag(tag: String): Boolean = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    /** Whether the list [listId] has drawn a row. */
    private fun hasRow(listId: String): Boolean {
        val prefix = StardewTrackerListMetric.rowTag(listId, "")
        return compose.onAllNodes(
            SemanticsMatcher("a row of $listId") {
                it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
            },
        ).fetchSemanticsNodes().isNotEmpty()
    }

    private fun click(text: String) {
        compose.onAllNodes(
            (hasText(text, substring = true) or hasContentDescription(text, substring = true)) and hasClickAction(),
        )[0].performClick()
        compose.waitForIdle()
    }

    private fun spoken(): List<String> = compose.onAllNodesWithContentDescription("", substring = true)
        .fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    private companion object {
        const val TIMEOUT = 10_000L
        const val TABLE = "tracker_progress"
    }
}
