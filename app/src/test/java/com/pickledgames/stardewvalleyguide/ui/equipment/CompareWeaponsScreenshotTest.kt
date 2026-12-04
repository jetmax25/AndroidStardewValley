package com.pickledgames.stardewvalleyguide.ui.equipment

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Compare weapons' goldens (ASV-316, decision A4) on farm "Test": the prompt (no picks) light, and the table light and
 * dark with three picks in pick order (Galaxy Sword, Lava Katana, Dragontooth Cutlass), which has a tie (Galaxy Sword
 * and Dragontooth Cutlass share the best crit. chance, 2%; all three share precision 0) beside single bests.
 * Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class CompareWeaponsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("compare-weapons-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = 1, season = "spring"))
    }

    @Test fun prompt_light() = capture("compare_weapons_prompt_light", dark = false, picks = emptyList())

    @Test fun table_light() = capture("compare_weapons_table_light", dark = false, picks = THREE_PICKS)

    @Test fun table_dark() = capture("compare_weapons_table_dark", dark = true, picks = THREE_PICKS)

    private fun capture(name: String, dark: Boolean, picks: List<String>) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = shellTestEnvironment(deps.guideData, farmStore)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithShellEnvironment(environment) { CompareWeaponsScreen(deps) }
            }
        }
        waitForTag(CompareWeaponsTags.PROMPT)
        picks.forEach { id ->
            compose.onNodeWithTag(CompareWeaponsTags.SCREEN).performScrollToNode(hasTestTag(CompareWeaponsTags.pick(id)))
            compose.onNodeWithTag(CompareWeaponsTags.pick(id)).performClick()
            compose.waitForIdle()
        }
        // Back to the top: the header, then the table (or the prompt).
        compose.onNodeWithTag(CompareWeaponsTags.SCREEN).performScrollToIndex(0)
        waitForTag(if (picks.size >= 2) WeaponComparisonTableTags.TABLE else CompareWeaponsTags.PROMPT)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    }

    private companion object {
        const val TIMEOUT = 10_000L
        val THREE_PICKS = listOf("galaxy-sword", "lava-katana", "dragontooth-cutlass")

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
