package com.pickledgames.stardewvalleyguide.ui.skills

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.skills.SkillsData
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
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
 * The Skills screens' goldens (ASV-307, decision A4) on farm "Test": the root light and dark with Farming at level 10
 * and Tiller chosen; Farming's page light at level 10 with Tiller chosen (two level-5 cards, then Tiller's two
 * level-10 cards side by side); and at level 10 with no level-5 choice (all four level-10 cards stacked). Goldens live
 * in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1400dp-xhdpi")
class SkillsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val guideData: GuideData = GuideDataTestFiles.guideData()
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("skills-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = 1, season = "spring"))
    }

    @Test fun root_light() {
        farmingAt10(chosen = listOf("tiller"))
        capture("skills_root_light", dark = false, hasTestTag(SkillsRootTags.MASTERY)) { SkillsRootScreen(deps) }
    }

    @Test fun root_dark() {
        farmingAt10(chosen = listOf("tiller"))
        capture("skills_root_dark", dark = true, hasTestTag(SkillsRootTags.MASTERY)) { SkillsRootScreen(deps) }
    }

    @Test fun page_level10_tillerChosen_light() {
        farmingAt10(chosen = listOf("tiller"))
        capture("skill_page_level10_light", dark = false, hasTestTag(ProfessionCardMetric.tag("artisan"))) {
            SkillPageScreen(deps, ShellTab.Checklists, "farming")
        }
    }

    @Test fun page_level10_fourCards_light() {
        farmingAt10(chosen = emptyList())
        capture("skill_page_four_cards_light", dark = false, hasTestTag(ProfessionCardMetric.tag("shepherd"))) {
            SkillPageScreen(deps, ShellTab.Checklists, "farming")
        }
    }

    private fun farmingAt10(chosen: List<String>) = runBlocking {
        val progress = SkillsProgress(farmStore, farmId, SkillsData.load(guideData).professions)
        progress.setLevel("farming", SkillsProgress.MAX_LEVEL)
        chosen.forEach { progress.choose(it) }
    }

    private fun capture(name: String, dark: Boolean, waitFor: SemanticsMatcher, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = shellTestEnvironment(deps.guideData, farmStore)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithShellEnvironment(environment) { content() }
            }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(waitFor).fetchSemanticsNodes().isNotEmpty() }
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
