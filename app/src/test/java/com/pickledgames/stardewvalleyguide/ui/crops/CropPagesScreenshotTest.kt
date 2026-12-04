package com.pickledgames.stardewvalleyguide.ui.crops

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The crop and fruit tree pages' goldens (ASV-421): Sunflower's crop page light and dark (summer and fall, no
 * regrowth, a negative gold per day), Corn's light (regrowing: the Regrowth stage beside the Harvest), Parsnip's light
 * (one season: the header's line "Spring" with the season's icon, as 38 of the 46 crops draw it), and Apple Tree's fruit
 * tree page light. Exact, no threshold (LANES rule 4): since ASV-452 every scaled sprite (the header's sprite and season
 * icon, the stats icons) is drawn the same on the Mac and Linux, and the art this ticket draws (the growth strip's
 * 40 dp phases and the 32 dp figure line icons) is tie-free at xhdpi besides
 * ([thePhaseAndFigureArt_isDrawnAtATieFreeSize]). Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class CropPagesScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("crop-pages-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val guideData = GuideDataTestFiles.guideData()
    private val crops: List<CropRow> by lazy { runBlocking { guideData.crops().rows } }
    private lateinit var deps: FarmDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        deps = FarmDependencies(
            guideData = guideData,
            farmStore = farmStore,
            feedback = FeedbackComposer(NoMail),
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
        )
    }

    @Test fun cropPage_light() = captureCrop("crop_page_light", SUNFLOWER, dark = false)

    @Test fun cropPage_dark() = captureCrop("crop_page_dark", SUNFLOWER, dark = true)

    @Test fun cropPage_regrowing_light() = captureCrop("crop_page_regrowing_light", CORN, dark = false)

    @Test fun cropPage_oneSeason_light() = captureCrop("crop_page_one_season_light", PARSNIP, dark = false)

    @Test fun fruitTreePage_light() {
        show(dark = false, ready = FruitTreePageMetric.SCREEN_TAG) { FruitTreePageScreen(deps, ShellTab.Farm, APPLE_TREE) }
        compose.onRoot().captureRoboImage("src/test/screenshots/fruit_tree_page_light.png")
    }

    /**
     * At xhdpi the phase box is 80 px and a figure line's icon 64 px. Every phase, harvest and regrowth art of the golden
     * crops (and of Parsnip and Blueberry, the screen test's) and every figure icon they draw is tie-free there: the
     * drawn size over the art's in lowest terms has an odd denominator on both axes.
     */
    @Test fun thePhaseAndFigureArt_isDrawnAtATieFreeSize() {
        val density = context.resources.displayMetrics.density
        assertEquals(2f, density)
        val phase = (GrowthStripMetric.phaseImage.value * density).roundToInt()
        val icon = (CropPageMetric.lineIcon.value * density).roundToInt()
        assertEquals(80, phase)
        assertEquals(64, icon)
        var checked = 0
        for (name in listOf("Sunflower", "Corn", "Parsnip", "Blueberry")) {
            val crop = crops.single { it.name == name }
            val growth = CropPageFacts.growth(crop)
            for (art in (growth.stages + listOfNotNull(growth.harvest, growth.regrowth)).mapNotNull { it.image }) {
                assertDrawnTieFree(art, IntSize(phase, phase))
                checked++
            }
            for (line in CropPageFacts.figureLines(crop)) {
                assertDrawnTieFree(checkNotNull(line.icon), IntSize(icon, icon))
                checked++
            }
        }
        assertEquals(8 + 5 + 7 + 5 + 7, checked)
    }

    private fun captureCrop(name: String, itemId: String, dark: Boolean) {
        show(dark, ready = CropPageMetric.SCREEN_TAG) { CropPageScreen(deps, ShellTab.Farm, itemId) }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun show(dark: Boolean, ready: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = ShellEnvironment(guideData, farmStore, FeedbackComposer(NoMail))
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) { content() }
            }
        }
        waitFor(hasTestTag(ready))
        compose.waitForIdle()
    }

    /** [name] aspect-fit into [box] as `drawFitted` draws it, tie-free on both axes. */
    private fun assertDrawnTieFree(name: String, box: IntSize) {
        val id = checkNotNull(SpriteResolver.find(context, name)) { "no sprite $name" }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
        BitmapFactory.decodeResource(context.resources, id, bounds)
        val image = IntSize(bounds.outWidth, bounds.outHeight)
        val sample = StardewArtCache.sampleSize(image, box)
        val decoded = IntSize(image.width / sample, image.height / sample)
        val scale = min(box.width.toFloat() / decoded.width, box.height.toFloat() / decoded.height)
        val drawn = IntSize((decoded.width * scale).roundToInt(), (decoded.height * scale).roundToInt())
        assertTrue("$name: ${drawn.width}/${decoded.width}", tieFree(drawn.width, decoded.width))
        assertTrue("$name: ${drawn.height}/${decoded.height}", tieFree(drawn.height, decoded.height))
    }

    /** drawn / source in lowest terms has an odd denominator. */
    private fun tieFree(drawn: Int, source: Int): Boolean = (source / gcd(drawn, source)) % 2 == 1

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    /** Waits until a node matches [matcher] (the plural fetch: a wait never throws on a missing node). */
    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SUNFLOWER = "(O)421"
        const val CORN = "(O)270"
        const val PARSNIP = "(O)24"
        const val APPLE_TREE = "(O)613"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
