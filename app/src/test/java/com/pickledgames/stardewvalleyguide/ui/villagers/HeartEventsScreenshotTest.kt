package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtTokens
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartMeter
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.villagers.HeartEventsModel
import com.pickledgames.stardewvalleyguide.villagers.HeartEventsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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
 * Heart Events' list goldens (ASV-173, decision A4): the whole list, light and dark (`heart_events_{light,dark}`), on a
 * farm where Abigail has 2 hearts (so "Relevant now" keeps her 2-heart event only) and Alex's 2-heart event is seen;
 * and Alex's own list, light (`heart_events_one_villager_light`), at 5 hearts with that event seen: the hearts line
 * "Hearts: 5 of 10", then his 2-, 4- and 5-heart rows. Both with the farm line "Test Farm" and the unsaved choices
 * (All, Relevant now, A–Z). Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Linux CI and macOS round a nearest-neighbour sample that lands exactly on a pixel edge differently, so every sprite is
 * drawn where no sample does (`ComponentCatalog.kt`'s rule: drawn size over decoded size, in lowest terms, has an odd
 * denominator on each axis). Almost every face is 64 px tall, tie-free only at a whole multiple of 64, so the faces are
 * drawn 3× at xxxhdpi, as Birthdays' (the row sprite's 48 dp is 192 px); the heart (30 × 30 at 24 dp, 96 px), the box
 * (`Check` / `Uncheck`, 188 × 188 at 36 dp, 144 px) and the arrow (90 × 90 at 24 dp, 96 px) are tie-free there too.
 * [everySprite_isDrawnAtATieFreeSize] checks every face the shots compose.
 *
 * The one exception is Abigail (58 × 65): fitted in 192 px she draws 171 × 192, and 171/58 has one tie (drawn column
 * 85). No square box makes both her and the 64-tall faces tie-free at a whole density (her width is even only at
 * heights that are not multiples of 64). So the whole-list goldens allow [ABIGAIL_COLUMN] of their pixels to differ:
 * one 192 px column of her one row, 192 of 1568 × 4160. Alex's list compares exactly.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w392dp-h1040dp-xxxhdpi")
class HeartEventsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val rows = runBlocking { GuideDataTestFiles.guideData().villagers().rows }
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

    @Test fun whole_light() = capture("heart_events_light", whole(), title = HeartEventsStrings.TITLE, dark = false, options = ABIGAIL_COLUMN)

    @Test fun whole_dark() = capture("heart_events_dark", whole(), title = HeartEventsStrings.TITLE, dark = true, options = ABIGAIL_COLUMN)

    @Test fun oneVillager_light() = capture("heart_events_one_villager_light", alex(), title = "Alex's Events", dark = false)

    @Test fun everySprite_isDrawnAtATieFreeSize() {
        val density = context.resources.displayMetrics.density
        assertEquals(4f, density)
        val face = (48 * density).roundToInt()
        assertEquals(192, face)
        // Every face the whole list composes; Alex's list draws only his.
        show(whole(), HeartEventsStrings.TITLE, dark = false)
        val names = composedNames() + alex().events.map { it.villagerName }
        assertTrue("$names", names.containsAll(listOf("Abigail", "Alex", "Caroline")))
        for (name in names - ABIGAIL) assertDrawnTieFree(name, IntSize(face, face))
        // Abigail: 171 × 192, one tied column (see the class comment).
        val (drawn, decoded) = drawn(ABIGAIL, IntSize(face, face))
        assertEquals(IntSize(171, 192), drawn)
        assertEquals(1, ties(drawn.width, decoded.width))
        assertEquals(0, ties(drawn.height, decoded.height))
        // The heart and the arrow, 24 dp; the box's art, 44 dp less its 4 dp inset each side.
        val icon = (24 * density).roundToInt()
        assertDrawnTieFree(StardewHeartMeter.HEART_ICON, IntSize(icon, icon))
        assertDrawnTieFree(StardewArtTokens.ARROW, IntSize(icon, icon))
        val box = (36 * density).roundToInt()
        assertDrawnTieFree(StardewArt.CHECK, IntSize(box, box))
        assertDrawnTieFree(StardewArt.UNCHECK, IntSize(box, box))
    }

    // States

    /** The whole list on a farm where Abigail has 2 hearts and Alex's 2-heart event (16) is seen. */
    private fun whole(): HeartEventsState = state(seen = setOf(16), hearts = mapOf(ABIGAIL to 2))

    /** Alex's list at 5 hearts, his 2-heart event seen. */
    private fun alex(): HeartEventsState = state(seen = setOf(16), hearts = mapOf("Alex" to 5), villager = "Alex")

    private fun state(seen: Set<Int>, hearts: Map<String, Int>, villager: String? = null): HeartEventsState = runBlocking {
        HeartEventsModel(
            flowOf(rows), MutableStateFlow(seen), MutableStateFlow(null), MutableStateFlow(hearts), MutableStateFlow(false),
            { _, _ -> }, villager,
        ).state.first()
    }

    // Drawing

    private fun show(state: HeartEventsState, title: String, dark: Boolean) {
        compose.registerIdlingResource(artIdle)
        val menu = heartEventsMenu(listOptions)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                HeartEventsList(state = state, menu = menu, title = title, farmName = FARM, onToggle = {}, onOpen = {})
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(HeartEventsMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun capture(name: String, state: HeartEventsState, title: String, dark: Boolean, options: RoborazziOptions = RoborazziOptions()) {
        show(state, title, dark)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    /** The villagers of every composed row ("Alex, 2 hearts" → Alex). */
    private fun composedNames(): Set<String> = compose.onAllNodesWithTag(HeartEventsMetric.ROW_TAG).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.ContentDescription].single().substringBefore(", ") }.toSet()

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
        assertEquals("$name: ${drawn.width}/${decoded.width}", 0, ties(drawn.width, decoded.width))
        assertEquals("$name: ${drawn.height}/${decoded.height}", 0, ties(drawn.height, decoded.height))
    }

    /** How many of [drawn] samples land exactly on an edge of [source] pixels: (i + ½) × source / drawn is whole. */
    private fun ties(drawn: Int, source: Int): Int = (0 until drawn).count { ((2 * it + 1) * source) % (2 * drawn) == 0 }

    private companion object {
        const val FARM = "Test Farm"
        const val ABIGAIL = "Abigail"
        const val ART_TIMEOUT_MS = 10_000L

        /** Abigail's one tied column (see the class comment): 192 px of 1568 × 4160, under 0.003%. */
        val ABIGAIL_COLUMN = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00003f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
