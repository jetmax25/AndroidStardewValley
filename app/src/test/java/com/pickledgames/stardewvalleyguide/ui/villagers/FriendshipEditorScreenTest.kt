package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartsStepper
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorModel
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorState
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-176: a villager's page on the Friendship tracker ([FriendshipEditorScreen]) over the shipped tables and a Room
 * in-memory farm, ported from iOS `FriendshipScreenTests` at `034ccf35` (each test names the iOS case it ports), with the
 * ticket's criteria (the dating switch writes `friendshipDating/<id>` = `on`; "Gifts" opens the villager's detail) and
 * the review notes' races: the stepper ignores taps until the farm's value has loaded, and two quick taps on + are two
 * steps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-mdpi")
class FriendshipEditorScreenTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = room.db
    private val preferences = context.getSharedPreferences("friendship-editor-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private lateinit var listOptions: ListDisplayOptionsStore
    private val opened = mutableListOf<String>()

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
        val options = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        options.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(options)
    }

    // Hosting

    private fun farm(name: String = "Test"): Long = db.getFarmDao().insertFarm(Farm(name, FarmType.Standard))

    private fun select(farmId: Long) = preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmId).commit()

    private fun show(name: String = "Abigail", farmLine: String = "Test Farm") {
        val deps = VillagersDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { 0 },
            openItem = {},
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                FriendshipEditorScreen(name, deps, onOpenVillager = { opened += it })
            }
        }
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasContentDescription("$name, $farmLine") and isHeading()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Waits until the hearts card reads [value] ("not set", "1 of 10"). */
    private fun waitForHearts(value: String) = compose.waitUntil(WAIT_MS) { heartsValue() == value }

    private fun heartsValue(): String? = compose.onAllNodes(hasTestTag(FriendshipEditorMetric.HEARTS_TAG)).fetchSemanticsNodes()
        .singleOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

    private fun rows(farmId: Long): List<TrackerProgressEntry> = db.getTrackerProgressDao().allRows(farmId)

    private fun storedHearts(farmId: Long): Int? =
        rows(farmId).singleOrNull { it.domain == TrackerDomains.FRIENDSHIP_HEARTS && it.entityId == "Abigail" }?.intValue

    private fun storedDating(farmId: Long): String? =
        rows(farmId).singleOrNull { it.domain == TrackerDomains.FRIENDSHIP_DATING && it.entityId == "Abigail" }?.textValue

    private fun has(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    // iOS FriendshipScreenTests

    /**
     * iOS `testTheRenderedPageComposesTheStepperDatingAndGiftsAndTheyAct`: the hearts card is one stop named "Hearts
     * with Abigail", "not set"; two steps up store 1; the dating switch stores `on`; "Gifts" opens Abigail's detail;
     * nothing is a check-off.
     */
    @Test
    fun theRenderedPageComposesTheStepperDatingAndGifts_andTheyAct() {
        val farmId = farm()
        show()
        waitForHearts("not set")
        compose.onNode(hasContentDescription("Hearts with Abigail") and hasTestTag(FriendshipEditorMetric.HEARTS_TAG)).assertExists()

        plus()
        waitForHearts("0 of 10")
        plus()
        compose.waitUntil(WAIT_MS) { storedHearts(farmId) == 1 && heartsValue() == "1 of 10" }
        assertEquals(1, storedHearts(farmId))

        compose.onNodeWithTag(FriendshipEditorMetric.DATING_TAG).performClick()
        compose.waitUntil(WAIT_MS) { storedDating(farmId) == "on" }
        assertEquals("on", storedDating(farmId))

        compose.onNodeWithTag(FriendshipEditorMetric.GIFTS_TAG).performClick()
        assertEquals(listOf("Abigail"), opened)
        assertTrue("an edit fired a check-off: ${rows(farmId)}", rows(farmId).none { it.completed })
    }

    /** iOS `testTheHeartsStepperAndDatingToggleWriteTheStoreAndNeverACheckOff`: Pierre is not dateable; the spouse is not. */
    @Test
    fun theDatingSwitch_isOfferedOnlyToADateableVillagerWhoIsNotThePartner() {
        val farmId = farm()
        runBlocking { FriendshipProgress(store, farmId) { ProgressScope.HOST }.setSpouse("Abigail") }
        show("Pierre")
        compose.waitUntil(WAIT_MS) { has(FriendshipEditorMetric.HEARTS_TAG) }
        assertFalse(has(FriendshipEditorMetric.DATING_TAG))
        assertTrue(has(FriendshipEditorMetric.GIFTS_TAG))
    }

    /**
     * The partner half of the case above, on screen (ASV-350, backlog 10.3.4, #145): Abigail is dateable, but as the
     * farm's spouse she has no dating switch; once the spouse is cleared the switch appears.
     */
    @Test
    fun theDatingSwitch_isNotOfferedToTheFarmsPartner() {
        val farmId = farm()
        runBlocking { FriendshipProgress(store, farmId) { ProgressScope.HOST }.setSpouse("Abigail") }
        show("Abigail")
        compose.waitUntil(WAIT_MS) { has(FriendshipEditorMetric.HEARTS_TAG) }
        assertFalse(has(FriendshipEditorMetric.DATING_TAG))
        assertTrue(has(FriendshipEditorMetric.GIFTS_TAG))

        runBlocking { FriendshipProgress(store, farmId) { ProgressScope.HOST }.setSpouse(null) }
        compose.waitUntil(WAIT_MS) { has(FriendshipEditorMetric.DATING_TAG) }
    }

    // Ticket criteria

    /** The editor's dating switch writes `friendshipDating/<id>` = `on`, an edit, not a check-off; again clears it. */
    @Test
    fun theDatingSwitch_writesFriendshipDatingOn() {
        val farmId = farm()
        show()
        compose.waitUntil(WAIT_MS) { has(FriendshipEditorMetric.DATING_TAG) }

        compose.onNodeWithTag(FriendshipEditorMetric.DATING_TAG).performClick()

        compose.waitUntil(WAIT_MS) { storedDating(farmId) == "on" }
        assertEquals(
            listOf("${TrackerDomains.FRIENDSHIP_DATING}/Abigail on false"),
            rows(farmId).map { "${it.domain}/${it.entityId} ${it.textValue} ${it.completed}" },
        )

        compose.onNodeWithTag(FriendshipEditorMetric.DATING_TAG).performClick()
        compose.waitUntil(WAIT_MS) { rows(farmId).isEmpty() }
        assertNull(storedDating(farmId))
    }

    /** "Gifts" routes to the villager's detail, by `Villagers.json` name. */
    @Test
    fun theGiftsRow_opensTheVillagersDetail() {
        farm()
        show()
        compose.waitUntil(WAIT_MS) { has(FriendshipEditorMetric.GIFTS_TAG) }

        compose.onNodeWithTag(FriendshipEditorMetric.GIFTS_TAG).performClick()

        assertEquals(listOf("Abigail"), opened)
    }

    // Review notes

    /** Review note 4: two taps on + before the store answers are two steps (not set → 0 → 1), as iOS's stepper. */
    @Test
    fun twoQuickTapsOnPlus_areTwoSteps() {
        val farmId = farm()
        show()
        waitForHearts("not set")

        compose.onNodeWithTag(StardewHeartsStepper.PLUS_TAG, useUnmergedTree = true).performTouchInput {
            click()
            click()
        }

        compose.waitUntil(WAIT_MS) { storedHearts(farmId) == 1 && heartsValue() == "1 of 10" }
        assertEquals(1, storedHearts(farmId))
        assertEquals("1 of 10", heartsValue())
    }

    /**
     * Review note 3: a stepper tap before the store's value has loaded does nothing. [FriendshipEditorEdits] on its own
     * (the screen keeps one per farm): + and the switch write nothing until the first answer; then − steps from it.
     */
    @Test
    fun theStepper_ignoresTapsUntilTheStoresValueHasLoaded() {
        val farmId = farm()
        val abigail = runBlocking { guideData.villagers().rows.single { it.id == "Abigail" } }
        runBlocking { FriendshipProgress(store, farmId) { ProgressScope.HOST }.setHearts(8, "Abigail") }
        val edits = FriendshipEditorEdits(FriendshipEditorModel(abigail, FriendshipProgress(store, farmId) { ProgressScope.HOST }), room.scope(Dispatchers.Unconfined))

        assertFalse(edits.stepHearts(-1))
        assertFalse(edits.stepHearts(+1))
        assertFalse(edits.toggleDating())
        assertNull(edits.shown)

        edits.onStore(FriendshipEditorState(hearts = 8, cap = 10, isDating = false, offersDating = true, villagerName = "Abigail"))
        assertTrue(edits.stepHearts(-1))
        compose.waitUntil(WAIT_MS) { storedHearts(farmId) == 7 }
        assertEquals(7, storedHearts(farmId))
        assertTrue(rows(farmId).none { it.domain == TrackerDomains.FRIENDSHIP_DATING })
    }

    /**
     * Review note 3, on screen: after the current farm switches, the card shows the new farm's hearts before − acts, and
     * − steps from them (8 → 7 on the new farm); the old farm keeps its 2.
     */
    @Test
    fun aFarmSwitch_stepsFromTheNewFarmsHearts_neverTheOldOnes() {
        val first = farm("Test")
        val second = farm("Other")
        runBlocking {
            FriendshipProgress(store, first) { ProgressScope.HOST }.setHearts(2, "Abigail")
            FriendshipProgress(store, second) { ProgressScope.HOST }.setHearts(8, "Abigail")
        }
        select(first)
        show()
        waitForHearts("2 of 10")

        select(second)
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasContentDescription("Abigail, Other Farm") and isHeading()).fetchSemanticsNodes().isNotEmpty()
        }
        waitForHearts("8 of 10")
        minus()

        compose.waitUntil(WAIT_MS) { storedHearts(second) == 7 && heartsValue() == "7 of 10" }
        assertEquals(7, storedHearts(second))
        assertEquals(2, storedHearts(first))
    }

    /** With no farm there is nowhere to write: the page shows the "Gifts" row alone. */
    @Test
    fun noFarm_showsTheGiftsRowAlone() {
        show(farmLine = "Unnamed Farm")
        compose.waitUntil(WAIT_MS) { has(FriendshipEditorMetric.GIFTS_TAG) }
        compose.waitForIdle()
        assertFalse(has(FriendshipEditorMetric.HEARTS_TAG))
        assertFalse(has(FriendshipEditorMetric.DATING_TAG))

        compose.onNodeWithTag(FriendshipEditorMetric.GIFTS_TAG).performClick()
        assertEquals(listOf("Abigail"), opened)
    }

    /** A name the table does not have shows the bar and the message (iOS `makeEditor` returns nil for it). */
    @Test
    fun anUnknownName_saysSo() {
        farm()
        show("Nobody")
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasContentDescription(VillagerDetailStrings.notFound("Nobody"))).fetchSemanticsNodes().isNotEmpty()
        }
        assertFalse(has(FriendshipEditorMetric.GIFTS_TAG))
    }

    private fun plus() = compose.onNodeWithTag(StardewHeartsStepper.PLUS_TAG, useUnmergedTree = true).performClick()

    private fun minus() = compose.onNodeWithTag(StardewHeartsStepper.MINUS_TAG, useUnmergedTree = true).performClick()

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
