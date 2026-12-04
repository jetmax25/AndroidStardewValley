package com.pickledgames.stardewvalleyguide.ui.crafting

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-247's goldens (decision A4) on farm "Test" with Aquamarine and "Any Fish" chosen and Bee House learned: the
 * "Ingredients I have" picker light and dark; Bee House's page light and dark (Crafted off, Learned on); Mini-Jukebox's page light
 * (a friendship unlock: "Show Gus"). Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug`
 * rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class CraftingDetailScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("crafting-detail-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        runBlocking {
            val progress = CraftingProgress(farmStore, farmId)
            progress.setLearned("(BC)10", true)
            // Aquamarine and the category chip "Any Fish", both in the picker's first screenful.
            progress.setMaterials(setOf("(O)62", "category:Fish"))
        }
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
    }

    @Test fun materials_light() = capture("crafting_materials_light", dark = false, readyTag = MaterialsPickerMetric.ROW_TAG) {
        WithTestShell(deps.farmStore, deps.guideData) { MaterialsPickerScreen(deps) }
    }

    @Test fun materials_dark() = capture("crafting_materials_dark", dark = true, readyTag = MaterialsPickerMetric.ROW_TAG) {
        WithTestShell(deps.farmStore, deps.guideData) { MaterialsPickerScreen(deps) }
    }

    @Test fun detail_light() = capture("crafting_detail_light", dark = false) {
        WithTestShell(deps.farmStore, deps.guideData) { CraftingDetailScreen("(BC)10", ShellTab.Checklists, deps) }
    }

    @Test fun detail_dark() = capture("crafting_detail_dark", dark = true) {
        WithTestShell(deps.farmStore, deps.guideData) { CraftingDetailScreen("(BC)10", ShellTab.Checklists, deps) }
    }

    @Test fun detailFriendship_light() = capture("crafting_detail_friendship_light", dark = false) {
        WithTestShell(deps.farmStore, deps.guideData) { CraftingDetailScreen("(BC)209", ShellTab.Checklists, deps) }
    }

    private fun capture(
        name: String,
        dark: Boolean,
        readyTag: String = CraftingDetailMetric.CRAFTED_TAG,
        content: @Composable () -> Unit,
    ) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent { StardewTheme(darkTheme = dark, language = "en") { content() } }
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(readyTag).fetchSemanticsNodes().isNotEmpty() }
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
