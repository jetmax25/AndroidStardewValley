package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmRoutes
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections

/**
 * ASV-407 with the real [ShellActivity] (ASV-405 and ASV-402 review notes): the re-created shell's switch watch first
 * reads the stored farm and its own viewed player (`CoopPlayers.viewedPlayer(farmId)`, ASV-547; not the shell's
 * [ShellEnvironment.viewedPlayer] seed), no host value follows it (which would pop every restored
 * back stack on a rotation), and a player switch made from Today's root right after a re-creation, before any other
 * screen is opened, still pops the other tabs (Today's root starts the switch watch).
 *
 * Farm "Sunny" (current) with Ben, whom this device views, before the activity starts. What the shell's switch watch
 * reads is seen through [ShellProgressKeys]; routes are asserted with [ShellNavigator.currentRoute].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ShellPlayerSwitchTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("shell-player-switch-test", Context.MODE_PRIVATE)

    /** The activity's own viewed-player preference lives in the app's preferences (`ShellActivity`, ASV-405). */
    private val appPreferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private lateinit var store: FarmStore
    private lateinit var coop: CoopPlayers
    private var sunny = 0L
    private lateinit var ben: PlayerRecord

    /** Every pair the shell's switch watch read, in order. */
    private val keys: MutableList<ShellProgressKey> = Collections.synchronizedList(mutableListOf())

    private val seams = object : ExternalResource() {
        override fun before() {
            store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
            coop = CoopPlayers(store, ActivePlayerPreference(appPreferences), room.scope())
            sunny = db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
            preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, sunny).commit()
            runBlocking {
                ben = coop.addPlayer(sunny, "Ben")
                coop.setViewedPlayer(sunny, ben.id)
            }
            ShellProgressKeys.onRead = { keys += it }
            ShellActivity.spriteWarmUp = {}
            ShellActivity.backdropPrewarm = { _, _, _ -> }
            ShellActivity.farmStoreProvider = { store }
            ShellActivity.guideDataProvider = { GuideDataTestFiles.guideData() }
        }

        override fun after() {
            ShellProgressKeys.onRead = null
            preferences.edit().clear().commit()
            appPreferences.edit().clear().commit()
            ShellActivity.spriteWarmUp = SpriteResolver::warmUp
            ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
            ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
            ShellActivity.guideDataProvider = { (it.applicationContext as StardewApp).component.guideData() }
        }
    }

    private val compose = createAndroidComposeRule<ShellActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(seams).around(compose)

    private fun route(): String? = compose.runOnIdle { checkNotNull(compose.activity.navigator).currentRoute() }

    private fun select(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        compose.waitForIdle()
    }

    private fun push(route: String) {
        compose.runOnUiThread { checkNotNull(compose.activity.navigator).push(route) }
        compose.waitForIdle()
    }

    /** Villagers on Abigail's schedule and Farm on the Farms list; then back on Today, the watch running. */
    private fun openScreensOnTwoTabs() {
        compose.waitUntil(TIMEOUT) { keys.isNotEmpty() }
        select(ShellTab.Villagers)
        push(ShellRoutes.villager(ShellTab.Villagers, "Abigail"))
        push(ShellRoutes.villagerSchedule(ShellTab.Villagers, "Abigail"))
        select(ShellTab.Farm)
        push(FarmRoutes.farms(ShellTab.Farm))
        select(ShellTab.Today)
        assertEquals(ShellTab.Today.rootRoute, route())
    }

    /** Re-creates the shell (a rotation) and waits until its watch has read its first pair. */
    private fun recreate() {
        keys.clear()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(TIMEOUT) { keys.isNotEmpty() }
        compose.waitForIdle()
    }

    /**
     * ASV-405 review: the viewed player seeded before the first frame is what the re-created shell reads first (from
     * Today's root, its first screen), and no host value follows it: every pair read after the re-creation is Ben's.
     */
    @Test
    fun aRecreatedShell_readsTheSeededViewedPlayerFirst_andNoHostAfterIt() {
        compose.waitUntil(TIMEOUT) { keys.isNotEmpty() }
        assertEquals("a fresh start reads Ben first", ShellProgressKey(sunny, ben.id), keys.first())

        recreate()
        compose.waitUntil(TIMEOUT) { runBlocking { coop.viewedPlayerId(sunny) } == ben.id }
        compose.waitForIdle()
        assertEquals("only Ben, never the host", listOf(ShellProgressKey(sunny, ben.id)), keys.toList())
    }

    /** ASV-405 review: since no host value flashes after the seed, a rotation keeps every restored back stack. */
    @Test
    fun aRecreatedShell_keepsTheOtherTabsStacks() {
        openScreensOnTwoTabs()

        recreate()
        select(ShellTab.Villagers)
        assertEquals("tab/Villagers/villager/Abigail/schedule", route())
        select(ShellTab.Farm)
        assertEquals("tab/Farm/farms", route())
    }

    /**
     * ASV-402 review: right after a re-creation, with only Today's root shown, a switch to the host pops the other tabs
     * on their next selection; Today's own stack stays. Before ASV-407 the watch started only with a provider screen,
     * so Villagers came back on Abigail's schedule.
     */
    @Test
    fun aSwitchFromTodaysRootRightAfterARecreation_popsTheOtherTabs() {
        openScreensOnTwoTabs()
        recreate()

        runBlocking { coop.setViewedPlayer(sunny, PlayerRecord.hostId(sunny)) }
        compose.waitUntil(TIMEOUT) { ShellProgressKey(sunny, ProgressScope.HOST) in keys.toList() }
        compose.waitForIdle()
        assertEquals(ShellTab.Today.rootRoute, route())

        select(ShellTab.Villagers)
        assertEquals(ShellTab.Villagers.rootRoute, route())
        select(ShellTab.Farm)
        assertEquals(ShellTab.Farm.rootRoute, route())
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
