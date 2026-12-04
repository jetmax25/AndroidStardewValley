package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtTokens
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartMeter
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The villager page's goldens (ASV-169, decision A4): the top of Abigail's page (bar, header, Schedule and Events, and
 * since ASV-170 the Friendship cards under them) light and dark with no farm; light with a gift tile's long-press menu
 * open on a farm where a gift can be logged, scrolled to the gift header (`captureScreenRoboImage`: the menu is a
 * popup); and (ASV-170) `villager_detail_marriage_{light,dark}`, scrolled to the Friendship cards on a farm where Haley
 * is the spouse and Abigail has 8 hearts: the stepper, the status naming Haley, "Set as spouse", the Marriage facts,
 * the Bouquet and Mermaid's Pendant rows and the Children row. Since ASV-351 the bar carries the Report button (text only;
 * the deps hold a composer that never opens mail). Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Linux CI and macOS round a nearest-neighbour sample that lands exactly on a pixel edge differently, so every sprite
 * is drawn where no sample does (`ComponentCatalog.kt`'s rule: drawn size over decoded size, in lowest terms, has an
 * odd denominator on each axis). At 410 dp, xhdpi: the portrait's box is 192 − 2 × 13 = 166 px and Abigail (58 × 65)
 * draws 148 × 166; gift sprites draw 48 px (48 × 48 art at 1, 96 × 96 art decoded at half); the plank heart (30) 60;
 * the calendar (200) 96; the "Can be married" badge's heart (30) 64 (ASV-345); the marriage rows' arrow 48 (ASV-170;
 * their two items have no exported art: a blank frame). A gift tile is measured by the art it draws, its item's
 * `spriteKey` (ASV-350), not by its name.
 * [everySmallSprite_isDrawnAtATieFreeSize] checks each.
 *
 * The one exception is the birthday's season icon: every season is 48 × 32 in a square 32 dp box, so it draws
 * 64 × 43, and 43/32 has one tie (the sample on source row 16). No density avoids it without a tie on the gift sprites
 * (a 48 × 32 icon is tie-free only in a box of 48 or 96 px, where 24 dp sprites draw 36 or 72 px from 48). So these
 * goldens allow [SEASON_ROW] of their pixels to differ: one drawn row of the 64 px icon, 64 of 820 × 1800. The goldens
 * scrolled past the header (the gift menu, the marriage cards) do not draw it and compare exactly.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
class VillagerDetailScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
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

    /** Whether the screen is composed; [closeScreen] takes it away first. */
    private var composed by mutableStateOf(true)

    /** Hosts [content] while [composed], so teardown can dispose it (and its store collectors) before the database closes. */
    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    /**
     * Disposes the screen, which cancels its `FriendshipProgress` / `FarmStore` collectors, and waits for the UI to
     * settle; [RoomTestDb] then drains Room's thread and closes the database (A15): closing it under a live collector
     * failed a run with "connection pool has been closed" (the ASV-169 flake).
     */
    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    @Test fun detail_light() = capture("villager_detail_light", dark = false)

    @Test fun detail_dark() = capture("villager_detail_dark", dark = true)

    @Test fun marriage_light() = captureMarriage("villager_detail_marriage_light", dark = false)

    @Test fun marriage_dark() = captureMarriage("villager_detail_marriage_dark", dark = true)

    /** Haley the spouse and Abigail at 8 hearts, then the page scrolled so the Friendship plank is at the top. */
    private fun captureMarriage(name: String, dark: Boolean) {
        blocking {
            val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
            store.updateContext(farmId, FarmContext(season = Season.SUMMER, day = 5))
            FriendshipProgress(store, farmId).setSpouse("Haley")
            FriendshipProgress(store, farmId).setHearts(8, VILLAGER)
        }
        show(dark)
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasStateDescription("8 of 10")).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasContentDescription("Set as spouse")).fetchSemanticsNodes().isNotEmpty()
        }
        scrollTo(VillagerDetailMetric.FRIENDSHIP_KEY)
        compose.onNodeWithTag(VillagerRelationshipTags.CHILDREN).assertIsDisplayed()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    /** ASV-454: [runBlocking] for a store write (which takes the farm's lock) that fails after 10 s instead of hanging. */
    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(10_000) { block() } }

    private fun scrollTo(key: String) {
        compose.onNode(hasScrollToKeyAction()).performScrollToKey(key)
        compose.waitForIdle()
    }

    @Test fun giftMenu_light() {
        blocking {
            db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
                .also { store.updateContext(it, FarmContext(season = Season.SUMMER, day = 5)) }
        }
        show(dark = false)
        // Since ASV-170 the cards sit between the buttons and the gifts: the gifts start at their header.
        scrollTo(GIFTS_HEADER_KEY)
        compose.onNode(hasContentDescription(FIRST_LOVE) and hasClickAction()).performTouchInput { longClick() }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(VillagerDetailStrings.GAVE_GIFT_TODAY).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/villager_detail_gift_menu_light.png")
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
        // ASV-345's "Can be married" badge after the name: the heart at the line icon's 32 dp (30 × 30 art, 32/15).
        val badge = (32 * density).roundToInt()
        assertDrawnTieFree(StardewHeartMeter.HEART_ICON, IntSize(badge, badge), IntSize(64, 64))
        // The season icon: 64 × 43, whose one tie the goldens' threshold allows (see the class comment).
        val line = (32 * density).roundToInt()
        assertEquals(IntSize(64, 43), drawn("Fall", IntSize(line, line)).first)
        assertEquals(1, (0 until 43).count { (2 * it + 1) * 32 % (2 * 43) == 0 })
        // ASV-170: the marriage item rows draw a blank 48 dp frame (no exported art for either item, as on iOS) and the
        // rows' 24 dp arrow.
        for (item in listOf("Bouquet", "Mermaid's Pendant")) assertNull(item, SpriteResolver.find(context, item))
        val arrow = (24 * density).roundToInt()
        assertDrawnTieFree(StardewArtTokens.ARROW, IntSize(arrow, arrow), expected = null)
        // Every gift tile on screen: its 24 dp sprite, measured by the art the tile draws (the item's `spriteKey`, the
        // name only for a gift with no item, as `giftTile`), when the guide has one.
        val graph = runBlocking { guideData.itemGraph() }
        show(dark = false)
        scrollTo(GIFTS_HEADER_KEY)
        val sprite = (24 * density).roundToInt()
        val tiles = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .mapNotNull { node -> node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.singleOrNull() }
        assertTrue(FIRST_LOVE in tiles)
        var checked = 0
        for (name in tiles) {
            val buttons = setOf(VillagerDetailStrings.SCHEDULE, "Sort & filter", StardewReportButtonMetric.LABEL)
            if (name in buttons || name.startsWith("Events")) continue
            val spriteKey = GiftsListSections.sprite(graph, graph.itemNamed(name)?.id, name) ?: continue
            if (decodedSize(spriteKey) == null) continue
            assertDrawnTieFree(spriteKey, IntSize(sprite, sprite), expected = null)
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
            // ASV-351: a composer, so the bar draws its Report button as the shell's page does.
            feedback = FeedbackComposer(NoMail),
        )
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        setScreen {
            StardewTheme(darkTheme = dark, language = "en") {
                VillagerDetailScreen(VILLAGER, deps, onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = {})
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription(VillagerDetailStrings.SCHEDULE)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun capture(name: String, dark: Boolean) {
        show(dark)
        // ASV-454: the Friendship and Marriage cards load after the bar and the Schedule button (they wait on the farm
        // and its progress); under full-suite load the shot was once taken before them, with the gifts list in their
        // place. Wait for both cards' tags before capturing.
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag(VillagerRelationshipTags.HEARTS, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag(VillagerRelationshipTags.MARRIAGE, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = SEASON_ROW)
    }

    private companion object {
        const val VILLAGER = "Abigail"

        /** The gift header's key in the page's lazy list. */
        const val GIFTS_HEADER_KEY = "villager.gifts.header"

        /** Abigail's first love in in-game order. */
        const val FIRST_LOVE = "Amethyst"

        /** The season icon's one tied row (see the class comment): 64 px of 820 × 1800, under 0.005%. */
        val SEASON_ROW = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.00005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
