package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.checkoff.CheckSound
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.checkoff.CheckSounds
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.pro.LaunchCounter
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** ASV-632: [ShellServices] against its activity's lifecycle, over a real [FarmStore]. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShellServicesTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private lateinit var store: FarmStore
    private var farm = 0L

    /** One activity's sounds: what it played and how often it was freed. */
    private class Sounds : CheckSounds {
        val played = mutableListOf<CheckSound>()
        var released = 0

        override fun play(sound: CheckSound) {
            played += sound
        }

        override fun release() {
            released++
        }
    }

    /** A clock that never finds a sound still playing. */
    private var clock = 0L

    private fun player(sounds: Sounds) = CheckSoundPlayer(flowOf(false), { true }, sounds, { clock += 1_000; clock })

    class HostActivity : ComponentActivity() {
        lateinit var services: ShellServices

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            services = build(this)
        }

        companion object {
            lateinit var build: (ComponentActivity) -> ShellServices
        }
    }

    @Before
    fun seed() {
        preferences.edit().clear().commit()
        store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        farm = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun set(done: Boolean) {
        runBlocking { store.setCompleted(farm, "test.services", "one", done) }
        idle()
    }

    private fun host(sounds: Sounds, launches: LaunchCounter = LaunchCounter.process) =
        Robolectric.buildActivity(HostActivity::class.java).also {
            HostActivity.build = { activity -> ShellServices(activity, store, player(sounds), launches) }
        }

    @Test
    fun writesSoundWhileStartedAndNotWhileStopped() {
        val sounds = Sounds()
        val controller = host(sounds).setup()
        set(true)
        assertEquals(listOf(CheckSound.Check), sounds.played)

        controller.pause().stop()
        set(false)
        assertEquals("a stopped activity played", listOf(CheckSound.Check), sounds.played)

        controller.restart().start().resume()
        set(true)
        assertEquals(listOf(CheckSound.Check, CheckSound.Check), sounds.played)
        controller.pause().stop().destroy()
    }

    @Test
    fun destroyFreesTheSounds() {
        val sounds = Sounds()
        val controller = host(sounds).setup()
        assertEquals(0, sounds.released)

        controller.pause().stop().destroy()

        assertEquals(1, sounds.released)
    }

    @Test
    fun theFirstServicesOfAProcessCountTheLaunch() {
        preferences.edit().putInt(LaunchCounter.NUMBER_OF_LOGINS, 4).commit()

        val controller = host(Sounds(), LaunchCounter()).setup()

        assertEquals(5, controller.get().services.session)
        assertEquals(5, preferences.getInt(LaunchCounter.NUMBER_OF_LOGINS, 0))
        controller.pause().stop().destroy()
    }

    /** A re-created activity frees the old sounds, counts no second launch and sounds each write once. */
    @Test
    fun aRecreatedActivityHasItsOwnSoundsAndTheSameLaunch() {
        val first = Sounds()
        val second = Sounds()
        val players = ArrayDeque(listOf(first, second))
        HostActivity.build = { activity -> ShellServices(activity, store, player(players.removeFirst())) }
        val controller = Robolectric.buildActivity(HostActivity::class.java).setup()
        val session = controller.get().services.session
        val logins = preferences.getInt(LaunchCounter.NUMBER_OF_LOGINS, 0)

        controller.recreate()
        idle()
        set(true)

        assertEquals(1, first.released)
        assertEquals(0, second.released)
        assertEquals(emptyList<CheckSound>(), first.played)
        assertEquals(listOf(CheckSound.Check), second.played)
        assertEquals(session, controller.get().services.session)
        assertEquals(logins, preferences.getInt(LaunchCounter.NUMBER_OF_LOGINS, 0))
        controller.pause().stop().destroy()
    }
}
