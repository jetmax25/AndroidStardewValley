package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import com.pickledgames.stardewvalleyguide.skills.SkillsData
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsListScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRootScreen
import com.pickledgames.stardewvalleyguide.ui.monsters.KillGoalsScreen
import com.pickledgames.stardewvalleyguide.ui.monsters.MonsterDetailScreen
import com.pickledgames.stardewvalleyguide.ui.monsters.MonsterListScreen
import com.pickledgames.stardewvalleyguide.ui.monsters.monsterTitleFromId
import com.pickledgames.stardewvalleyguide.ui.perfection.PerfectionScreen
import com.pickledgames.stardewvalleyguide.ui.perfection.ShippingListScreen
import com.pickledgames.stardewvalleyguide.ui.perfection.StardropsListScreen
import com.pickledgames.stardewvalleyguide.ui.skills.SkillPageScreen
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRootScreen
import com.pickledgames.stardewvalleyguide.ui.skills.skillTitleFromId
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-413 (BACKLOG 10.1.8, 11.1.4): the sprint-5 screens draw their bar's farm line, and the monster and skill pages
 * their own title, in their **first composed frame**. The clock is held (`autoAdvance = false`), so only the first
 * composition is drawn when the bar is read: the shell's farm name ([rememberShellFarmName]) is there at once, where a
 * screen's own `produceState(null) { farmStore.currentFarm()… }` drew the bar without it in that frame; the page title
 * comes from the route id ([monsterTitleFromId], [skillTitleFromId]) where the old page drew the group's title until its
 * source had read the tables.
 *
 * The Monsters root has no farm line (ASV-445, as iOS): its two lists, Kill goals and the monster list, are checked in
 * its place (the ticket's amended criterion). Each screen is hosted alone, its own holder, as on a tab with no group.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SprintFiveFirstFrameTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData: GuideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("sprint-five-first-frame-test", Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private lateinit var deps: ChecklistsDependencies

    @Before
    fun setUp() {
        val options = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        options.edit().clear().commit()
        deps = ChecklistsDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore(options),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    /** [screen] composed once, the clock held: the bar reads "[title], Test Farm" in that first frame. */
    private fun firstFrameBarReads(title: String, screen: @Composable () -> Unit) {
        val environment = shellTestEnvironment(guideData, store)
        assertEquals("the shell's farm line", FARM_LINE, environment.farmName.value)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment, screen) }
        }
        compose.onNodeWithContentDescription("$title, $FARM_LINE").assertExists()
    }

    // 10.1.8: the farm line, the four roots that draw one and the Monsters root's two lists

    @Test
    fun theFarmLineDrawsInTheFirstFrame_skills() = firstFrameBarReads("Skills") { SkillsRootScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_achievements() = firstFrameBarReads("Achievements") {
        AchievementsListScreen(deps, ShellTab.Checklists)
    }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_equipment() = firstFrameBarReads("Equipment") { EquipmentRootScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_perfection() = firstFrameBarReads("Perfection") { PerfectionScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_monstersKillGoals() = firstFrameBarReads("Kill goals") { KillGoalsScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_monstersList() = firstFrameBarReads("Monster list") { MonsterListScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_stardrops() = firstFrameBarReads("Stardrops") { StardropsListScreen(deps) }

    @Test
    fun theFarmLineDrawsInTheFirstFrame_shipping() = firstFrameBarReads("Shipping Collection") { ShippingListScreen(deps) }

    // 11.1.4: the pages' own titles

    @Test
    fun theMonsterPageTitleIsGreenSlimeInTheFirstFrame() = firstFrameBarReads("Green Slime") {
        MonsterDetailScreen(deps, "green-slime")
    }

    @Test
    fun theSkillPageTitleIsFarmingInTheFirstFrame() = firstFrameBarReads("Farming") {
        SkillPageScreen(deps, ShellTab.Checklists, "farming")
    }

    /** The first-frame title is the row's name for every bundled monster and skill, so the bar never changes word. */
    @Test
    fun everyBundledMonsterAndSkill_hasItsNameAsItsFirstFrameTitle() {
        val monsters = runBlocking { MonstersTables(guideData).monsters() }
        assertEquals(monsters.map { it.name }, monsters.map { monsterTitleFromId(it.id) })
        val skills = runBlocking { SkillsData.load(guideData) }.skills
        assertEquals(skills.map { it.name }, skills.map { skillTitleFromId(it.id) })
        assertEquals("a profession's page keeps the group title until the tables are read", "Skills", skillTitleFromId("profession.tiller"))
    }

    private companion object {
        const val FARM_LINE = "Test Farm"
    }
}
