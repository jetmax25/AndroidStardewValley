package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.testing.WideWindows
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.BundleScreenMetric
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterListMetric
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridMetric
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The detail column's goldens (ASV-671): a villager, an item and a bundle beside their list on a tablet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = WideWindows.TABLET)
class DetailColumnScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private lateinit var nav: NavHostController
    private lateinit var columns: DetailColumns

    private val inColumn = hasAnyAncestor(hasTestTag(DetailColumnMetric.TAG))

    @Test
    fun villager_tablet() = capture(
        ShellTab.Villagers,
        list = ShellRoutes.villagerList(ShellTab.Villagers),
        listReady = hasTestTag(VillagersGridMetric.TILE_TAG),
        detail = ShellRoutes.villager(ShellTab.Villagers, "Abigail"),
        detailReady = hasTestTag(VillagerDetailMetric.SHOW_ON_MAP_TAG),
        name = "split_detail_villager_tablet",
    )

    @Test
    fun item_tablet() = capture(
        ShellTab.Checklists,
        list = CommunityCenterRoutes.hub,
        listReady = hasTestTag(CommunityCenterListMetric.ROW_TAG),
        detail = ShellRoutes.item(ShellTab.Checklists, "(O)24"),
        detailReady = SemanticsMatcher("the item's name") { node ->
            node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.any { "Parsnip" in it } ||
                node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.any { "Parsnip" in it.text }
        } and inColumn,
        name = "split_detail_item_tablet",
    )

    @Test
    fun bundle_tablet() = capture(
        ShellTab.Checklists,
        list = CommunityCenterRoutes.hub,
        listReady = hasTestTag(CommunityCenterListMetric.ROW_TAG),
        detail = CommunityCenterRoutes.bundle(ShellTab.Checklists, "Spring Crops Bundle"),
        detailReady = hasTestTag(BundleScreenMetric.ROW_TAG),
        name = "split_detail_bundle_tablet",
    )

    private fun capture(
        tab: ShellTab,
        list: String,
        listReady: SemanticsMatcher,
        detail: String,
        detailReady: SemanticsMatcher,
        name: String,
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("detail-column-screenshot", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val farm = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        val environment = shellTestEnvironment(GuideDataTestFiles.guideData(), store)
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            nav = rememberNavController()
            columns = rememberDetailColumns(nav)
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    StardewShell(farmName = "Sunny Farm", navController = nav, startTab = tab, detailColumns = columns)
                }
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread { nav.navigate(list) }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(listReady).fetchSemanticsNodes().isNotEmpty() }
        compose.runOnUiThread { ShellNavigator(nav, columns).push(detail) }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(detailReady).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
