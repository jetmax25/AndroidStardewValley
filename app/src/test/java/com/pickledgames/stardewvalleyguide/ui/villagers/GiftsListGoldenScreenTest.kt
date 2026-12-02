package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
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
 * The Gifts list's goldens (ASV-171, decision A4), `gifts_list_{light,dark}`: the shipped tables in a new list's
 * in-game order, under "Gifts" with the farm line "Test Farm", at the top (the header, then the first category planks
 * and their tiles). Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Linux CI and macOS round a nearest-neighbour sample that lands exactly on a pixel edge differently, so every sprite
 * is drawn where no sample does (`ComponentCatalog.kt`'s rule: drawn size over decoded size, in lowest terms, has an
 * odd denominator on each axis). At xhdpi a name tile's 24 dp sprite is 48 px: 48 × 48 art draws at 1, 96 × 96 art
 * decodes at half and draws at 1, 136 × 136 decodes at 68 and draws 48/68 = 12/17. The gift items are many and not all
 * tie-free at 48 px (64 × 64 art draws 3/4), so the shot is this one window, and
 * [everyComposedSprite_isDrawnAtATieFreeSize] checks every tile it composes; the plain planks draw no sprite. So both
 * goldens compare exactly.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
class GiftsListGoldenScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val content: GiftsListContent = runBlocking { GiftsListContent.load(GuideDataTestFiles.guideData()) }
    private lateinit var listOptions: ListDisplayOptionsStore

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
    }

    /** No sprite is left decoding when the screen goes away: a stuck [StardewArtCache] would stall later screenshot tests. */
    @After
    fun waitForArt() {
        compose.waitUntil(ART_TIMEOUT_MS) { StardewArtCache.isIdle }
    }

    @Test fun list_light() = capture("gifts_list_light", dark = false)

    @Test fun list_dark() = capture("gifts_list_dark", dark = true)

    @Test fun everyComposedSprite_isDrawnAtATieFreeSize() {
        val density = context.resources.displayMetrics.density
        assertEquals(2f, density)
        val sprite = (24 * density).roundToInt()
        assertEquals(48, sprite)
        show(dark = false)
        val tiles = composedTiles()
        assertTrue("$tiles", tiles.size >= 12)
        // The shot starts at the first category's first items.
        val first = content.model.itemCategories(listOptions.options(GiftsListMetric.LIST_ID).sort).first()
        assertEquals(first.items.map { it.name }.take(3), tiles.take(3))
        var checked = 0
        for (name in tiles) {
            // The tile's own art key: the item's `spriteKey` (the name only with no item), as the list draws it.
            val key = content.sprite(content.itemIdForName(name), name) ?: continue
            val image = decodedSize(key) ?: continue
            val (drawn, decoded) = drawn(image, IntSize(sprite, sprite))
            assertTrue("$name: ${drawn.width}/${decoded.width}", tieFree(drawn.width, decoded.width))
            assertTrue("$name: ${drawn.height}/${decoded.height}", tieFree(drawn.height, decoded.height))
            checked++
        }
        assertTrue("$checked of $tiles", checked >= 10)
    }

    private fun show(dark: Boolean) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                GiftsList(content, listOptions, onOpenItem = {}, farmName = FARM)
            }
        }
        compose.waitUntil(5_000) { composedTiles().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun capture(name: String, dark: Boolean) {
        show(dark)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    /** The composed tiles' names, top to bottom: the list's nodes named by a gift item. */
    private fun composedTiles(): List<String> {
        val names = content.model.uniqueItems.mapTo(HashSet()) { it.name }
        return compose.onAllNodes(hasAnyAncestor(hasTestTag(GiftsListMetric.LIST_TAG)) and !isHeading()).fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull() }
            .filter { it in names }
    }

    /** The art's own size, or null when no sprite has that key (a blank is drawn). */
    private fun decodedSize(name: String): IntSize? {
        val id = SpriteResolver.find(context, name) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
        BitmapFactory.decodeResource(context.resources, id, bounds)
        if (bounds.outWidth <= 0) return null
        return IntSize(bounds.outWidth, bounds.outHeight)
    }

    /** [image] aspect-fit into [box] as `drawFitted` draws it: its drawn and decoded sizes. */
    private fun drawn(image: IntSize, box: IntSize): Pair<IntSize, IntSize> {
        val sample = StardewArtCache.sampleSize(image, box)
        val decoded = IntSize(image.width / sample, image.height / sample)
        val scale = min(box.width.toFloat() / decoded.width, box.height.toFloat() / decoded.height)
        return IntSize((decoded.width * scale).roundToInt(), (decoded.height * scale).roundToInt()) to decoded
    }

    /** d / s in lowest terms has an odd denominator. */
    private fun tieFree(drawn: Int, source: Int): Boolean = (source / gcd(drawn, source)) % 2 == 1

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    private companion object {
        const val FARM = "Test Farm"
        const val ART_TIMEOUT_MS = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
