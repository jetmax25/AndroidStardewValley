package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.saveimport.SaveFixtures
import com.pickledgames.stardewvalleyguide.saveimport.SaveFolderEntry
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportItem
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportModel
import com.pickledgames.stardewvalleyguide.ui.saveimport.saveImportDependencies
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayDependencies
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.pro.ProModel
import com.pickledgames.stardewvalleyguide.ui.pro.ProScreen
import com.pickledgames.stardewvalleyguide.ui.saveimport.SaveImportScreen
import com.pickledgames.stardewvalleyguide.ui.saveimport.SaveImportTags
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.today.TodayContent
import com.pickledgames.stardewvalleyguide.ui.today.TodaySectionActions
import com.pickledgames.stardewvalleyguide.ui.today.TodaySections
import com.pickledgames.stardewvalleyguide.ui.today.TodaySpriteByName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-669: five screens in German (the longest text, in the pixel face), Japanese and Simplified Chinese (the system
 * face), as goldens `l10n_<screen>_<language>.png`. A golden only says "unchanged", so two more tests say what must be
 * true of them: the CJK faces have their glyphs, and each language draws a different picture.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class LanguageScreenshotTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guide = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("l10n-screenshot-test", Context.MODE_PRIVATE)
    private val store by lazy {
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    }

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
    }

    @Test fun today_de() = capture("today", "de", ::today)

    @Test fun today_ja() = capture("today", "ja", ::today)

    @Test fun today_zhHans() = capture("today", "zh-Hans", ::today)

    @Test fun fishing_de() = capture("fishing", "de", ::fishing)

    @Test fun fishing_ja() = capture("fishing", "ja", ::fishing)

    @Test fun fishing_zhHans() = capture("fishing", "zh-Hans", ::fishing)

    @Test fun farmHub_de() = capture("farm_hub", "de", ::farmHub)

    @Test fun farmHub_ja() = capture("farm_hub", "ja", ::farmHub)

    @Test fun farmHub_zhHans() = capture("farm_hub", "zh-Hans", ::farmHub)

    @Test fun paywall_de() = capture("paywall", "de", ::paywall)

    @Test fun paywall_ja() = capture("paywall", "ja", ::paywall)

    @Test fun paywall_zhHans() = capture("paywall", "zh-Hans", ::paywall)

    @Test fun saveImportPreview_de() = capture("save_import_preview", "de", ::saveImportPreview)

    @Test fun saveImportPreview_ja() = capture("save_import_preview", "ja", ::saveImportPreview)

    @Test fun saveImportPreview_zhHans() = capture("save_import_preview", "zh-Hans", ::saveImportPreview)

    @Test
    fun theCjkFacesHaveTheirGlyphs() {
        val paint = Paint()
        assertTrue("U+8A2D (設, Japanese)", paint.hasGlyph("\u8A2D"))
        assertTrue("U+8BBE (设, Chinese)", paint.hasGlyph("\u8BBE"))
        // A code point no font has: the check can say no.
        assertFalse(paint.hasGlyph("\uDBFF\uDFFD"))
    }

    /**
     * The farm hub in Japanese and Chinese: each picture differs from the English one **in the same face**, so only the
     * words can make it differ, and the two languages' words differ from each other (compared as text: their pictures
     * would differ by the font alone).
     */
    @Test
    fun japaneseAndChineseDrawDifferentlyFromEnglishAndEachOther() {
        var shown by mutableStateOf("en" to "ja")
        farmHubEnvironment()
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            key(shown) { Themed(shown.second) { WithShellEnvironment(environment) { FarmHub() } } }
        }
        fun draw(words: String, face: String): Pair<Bitmap, List<String>> {
            compose.runOnUiThread {
                if (words == "en") L10n.use("en", null) else L10nTestAssets.use(words)
                shown = words to face
            }
            compose.waitForIdle()
            return compose.onRoot().captureToImage().asAndroidBitmap() to L10nSweep(compose).texts()
        }
        val (japanese, japaneseText) = draw("ja", "ja")
        val (chinese, chineseText) = draw("zh-Hans", "zh-Hans")
        assertFalse("ja draws as English", japanese.sameAs(draw("en", "ja").first))
        assertFalse("zh-Hans draws as English", chinese.sameAs(draw("en", "zh-Hans").first))
        assertNotEquals("ja says what zh-Hans says", japaneseText, chineseText)
    }

    private fun capture(screen: String, language: String, content: (String) -> Ready) {
        L10nTestAssets.use(language)
        val ready = content(language)
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent { Themed(language, ready.draw) }
        ready.await()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/l10n_${screen}_$language.png")
    }

    /** What to draw and how to know it has drawn. */
    private class Ready(val draw: @Composable () -> Unit, val await: () -> Unit = {})

    @Composable
    private fun Themed(language: String, content: @Composable () -> Unit) {
        StardewTheme(darkTheme = false, language = language) { content() }
    }

    private fun today(language: String): Ready {
        val state = farmDay()
        return Ready({
            StardewShell(
                farmName = null,
                startTab = ShellTab.Today,
                navController = rememberNavController(),
                todayRoot = {
                    TodayContent(
                        state = state,
                        onNextDay = {},
                        onOpenVillager = {},
                        onOpenItem = {},
                        onOpenCrops = {},
                        onOpenFishing = {},
                        onToggleForageExpanded = {},
                        onToggleForage = {},
                        sprite = TodaySpriteByName,
                        sections = { TodaySections(state, TodaySectionActions(), TodaySpriteByName) },
                    )
                },
            )
        })
    }

    private fun fishing(language: String): Ready {
        farmHubEnvironment()
        return Ready({
            val controller = rememberNavController()
            WithShellEnvironment(environment) {
                StardewShell(farmName = null, startTab = ShellTab.Checklists, navController = controller, todayRoot = {})
            }
            LaunchedEffect(Unit) { controller.navigate("tab/Checklists/fishing") }
        }) {
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasText("Anchovy", substring = true), useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    private lateinit var environment: ShellEnvironment

    private fun farmHubEnvironment() {
        runBlocking { room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard)) }
        environment = shellTestEnvironment(guide, store)
    }

    @Composable
    private fun FarmHub() {
        StardewShell(
            farmName = farmDisplayName("Sunny"),
            startTab = ShellTab.Farm,
            navController = rememberNavController(),
            todayRoot = {},
        )
    }

    private fun farmHub(language: String): Ready = Ready({ FarmHub() })

    private fun paywall(language: String): Ready {
        val model = ProModel(FakeProPurchases(), MutableStateFlow(false), CoroutineScope(Dispatchers.Unconfined))
        return Ready({ ProScreen(model, onPurchase = {}) })
    }

    /** The committed `pc16` save against an empty farm, as `SaveImportScreenshotTest.preview_light`. */
    private fun saveImportPreview(language: String): Ready {
        runBlocking { withTimeout(TIMEOUT) { store.ensureFirstFarm() } }
        val model = SaveImportModel(saveImportDependencies(store, guide) {}, room.scope(Dispatchers.Main))
        val farm = SaveFixtures.bytes("pc16.farm")
        val info = SaveFixtures.bytes("pc16.SaveGameInfo")
        model.handlePicked(
            Result.success(
                listOf(
                    SaveImportItem.Folder(
                        SaveFixtures.FOLDER_NAME,
                        listOf(
                            SaveFolderEntry(SaveFixtures.FOLDER_NAME) { farm.inputStream() },
                            SaveFolderEntry("SaveGameInfo") { info.inputStream() },
                        ),
                    ),
                ),
            ),
        )
        val name = farmDisplayName(runBlocking { store.currentFarm().first()?.name.orEmpty() })
        return Ready({ SaveImportScreen(model, farmName = name) }) {
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasTestTag(SaveImportTags.APPLY)).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    /** The real view model's settled state over a new farm on Spring 13, Year 1 (the Egg Festival). */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun farmDay(): TodayUiState {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val farm = runBlocking {
                val id = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
                store.updateContext(id, FarmContext(day = 13, season = Season.SPRING, year = 1))
                store.farms().first().single { it.id == id }
            }
            val source = FarmTodayDataSource(store, guide, farm, buildDispatcher = Dispatchers.Unconfined)
            val model = TodayViewModel(
                TodayDependencies(
                    farm = MutableStateFlow(farm),
                    guideData = guide,
                    advanceDay = {},
                    loadDay = { date, _ -> source.day(date) },
                    sliderPreferences = preferences,
                    toggleTodo = {},
                    toggleGoalItem = { _, _ -> },
                    openVillager = {},
                    openCrops = {},
                    openFishing = {},
                    openItem = {},
                    openFestival = {},
                    openSchedule = { _, _ -> },
                ),
            )
            runBlocking { withTimeout(TIMEOUT) { model.waitForLoad() } }
            return model.state.value
        } finally {
            Dispatchers.resetMain()
        }
    }

    private companion object {
        const val TIMEOUT = 20_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
