package com.pickledgames.stardewvalleyguide.checkoff

import android.app.Application
import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.more.MoreModel
import com.pickledgames.stardewvalleyguide.more.SoundEffectsSetting
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** ASV-604: the check-off sounds, fed what a real [FarmStore] reports (iOS `ShellHostViewControllerTests`). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CheckSoundPlayerTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("check-sound-test", Context.MODE_PRIVATE)
    private val settings = AppSettings(preferences)
    private val audio = context.getSystemService(AudioManager::class.java)
    private lateinit var store: FarmStore
    private var farm = 0L

    private val played = mutableListOf<CheckSound>()
    private val fake = object : CheckSounds {
        override fun play(sound: CheckSound) {
            played += sound
        }

        override fun release() = Unit
    }
    private var clock = 0L
    private val player = CheckSoundPlayer(
        settings.isMuted, { audio.ringerMode == AudioManager.RINGER_MODE_NORMAL }, fake, { clock },
    )

    @Before
    fun seed() {
        preferences.edit().clear().commit()
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        farm = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
    }

    /** Runs [writes] on the store and hands each of its [count] reports to the player. */
    private fun feed(count: Int, writes: suspend () -> Unit): List<FarmWrite> = runBlocking {
        withTimeout(TIMEOUT) {
            val reports = async(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) {
                store.writes.take(count).toList()
            }
            writes()
            reports.await().onEach { player.onWrite(it) }
        }
    }

    private suspend fun set(done: Boolean) = store.setCompleted(farm, DOMAIN, "one", done)

    @Test
    fun aCheckOnPlaysCheckAndAnUnCheckPlaysUncheck() {
        feed(2) {
            set(true)
            set(false)
        }

        assertEquals(listOf(CheckSound.Check, CheckSound.Uncheck), played)
    }

    /** ASV-693 18.2.8: the check sound's window is 100 ms (the file is 32; the rest is the output's latency). */
    @Test
    fun aSecondCheckPlaysFromOneHundredMillisecondsOn() {
        feed(2) {
            set(true)
            set(false)
        }
        clock = 99
        feed(1) { set(true) }
        assertEquals("inside the window", 1, played.count { it == CheckSound.Check })
        feed(1) { set(false) }
        clock = 100
        feed(1) { set(true) }
        assertEquals(2, played.count { it == CheckSound.Check })
    }

    @Test
    fun aWriteThatChangesNothingIsSilent() {
        feed(1) { set(true) }
        // Past the first sound, so only `changed` can keep the second silent.
        clock += CheckSound.Check.playingMillis
        val again = feed(1) { set(true) }

        assertEquals(false, (again.single() as FarmWrite.CheckOff).changed)
        assertEquals(listOf(CheckSound.Check), played)
    }

    @Test
    fun anImportAndAQuietNoteAreSilent() {
        val reports = feed(2) {
            store.applyImport(farm) { setCompleted(DOMAIN, "one", true) }
            store.noteCheckOff()
        }

        assertTrue(reports[0] is FarmWrite.Imported)
        assertEquals(emptyList<CheckSound>(), played)
    }

    @Test
    fun neitherPlaysWhenMuted() {
        settings.setMuted(true)

        feed(2) {
            set(true)
            set(false)
        }

        assertEquals(emptyList<CheckSound>(), played)
    }

    @Test
    fun moresSoundRowChangesWhatTheCheckSoundReads() {
        val more = MoreModel(
            SoundEffectsSetting(settings.isMuted, settings::setMuted), null, null, emptyList(),
            { error("no feedback here") }, {}, {},
        )

        more.setSoundEffects(false)
        feed(1) { set(true) }
        assertEquals(emptyList<CheckSound>(), played)

        more.setSoundEffects(true)
        feed(1) { set(false) }
        assertEquals(listOf(CheckSound.Uncheck), played)
    }

    @Test
    fun noSoundWithTheRingerOnSilentOrVibrate() {
        for (mode in listOf(AudioManager.RINGER_MODE_SILENT, AudioManager.RINGER_MODE_VIBRATE)) {
            audio.ringerMode = mode
            feed(2) {
                set(true)
                set(false)
            }
        }

        assertEquals(emptyList<CheckSound>(), played)
    }

    /** iOS ignores `play()` while the same sound is still playing; the other sound is not held back. */
    @Test
    fun aSoundStillPlayingIsNotStartedAgain() {
        fun write(checked: Boolean) = runBlocking {
            player.onWrite(FarmWrite.CheckOff(farm, DOMAIN, "one", "host", checked, true, false))
        }

        write(true)
        clock = CheckSound.Check.playingMillis - 1
        write(true)
        write(false)
        assertEquals(listOf(CheckSound.Check, CheckSound.Uncheck), played)

        clock = CheckSound.Check.playingMillis
        write(true)
        write(false)
        assertEquals(listOf(CheckSound.Check, CheckSound.Uncheck, CheckSound.Check), played)

        // The uncheck file's own length, 463 ms.
        played.clear()
        clock = 10_000
        write(false)
        clock = 10_462
        write(false)
        assertEquals(listOf(CheckSound.Uncheck), played)
        clock = 10_463
        write(false)
        assertEquals(listOf(CheckSound.Uncheck, CheckSound.Uncheck), played)
    }

    /** The shipped wiring ([CheckSoundPlayer.create]): the app's mute setting and the device's ringer. */
    @Test
    fun theShippedPlayerIsSilentWhenMutedOrTheRingerIsNotNormal() {
        val app = AppSettings.create(context)
        val write = FarmWrite.CheckOff(farm, DOMAIN, "one", "host", true, true, false)
        fun heard(): List<CheckSound> {
            played.clear()
            runBlocking { CheckSoundPlayer.create(context, fake).onWrite(write) }
            return played.toList()
        }
        try {
            app.setMuted(false)
            assertEquals(listOf(CheckSound.Check), heard())
            app.setMuted(true)
            assertEquals("muted", emptyList<CheckSound>(), heard())
            app.setMuted(false)
            for (mode in listOf(AudioManager.RINGER_MODE_VIBRATE, AudioManager.RINGER_MODE_SILENT)) {
                audio.ringerMode = mode
                assertEquals("ringer mode $mode", emptyList<CheckSound>(), heard())
            }
        } finally {
            app.setMuted(false)
            audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        }
    }

    @Test
    fun bothSoundFilesShip() {
        for (sound in CheckSound.entries) {
            context.resources.openRawResourceFd(sound.resource).use { assertTrue(sound.name, it.length > 0) }
        }
    }

    @Test
    fun thePlayerRequestsNoAudioFocus() {
        val device = CheckSoundPlayer.create(context)

        runBlocking { device.onWrite(FarmWrite.CheckOff(farm, DOMAIN, "one", "host", true, true, false)) }

        assertNull(shadowOf(audio).lastAudioFocusRequest)
        device.release()
    }

    @Test
    fun theDevicesSoundsPlayTheTwoFiles() {
        val sounds = SoundPoolCheckSounds(context)
        val pool = shadowOf(sounds.pool)
        CheckSound.entries.forEach { pool.notifyResourceLoaded(it.resource, true) }

        sounds.play(CheckSound.Check)
        assertTrue(pool.wasResourcePlayed(CheckSound.Check.resource))
        assertFalse(pool.wasResourcePlayed(CheckSound.Uncheck.resource))

        sounds.play(CheckSound.Uncheck)
        val playback = pool.getResourcePlaybacks(CheckSound.Uncheck.resource).single()
        assertEquals(1f, playback.leftVolume)
        assertEquals(1f, playback.rightVolume)
        sounds.release()
    }

    private companion object {
        const val DOMAIN = "test.checkSound"
        const val TIMEOUT = 10_000L
    }
}
