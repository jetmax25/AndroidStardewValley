package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The event page's goldens (ASV-173, decision A4): Abigail's 6-heart event (135), light and dark
 * (`heart_event_detail_{light,dark}`), with the farm line "Test Farm" and **Mark Seen**: the portrait header over
 * "Fall 13", the Trigger and Description planks over their centred text, "Option | Friendship" over its four choices
 * ("10", "10", "-100", "0"), then the button. Since ASV-351 the bar carries the Report button (text only). Goldens
 * live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Drawn as the villager page's goldens are (`VillagerDetailScreenshotTest`, the same header): at 410 dp, xhdpi, the
 * portrait's box is 192 − 2 × 13 = 166 px and Abigail (58 × 65) draws 148 × 166, tie-free. The one exception is the
 * birthday's season icon, 48 × 32 in a 32 dp box: it draws 64 × 43, and 43/32 has one tie (source row 16); no density
 * frees it while the portrait stays tie-free (see that class). So these goldens allow [SEASON_ROW] of their pixels to
 * differ: one drawn row of the 64 px icon, 64 of 820 × 1800. [everySprite_isDrawnAtATieFreeSize] checks both.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
class HeartEventScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val event = runBlocking {
        HeartEventScreenLookup.find(GuideDataTestFiles.guideData().villagers().rows, "$EVENT")
    }

    /** No art is left decoding when the screen goes away: a stuck [StardewArtCache] would stall later screenshot tests. */
    @After
    fun waitForArt() {
        compose.waitUntil(ART_TIMEOUT_MS) { StardewArtCache.isIdle }
    }

    @Test fun detail_light() = capture("heart_event_detail_light", dark = false)

    @Test fun detail_dark() = capture("heart_event_detail_dark", dark = true)

    @Test fun everySprite_isDrawnAtATieFreeSize() {
        val density = context.resources.displayMetrics.density
        assertEquals(2f, density)
        // The portrait: the 96 dp frame less its 7% inset each side, rounded to pixels as padding is.
        val frame = (96 * density).roundToInt()
        val box = frame - 2 * (96 * 0.07f * density).roundToInt()
        assertEquals(166, box)
        val (portrait, portraitSource) = drawn("Abigail", IntSize(box, box))
        assertEquals(IntSize(148, 166), portrait)
        assertEquals(0, ties(portrait.width, portraitSource.width))
        assertEquals(0, ties(portrait.height, portraitSource.height))
        // The season icon: 64 × 43, whose one tie the goldens' threshold allows (see the class comment).
        val line = (32 * density).roundToInt()
        val (season, seasonSource) = drawn("Fall", IntSize(line, line))
        assertEquals(IntSize(64, 43), season)
        assertEquals(0, ties(season.width, seasonSource.width))
        assertEquals(1, ties(season.height, seasonSource.height))
    }

    private fun capture(name: String, dark: Boolean) {
        val shown = checkNotNull(event) { "no event $EVENT" }
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                HeartEventPage(event = shown, lockReason = null, showsToggle = true, farmName = FARM, onToggle = {}, onReport = {})
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(HeartEventMetric.TOGGLE_TAG).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = SEASON_ROW)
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

    /** How many of [drawn] samples land exactly on an edge of [source] pixels: (i + ½) × source / drawn is whole. */
    private fun ties(drawn: Int, source: Int): Int = (0 until drawn).count { ((2 * it + 1) * source) % (2 * drawn) == 0 }

    private companion object {
        /** Abigail's 6-heart event, with four choices. */
        const val EVENT = 135
        const val FARM = "Test Farm"
        const val ART_TIMEOUT_MS = 10_000L

        /** The season icon's one tied row (see the class comment): 64 px of 820 × 1800, under 0.005%. */
        val SEASON_ROW = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
