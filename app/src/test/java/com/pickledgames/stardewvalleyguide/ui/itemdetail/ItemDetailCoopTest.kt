package com.pickledgames.stardewvalleyguide.ui.itemdetail

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailViewModel
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.checklists.TestShell
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ASV-635: the item page's "Your status" on a co-op farm (host + Sam, a real [CoopPlayers] over a [RoomTestDb] store),
 * through the screen the shell mounts. "Caught" and "Cooked" are the viewed player's; "Donated" and the bundle rows are
 * the farm's (iOS `SDFarmProgressService.toggleFish`, `farmhandID()`, at `034ccf35`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h12000dp")
class ItemDetailCoopTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("item-detail-coop-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
    private val home = db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        .also { preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, it).commit() }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun <T> onStore(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun addSam() = onStore { coop.addPlayer(home, PlayerRecord(id = SAM, name = "Sam")) }

    private fun view(id: String) = onStore { assertTrue(coop.setViewedPlayer(home, id)) }

    private fun viewSam() = view(SAM)

    private fun viewHost() = view(PlayerRecord.hostId(home))

    private fun check(domain: String, entity: String, player: String) =
        onStore { store.toggleCompleted(home, domain, entity, player) }

    /** `domain/entity/player` of every completed check-off of [domains], sorted. */
    private fun completed(vararg domains: String): List<String> = onStore {
        withContext(room.io) {
            db.getTrackerProgressDao().allRows(home).filter { it.domain in domains && it.completed }
                .map { "${it.domain}/${it.entityId}/${it.playerId}" }.sorted()
        }
    }

    private fun open(itemId: String) {
        val environment = ShellEnvironment(
            guideData, store, TestShell.composer, MutableStateFlow("Home Farm"), coop, coop.viewedPlayer(),
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    ItemDetailScreen(itemId, onOpenItem = {}, onOpenDomain = {}, onOpenVillager = {})
                }
            }
        }
    }

    private fun state(done: Boolean) = SemanticsMatcher.expectValue(
        SemanticsProperties.StateDescription,
        if (done) StardewComponentStrings.DONE else StardewComponentStrings.NOT_DONE,
    )

    /** Waits for the status row [title] to show [done]. */
    private fun waitRow(title: String, done: Boolean) = compose.waitUntil("$title done=$done", TIMEOUT) {
        compose.onAllNodes(hasContentDescription(title) and state(done)).fetchSemanticsNodes().isNotEmpty()
    }

    /** Taps the status row [title]: the node with a check-off state, as "Needed for" names the bundle too. */
    private fun tap(title: String) = compose.onNode(
        hasContentDescription(title) and SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription),
    ).performScrollTo().performClick()

    @Test
    fun withSamViewed_thePageShowsSamsCaught() {
        addSam()
        check(TrackerDomains.FISH, PUFFERFISH, SAM)
        viewSam()

        open(PUFFERFISH)

        waitRow(CAUGHT, done = true)
    }

    @Test
    fun withSamViewed_thePageShowsSamsCooked_notTheHosts() {
        addSam()
        check(TrackerDomains.COOKED_DISHES, FRIED_EGG_DISH, "")
        viewSam()

        open(FRIED_EGG)

        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription(COOKED)).fetchSemanticsNodes().isNotEmpty() }
        waitRow(COOKED, done = false)
        compose.onNode(hasContentDescription(COOKED)).assert(state(done = false))
    }

    @Test
    fun aCaughtTap_changesSamsRow_andLeavesTheHosts() {
        addSam()
        check(TrackerDomains.FISH, PUFFERFISH, "")
        viewSam()
        open(PUFFERFISH)
        waitRow(CAUGHT, done = false)

        tap(CAUGHT)

        waitRow(CAUGHT, done = true)
        assertEquals(listOf("fish/$PUFFERFISH/", "fish/$PUFFERFISH/$SAM"), completed(TrackerDomains.FISH))
    }

    @Test
    fun aCookedTap_changesSamsRow_andLeavesTheHosts() {
        addSam()
        viewSam()
        open(FRIED_EGG)
        waitRow(COOKED, done = false)

        tap(COOKED)

        waitRow(COOKED, done = true)
        assertEquals(listOf("eventIds/$FRIED_EGG_DISH/$SAM"), completed(TrackerDomains.COOKED_DISHES))
    }

    @Test
    fun aSwitchOfPlayer_refreshesTheOpenPagesRows() {
        addSam()
        check(TrackerDomains.FISH, PUFFERFISH, SAM)
        open(PUFFERFISH)
        waitRow(CAUGHT, done = false)

        viewSam()
        waitRow(CAUGHT, done = true)

        viewHost()
        waitRow(CAUGHT, done = false)
    }

    @Test
    fun withSamViewed_theBundleRowStaysShared_besideSamsCaught() {
        addSam()
        viewSam()
        open(PUFFERFISH)
        waitRow(CAUGHT, done = false)

        tap(CAUGHT)
        waitRow(CAUGHT, done = true)
        tap(BUNDLE)
        waitRow(BUNDLE, done = true)

        assertEquals(
            listOf("ccStandard/specialty-fish-bundle.(O)128/", "fish/$PUFFERFISH/$SAM"),
            completed(TrackerDomains.CC_STANDARD, TrackerDomains.FISH),
        )
        viewHost()
        waitRow(CAUGHT, done = false)
        waitRow(BUNDLE, done = true)
    }

    @Test
    fun aDonatedTapWithSamViewed_writesTheSharedRow_whichTheHostThenSees() {
        addSam()
        check(TrackerDomains.COOKED_DISHES, FRIED_EGG_DISH, SAM)
        viewSam()
        open(PRISMATIC_SHARD)
        waitRow(DONATED, done = false)

        tap(DONATED)
        waitRow(DONATED, done = true)

        assertEquals(listOf("museum/mineral:prismatic-shard/"), completed(TrackerDomains.MUSEUM))
        viewHost()
        waitRow(DONATED, done = true)
    }

    /**
     * Room's thread is held, so the tap's write (the viewed player's read and the row) is still queued when the page's
     * view model is cleared. With a plain `viewModelScope.launch` the clear cancels it and nothing is written.
     */
    @Test
    fun leavingThePageDuringAHeldWrite_stillWritesSamsRow() {
        addSam()
        viewSam()
        val viewModels = ViewModelStore()
        val model = ViewModelProvider(
            viewModels,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ItemDetailViewModel(PUFFERFISH, guideData, store, ChecklistPlayer(coop)) as T
            },
        )[ItemDetailViewModel::class.java]
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                ItemDetailScreen(model, TestShell.composer, onOpenItem = {})
            }
        }
        waitRow(CAUGHT, done = false)

        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        db.queryExecutor.execute {
            held.countDown()
            release.await(TIMEOUT, TimeUnit.MILLISECONDS)
        }
        try {
            assertTrue(held.await(TIMEOUT, TimeUnit.MILLISECONDS))
            tap(CAUGHT)
            compose.runOnUiThread { viewModels.clear() }
        } finally {
            release.countDown()
        }

        compose.waitUntil("Sam's row written", TIMEOUT) {
            // The write resumes on the main looper between Room's answers.
            shadowOf(Looper.getMainLooper()).idle()
            completed(TrackerDomains.FISH) == listOf("fish/$PUFFERFISH/$SAM")
        }
    }

    private companion object {
        const val SAM = "player-SAM"
        const val PUFFERFISH = "(O)128"
        const val FRIED_EGG = "(O)194"
        const val FRIED_EGG_DISH = "28"
        const val PRISMATIC_SHARD = "(O)74"
        const val CAUGHT = "Caught"
        const val COOKED = "Cooked"
        const val DONATED = "Donated"
        const val BUNDLE = "Specialty Fish Bundle"
        const val TIMEOUT = 10_000L
    }
}
