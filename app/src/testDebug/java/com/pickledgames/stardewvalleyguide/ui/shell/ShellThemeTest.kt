package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.util.Collections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-515: the running [ShellActivity] draws in the saved font choice from its first frame and follows a change at once.
 * A probe drawn inside the shell's theme ([ShellActivity.themeProbe]) records the font style of the [StardewTheme]
 * typography in scope on every composition. iOS: `ThemeFontStyleTests.swift` (`034ccf35`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShellThemeTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val preferences = context.getSharedPreferences("shell-theme-test", Context.MODE_PRIVATE)
    private val settings = AppSettings(context.getSharedPreferences("shell-theme-test-settings", Context.MODE_PRIVATE))

    /** Every font style the probe read, in composition order: the first is the first frame's. */
    private val seen: MutableList<FontStyle> = Collections.synchronizedList(mutableListOf())

    /**
     * Runs before the activity starts: the seams pointed at this test's store and settings, and the font a test marked
     * [SavedFont] names saved (none otherwise: the Pixel default).
     */
    private val seams = object : ExternalResource() {
        private var saved: String? = null

        override fun apply(base: Statement, description: Description): Statement {
            saved = description.getAnnotation(SavedFont::class.java)?.key
            return super.apply(base, description)
        }

        override fun before() {
            preferences.edit().clear().commit()
            context.getSharedPreferences("shell-theme-test-settings", Context.MODE_PRIVATE).edit().clear()
                .apply { saved?.let { putString(AppSettings.FONT_STYLE, it) } }.commit()
            val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
            ShellActivity.spriteWarmUp = {}
            ShellActivity.backdropPrewarm = { _, _, _ -> }
            ShellActivity.farmStoreProvider = { store }
            ShellActivity.guideDataProvider = { GuideDataTestFiles.guideData() }
            ShellActivity.settingsProvider = { settings }
            ShellActivity.themeProbe = {
                val style = StardewTheme.typography.fontStyle
                SideEffect { seen += style }
            }
        }

        override fun after() {
            ShellActivity.spriteWarmUp = SpriteResolver::warmUp
            ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
            ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
            ShellActivity.guideDataProvider = { (it.applicationContext as StardewApp).component.guideData() }
            ShellActivity.settingsProvider = AppSettings::create
            ShellActivity.themeProbe = null
        }
    }

    private val compose = createAndroidComposeRule<ShellActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(seams).around(compose)

    /** iOS `testLaunchAppliesTheSavedFontStyle`: with "system" saved, the very first frame reads System. */
    @Test
    @SavedFont("system")
    fun launchAppliesTheSavedFontStyle() {
        compose.waitForIdle()
        assertEquals(FontStyle.System, seen.first())
        assertEquals("never the pixel face, not even for a frame", setOf(FontStyle.System), seen.toSet())
    }

    /**
     * iOS `testTheSettingSavesTheChoiceAndAppliesItAtOnce` (apply half) and `testAFontChangeReachesEveryBarOnTheRealRoot`:
     * a choice saved while the shell runs reaches the theme the whole shell draws in, without recreating the activity.
     */
    @Test
    fun aFontChangeReachesTheWholeShellAtOnce() {
        compose.waitForIdle()
        val activity = compose.activity
        assertEquals(FontStyle.Pixel, seen.last())

        compose.runOnUiThread { settings.setFontStyle(FontStyle.System) }
        compose.waitUntil(5_000) { seen.last() == FontStyle.System }
        assertEquals(FontStyle.System, seen.last())

        compose.runOnUiThread { settings.setFontStyle(FontStyle.Pixel) }
        compose.waitUntil(5_000) { seen.last() == FontStyle.Pixel }
        assertEquals(FontStyle.Pixel, seen.last())
        assertSame("the same activity: no re-creation", activity, compose.activity)
    }

    /** The font key saved before the activity starts. */
    @Retention(AnnotationRetention.RUNTIME)
    @Target(AnnotationTarget.FUNCTION)
    private annotation class SavedFont(val key: String)
}
