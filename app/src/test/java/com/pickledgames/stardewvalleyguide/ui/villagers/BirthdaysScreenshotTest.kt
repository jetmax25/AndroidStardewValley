package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtTokens
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.villagers.BirthdaysModel
import kotlinx.coroutines.runBlocking
import org.junit.After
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
 * Birthdays' goldens (ASV-172, decision A4): the whole screen on Spring, light and dark (`birthdays_{light,dark}`), and
 * on Winter, light (`birthdays_winter_light`), each with the farm line "Test Farm" and every row of the season. Goldens
 * live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Linux CI and macOS round a nearest-neighbour sample that lands exactly on a pixel edge differently, so every sprite is
 * drawn where no sample does (`ComponentCatalog.kt`'s rule: drawn size over decoded size, in lowest terms, has an odd
 * denominator on each axis). Almost every villager face is 64 px tall, and a 64 px side is tie-free only at a whole
 * multiple of 64, so the faces are drawn 3× at xxxhdpi (4 px a dp): the row sprite's 48 dp is 192 px, and at 392 dp
 * wide a day is (392 − 2 × 8 − 6 × 2) ÷ 7 = 52 dp, its face square 52 − 2 × 2 = 48 dp, 192 px too. At 192 px every
 * Spring face and every Winter face but Harvey's is tie-free; the plank arrows (90 × 90 at 28 dp, 112 px) and the rows'
 * arrow (90 × 90 at 24 dp, 96 px) are too. [everySprite_isDrawnAtATieFreeSize] checks each.
 *
 * The one exception is Harvey (Winter 14, 64 × 65): fitted in 192 px he draws 189 × 192, and 189/64 has one tie (drawn
 * column 94). No square box avoids it while the 64-tall faces beside him stay tie-free (his width is a multiple of 64
 * only at a height that is 65/64 of one). So the Winter golden allows [HARVEY_COLUMNS] of its pixels to differ: one
 * 192 px column of each of his two drawings (the calendar and the row), 384 of 1568 × 4160. The Spring goldens compare
 * exactly.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w392dp-h1040dp-xxxhdpi")
class BirthdaysScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val model = runBlocking { BirthdaysModel.load(GuideDataTestFiles.guideData()) }
    private lateinit var listOptions: ListDisplayOptionsStore

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
    }

    /** No face is left decoding when the screen goes away: a stuck [StardewArtCache] would stall later screenshot tests. */
    @After
    fun waitForArt() {
        compose.waitUntil(ART_TIMEOUT_MS) { StardewArtCache.isIdle }
    }

    @Test fun spring_light() = capture("birthdays_light", Season.SPRING, dark = false)

    @Test fun spring_dark() = capture("birthdays_dark", Season.SPRING, dark = true)

    @Test fun winter_light() = capture("birthdays_winter_light", Season.WINTER, dark = false, options = HARVEY_COLUMNS)

    @Test fun everySprite_isDrawnAtATieFreeSize() {
        val density = context.resources.displayMetrics.density
        assertEquals(4f, density)
        show(Season.SPRING, dark = false)
        // Every day is 52 dp wide, so every face square is 48 dp: 192 px.
        val widths = (1..BirthdaysModel.DAYS_IN_SEASON).map { day ->
            compose.onNodeWithTag(BirthdaysMetric.dayTag(day)).fetchSemanticsNode().size.width
        }.toSet()
        assertEquals(setOf(208), widths)
        val face = 208 - 2 * (2 * density).roundToInt()
        val rowSprite = (48 * density).roundToInt()
        assertEquals(192, face)
        assertEquals(192, rowSprite)
        assertEquals(8, compose.onAllNodesWithTag(BirthdaysMetric.ROW_TAG).fetchSemanticsNodes().size)
        for (season in listOf(Season.SPRING, Season.WINTER)) {
            for (entry in model.birthdays(season)) {
                if (entry.name == HARVEY) continue
                assertDrawnTieFree(entry.name, IntSize(face, face))
            }
        }
        // The plank's arrows, 28 dp; the rows' arrow, 24 dp.
        val plankArrow = (28 * density).roundToInt()
        assertDrawnTieFree(BirthdaysCalendarMetric.LEFT_ART, IntSize(plankArrow, plankArrow))
        assertDrawnTieFree(BirthdaysCalendarMetric.RIGHT_ART, IntSize(plankArrow, plankArrow))
        val arrow = (24 * density).roundToInt()
        assertDrawnTieFree(StardewArtTokens.ARROW, IntSize(arrow, arrow))
        // Harvey: 189 × 192, one tied column of 192 px in each of his two drawings (see the class comment).
        val (drawn, decoded) = drawn(HARVEY, IntSize(face, face))
        assertEquals(IntSize(189, 192), drawn)
        assertEquals(IntSize(64, 65), decoded)
        assertEquals(1, ties(drawn.width, decoded.width))
        assertEquals(0, ties(drawn.height, decoded.height))
    }

    /** [name] aspect-fit into [box] as `drawFitted` draws it: its drawn and decoded sizes. */
    private fun drawn(name: String, box: IntSize): Pair<IntSize, IntSize> {
        val id = SpriteResolver.find(context, name) ?: error("no sprite $name")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
        BitmapFactory.decodeResource(context.resources, id, bounds)
        val image = IntSize(bounds.outWidth, bounds.outHeight)
        val sample = StardewArtCache.sampleSize(image, box)
        val decoded = IntSize(image.width / sample, image.height / sample)
        val scale = min(box.width.toFloat() / decoded.width, box.height.toFloat() / decoded.height)
        return IntSize((decoded.width * scale).roundToInt(), (decoded.height * scale).roundToInt()) to decoded
    }

    private fun assertDrawnTieFree(name: String, box: IntSize) {
        val (drawn, decoded) = drawn(name, box)
        assertTrue("$name: ${drawn.width}/${decoded.width}", ties(drawn.width, decoded.width) == 0)
        assertTrue("$name: ${drawn.height}/${decoded.height}", ties(drawn.height, decoded.height) == 0)
    }

    /** How many of [drawn] samples land exactly on an edge of [source] pixels: (i + ½) × source / drawn is whole. */
    private fun ties(drawn: Int, source: Int): Int = (0 until drawn).count { ((2 * it + 1) * source) % (2 * drawn) == 0 }

    private fun show(season: Season, dark: Boolean) {
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                Birthdays(
                    model = model,
                    season = season,
                    onSeasonChange = {},
                    store = listOptions,
                    onOpenVillager = {},
                    farmName = FARM,
                )
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(BirthdaysMetric.dayTag(1)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun capture(name: String, season: Season, dark: Boolean, options: RoborazziOptions = RoborazziOptions()) {
        show(season, dark)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    private companion object {
        const val FARM = "Test Farm"
        const val HARVEY = "Harvey"
        const val ART_TIMEOUT_MS = 10_000L

        /** Harvey's two tied columns (see the class comment): 384 px of 1568 × 4160, under 0.006%. */
        val HARVEY_COLUMNS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00006f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
