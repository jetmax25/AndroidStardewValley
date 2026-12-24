package com.pickledgames.stardewvalleyguide.map

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ForageFocusHolder
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ItemDetailTags
import com.pickledgames.stardewvalleyguide.ui.map.MapScreenMetric
import com.pickledgames.stardewvalleyguide.ui.map.MapScreenStrings
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailStrings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.InputStream
import kotlin.reflect.KClass

/**
 * ASV-524: "Show on map" through the shell's wiring, the screen halves of iOS `MapWiringTests`
 * (`Packages/AppShell/Tests/AppShellTests/MapWiringTests.swift` at `034ccf35`):
 * `testShowOnMapIsOfferedOnlyOnTheMapAndOpensItFocused` (the villager page's row, over iOS's `fixtureContent()`
 * schedules and pins, ASV-522's fixtures) and `testForageItemsWithAPinOpenTheMap` (the item page's button, over the
 * bundled pins). Each push lands on the opener's tab (DECISIONS A11; sprint-6a LANES rule 5: Farm and Today too), on
 * the focused Map with the focus's layer pill selected.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ShowOnMapWiringTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val preferences = context.getSharedPreferences("show-on-map-wiring-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private lateinit var nav: NavHostController

    @Before
    @After
    fun clear() {
        preferences.edit().clear().commit()
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Best effort, as `VillagersNavGraphTest.closeScreen`: a portrait still decoding would keep the art cache busy. */
    @After
    fun waitForArt() {
        try {
            compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
        } catch (_: ComposeTimeoutException) {
            // A load that never ends: the database rule still tears down in order.
        }
    }

    // region hosts

    private fun farm(change: (FarmContext) -> FarmContext = { it }): Long = runBlocking {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, change(FarmContext.NEW_FARM_DEFAULT))
        id
    }

    private fun resource(name: String): String =
        ShowOnMapWiringTest::class.java.getResourceAsStream("/map/$name")!!.use { it.readBytes().toString(Charsets.UTF_8) }

    /**
     * The bundled tables with iOS `fixtureContent()`'s schedules and pins (Abigail at the trailer from 7:00, Sandy in
     * the desert, off the map; a summer Grape pin): the villager page still has its villagers and gifts.
     */
    private fun fixtureGuideData(): GuideData {
        val files = FileGuideDataSource(GuideDataTestFiles.assetsDir)
        val schedules = resource("Schedules.fixture.json")
        val pins = resource("MapPins.wiring.fixture.json")
        return GuideData(
            object : GuideDataSource {
                override fun open(path: String): InputStream = when (path) {
                    "Schedules.json" -> schedules.byteInputStream()
                    "MapPins.json" -> pins.byteInputStream()
                    else -> files.open(path)
                }

                override fun list(path: String): List<String> = files.list(path)
            },
        )
    }

    private fun showShell(guideData: GuideData) {
        val environment = shellTestEnvironment(guideData, store)
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun count(tag: String): Int = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size

    private fun await(what: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT, condition)
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("timed out waiting for $what", e)
        }
    }

    /**
     * Waits until the route is exactly [expected], since the Map's scroll can be drawn first. A timeout names both routes,
     * which is how ASV-631 found BACKLOG 16.4.2's cause, a stale "Show on map" button (see [awaitPageFocus]).
     */
    private fun awaitRoute(expected: String) {
        var actual: String? = null
        try {
            compose.waitUntil(TIMEOUT) { route().also { actual = it } == expected }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("timed out waiting for the route: expected <$expected>, was <$actual>", e)
        }
    }

    /** Gives a link that should not come [GRACE] ms to appear, then asserts it did not. */
    private fun assertNeverShows(message: String, tag: String) {
        try {
            compose.waitUntil(GRACE) { count(tag) > 0 }
        } catch (_: ComposeTimeoutException) {
            // None came, as expected.
        }
        assertEquals(message, 0, count(tag))
    }

    /** [shellTab]'s villager page for [name], read once the tables and the farm line are in. */
    private fun openVillager(shellTab: ShellTab, name: String) {
        tab(shellTab).performClick()
        compose.waitForIdle()
        compose.runOnUiThread { navigator().openVillager(shellTab, name) }
        await("$name's page") {
            compose.onAllNodes(hasText(VillagerDetailStrings.SEARCH_PLACEHOLDER)).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(hasContentDescription(VillagerDetailStrings.notFound(name))).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** [shellTab]'s item page for [id], read once "Report incorrect info" is drawn. */
    private fun openItem(shellTab: ShellTab, id: String) {
        tab(shellTab).performClick()
        compose.waitForIdle()
        compose.runOnUiThread { navigator().openItem(shellTab, id) }
        await("item $id") { compose.onAllNodes(hasText(ItemDetailStrings.REPORT_INCORRECT_INFO)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Waits until the shown page of item [id] has read its "Show on map" focus as [pinId] (`ForageFocusHolder`). */
    private fun awaitPageFocus(id: String, pinId: String) {
        var actual: String? = null
        fun read() = compose.runOnIdle {
            val store = checkNotNull(nav.currentBackStackEntry).viewModelStore
            ViewModelProvider.create(store, NoNewHolder)["item/$id/mapFocus", ForageFocusHolder::class].focus.value?.pinId
        }
        try {
            compose.waitUntil(TIMEOUT) { read().also { actual = it } == pinId }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("timed out waiting for the page's focus: expected <$pinId>, was <$actual>", e)
        }
    }

    /** Reads only a holder the page already made: never creates one. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no focus holder on this page")
    }

    private fun tap(tag: String) {
        await(tag) { count(tag) > 0 }
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** Lets [GRACE] ms pass with the UI running: time for a read that must (or must not) follow a farm change. */
    private fun pause() {
        try {
            compose.waitUntil(GRACE) { false }
        } catch (_: ComposeTimeoutException) {
            // The time has passed.
        }
        compose.waitForIdle()
    }

    private fun pill(title: String) =
        compose.onNode(hasContentDescription(title) and hasClickAction() and hasAnyAncestor(hasContentDescription("Layers")))

    /** The focused Map on [shellTab] at [expected]: its bar, its scroll, [layer]'s pill alone selected, the tab kept. */
    private fun assertOnFocusedMap(shellTab: ShellTab, expected: String, layer: String) {
        await("the Map") { count(MapScreenMetric.SCROLL_TAG) > 0 }
        awaitRoute(expected)
        compose.onNode(isHeading() and hasContentDescription(MapScreenStrings.TITLE)).assertIsDisplayed()
        pill(layer).assertIsSelected()
        pill("None").assertIsNotSelected()
        tab(shellTab).assertIsSelected()
    }

    // endregion

    /** The screen half of iOS `testShowOnMapIsOfferedOnlyOnTheMapAndOpensItFocused`. */
    @Test
    fun aVillagerLinkOpensTheMapFocused() {
        farm()
        showShell(fixtureGuideData())
        val tag = VillagerDetailMetric.SHOW_ON_MAP_TAG

        openVillager(ShellTab.Villagers, "Abigail")
        await("Abigail's link") { count(tag) > 0 }
        compose.onNodeWithTag(tag).assert(hasText(MapPlaces.VILLAGER_MAP_LINK_TITLE))
        tap(tag)
        assertOnFocusedMap(ShellTab.Villagers, "tab/Villagers/map?pin=location:trailer&layer=villagers", "Villagers")

        openVillager(ShellTab.Villagers, "Sandy")
        assertNeverShows("Sandy is off the map", tag)

        openVillager(ShellTab.Villagers, "Pierre")
        assertNeverShows("Pierre has no schedule in the fixture", tag)
    }

    /** The screen half of iOS `testForageItemsWithAPinOpenTheMap`, on a summer farm over the bundled pins. */
    @Test
    fun aForageItemOpensTheMapFocused() {
        farm { it.copy(season = Season.SUMMER) }
        showShell(GuideDataTestFiles.guideData())

        openItem(ShellTab.Explore, "(O)398")
        tap(ItemDetailTags.SHOW_ON_MAP)
        assertOnFocusedMap(ShellTab.Explore, "tab/Explore/map?pin=forage:backwoods:grape&layer=forage", "Forage")

        openItem(ShellTab.Explore, "(O)24")
        assertNeverShows("Parsnip has no forage pin", ItemDetailTags.SHOW_ON_MAP)
    }

    /**
     * DECISIONS A13 (iOS reads the focus when `makeItemScreen` builds the page): the item's pin is read once per page
     * and farm id. Common Mushroom has no pin in season in summer, so summer takes `forageMapFocus`'s fallback, the first
     * pin by id (`forage:backwoods:common-mushroom`); spring takes the in-season path (`forage:secret-woods:…`). A
     * season change on the same farm keeps the page's summer pin, also after coming back from the Map (the page's own
     * holder, not its composition); a new page reads again; a switch to another farm reads again on the shown page.
     */
    @Test
    fun theItemFocusIsReadOncePerFarmId() {
        val farmA = farm { it.copy(season = Season.SUMMER) }
        showShell(GuideDataTestFiles.guideData())
        openItem(ShellTab.Explore, MUSHROOM)
        await("the Map button") { count(ItemDetailTags.SHOW_ON_MAP) > 0 }

        runBlocking { store.updateContext(farmA) { it.copy(season = Season.SPRING) } }
        pause()
        tap(ItemDetailTags.SHOW_ON_MAP)
        assertOnFocusedMap(ShellTab.Explore, "tab/Explore/map?pin=forage:backwoods:common-mushroom&layer=forage", "Forage")
        back()
        await("the item page again") { count(ItemDetailTags.SHOW_ON_MAP) > 0 }
        pause()
        tap(ItemDetailTags.SHOW_ON_MAP)
        assertEquals(
            "coming back from the Map keeps the focus",
            "tab/Explore/map?pin=forage:backwoods:common-mushroom&layer=forage",
            route(),
        )
        back()
        back()
        openItem(ShellTab.Explore, MUSHROOM)
        pause()
        tap(ItemDetailTags.SHOW_ON_MAP)
        assertEquals(
            "a new page reads again",
            "tab/Explore/map?pin=forage:secret-woods:common-mushroom&layer=forage",
            route(),
        )

        // A fresh page on spring farm A, then a switch to summer farm B while it is shown: read again.
        openItem(ShellTab.Explore, MUSHROOM)
        await("the Map button") { count(ItemDetailTags.SHOW_ON_MAP) > 0 }
        pause()
        runBlocking {
            val farmB = db.getFarmDao().insertFarm(Farm("Summer", FarmType.Standard))
            store.updateContext(farmB) { it.copy(season = Season.SUMMER) }
            store.selectFarm(farmB)
        }
        pause()
        // The old farm's button stays drawn until the page has read again (ASV-631): wait for the page's own focus.
        awaitPageFocus(MUSHROOM, "forage:backwoods:common-mushroom")
        await("the item page on the new farm") { count(ItemDetailTags.SHOW_ON_MAP) > 0 }
        tap(ItemDetailTags.SHOW_ON_MAP)
        assertOnFocusedMap(ShellTab.Explore, "tab/Explore/map?pin=forage:backwoods:common-mushroom&layer=forage", "Forage")
    }

    /** DECISIONS A11, sprint-6a LANES rule 5: the villager row pushes the focused Map on Farm and on Today. */
    @Test
    fun aVillagerLinkPushesOnFarmAndToday() {
        farm()
        showShell(fixtureGuideData())
        for (shellTab in listOf(ShellTab.Farm, ShellTab.Today)) {
            openVillager(shellTab, "Abigail")
            tap(VillagerDetailMetric.SHOW_ON_MAP_TAG)
            assertOnFocusedMap(shellTab, "${shellTab.route}/map?pin=location:trailer&layer=villagers", "Villagers")
        }
    }

    /** DECISIONS A11, sprint-6a LANES rule 5: the item button pushes the focused Map on Farm and on Today. */
    @Test
    fun aForageItemPushesOnFarmAndToday() {
        farm { it.copy(season = Season.SUMMER) }
        showShell(GuideDataTestFiles.guideData())
        for (shellTab in listOf(ShellTab.Farm, ShellTab.Today)) {
            openItem(shellTab, "(O)398")
            tap(ItemDetailTags.SHOW_ON_MAP)
            assertOnFocusedMap(shellTab, "${shellTab.route}/map?pin=forage:backwoods:grape&layer=forage", "Forage")
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** Common Mushroom: in spring its first in-season pin; in summer (none in season) its first pin by id. */
        const val MUSHROOM = "(O)404"

        /** How long a link that must not come is given to appear (the reads run on Room's thread). */
        const val GRACE = 1_500L
    }
}
