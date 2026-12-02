package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtTokens
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorState
import com.pickledgames.stardewvalleyguide.villagers.FriendshipListModel
import com.pickledgames.stardewvalleyguide.villagers.FriendshipListState
import com.pickledgames.stardewvalleyguide.villagers.FriendshipSnapshot
import com.pickledgames.stardewvalleyguide.villagers.FriendshipTag
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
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
 * The Friendship screens' goldens (ASV-176, decision A4), light and dark, with the farm line "Test Farm":
 *
 * - `friendship_{light,dark}`: the tracker on Spring 14, Year 1 (Haley's birthday) with "Show all" on, so Kent shows
 *   why he is away and has no box; Lewis talked to at 4 hearts, Vincent gifted today, Haley at 6 with her birthday
 *   badge, Pam at 0, Shane at 3, the rest not set (Spring 14 is a Sunday, the first day of a gift week).
 * - `friendship_editor_{light,dark}`: Abigail's page at 6 of 10 hearts, dating, then the "Gifts" row.
 *
 * Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Linux CI and macOS round a nearest-neighbour sample that lands exactly on a pixel edge differently, so every sprite is
 * drawn where no sample does (`ComponentCatalog.kt`'s rule: drawn size over decoded size, in lowest terms, has an odd
 * denominator on each axis), as Heart Events' goldens: faces 3× at xxxhdpi (the row sprite's 48 dp is 192 px), the tag
 * icons (30 × 30 at 24 dp, 96 px), the arrow (90 × 90 at 24 dp) and the box (188 × 188 at 36 dp, 144 px). The window is
 * short enough that only the first rows of the in-game order are composed, Kent to Gus, whose faces are all tie-free
 * at 192 px (Maru, the next, has a tied column). [everySprite_isDrawnAtATieFreeSize] checks every sprite the shots
 * compose, so every golden compares exactly.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w392dp-h740dp-xxxhdpi")
class FriendshipGoldenScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private lateinit var listOptions: ListDisplayOptionsStore

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        listOptions.save(
            listOptions.options(FriendshipListModel.LIST_ID)
                .withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF),
            FriendshipListModel.LIST_ID,
        )
    }

    /** No face is left decoding when the screen goes away: a stuck [StardewArtCache] would stall later screenshot tests. */
    @After
    fun waitForArt() {
        compose.waitUntil(ART_TIMEOUT_MS) { StardewArtCache.isIdle }
    }

    @Test fun list_light() = captureList("friendship_light", dark = false)

    @Test fun list_dark() = captureList("friendship_dark", dark = true)

    @Test fun editor_light() = captureEditor("friendship_editor_light", dark = false)

    @Test fun editor_dark() = captureEditor("friendship_editor_dark", dark = true)

    @Test fun everySprite_isDrawnAtATieFreeSize() {
        val density = context.resources.displayMetrics.density
        assertEquals(4f, density)
        val face = (48 * density).roundToInt()
        assertEquals(192, face)
        val (model, state) = list()
        showList(model, state, dark = false)
        val names = composedIds()
        assertEquals(listOf("Kent", "Lewis", "Vincent", "Haley", "Pam", "Shane", "Pierre", "Emily", "Jas", "Gus").take(names.size), names)
        assertTrue("$names", names.size >= 8)
        for (name in names) assertDrawnTieFree(name, IntSize(face, face))
        val icon = (24 * density).roundToInt()
        FriendshipTag.Icon.entries.forEach { assertDrawnTieFree(FriendshipMetric.art(it), IntSize(icon, icon)) }
        assertDrawnTieFree(StardewArtTokens.ARROW, IntSize(icon, icon))
        val box = (36 * density).roundToInt()
        assertDrawnTieFree(StardewArt.CHECK, IntSize(box, box))
        assertDrawnTieFree(StardewArt.UNCHECK, IntSize(box, box))
    }

    // States

    /** Spring 14, Year 1: the tracker as described in the class comment. */
    private fun list(): Pair<FriendshipListModel, FriendshipListState> = runBlocking {
        val farmContext = FarmContext(season = Season.SPRING, day = 14)
        val today = FarmDate.of(farmContext).absoluteDay
        val snapshot = FriendshipSnapshot(
            hearts = mapOf("Lewis" to 4, "Vincent" to 2, "Haley" to 6, "Pam" to 0, "Shane" to 3),
            talked = setOf("Lewis"),
            giftStamps = mapOf("Vincent" to listOf(today)),
        )
        val model = FriendshipListModel(
            villagers = flowOf(guideData.villagers().rows),
            marriages = flowOf(VillagerTables(guideData).marriages()),
            context = flowOf(farmContext),
            friendship = flowOf(snapshot),
            displayOptions = listOptions,
            setTalked = { _, _ -> },
        )
        model to model.state.first()
    }

    // Drawing

    private fun showList(model: FriendshipListModel, state: FriendshipListState, dark: Boolean) {
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                FriendshipList(
                    state = state,
                    menu = model.menu,
                    farmName = FARM,
                    search = "",
                    onSearchChange = {},
                    onToggle = {},
                    onOpen = {},
                    onEmptyState = {},
                )
            }
        }
        compose.waitUntil(5_000) { composedIds().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun captureList(name: String, dark: Boolean) {
        val (model, state) = list()
        showList(model, state, dark)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun captureEditor(name: String, dark: Boolean) {
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                FriendshipEditor(
                    title = "Abigail",
                    farmName = FARM,
                    found = true,
                    state = FriendshipEditorState(hearts = 6, cap = 10, isDating = true, offersDating = true, villagerName = "Abigail"),
                    onStepHearts = {},
                    onToggleDating = {},
                    onOpenGifts = {},
                )
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(FriendshipEditorMetric.GIFTS_TAG).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    /** The villager ids of the composed rows, top to bottom. */
    private fun composedIds(): List<String> = compose.onAllNodes(
        SemanticsMatcher("a Friendship row") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(ROW_PREFIX) == true },
    ).fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag].removePrefix(ROW_PREFIX) }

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
        const val ROW_PREFIX = "friendship.row."
        const val ART_TIMEOUT_MS = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
