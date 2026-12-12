package com.pickledgames.stardewvalleyguide.ui.monsters

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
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
 * The Monsters root and Kill goals goldens (ASV-303, decision A4) on farm "Test": the root light; the goals light and
 * dark with Slimes at 120 of 1000, Void Spirits claimed at its target and Bats ready (the bar empty, part-filled and
 * full; an item reward chip); the Set kills prompt light over the goals (its own full-window dialog since ASV-445,
 * so `captureScreenRoboImage`). ASV-304: the
 * monster list light and dark on the fresh farm (no `mines` row: Mines-only monsters say "Not reached yet") and Green
 * Slime's page light (its goal line "Slimes: 120 / 1000 kills"). No sprite is scaled: the only art is the box's and the
 * planks'. Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class MonstersScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("monsters-screenshot-test", Context.MODE_PRIVATE),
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
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = 1, season = "spring"))
        runBlocking {
            val progress = EradicationProgress(farmStore, farmId)
            progress.setKills("slimes", 120)
            progress.setKills("void-spirits", 150)
            progress.toggleClaimed("void-spirits")
            progress.setKills("bats", 200)
        }
    }

    // The root has no farm line (ASV-445, iOS `MonstersFeature.swift:78-81`): nothing to wait for beyond its rows.
    @Test fun root_light() = capture("monsters_root_light", dark = false, hasTestTag("monsters.root.all"), farmLine = false) {
        MonstersRootScreen(deps)
    }

    @Test fun goals_light() = capture("monsters_goals_light", dark = false, slimesAt120) { KillGoalsScreen(deps) }

    @Test fun goals_dark() = capture("monsters_goals_dark", dark = true, slimesAt120) { KillGoalsScreen(deps) }

    @Test fun setKills_light() {
        show(dark = false, slimesAt120) { KillGoalsScreen(deps) }
        compose.onNodeWithTag(KillGoalsTags.setKills("slimes")).performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(KillGoalsTags.KILLS_FIELD)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        // The prompt is its own full-window dialog (ASV-445): the whole screen is captured, not the screen's root.
        captureScreenRoboImage("src/test/screenshots/monsters_set_kills_light.png")
    }

    @Test fun monsterList_light() = capture("monster_list_light", dark = false, hasTestTag(GREEN_SLIME_ROW)) {
        MonsterListScreen(deps)
    }

    @Test fun monsterList_dark() = capture("monster_list_dark", dark = true, hasTestTag(GREEN_SLIME_ROW)) {
        MonsterListScreen(deps)
    }

    @Test fun monsterDetail_light() = capture("monster_detail_light", dark = false, hasTestTag(MonsterDetailTags.GOAL)) {
        MonsterDetailScreen(deps, "green-slime", showCaveFloor = { _, _ -> })
    }

    private fun show(dark: Boolean, waitFor: SemanticsMatcher, farmLine: Boolean = true, content: @Composable () -> Unit) {
        // The box art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = shellTestEnvironment(deps.guideData, farmStore)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithShellEnvironment(environment) { content() }
            }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(waitFor).fetchSemanticsNodes().isNotEmpty() }
        // The bar's farm line arrives on the store's first emission, apart from the rows: wait for it too.
        if (farmLine) {
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasContentDescription(FARM_LINE, substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
        }
        compose.waitForIdle()
    }

    private fun capture(
        name: String,
        dark: Boolean,
        waitFor: SemanticsMatcher,
        farmLine: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        show(dark, waitFor, farmLine, content)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** Green Slime's row under The Mines: the monster list has read the farm. */
        const val GREEN_SLIME_ROW = "monsters.all.mines.green-slime"

        /** Farm "Test"'s bar line. */
        const val FARM_LINE = "Test Farm"

        /** The Slimes card with its stored 120 kills: the list has read the farm. */
        val slimesAt120 = hasTestTag(KillGoalsTags.goal("slimes")) and SemanticsMatcher("Slimes at 120") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty().contains("120 / 1000")
        }

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
