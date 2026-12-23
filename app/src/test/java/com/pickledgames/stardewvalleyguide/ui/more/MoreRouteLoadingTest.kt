package com.pickledgames.stardewvalleyguide.ui.more

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.more.MoreTags
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.coroutines.CoroutineContext

/** ASV-634 (BACKLOG 15.10): More's route while the installed packs' attributions are not read yet. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w402dp-h874dp")
class MoreRouteLoadingTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    /** Keeps the guide data's tasks until [release], then runs them and every later one on an IO thread. */
    private class HeldDispatcher : CoroutineDispatcher() {
        private val held = mutableListOf<Runnable>()
        private var released = false

        val heldCount: Int get() = synchronized(held) { held.size }

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            synchronized(held) {
                if (!released) {
                    held += block
                    return
                }
            }
            Dispatchers.IO.asExecutor().execute(block)
        }

        fun release() {
            val waiting = synchronized(held) {
                released = true
                held.toList().also { held.clear() }
            }
            waiting.forEach(Dispatchers.IO.asExecutor()::execute)
        }
    }

    @Test
    fun theBarDrawsBeforeTheAttributionsLoad() {
        val io = HeldDispatcher()
        try {
            val dependencies = ExploreDependencies(
                guideData = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), ioDispatcher = io),
                farmStore = FarmStore(
                    room.db.getFarmDao(),
                    room.db.getTrackerProgressDao(),
                    context.getSharedPreferences("more-route-loading-test", Context.MODE_PRIVATE),
                    room.io,
                ),
                push = {},
                openItem = {},
                openVillager = {},
                listDisplayOptions = ListDisplayOptionsStore.create(context),
                sprite = { 0 },
            )
            compose.setContent {
                StardewTheme(darkTheme = false, language = "en") {
                    NavHost(rememberNavController(), startDestination = MoreRoutes.more(ShellTab.Today)) {
                        moreDestinations(ShellTab.Today, { dependencies })
                    }
                }
            }
            compose.waitForIdle()

            assertTrue("the attributions' read is not held", io.heldCount > 0)
            compose.onNode(isHeading() and hasContentDescription("More")).assertIsDisplayed()
            compose.onNodeWithTag(MoreTags.ROOT).assertDoesNotExist()

            io.release()
            compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(MoreTags.ROOT)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag(MoreTags.ROOT).assertIsDisplayed()
        } finally {
            io.release()
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
