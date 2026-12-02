package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.runtime.Composable
import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartsStepper
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-170: the villager detail's Friendship and marriage cards over the shipped tables and a Room in-memory farm. The
 * screen cases of iOS `VillagerRelationshipTests` at `034ccf35`
 * (`Packages/VillagersFeature/Tests/VillagersFeatureTests/VillagerRelationshipTests.swift`), each test naming its
 * iOS case; the model-only cases are ASV-175's `VillagerRelationshipModelTest`, the Children screen's
 * `ChildrenScreenTest`. Tall enough that the whole page is composed.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h4000dp-xhdpi")
class VillagerRelationshipCardTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    /** Room's queries and writes run here, one at a time, so teardown can wait for the last one (see [closeDatabase]). */
    private val roomThread = Executors.newSingleThreadExecutor()
    private val roomTasks = AtomicInteger(0)
    private val roomExecutor = Executor { task -> roomTasks.incrementAndGet(); roomThread.execute(task) }
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryExecutor(roomExecutor)
        .setTransactionExecutor(roomExecutor)
        .build()
    private val trackerDao = db.getTrackerProgressDao()
    private val store = FarmStore(
        db.getFarmDao(),
        trackerDao,
        context.getSharedPreferences("villager-relationship-card-test", Context.MODE_PRIVATE),
        Dispatchers.Unconfined,
    )
    private lateinit var listOptions: ListDisplayOptionsStore
    private val opened = mutableListOf<String>()
    private var children = 0
    private var villager by mutableStateOf("Abigail")

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
    }

    /** Whether the screen is composed; [closeDatabase] takes it away first. */
    private var composed by mutableStateOf(true)

    /** Hosts [content] while [composed], so teardown can dispose it (and its store collectors) before the database closes. */
    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    /**
     * Disposes the screen, which cancels its `FriendshipProgress` / `FarmStore` collectors, waits for the UI to settle,
     * then closes the database: closing it under a live collector failed a run with "connection pool has been closed"
     * (the ASV-169 flake, fixed in ASV-170). Disposing alone was not enough: a query or a write (an edit runs to the end,
     * [launchEdit]) could still be on Room's thread when the database closed, and a face still decoding left
     * [StardewArtCache] busy for later tests. So it first waits for the art, and after disposing it waits until Room's
     * thread has run everything handed to it and the UI has nothing left to hand it.
     */
    @After
    fun closeDatabase() {
        compose.waitUntil(10_000) { StardewArtCache.isIdle }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        do {
            val handed = roomTasks.get()
            roomThread.submit {}.get()
            compose.waitForIdle()
        } while (roomTasks.get() != handed)
        db.close()
        roomThread.shutdown()
    }

    private fun farm(): Long = runBlocking {
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
            .also { store.updateContext(it, FarmContext(season = Season.SUMMER, day = 5)) }
    }

    private fun show(name: String) {
        villager = name
        val deps = VillagersDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { 0 },
            openItem = { opened += it },
        )
        setScreen {
            StardewTheme(darkTheme = false, language = "en") {
                VillagerDetailScreen(villager, deps, onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = { children++ })
            }
        }
        awaitPage()
    }

    /** Switches the page to [name] (a push of another villager on the same farm). */
    private fun switchTo(name: String) {
        compose.runOnIdle { villager = name }
        awaitPage()
    }

    private fun awaitPage() {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription(VillagerDetailStrings.SCHEDULE)).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag(VillagerRelationshipTags.HEARTS).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private fun plus() = compose.onNodeWithTag(StardewHeartsStepper.PLUS_TAG, useUnmergedTree = true).performClick()

    private fun minus() = compose.onNodeWithTag(StardewHeartsStepper.MINUS_TAG, useUnmergedTree = true).performClick()

    private fun hearts(farmId: Long, id: String): Int? = trackerDao.find(farmId, TrackerDomains.FRIENDSHIP_HEARTS, id, "")?.intValue

    private fun waitForStored(farmId: Long, id: String, hearts: Int?) =
        compose.waitUntil(5_000) { hearts(farmId, id) == hearts }

    private fun heartsValue(): String? = compose.onNodeWithTag(VillagerRelationshipTags.HEARTS).fetchSemanticsNode()
        .config.getOrElseNullable(SemanticsProperties.StateDescription) { null }

    /** Waits until the stepper says [value] ("4 of 10", "not set"): the store's flow reaches the page a frame later. */
    private fun waitForValue(value: String) = compose.waitUntil(5_000) { heartsValue() == value }

    private fun waitForText(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    /** + once, then waits for the stepper to show [value], so the next tap steps from it. */
    private fun plusTo(value: String) {
        plus()
        waitForValue(value)
    }

    private fun spouseRows(farmId: Long) = trackerDao.allRows(farmId).filter { it.domain == TrackerDomains.SPOUSE }

    /** iOS `testBelowZeroIsNotSetAndZeroIsStored` and `testTheHeartsStepperCapsAt…`: + from "not set" stores 0. */
    @Test
    fun theStepper_writesFriendshipHearts_fromNotSetUpward() {
        val farmId = farm()
        show("Abigail")
        assertEquals("not set", heartsValue())
        plusTo("0 of 10")
        assertEquals(0, hearts(farmId, "Abigail"))
        for (n in 1..4) plusTo("$n of 10")
        assertEquals(4, hearts(farmId, "Abigail"))
    }

    /** iOS `testBelowZeroIsNotSetAndZeroIsStored`: − from 0 clears the stored value. */
    @Test
    fun minusFromZero_clearsTheStoredHearts() {
        val farmId = farm()
        runBlocking { FriendshipProgress(store, farmId).setHearts(0, "Sam") }
        show("Sam")
        assertEquals("0 of 10", heartsValue())
        minus()
        waitForStored(farmId, "Sam", null)
        waitForValue("not set")
    }

    /** iOS `testSettingHaleyAfterAbigailLeavesOnlyHaley`, through the detail's selector. */
    @Test
    fun settingAbigailThenHaley_leavesOneSpouseRow_haley() {
        val farmId = farm()
        show("Abigail")
        compose.onNodeWithText("No spouse or roommate set on this farm.").assertExists()
        compose.onNodeWithTag(VillagerRelationshipTags.PARTNER).assertExists()
        compose.onNode(hasContentDescription("Set as spouse")).performClick()
        compose.waitUntil(5_000) { spouseRows(farmId).singleOrNull()?.textValue == "Abigail" }
        waitForText("Abigail is your spouse.")
        compose.onNode(hasContentDescription("Clear spouse")).assertExists()

        switchTo("Haley")
        waitForText("Abigail is your spouse or roommate now; setting Haley replaces them.")
        compose.onNode(hasContentDescription("Set as spouse")).performClick()
        compose.waitUntil(5_000) { spouseRows(farmId).singleOrNull()?.textValue == "Haley" }
        val row = spouseRows(farmId).single()
        assertEquals(FriendshipProgress.SPOUSE_ENTRY_ID, row.entityId)
        assertEquals("Haley", row.textValue)
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Clear spouse")).fetchSemanticsNodes().isNotEmpty() }
    }

    /** iOS `testTheSelectorIsTheTwelveCandidatesPlusKrobusAsRoommate`: Krobus's selector says "roommate". */
    @Test
    fun krobus_isARoommate() {
        farm()
        show("Krobus")
        compose.onNode(hasContentDescription("Set as roommate")).assertExists()
        assertTrue(compose.onAllNodes(hasContentDescription("Set as spouse")).fetchSemanticsNodes().isEmpty())
        // iOS `testKrobusIsARoommateWithNoDatingAndNoChildren`: the Roommate plank, no Children row.
        compose.onNode(hasContentDescription(VillagerRelationshipStrings.ROOMMATE) and isHeading()).assertExists()
        assertTrue(compose.onAllNodesWithTag(VillagerRelationshipTags.CHILDREN).fetchSemanticsNodes().isEmpty())
    }

    /** iOS `testTheEventsCountFollowsTheRoommate`: Krobus's 14-heart event counts once he is the roommate. */
    @Test
    fun theEventsCount_followsTheRoommate() {
        farm()
        show("Krobus")
        compose.onNodeWithText(VillagerDetailStrings.events(0)).assertExists()
        compose.onNode(hasContentDescription("Set as roommate")).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(VillagerDetailStrings.events(1)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** iOS `testTheDetailHostsTheCardsAndTheirTapsReachTheHost`: an item row opens its item; Children pushes. */
    @Test
    fun abigailsItemRows_openTheirItems_andTheChildrenRowPushesChildren() {
        show("Abigail")
        compose.onNodeWithTag(VillagerRelationshipTags.item("(O)460")).assertExists()
        compose.onNode(hasContentDescription("Mermaid's Pendant")).performClick()
        compose.onNode(hasContentDescription("Bouquet")).performClick()
        assertEquals(listOf("(O)460", "(O)458"), opened)
        compose.onNodeWithTag(VillagerRelationshipTags.CHILDREN).performClick()
        assertEquals(1, children)
    }

    /** iOS `testAbigailsFactsNameTheBouquetThePendantAndTheKitchen`, over `Marriage.json`, the item graph and Buildings. */
    @Test
    fun abigailsFacts_matchMarriageJson_withItemAndBuildingNamesResolved() {
        val marriage = runBlocking { VillagerTables(guideData).marriages().first { it.villagerId == "Abigail" } }
        assertEquals(8, marriage.datingHearts)
        assertEquals(10, marriage.proposalHearts)
        val facts = runBlocking { VillagerRelationshipContent.load(guideData, "Abigail") }.facts!!
        assertEquals("Marriage", facts.title)
        assertEquals(listOf("Bouquet", "Mermaid's Pendant"), facts.items.map { it.name })
        assertEquals(listOf("(O)458", "(O)460"), facts.items.map { it.id })
        assertEquals(
            listOf(
                "Dating: at 8 hearts, give a Bouquet.",
                "Proposal: at 10 hearts, give the Mermaid's Pendant.",
                "First: Kitchen.",
                "Wedding 3 days after.",
                "Patio: ${marriage.patio}",
                marriage.dailyBehaviour,
            ),
            facts.lines.map { it.text },
        )
        assertTrue(facts.offersChildren)

        // The card on the page says the same, as one TalkBack stop.
        show("Abigail")
        compose.onNodeWithTag(VillagerRelationshipTags.MARRIAGE)
            .assert(hasContentDescription(facts.lines.joinToString("\n") { it.text }))
        compose.onNode(hasContentDescription(VillagerRelationshipStrings.MARRIAGE) and isHeading()).assertExists()
    }

    /** iOS `testKrobusIsARoommateWithNoDatingAndNoChildren`. */
    @Test
    fun krobusFacts_areARoommateWithNoDatingAndNoChildren() {
        val facts = runBlocking { VillagerRelationshipContent.load(guideData, "Krobus") }.facts!!
        assertEquals("Roommate", facts.title)
        assertEquals(1, facts.items.size)
        assertTrue(facts.lines[0].text.startsWith("Roommate: at"))
        assertFalse(facts.offersChildren)
    }

    /** iOS `testANonCandidateHasHeartsButNoSelectorOrFacts`. */
    @Test
    fun pierre_hasTheHeartsCard_butNoSelectorOrFacts() {
        farm()
        show("Pierre")
        assertEquals("not set", heartsValue())
        assertTrue(compose.onAllNodesWithTag(VillagerRelationshipTags.PARTNER).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithTag(VillagerRelationshipTags.MARRIAGE).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithTag(VillagerRelationshipTags.CHILDREN).fetchSemanticsNodes().isEmpty())
    }

    /** iOS `testNoStoreAndNoMarriageRowDrawsNoCards`: no farm and no marriage row, no cards. */
    @Test
    fun pierre_withNoFarm_hasNoCards() {
        villager = "Pierre"
        val deps = VillagersDependencies(store, guideData, listOptions, sprite = { 0 }, openItem = {})
        setScreen {
            StardewTheme(darkTheme = false, language = "en") {
                VillagerDetailScreen("Pierre", deps, onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = {})
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasContentDescription(VillagerDetailStrings.SCHEDULE)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithTag(VillagerRelationshipTags.HEARTS).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(hasContentDescription(VillagerRelationshipStrings.FRIENDSHIP) and isHeading()).fetchSemanticsNodes().isEmpty())
    }

    /** iOS `testTheStepperAndTheSelectorNeverCheckOff` (R21): the cards' writes are edits, never a check-off. */
    @Test
    fun theStepperAndTheSelector_neverCheckOff() {
        val farmId = farm()
        show("Abigail")
        plusTo("0 of 10")
        plusTo("1 of 10")
        compose.onNode(hasContentDescription("Set as spouse")).performClick()
        compose.waitUntil(5_000) { spouseRows(farmId).singleOrNull()?.textValue == "Abigail" }
        compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Clear spouse")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription("Clear spouse")).performClick()
        compose.waitUntil(5_000) { spouseRows(farmId).all { it.textValue == null } }
        assertTrue(trackerDao.allRows(farmId).none { it.completed })
    }

    /** A write launched by [launchEdit] lands even when the page's scope is cancelled while it runs (a quick Back). */
    @Test
    fun launchEdit_finishesTheWrite_whenTheScopeIsCancelled() = runBlocking {
        val scope = CoroutineScope(Job())
        val gate = CompletableDeferred<Unit>()
        var written = false
        val job = scope.launchEdit {
            gate.await()
            written = true
        }
        scope.cancel()
        gate.complete(Unit)
        job.join()
        assertTrue(written)
    }

    /** The no-farm page of a candidate still draws the cards (iOS: a marriage row alone is enough), writing nothing. */
    @Test
    fun abigail_withNoFarm_showsTheCards_andTheStepperWritesNothing() {
        show("Abigail")
        compose.onNodeWithTag(VillagerRelationshipTags.MARRIAGE).assertExists()
        plus()
        compose.waitForIdle()
        assertEquals("not set", heartsValue())
    }
}
