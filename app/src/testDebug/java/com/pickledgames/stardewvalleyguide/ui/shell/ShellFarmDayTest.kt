package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.day.FarmDayFollow
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-622: the debug shell starts the farm day follow in `onCreate` and reports leaving in `onStop`. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShellFarmDayTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val calls = mutableListOf<String>()

    @Before
    fun seams() {
        val store = FarmStore(
            room.db.getFarmDao(), room.db.getTrackerProgressDao(),
            context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE), room.io,
        )
        room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        ShellActivity.farmStoreProvider = { store }
        ShellActivity.guideDataProvider = { GuideDataTestFiles.guideData() }
        ShellActivity.spriteWarmUp = {}
        ShellActivity.backdropPrewarm = { _, _, _ -> }
        ShellActivity.farmDayStart = { _, followed, _, _, _ -> calls += if (followed === store) "start" else "other store" }
        ShellActivity.farmDayStopped = { calls += "stopped $it" }
    }

    @After
    fun restore() {
        ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
        ShellActivity.guideDataProvider = { (it.applicationContext as StardewApp).component.guideData() }
        ShellActivity.spriteWarmUp = SpriteResolver::warmUp
        ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
        ShellActivity.farmDayStart = FarmDayFollow::start
        ShellActivity.farmDayStopped = FarmDayFollow::stopped
    }

    @Test
    fun theShellStartsTheFollowAndSaysWhenItStops() {
        val controller = Robolectric.buildActivity(ShellActivity::class.java).setup()
        assertEquals(listOf("start"), calls)

        controller.pause().stop()
        assertEquals(listOf("start", "stopped false"), calls)

        controller.destroy()
    }
}
