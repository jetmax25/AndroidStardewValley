package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailViewModel
import com.pickledgames.stardewvalleyguide.search.CoreSearchEntities
import com.pickledgames.stardewvalleyguide.search.SearchEngine
import com.pickledgames.stardewvalleyguide.search.SearchState
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ItemDetailScreen
import com.pickledgames.stardewvalleyguide.ui.search.SearchResults
import com.pickledgames.stardewvalleyguide.ui.today.todayItemSprite
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
 * ASV-410: a content pack's villager, which has no art, draws its initials avatar where iOS draws it, and nothing else
 * does. Ports iOS `AppShellTests/ContentPackWiringTests.testAPackVillagerWithNoArtGetsTheInitialsAvatarAndAnItemStaysBlank`
 * (`034ccf35`): the lookup's rules first, then each place iOS wires `villagerAwareSprite` / `villagerPortrait` into
 * (`AppShellCoordinator.swift` :2601 the Villagers grid, :1277 the villager-keyed gifts (Android's villager page), :2125
 * search results, :2441 item detail's "Loved by"), with the `test` fixture pack ("Pack Fixture", who loves Amethyst) on.
 *
 * The avatar is not a TalkBack node and the tiles and rows clear their children's semantics, so each screen test reads
 * which villagers drew initials through [LocalVillagerInitialsProbe].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h4000dp-xhdpi")
class VillagerArtTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** The shipped tables with the fixture packs listed; [packOn] turns the `test` pack on. */
    private val guideData = GuideData(
        FileGuideDataSource(GuideDataTestFiles.assetsDir), Dispatchers.Unconfined, includeFixturePacks = true,
    )
    private val store by lazy {
        FarmStore(
            room.db.getFarmDao(),
            room.db.getTrackerProgressDao(),
            context.getSharedPreferences("villager-art-test", Context.MODE_PRIVATE),
            Dispatchers.Unconfined,
        )
    }
    private lateinit var listOptions: ListDisplayOptionsStore

    /** Every villager whose initials avatar was drawn. */
    private val drawn: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    /** Whether the screen is composed; [closeScreen] takes it away before the database closes. */
    private var composed by mutableStateOf(true)

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
    }

    @After
    fun closeScreen() {
        compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    private fun packOn() = runBlocking { assertTrue(guideData.setActivePacks(listOf(PACK))) }

    private fun villagerNames(): Set<String> = runBlocking { guideData.villagers().rows.mapTo(HashSet()) { it.name } }

    private fun lookup() = VillagerArt(villagerNames(), VillagerArt.spriteExists(context))

    private fun deps() = VillagersDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = listOptions,
        sprite = { 0 },
        openItem = {},
    )

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            if (composed) {
                CompositionLocalProvider(LocalVillagerInitialsProbe provides { villager -> drawn += villager }) {
                    StardewTheme(darkTheme = false, language = "en") { content() }
                }
            }
        }
        compose.waitForIdle()
    }

    /** Waits for [villager]'s initials, then checks they are the only ones drawn. */
    private fun assertOnlyInitialsOf(villager: String) {
        compose.waitUntil(WAIT_MS) { villager in drawn }
        compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
        compose.waitForIdle()
        assertEquals(setOf(villager), drawn.toSet())
    }

    // The lookup (iOS `villagerAwareSprite`, `villagerPortrait`, `initialsPortrait`)

    @Test
    fun aPackVillagerWithNoArtGetsTheInitialsAvatarAndAnItemStaysBlank() {
        assertNull("not a villager while the pack is off", lookup().initialsFor("Villager_$FIXTURE"))
        packOn()
        val art = lookup()
        assertEquals(FIXTURE, art.initialsFor("Villager_$FIXTURE"))
        assertEquals(FIXTURE, art.initialsFor(FIXTURE))
        assertNull(art.initialsFor("Not A Villager"))
        assertNull("an item id never gets initials", art.initialsFor(FIXTURE, itemId = "(O)999999"))
        assertNull(art.initialsFor("Nobody"))
        assertNull("an empty name stays blank", art.initialsFor(""))
        assertNull(art.initialsFor(null))
        // Abigail keeps her sprite: the portrait and the quick-info art both exist.
        assertNull(art.initialsFor("Abigail"))
        assertNull(art.initialsFor("Villager_Abigail"))
        // iOS checks the tile's image is the avatar's size: square on Android too, where the composite is 300 × 152.
        assertEquals(VillagersGridMetric.INITIALS_ASPECT, VillagersGridMetric.aspect(FIXTURE, art))
        assertEquals(VillagersGridMetric.QUICK_INFO_ASPECT, VillagersGridMetric.aspect("Abigail", art))
        assertEquals(VillagersGridMetric.QUICK_INFO_ASPECT, VillagersGridMetric.aspect(FIXTURE, null))
    }

    // The places (iOS `AppShellCoordinator.swift`)

    @Test
    fun theGridDrawsThePackVillagersInitialsAndNoOtherVillagers() {
        packOn()
        show { VillagersGridScreen(deps(), onOpenVillager = {}) }
        assertOnlyInitialsOf(FIXTURE)
    }

    @Test
    fun theGridDrawsNoInitialsWithThePackOff() {
        show { VillagersGridScreen(deps(), onOpenVillager = {}) }
        compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
        compose.waitForIdle()
        assertTrue(drawn.isEmpty())
    }

    @Test
    fun theVillagerPageHeaderDrawsThePackVillagersInitials() {
        packOn()
        show { VillagerDetailScreen(FIXTURE, deps(), onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = {}) }
        assertOnlyInitialsOf(FIXTURE)
    }

    @Test
    fun abigailsPageKeepsHerPortrait() {
        packOn()
        show { VillagerDetailScreen("Abigail", deps(), onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = {}) }
        compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
        compose.waitForIdle()
        assertTrue(drawn.isEmpty())
    }

    @Test
    fun aSearchResultForThePackVillagerDrawsItsInitials() {
        packOn()
        val state = search("pack fixture")
        show { SearchResults(state, onOpen = {}, sprite = todayItemSprite(graph())) }
        assertOnlyInitialsOf(FIXTURE)
    }

    @Test
    fun aSearchForAbigailDrawsNoInitials() {
        packOn()
        val state = search("abigail")
        show { SearchResults(state, onOpen = {}, sprite = todayItemSprite(graph())) }
        compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
        compose.waitForIdle()
        assertTrue(drawn.isEmpty())
    }

    @Test
    fun amethystsLovedByDrawsThePackVillagersInitials() {
        packOn()
        val viewModel = ItemDetailViewModel(
            AMETHYST,
            MutableStateFlow(FarmContext(season = Season.SUMMER)),
            loadGraph = { guideData.itemGraph() },
            tablePrice = { null },
        )
        show { ItemDetailScreen(viewModel, composer, onOpenItem = {}) }
        compose.waitUntil(WAIT_MS) { FIXTURE in viewModel.state.value.lovedBy }
        // Emily loves Amethyst too, and keeps her portrait (the fixture pack overrides Abigail's taste for it).
        assertTrue(viewModel.state.value.lovedBy.toString(), "Emily" in viewModel.state.value.lovedBy)
        assertOnlyInitialsOf(FIXTURE)
    }

    // ASV-544: intrinsic measurement

    /**
     * Inside a `Row(Modifier.height(IntrinsicSize.Min))`, which asks each child's intrinsic height, the initials art
     * composes without throwing (the old `BoxWithConstraints` is a `SubcomposeLayout`, which throws there) and draws its
     * avatar: the probe is told, and the art is a square of its width, the row's height.
     */
    @Test
    fun theInitialsArt_measuresUnderIntrinsicSize() {
        show {
            Row(Modifier.height(IntrinsicSize.Min)) {
                VillagerInitialsArt(FIXTURE, Modifier.width(ART_SIDE).testTag(ART_TAG))
                Text("Beside the art")
            }
        }
        compose.waitUntil(WAIT_MS) { FIXTURE in drawn }
        compose.onNodeWithTag(ART_TAG).assertWidthIsEqualTo(ART_SIDE).assertHeightIsEqualTo(ART_SIDE)
        assertEquals(setOf(FIXTURE), drawn.toSet())
    }

    private fun graph() = runBlocking { guideData.itemGraph() }

    private fun search(query: String): SearchState = runBlocking {
        val content = CoreSearchEntities(guideData)
        val results = SearchEngine(content.searchEntities(), content.synonyms()).search(query)
        assertFalse(results.isEmpty)
        SearchState.Results(results)
    }

    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit

            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    private companion object {
        const val PACK = "test"
        const val FIXTURE = "Pack Fixture"
        const val AMETHYST = "(O)66"
        const val WAIT_MS = 20_000L
        const val ART_TAG = "initials-art"
        val ART_SIDE = 48.dp
    }
}
