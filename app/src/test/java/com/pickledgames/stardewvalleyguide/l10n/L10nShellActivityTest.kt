package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.StardewAppAdsInitTest
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import com.pickledgames.stardewvalleyguide.ui.notes.NotesRoutes
import com.pickledgames.stardewvalleyguide.ui.notes.NotesTags
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

/** A language change re-creates `ShellActivity` with new words and new screen models (ASV-660). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp")
class L10nShellActivityTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createEmptyComposeRule()

    /** Stands for a screen's model: it keeps the words of the language it was made in. */
    class Probe : ViewModel() {
        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    private val restore = mutableListOf<() -> Unit>()

    @Before
    fun seams() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val store = FarmStore(
            room.db.getFarmDao(),
            room.db.getTrackerProgressDao(),
            context.getSharedPreferences("l10n-shell-test", Context.MODE_PRIVATE),
            room.io,
        )
        val farmStoreProvider = ShellActivity.farmStoreProvider
        val guideDataProvider = ShellActivity.guideDataProvider
        val farmDayStart = ShellActivity.farmDayStart
        val farmDayStopped = ShellActivity.farmDayStopped
        val spriteWarmUp = ShellActivity.spriteWarmUp
        val backdropPrewarm = ShellActivity.backdropPrewarm
        restore += {
            ShellActivity.farmStoreProvider = farmStoreProvider
            ShellActivity.guideDataProvider = guideDataProvider
            ShellActivity.farmDayStart = farmDayStart
            ShellActivity.farmDayStopped = farmDayStopped
            ShellActivity.spriteWarmUp = spriteWarmUp
            ShellActivity.backdropPrewarm = backdropPrewarm
        }
        ShellActivity.farmStoreProvider = { store }
        ShellActivity.guideDataProvider = { GuideDataTestFiles.guideData() }
        ShellActivity.farmDayStart = { _, _, _, _, _ -> }
        ShellActivity.farmDayStopped = {}
        ShellActivity.spriteWarmUp = {}
        ShellActivity.backdropPrewarm = { _, _, _ -> }
    }

    @After
    fun restoreSeams() = restore.forEach { it() }

    private fun shows(text: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasContentDescription(text, substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun probe(scenario: ActivityScenario<ShellActivity>): Probe {
        lateinit var probe: Probe
        scenario.onActivity { probe = ViewModelProvider(it)[Probe::class.java] }
        return probe
    }

    @Test
    fun recreatedInGerman_showsGermanAndHasNewModels() {
        ActivityScenario.launch(ShellActivity::class.java).use { scenario ->
            shows(ENGLISH_FARM)
            val english = probe(scenario)

            // The same language keeps the models, as a rotation must.
            scenario.recreate()
            shows(ENGLISH_FARM)
            assertSame(english, probe(scenario))

            RuntimeEnvironment.setQualifiers("+de")
            scenario.recreate()
            shows("Unbenannte Farm")
            assertEquals("de", L10n.language)
            assertTrue(english.cleared)
            assertNotSame(english, probe(scenario))
        }
    }

    /** Clearing the models must not take the screens' saved state with them: what was typed stays. */
    @Test
    fun aNoteBeingTyped_survivesTheChange() {
        ActivityScenario.launch(ShellActivity::class.java).use { scenario ->
            shows(ENGLISH_FARM)
            scenario.onActivity { it.navigator!!.push(NotesRoutes.note(ShellTab.Farm)) }
            val field = hasTestTag(NotesTags.TEXT_FIELD)
            waitFor(field)
            compose.onNode(field).performTextInput(TYPED)
            // The screen saves what was typed from an effect, a frame later.
            compose.waitForIdle()
            waitFor(field and hasText(TYPED))

            RuntimeEnvironment.setQualifiers("+de")
            scenario.recreate()
            shows("Unbenannte Farm")

            waitFor(field and hasText(TYPED))
        }
    }

    /**
     * A visible activity (split screen, `cmd locale`) hears the change after the application has installed the new
     * language, and only then saves its state. Robolectric re-creates it from inside `setQualifiers`, so the
     * application's install is made just before.
     */
    @Test
    fun theApplicationInstallingFirst_stillGivesNewModels() {
        val context: Context = ApplicationProvider.getApplicationContext()
        ActivityScenario.launch(ShellActivity::class.java).use { scenario ->
            shows(ENGLISH_FARM)
            val english = probe(scenario)

            L10n.install(context, Locale.GERMANY) // StardewApp.onConfigurationChanged, before the activity saves
            RuntimeEnvironment.setQualifiers("+de")
            scenario.recreate()

            shows("Unbenannte Farm")
            assertTrue(english.cleared)
            assertNotSame(english, probe(scenario))
        }
    }

    /** Widgets, reminders and receivers draw text with no activity: the application installs, and follows a change. */
    @Test
    @Config(application = StardewAppAdsInitTest.RecordingStardewApp::class, sdk = [35], qualifiers = "de")
    fun theApplicationInstallsItsLanguage_andFollowsAChange() {
        val app: StardewApp = ApplicationProvider.getApplicationContext()
        assertEquals("de", L10n.language)
        assertEquals("Fertig", trc("CoreUI", "Done"))

        // The application reads its resources, as onCreate does, not the configuration it is handed.
        RuntimeEnvironment.setQualifiers("+fr")
        app.onConfigurationChanged(Configuration(app.resources.configuration).apply { setLocale(Locale.ITALY) })

        assertEquals("fr", L10n.language)
        L10n.use("en", null)
    }

    @Test
    fun onlyTheDebugManifestOffersTheLanguages() {
        assertTrue("localeConfig" !in File("src/main/AndroidManifest.xml").readText())
        assertTrue("android:localeConfig=\"@xml/locales_config\"" in File("src/debug/AndroidManifest.xml").readText())
        val listed = Regex("<locale android:name=\"([^\"]+)\"").findAll(File("src/debug/res/xml/locales_config.xml").readText())
            .map { it.groupValues[1] }.toList()
        assertEquals(listOf("en") + L10n.LANGUAGES, listed)
    }

    private companion object {
        const val ENGLISH_FARM = "Unnamed Farm"
        const val TYPED = "Buy parsnip seeds"
        const val TIMEOUT = 10_000L
    }
}
