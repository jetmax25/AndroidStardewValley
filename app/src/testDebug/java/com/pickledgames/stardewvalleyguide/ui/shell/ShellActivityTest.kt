package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The debug-only [ShellActivity] (ASV-007): it warms the sprite manifest on start, binds the
 * current farm from [FarmStore], and routes the five tabs and the hub rows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ShellActivityTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("shell-activity-test", Context.MODE_PRIVATE)
    private val warmUps = mutableListOf<Context>()
    private lateinit var sunny: Farm
    private lateinit var hilltop: Farm

    /** Runs before the activity starts: two farms, Sunny chosen, and the seams pointed at them. */
    private val seams = object : ExternalResource() {
        override fun before() {
            sunny = Farm("Sunny", FarmType.Standard).let { it.copy(id = db.getFarmDao().insertFarm(it)) }
            hilltop = Farm("Hilltop Farm", FarmType.Standard).let { it.copy(id = db.getFarmDao().insertFarm(it)) }
            preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, sunny.id).commit()
            ShellActivity.spriteWarmUp = { warmUps += it }
            ShellActivity.farmStoreProvider = { FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences) }
        }

        override fun after() {
            ShellActivity.spriteWarmUp = SpriteResolver::warmUp
            ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
            db.close()
        }
    }

    private val compose = createAndroidComposeRule<ShellActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(seams).around(compose)

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun waitForText(description: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun start_warmsTheSpriteManifestOnce_withTheAppContext() {
        compose.waitForIdle()
        assertEquals(1, warmUps.size)
        assertSame(context.applicationContext, warmUps.single())
    }

    @Test
    fun opensOnToday_showingTheCurrentFarm() {
        tab(ShellTab.Today).assertIsSelected()
        waitForText("Today, Sunny Farm")
        compose.onNodeWithContentDescription("Today, Sunny Farm").assertIsDisplayed()
    }

    @Test
    fun farmSettings_showsTheCurrentFarm_andFollowsASwitch() {
        tab(ShellTab.Farm).performClick()
        tab(ShellTab.Farm).assertIsSelected()
        waitForText("Farm Settings, Sunny Farm")
        // The old screens switch farms by writing SELECTED_FARM_ID; the shell follows.
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, hilltop.id).commit()
        waitForText("Farm Settings, Hilltop Farm")
    }

    @Test
    fun hubRow_opensComingSoonNamingTheFeature_andBackReturnsToTheHub() {
        tab(ShellTab.Checklists).performClick()
        compose.onNodeWithTag(hubTestTag(ShellTab.Checklists)).assertIsDisplayed()
        compose.onNodeWithContentDescription("Equipment").performClick()
        compose.onNodeWithText(ShellStrings.comingSoon("Equipment")).assertIsDisplayed()
        compose.onNodeWithContentDescription("Equipment").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag(hubTestTag(ShellTab.Checklists)).assertIsDisplayed()
    }

    @Test
    fun eachTabKeepsItsPlace_andReselectingReturnsToTheHub() {
        tab(ShellTab.Explore).performClick()
        compose.onNodeWithContentDescription("Notes & To-dos").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pro").performClick()
        compose.onNodeWithText(ShellStrings.comingSoon("Pro")).assertIsDisplayed()
        tab(ShellTab.Farm).performClick()
        compose.onNodeWithContentDescription("Notes & To-dos").performClick()
        compose.onNodeWithText(ShellStrings.comingSoon("Notes & To-dos")).assertIsDisplayed()
        // Back on Explore: still on its Pro placeholder.
        tab(ShellTab.Explore).performClick()
        tab(ShellTab.Explore).assertIsSelected()
        compose.onNodeWithText(ShellStrings.comingSoon("Pro")).assertIsDisplayed()
        // Tapping the chosen tab again returns it to its hub.
        tab(ShellTab.Explore).performClick()
        compose.onNodeWithTag(hubTestTag(ShellTab.Explore)).assertIsDisplayed()
    }
}
