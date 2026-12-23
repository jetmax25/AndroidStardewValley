package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.media.AudioManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.checkoff.CheckSound
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.checkoff.CheckSounds
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.today.TodayTags
import com.pickledgames.stardewvalleyguide.ui.today.todayPreferences
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-604: a box ticked in the running debug shell reaches the check-off sound. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ShellCheckSoundTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val preferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private val played = mutableListOf<CheckSound>()
    private var farm = 0L
    private lateinit var todoId: String

    private val seams = object : ExternalResource() {
        override fun before() {
            preferences.edit().clear().commit()
            todayPreferences(context).edit().clear().commit()
            val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
            farm = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
            preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
            val today = FarmDate(12, Season.SPRING, 1).absoluteDay
            todoId = runBlocking {
                store.updateContext(farm, FarmContext(day = 12, season = Season.SPRING, year = 1))
                TodoStore(store, farm, { today }).add("Water crops", dueDay = today)!!.id
            }
            ShellActivity.farmStoreProvider = { store }
            ShellActivity.guideDataProvider = { GuideDataTestFiles.guideData() }
            ShellActivity.spriteWarmUp = {}
            ShellActivity.backdropPrewarm = { _, _, _ -> }
            val sounds = object : CheckSounds {
                override fun play(sound: CheckSound) {
                    played += sound
                }

                override fun release() = Unit
            }
            ShellActivity.shellServicesProvider = { activity, followed ->
                ShellServices(
                    activity, followed,
                    CheckSoundPlayer(AppSettings.create(activity).isMuted, { ringerIsNormal() }, sounds),
                )
            }
        }

        override fun after() {
            ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
            ShellActivity.guideDataProvider = { (it.applicationContext as StardewApp).component.guideData() }
            ShellActivity.spriteWarmUp = SpriteResolver::warmUp
            ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
            ShellActivity.shellServicesProvider = { activity, store -> ShellServices(activity, store) }
            preferences.edit().clear().commit()
            todayPreferences(context).edit().clear().commit()
        }
    }

    private val compose = createAndroidComposeRule<ShellActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(seams).around(compose)

    private fun ringerIsNormal() =
        context.getSystemService(AudioManager::class.java).ringerMode == AudioManager.RINGER_MODE_NORMAL

    /** As `TodayTodosTest`: no to-do write may keep the process-wide lock past the test. */
    @After
    fun drain() {
        compose.waitUntil(TIMEOUT) { !TodoStore.lockFor(farm, TodoStore.DOMAIN).isLocked }
    }

    @Test
    fun tickingABoxInTheRunningShellPlaysTheCheckSound() {
        val tag = TodayTags.todo(todoId)
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList<CheckSound>(), played)

        // The row's side padding, then its 44 dp box.
        val boxCentre = StardewSpace.xs + 22.dp
        compose.onNodeWithTag(tag).performScrollTo()
            .performTouchInput { click(Offset(boxCentre.toPx(), centerY)) }

        // runOnIdle: a bare flag check never runs what the tap posted.
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { played.isNotEmpty() } }
        assertEquals(listOf(CheckSound.Check), played)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
