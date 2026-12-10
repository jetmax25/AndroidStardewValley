package com.pickledgames.stardewvalleyguide.ui.checklists

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsListScreen
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsListTags
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsScreenStrings
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRootScreen
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRootTags
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentScreenStrings
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoot
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRootScreen
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersStrings
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRootScreen
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRootStrings
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRootTags
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

/**
 * ASV-537 (BACKLOG 13.4.3): the Skills, Equipment, Achievements and Monsters roots over a [GuideData] whose table for
 * that group throws (the stand-in of `PerfectionScreenTest.aLoadThatThrows_showsTheFailureNotABlankGroup`): the group's
 * holder passes an `onFailure` to `sourcePerPlayer`, so the root draws its failure row under the bar and the process
 * does not crash. Without the `onFailure` the load's throw escaped the holder's `viewModelScope` (recorded in the PR).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class CoopSourceFailureTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("coop-source-failure-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)

    init {
        room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
            .also { preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, it).commit() }
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    /** The bundled tables, except the table [fileName] (`Skills`, `Weapons` …), whose every read throws. */
    private fun throwingOn(fileName: String) = GuideData(GuideDataSource { path ->
        if (path.substringAfterLast('/').substringBeforeLast('.') == fileName) throw IOException("unreadable: $path")
        File(GuideDataTestFiles.assetsDir, path).inputStream()
    })

    private fun deps(broken: GuideData) = ChecklistsDependencies(
        farmStore = store,
        guideData = broken,
        listDisplayOptions = ListDisplayOptionsStore.create(context),
        sprite = { SpriteResolver.resolve(context, it) },
        openItem = {},
        push = {},
        backStackEntry = { null },
    )

    /** [root] on the shell's environment (the good tables: only the group's own load reads the broken ones). */
    private fun host(root: @Composable () -> Unit) {
        val environment = buildTestShellEnvironment(
            guideData, store, TestShell.composer, MutableStateFlow("Home Farm"), null, MutableStateFlow(ProgressScope.HOST),
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { root() } }
        }
    }

    /** What TalkBack reads on the node tagged [tag], or null with no such node. */
    private fun SemanticsNodeInteractionsProvider.spoken(tag: String): String? =
        onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().singleOrNull()
            ?.config?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()

    private fun assertFailureRow(tag: String, text: String) {
        compose.waitUntil(TIMEOUT) { compose.spoken(tag) == text }
        assertEquals(text, compose.spoken(tag))
    }

    @Test
    fun aTableThatFailsToLoad_showsTheFailureRow_skills() {
        val deps = deps(throwingOn("Skills"))
        host { SkillsRootScreen(deps) }
        assertFailureRow(SkillsRootTags.LOAD_FAILED, SkillsRootStrings.LOAD_FAILED)
    }

    @Test
    fun aTableThatFailsToLoad_showsTheFailureRow_equipment() {
        val deps = deps(throwingOn("Weapons"))
        host { EquipmentRootScreen(deps) }
        assertFailureRow(EquipmentRootTags.LOAD_FAILED, EquipmentScreenStrings.LOAD_FAILED)
    }

    @Test
    fun aTableThatFailsToLoad_showsTheFailureRow_achievements() {
        val deps = deps(throwingOn("Achievements"))
        host { AchievementsListScreen(deps, ShellTab.Checklists) }
        assertFailureRow(AchievementsListTags.LOAD_FAILED, AchievementsScreenStrings.LOAD_FAILED)
    }

    @Test
    fun aTableThatFailsToLoad_showsTheFailureRow_monsters() {
        val deps = deps(throwingOn("Monsters"))
        host { MonstersRootScreen(deps) }
        assertFailureRow(MonstersRoot.LOAD_FAILED_TAG, MonstersStrings.LOAD_FAILED)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
