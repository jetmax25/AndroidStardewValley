package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-346: [rememberShellFarmName] gives a newly pushed screen the shell's farm name in its first composed frame, where
 * the screens' own `produceState(null) { farmStore.currentFarm()… }` draws null in that frame. The control shares the
 * frame and the source's value, so the test can fail: a helper that read its flow the control's way fails as it does.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShellFarmNameTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("shell-farm-name-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    @Test
    fun aPushedScreen_hasTheShellsFarmName_inItsFirstFrame() {
        // The shell's farm already loaded (ShellActivity reads it before setContent); the control's own source holds it too.
        val shellFarmName = MutableStateFlow<String?>(SUNNY)
        val ownSource = MutableStateFlow<String?>(SUNNY)
        val environment = ShellEnvironment(GuideDataTestFiles.guideData(), store, composer, shellFarmName)
        val helperFrames = mutableListOf<String?>()
        val controlFrames = mutableListOf<String?>()
        var pushed by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    if (pushed) {
                        val name = rememberShellFarmName()
                        SideEffect { helperFrames += name }
                        Bar(HELPER, name)
                        val own by produceState<String?>(null) { ownSource.collect { value = it } }
                        SideEffect { controlFrames += own }
                        Bar(CONTROL, own)
                    }
                }
            }
        }
        // The push, then exactly one frame: the pushed composables' first.
        compose.runOnUiThread {
            pushed = true
            Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeByFrame()

        assertEquals(SUNNY, helperFrames.first())
        assertEquals(null, controlFrames.first())
        compose.onNodeWithContentDescription("$HELPER, $SUNNY").assertExists()
        compose.onNodeWithContentDescription(CONTROL).assertExists()
        compose.onNodeWithContentDescription("$CONTROL, $SUNNY").assertDoesNotExist()
    }

    /** A rename after the push reaches the pushed screen. */
    @Test
    fun aPushedScreen_followsTheShellsFarmName() {
        val shellFarmName = MutableStateFlow<String?>(SUNNY)
        val environment = ShellEnvironment(GuideDataTestFiles.guideData(), store, composer, shellFarmName)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    Bar(HELPER, rememberShellFarmName())
                }
            }
        }
        compose.onNodeWithContentDescription("$HELPER, $SUNNY").assertExists()
        shellFarmName.value = HILLTOP
        compose.waitForIdle()
        compose.onNodeWithContentDescription("$HELPER, $HILLTOP").assertExists()
    }

    /** With no shell farm name (the default, as the screens' existing test hosts build the environment) the line is left out. */
    @Test
    fun theDefaultEnvironment_hasNoFarmName() {
        val environment = ShellEnvironment(GuideDataTestFiles.guideData(), store, composer)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    Bar(HELPER, rememberShellFarmName())
                }
            }
        }
        compose.onNodeWithContentDescription(HELPER).assertExists()
    }

    @Composable
    private fun Bar(title: String, farm: String?) {
        StardewBarTitle(title, farm = farm)
    }

    private companion object {
        const val SUNNY = "Sunny Farm"
        const val HILLTOP = "Hilltop Farm"
        const val HELPER = "Helper"
        const val CONTROL = "Control"
    }
}
