package com.pickledgames.stardewvalleyguide.ui.crafting

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.crafting.CraftingStrings
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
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
 * The Crafting list's goldens (ASV-246, decision A4): [CraftingListScreen] on farm "Test" with Chest crafted and
 * "Show completed" saved (so a box shows checked) and Wood and Stone chosen, light and dark; then light with the
 * "I have the materials" pill on. Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug`
 * rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class CraftingScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("crafting-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val listOptions = ListDisplayOptionsStore(preferences)
        listOptions.save(ListDisplayOptions(showCompleted = true), "crafting")
        val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        runBlocking {
            val progress = CraftingProgress(farmStore, farmId)
            progress.setCrafted("(BC)130", true)
            // Wood and Stone.
            progress.setMaterials(setOf("(O)388", "(O)390"))
        }
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
    }

    @Test fun list_light() = capture("crafting_list_light", dark = false)

    @Test fun list_dark() = capture("crafting_list_dark", dark = true)

    @Test fun materialsFilter_light() = capture("crafting_list_materials_filter_light", dark = false) {
        compose.onNode(
            hasContentDescription(CraftingStrings.HAVE_MATERIALS) and hasClickAction() and
                hasAnyAncestor(hasContentDescription(CraftingStrings.MATERIALS)),
        ).performClick()
    }

    private fun capture(name: String, dark: Boolean, before: () -> Unit = {}) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { CraftingListScreen(deps) } }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(CraftingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        before()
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
