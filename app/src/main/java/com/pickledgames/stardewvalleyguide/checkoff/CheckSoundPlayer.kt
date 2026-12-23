package com.pickledgames.stardewvalleyguide.checkoff

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import androidx.annotation.RawRes
import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** The two check-off sounds (iOS `CheckSound`, `ShellHostViewController.swift` at `034ccf35`). */
enum class CheckSound(@RawRes val resource: Int) {
    Check(R.raw.check),
    Uncheck(R.raw.uncheck),
}

/** What makes a [CheckSound] audible: [SoundPoolCheckSounds] on a device, a fake in a test. */
interface CheckSounds {
    fun play(sound: CheckSound)

    /** Frees the sounds; [play] does nothing afterwards. */
    fun release()
}

/**
 * The sound a check-off makes (iOS `CheckSoundHook.recordToggle`): a tick plays [CheckSound.Check], an untick
 * [CheckSound.Uncheck]. Silent for a write that changed nothing, for every other [FarmWrite] (an import among them),
 * with More's sound setting off, and with the ringer on silent or vibrate (Android's stand-in for the iOS silent
 * switch). [isMuted] is read at each write, so a change on More counts at once.
 */
class CheckSoundPlayer(
    private val isMuted: Flow<Boolean>,
    private val isRingerNormal: () -> Boolean,
    private val sounds: CheckSounds,
) {
    suspend fun onWrite(write: FarmWrite) {
        if (write !is FarmWrite.CheckOff || !write.changed) return
        if (!isRingerNormal() || isMuted.first()) return
        sounds.play(if (write.checked) CheckSound.Check else CheckSound.Uncheck)
    }

    /** Frees [sounds]. */
    fun release() = sounds.release()

    companion object {
        /** The player over the device: the app's settings and ringer, holding only the application context. */
        fun create(context: Context): CheckSoundPlayer {
            val application = context.applicationContext
            val audio = application.getSystemService(AudioManager::class.java)
            return CheckSoundPlayer(
                AppSettings.create(application).isMuted,
                { audio.ringerMode == AudioManager.RINGER_MODE_NORMAL },
                SoundPoolCheckSounds(application),
            )
        }
    }
}

/**
 * Both sounds in one [SoundPool] at volume 1.0, loaded as it is made (loading is asynchronous: a [play] before it ends
 * is silent). Its usage is [AudioAttributes.USAGE_ASSISTANCE_SONIFICATION] and it requests no audio focus, so the
 * user's music keeps playing (iOS's `.ambient` session).
 */
class SoundPoolCheckSounds(context: Context) : CheckSounds {
    @VisibleForTesting
    internal val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val loaded: Map<CheckSound, Int> =
        CheckSound.entries.associateWith { pool.load(context, it.resource, 1) }

    override fun play(sound: CheckSound) {
        pool.play(loaded.getValue(sound), VOLUME, VOLUME, 1, 0, 1f)
    }

    override fun release() = pool.release()

    private companion object {
        const val VOLUME = 1f

        /** A quick tick and untick overlap, as iOS's one player per file does. */
        const val MAX_STREAMS = 2
    }
}
