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
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.villagers.VillagerRomanceFilter
import kotlinx.coroutines.Dispatchers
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
 * The Villagers grid's goldens (ASV-168, decision A4): [VillagersGrid] over the shipped villagers, light and dark
 * with nothing saved, and light with Romanceable saved; the bar's farm line is "Unnamed Farm" (no farm yet). Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 *
 * They compare exactly on macOS and Linux CI, so every quick-info composite is drawn with no nearest-neighbour ties
 * (`ComponentCatalog.kt`'s rule: drawn size over decoded size, in lowest terms, has an odd denominator on each
 * axis). Every `Villager_<Name>` is 300 × 152; at 410 dp and xhdpi a tile is (820 − 2 × 16 − 2 × 16) ÷ 3 = 252 px
 * wide, its art box 252 × 128 px, and the art is drawn 252 × 128 from the full-size decode: 252/300 = 21/25 and
 * 128/152 = 16/19. (At 360, 411 or 420 dp a tile is a fraction of a pixel wide; 386, 434 and 458 dp also work.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class VillagersGridScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val rows: List<VillagerRow> = runBlocking { GuideDataTestFiles.guideData().villagers().rows }
    private lateinit var store: ListDisplayOptionsStore

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = ListDisplayOptionsStore(preferences)
    }

    @Test fun grid_light() = capture("villagers_grid_light", dark = false)

    @Test fun grid_dark() = capture("villagers_grid_dark", dark = true)

    /**
     * ASV-410: the `test` fixture pack on, so "Pack Fixture" (no art) draws its square initials avatar. Its name wraps,
     * so its row is taller than its neighbours: ASV-449's layout puts every tile's art at the bottom and centres the name
     * in the slack. The avatar is drawn, not a scaled sprite; the other tiles keep their tie-free size.
     */
    @Test fun pack_light() {
        val packData = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), Dispatchers.Unconfined, includeFixturePacks = true)
        val packRows = runBlocking {
            assertTrue(packData.setActivePacks(listOf("test")))
            packData.villagers().rows
        }
        assertTrue(packRows.any { it.name == "Pack Fixture" })
        val art = VillagerArt(packRows.mapTo(HashSet()) { it.name }, VillagerArt.spriteExists(context))
        show(dark = false, villagers = packRows, art = art)
        compose.onRoot().captureRoboImage("src/test/screenshots/villagers_grid_pack_light.png")
    }

    @Test fun romanceable_light() {
        store.save(
            ListDisplayOptions().withExtra(VillagerRomanceFilter.EXTRA_KEY, VillagerRomanceFilter.ROMANCEABLE.raw),
            VillagersGridMetric.LIST_ID,
        )
        capture("villagers_grid_romanceable_light", dark = false)
    }

    /** Every composite is 300 × 152, so one tile width decides whether all of them are tie-free. */
    @Test fun everyQuickInfoArt_isThreeHundredBy152() {
        for (row in rows) {
            val id = SpriteResolver.resolve(context, VillagersGridMetric.quickInfoArt(row.name))
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
            BitmapFactory.decodeResource(context.resources, id, bounds)
            assertEquals(row.name, IntSize(ART_WIDTH, ART_HEIGHT), IntSize(bounds.outWidth, bounds.outHeight))
        }
    }

    /** Each drawn tile's art lands on a tie-free size (see the class comment), as `drawFitted` draws it. */
    @Test fun everyTilesArt_isDrawnAtATieFreeSize() {
        show(dark = false)
        val tiles = compose.onAllNodesWithTag(VillagersGridMetric.TILE_TAG).fetchSemanticsNodes()
        assertTrue(tiles.isNotEmpty())
        for (tile in tiles) {
            val name = tile.config[SemanticsProperties.ContentDescription].single()
            val box = IntSize(tile.size.width, (tile.size.width / VillagersGridMetric.QUICK_INFO_ASPECT).roundToInt())
            val sample = StardewArtCache.sampleSize(IntSize(ART_WIDTH, ART_HEIGHT), box)
            val decoded = IntSize(ART_WIDTH / sample, ART_HEIGHT / sample)
            val scale = min(box.width.toFloat() / decoded.width, box.height.toFloat() / decoded.height)
            val drawn = IntSize((decoded.width * scale).roundToInt(), (decoded.height * scale).roundToInt())
            assertEquals(name, IntSize(252, 128), drawn)
            assertTrue("$name: ${drawn.width}/${decoded.width}", tieFree(drawn.width, decoded.width))
            assertTrue("$name: ${drawn.height}/${decoded.height}", tieFree(drawn.height, decoded.height))
        }
    }

    /** d / s in lowest terms has an odd denominator. */
    private fun tieFree(drawn: Int, source: Int): Boolean = (source / gcd(drawn, source)) % 2 == 1

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    private fun show(dark: Boolean, villagers: List<VillagerRow> = rows, art: VillagerArt? = null) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                VillagersGrid(villagers, store, onOpenVillager = {}, farmName = farmDisplayName(""), art = art)
            }
        }
        compose.waitForIdle()
    }

    private fun capture(name: String, dark: Boolean) {
        show(dark)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val ART_WIDTH = 300
        const val ART_HEIGHT = 152

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
