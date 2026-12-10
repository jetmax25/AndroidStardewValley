package com.pickledgames.stardewvalleyguide.settings

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-515: the sound and font choices in the app's `PREFS` file under iOS's keys `muted` and `fontStyle`.
 * iOS: `ShellHostViewControllerTests.swift`, `ThemeFontStyleTests.swift` (`034ccf35`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AppSettingsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var preferences: SharedPreferences

    @Before
    fun setUp() {
        preferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
    }

    /** iOS `testTheSoundSettingReadsAndWritesTheLegacyMutedKey`. */
    @Test
    fun theSoundSettingReadsAndWritesTheMutedKey() = runBlocking {
        val settings = AppSettings.create(context)
        assertFalse("an empty file reads not muted", settings.isMuted.first())

        preferences.edit().putBoolean("muted", true).commit()
        assertTrue(settings.isMuted.first())
        preferences.edit().putBoolean("muted", false).commit()
        assertFalse(settings.isMuted.first())

        settings.setMuted(true)
        assertEquals(true, preferences.all["muted"])
    }

    /** iOS `as? Bool ?? false`: a value of another type under `muted` reads not muted, never a parse of it. */
    @Test
    fun aNonBooleanMutedReadsNotMuted() = runBlocking {
        val settings = AppSettings.create(context)

        preferences.edit().putString("muted", "true").commit()
        assertFalse("the String \"true\"", settings.isMuted.first())

        preferences.edit().putInt("muted", 1).commit()
        assertFalse("the Int 1", settings.isMuted.first())

        // The control: the Boolean true reads muted, so the reads above are the type rule, not a constant.
        preferences.edit().putBoolean("muted", true).commit()
        assertTrue(settings.isMuted.first())
    }

    /** A cleared file (a null changed key, API 30+) brings both flows back to their defaults. */
    @Test
    fun aClearedFileReachesTheFlows() = runTest(UnconfinedTestDispatcher()) {
        preferences.edit().putBoolean("muted", true).putString("fontStyle", "system").commit()
        val settings = AppSettings.create(context)
        val mutes = mutableListOf<Boolean>()
        val styles = mutableListOf<FontStyle>()
        val muteJob = launch { settings.isMuted.take(2).toList(mutes) }
        val styleJob = launch { settings.fontStyle.take(2).toList(styles) }

        preferences.edit().clear().commit()
        muteJob.join()
        styleJob.join()

        assertEquals(listOf(true, false), mutes)
        assertEquals(listOf(FontStyle.System, FontStyle.Pixel), styles)
    }

    /** The key half of iOS `testMoresSoundRowChangesWhatTheCheckSoundReads` (its sound half is S8's). */
    @Test
    fun aMoreSoundFlipChangesWhatTheCheckSoundWillRead() = runBlocking {
        assertEquals("muted", AppSettings.MUTED)
        val settings = AppSettings.create(context)
        preferences.edit().putBoolean("muted", false).commit()

        settings.setMuted(true)
        assertTrue("off: the check-off sound is muted", settings.isMuted.first())
        assertEquals(true, preferences.all["muted"])

        settings.setMuted(false)
        assertFalse("on: it plays", settings.isMuted.first())
        assertEquals(false, preferences.all["muted"])
    }

    /** iOS `testAnAbsentOrUnknownSavedValueIsThePixelDefault`. */
    @Test
    fun anAbsentOrUnknownSavedValueIsThePixelDefault() = runBlocking {
        val settings = AppSettings.create(context)
        assertEquals(FontStyle.Pixel, settings.fontStyle.first())
        assertEquals(FontStyle.Pixel, settings.currentFontStyle())

        preferences.edit().putString("fontStyle", "comic-sans").commit()
        assertEquals(FontStyle.Pixel, settings.fontStyle.first())
        assertEquals(FontStyle.Pixel, settings.currentFontStyle())

        preferences.edit().putInt("fontStyle", 42).commit()
        assertEquals(FontStyle.Pixel, settings.fontStyle.first())
        assertEquals(FontStyle.Pixel, settings.currentFontStyle())

        // The control: a saved "system" reads System, so the Pixel reads above are the default, not a constant.
        preferences.edit().putString("fontStyle", "system").commit()
        assertEquals(FontStyle.System, settings.fontStyle.first())
        assertEquals(FontStyle.System, settings.currentFontStyle())
    }

    /** The storage half of iOS `testTheSettingSavesTheChoiceAndAppliesItAtOnce` (its apply half: `ShellThemeTest`). */
    @Test
    fun theSettingSavesTheChoiceUnderItsKey() = runBlocking {
        val settings = AppSettings.create(context)

        settings.setFontStyle(FontStyle.System)
        assertEquals("system", preferences.all["fontStyle"])
        assertEquals(FontStyle.System, settings.fontStyle.first())

        settings.setFontStyle(FontStyle.Pixel)
        assertEquals("pixel", preferences.all["fontStyle"])
        assertEquals(FontStyle.Pixel, settings.fontStyle.first())
    }

    /** A write through a second `AppSettings` on the same file reaches the first one's flows, once each. */
    @Test
    fun aWriteElsewhereReachesTheFlows() = runTest(UnconfinedTestDispatcher()) {
        val shown = AppSettings.create(context)
        val elsewhere = AppSettings.create(context)
        val mutes = mutableListOf<Boolean>()
        val styles = mutableListOf<FontStyle>()
        val muteJob = launch { shown.isMuted.take(2).toList(mutes) }
        val styleJob = launch { shown.fontStyle.take(2).toList(styles) }

        elsewhere.setMuted(true)
        elsewhere.setFontStyle(FontStyle.System)
        muteJob.join()
        styleJob.join()

        assertEquals(listOf(false, true), mutes)
        assertEquals(listOf(FontStyle.Pixel, FontStyle.System), styles)
    }

    /**
     * The flow keeps its listener while collected (`SharedPreferences` holds listeners weakly), and a collector that stops
     * unregisters it: a later write reaches no flow and nothing is left behind.
     */
    @Test
    fun aCancelledCollectorLeavesNoListener() = runTest(UnconfinedTestDispatcher()) {
        val settings = AppSettings.create(context)
        val seen = mutableListOf<Boolean>()
        val job = launch { settings.isMuted.collect { seen += it } }
        // While collected, the flow holds its listener strongly: a collection of garbage leaves it registered.
        System.gc()
        assertEquals(1, listenerCount())
        job.cancel()
        job.join()

        settings.setMuted(true)

        assertEquals(listOf(false), seen)
        assertEquals(0, listenerCount())
    }

    /**
     * The listeners `SharedPreferencesImpl` holds: its private `mListeners`, a `WeakHashMap` keyed by listener, read by
     * reflection from Robolectric's SDK 35 android-all jar (this class's `@Config(sdk = [35])`); a later SDK that renames
     * the field fails this helper loudly with `NoSuchFieldException`.
     */
    private fun listenerCount(): Int {
        val field = preferences.javaClass.getDeclaredField("mListeners").apply { isAccessible = true }
        return (field.get(preferences) as Map<*, *>).size
    }
}
