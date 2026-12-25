package com.pickledgames.stardewvalleyguide.loadfailure

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.AdStartup
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk
import com.pickledgames.stardewvalleyguide.database.BrokenDatabases
import com.pickledgames.stardewvalleyguide.database.SeedDatabases
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.StoreHealth
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.shell.LoadFailureText
import com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** ASV-700: the real application and database opened over a file it cannot read. */
@RunWith(RobolectricTestRunner::class)
@Config(application = LoadFailureShellTest.BrokenApp::class, sdk = [35], qualifiers = "w411dp-h900dp")
class LoadFailureShellTest {

    class BrokenApp : StardewApp() {
        override fun adSdk(): AdSdk = FakeAdSdk()

        override fun reviewRequester(): ReviewRequester = NoReviewRequester
    }

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: BrokenApp = ApplicationProvider.getApplicationContext()
    private val preferences = app.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private val timeout = ShellActivity.firstFarmTimeoutMillis

    @Before
    fun seams() {
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, 2).commit()
        AdStartup.forgetProcess()
        ShellActivity.spriteWarmUp = {}
        ShellActivity.backdropPrewarm = { _, _, _ -> }
        ShellActivity.firstFarmTimeoutMillis = TIMEOUT
    }

    @After
    fun restore() {
        ShellActivity.spriteWarmUp = SpriteResolver::warmUp
        ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
        ShellActivity.firstFarmTimeoutMillis = timeout
        AdStartup.forgetProcess()
    }

    private fun alertShows() = compose.onAllNodes(hasTestTag(LoadFailureText.TAG)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForAlert() = compose.waitUntil(TIMEOUT) { alertShows() }

    @Test
    fun aCorruptFileIsReported_keptAndNothingIsWrittenOverTheData() {
        val file = BrokenDatabases.garbage(app, DATABASE)
        val bytes = file.readBytes()

        ActivityScenario.launch(ShellActivity::class.java).use { scenario ->
            waitForAlert()
            compose.onNode(hasText("Couldn't Load Your Saved Progress")).assertExists()
            compose.onNode(
                hasText(
                    "Your saved checklists and farms couldn't be opened, but they have not been deleted. " +
                        "Updating to the latest version of the app usually fixes this. " +
                        "Until then, changes you make won't be saved.",
                ),
            ).assertExists()

            // A rotation keeps it up, and its button closes it.
            scenario.recreate()
            waitForAlert()
            compose.onNode(hasText("Keep My Data")).performClick()
            compose.waitUntil(TIMEOUT) { !alertShows() }
            scenario.recreate()
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitForIdle()
            assertTrue("closed stays closed over a rotation", !alertShows())

            // The app goes on with a farm of its own, which can be changed and switched, and none of it is kept.
            val store = app.component.farmStore()
            runBlocking {
                val made = store.createFarm("Typed while broken", FarmType.Forest)
                store.selectFarm(made)
                assertEquals(made, store.currentFarm().first()?.id)
            }
            assertEquals(2L, preferences.getLong(FarmStore.SELECTED_FARM_ID, -1))
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertArrayEquals(bytes, file.readBytes())
    }

    /** Android ends the process and restores the activity from its saved state: nothing is saved, so it asks again. */
    @Test
    fun aClosedAlertShowsAgainInANewProcess() {
        BrokenDatabases.garbage(app, DATABASE)
        val provider = ShellActivity.farmStoreProvider
        var database: StardewDatabase? = null
        try {
            ActivityScenario.launch(ShellActivity::class.java).use { scenario ->
                waitForAlert()
                compose.onNode(hasText("Keep My Data")).performClick()
                compose.waitUntil(TIMEOUT) { !alertShows() }

                // What a new process has: its own store and health.
                val health = StoreHealth()
                val fresh = StardewDatabase.build(app, DATABASE, health).also { database = it }
                val store = FarmStore(fresh.getFarmDao(), fresh.getTrackerProgressDao(), preferences, health)
                ShellActivity.farmStoreProvider = { store }
                scenario.recreate()

                waitForAlert()
            }
        } finally {
            ShellActivity.farmStoreProvider = provider
            database?.close()
        }
    }

    @Test
    fun aFarmhandCanStillBeViewed_andTheChoiceIsNotStored() {
        BrokenDatabases.garbage(app, DATABASE)

        ActivityScenario.launch(ShellActivity::class.java).use { scenario ->
            waitForAlert()
            lateinit var coop: CoopPlayers
            lateinit var viewed: StateFlow<String>
            scenario.onActivity {
                coop = it.coopPlayers!!
                viewed = it.shellViewedPlayer!!
            }
            val before = preferences.all.toMap()
            val farmhand = runBlocking {
                val farm = app.component.farmStore().currentFarm().first()!!.id
                val added = coop.addPlayer(farm, "Robin")
                assertTrue(coop.setViewedPlayer(farm, added.id))
                assertEquals(added.id, coop.viewedPlayerId(farm))
                added.id
            }

            compose.waitUntil(TIMEOUT) { viewed.value == farmhand }
            assertEquals(before, preferences.all.toMap())
        }
    }

    /** A widget or notification tap closes the app's other alerts (ASV-687); this one is about all of them. */
    @Test
    fun aLinkArrivingUnderTheAlert_opensItsPageAndTheAlertStays() {
        BrokenDatabases.garbage(app, DATABASE)

        ActivityScenario.launch(ShellActivity::class.java).use { scenario ->
            waitForAlert()
            scenario.onActivity {
                val link = Intent(Intent.ACTION_VIEW, Uri.parse("stardewguide://perfection"))
                InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, link)
            }
            compose.waitUntil(TIMEOUT) {
                var route: String? = null
                scenario.onActivity { route = it.navigator?.currentRoute() }
                route == ChecklistsHubRoute.Perfection.route
            }
            compose.waitForIdle()

            assertTrue(alertShows())
        }
    }

    @Test
    fun theAlertIsInTheDevicesLanguage() {
        BrokenDatabases.newer(app, DATABASE)
        for (language in listOf("es", "pt-BR", "de", "fr", "zh-Hans", "ja")) {
            val english = listOf(LoadFailureText.title, LoadFailureText.message, LoadFailureText.keep)
            L10nTestAssets.use(language)
            val translated = listOf(LoadFailureText.title, LoadFailureText.message, LoadFailureText.keep)
            L10nTestAssets.use("en")
            english.zip(translated).forEach { (en, other) -> assertTrue("$language: $en", en != other) }
        }
    }

    @Test
    fun anOrdinaryStartShowsNoAlert() {
        SeedDatabases.install(app, "seed.db", DATABASE)

        ActivityScenario.launch(ShellActivity::class.java).use {
            compose.waitForIdle()
            val farms = runBlocking { app.component.farmStore().farms().first() }
            assertEquals(2, farms.size)
            compose.waitForIdle()
            assertTrue(!alertShows())
        }
    }

    private companion object {
        const val DATABASE = "STARDEW"
        const val TIMEOUT = 30_000L
    }
}
