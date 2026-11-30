package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.Dispatchers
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
 * The villager page's goldens (ASV-169, decision A4): Abigail's page (bar, header, Schedule and Events, the gift header
 * and the first gift rows) light and dark with no farm, and light with a gift tile's long-press menu open on a farm where
 * a gift can be logged (`captureScreenRoboImage`: the menu is a popup). Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Linux CI and macOS round a nearest-neighbour sample that lands exactly on a pixel edge differently, so every sprite
 * is drawn where no sample does (`ComponentCatalog.kt`'s rule: drawn size over decoded size, in lowest terms, has an
 * odd denominator on each axis). At 410 dp, xhdpi: the portrait's box is 192 − 2 × 13 = 166 px and Abigail (58 × 65)
 * draws 148 × 166; gift sprites draw 48 px (48 × 48 art at 1, 96 × 96 art decoded at half); the plank heart (30) 60;
 * the calendar (200) 96. [everySmallSprite_isDrawnAtATieFreeSize] checks each.
 *
 * The one exception is the birthday's season icon: every season is 48 × 32 in a square 32 dp box, so it draws
 * 64 × 43, and 43/32 has one tie (the sample on source row 16). No density avoids it without a tie on the gift sprites
 * (a 48 × 32 icon is tie-free only in a box of 48 or 96 px, where 24 dp sprites draw 36 or 72 px from 48). So these
 * goldens allow [SEASON_ROW] of their pixels to differ: one drawn row of the 64 px icon, 64 of 820 × 1800.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
class VillagerDetailScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("villager-detail-shots", Context.MODE_PRIVATE),
        Dispatchers.Unconfined,
    )
    private lateinit var listOptions: ListDisplayOptionsStore

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
    }

    @After
    fun closeDatabase() = db.close()

    @Test fun detail_light() = capture("villager_detail_light", dark = false)

    @Test fun detail_dark() = capture("villager_detail_dark", dark = true)

    @Test fun giftMenu_light() {
        runBlocking {
            db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
                .also { store.updateContext(it, FarmContext(season = Season.SUMMER, day = 5)) }
        }
        show(dark = false)
        compose.onNode(hasContentDescription(FIRST_LOVE) and hasClickAction()).performTouchInput { longClick() }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(VillagerDetailStrings.GAVE_GIFT_TODAY).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/villager_detail_gift_menu_light.png", SEASON_ROW)
    }

    @Test fun everySmallSprite_isDrawnAtATieFreeSize() {
        val density = context.resources.displayMetrics.density
        assertEquals(2f, density)
        // The portrait: the 96 dp frame less its 7% inset each side, rounded to pixels as padding is.
        val frame = (96 * density).roundToInt()
        val box = frame - 2 * (96 * 0.07f * density).roundToInt()
        assertEquals(166, box)
        assertDrawnTieFree(VILLAGER, IntSize(box, box), IntSize(148, 166))
        // The calendar, 48 dp; the plank's heart, 30 dp.
        val calendar = (48 * density).roundToInt()
        assertDrawnTieFree(VillagerDetailMetric.CALENDAR_ART, IntSize(calendar, calendar), IntSize(96, 96))
        val heart = (30 * density).roundToInt()
        assertDrawnTieFree("Friendship_Icon", IntSize(heart, heart), IntSize(60, 60))
        // The season icon: 64 × 43, whose one tie the goldens' threshold allows (see the class comment).
        val line = (32 * density).roundToInt()
        assertEquals(IntSize(64, 43), drawn("Fall", IntSize(line, line)).first)
        assertEquals(1, (0 until 43).count { (2 * it + 1) * 32 % (2 * 43) == 0 })
        // Every gift tile on screen: its 24 dp sprite, when the guide has one.
        show(dark = false)
        val sprite = (24 * density).roundToInt()
        val tiles = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .mapNotNull { node -> node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.singleOrNull() }
        assertTrue(FIRST_LOVE in tiles)
        var checked = 0
        for (name in tiles) {
            if (name == VillagerDetailStrings.SCHEDULE || name.startsWith("Events") || name == "Sort & filter") continue
            if (decodedSize(name) == null) continue
            assertDrawnTieFree(name, IntSize(sprite, sprite), expected = null)
            checked++
        }
        assertTrue("$checked", checked >= 10)
    }

    /** The art's own size, or null when no sprite has that name (a blank is drawn). */
    private fun decodedSize(name: String): IntSize? {
        val id = SpriteResolver.find(context, name) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
        BitmapFactory.decodeResource(context.resources, id, bounds)
        if (bounds.outWidth <= 0) return null
        return IntSize(bounds.outWidth, bounds.outHeight)
    }

    /** [name] aspect-fit into [box] as `drawFitted` draws it: its drawn and decoded sizes. */
    private fun drawn(name: String, box: IntSize): Pair<IntSize, IntSize> {
        val image = decodedSize(name) ?: error("no sprite $name")
        val sample = StardewArtCache.sampleSize(image, box)
        val decoded = IntSize(image.width / sample, image.height / sample)
        val scale = min(box.width.toFloat() / decoded.width, box.height.toFloat() / decoded.height)
        return IntSize((decoded.width * scale).roundToInt(), (decoded.height * scale).roundToInt()) to decoded
    }

    /** [name] in [box] draws at [expected] (when given), tie-free on both axes. */
    private fun assertDrawnTieFree(name: String, box: IntSize, expected: IntSize?) {
        val (drawn, decoded) = drawn(name, box)
        if (expected != null) assertEquals(name, expected, drawn)
        assertTrue("$name: ${drawn.width}/${decoded.width}", tieFree(drawn.width, decoded.width))
        assertTrue("$name: ${drawn.height}/${decoded.height}", tieFree(drawn.height, decoded.height))
    }

    /** d / s in lowest terms has an odd denominator. */
    private fun tieFree(drawn: Int, source: Int): Boolean = (source / gcd(drawn, source)) % 2 == 1

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    private fun show(dark: Boolean) {
        val deps = VillagersDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
        )
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                VillagerDetailScreen(VILLAGER, deps, onOpenSchedule = {}, onOpenEvents = {})
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription(FIRST_LOVE)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun capture(name: String, dark: Boolean) {
        show(dark)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = SEASON_ROW)
    }

    private companion object {
        const val VILLAGER = "Abigail"

        /** Abigail's first love in in-game order. */
        const val FIRST_LOVE = "Amethyst"

        /** The season icon's one tied row (see the class comment): 64 px of 820 × 1800, under 0.005%. */
        val SEASON_ROW = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
