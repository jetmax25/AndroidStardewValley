package com.pickledgames.stardewvalleyguide.ui.today

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.today.TodayBirthday
import com.pickledgames.stardewvalleyguide.today.TodayForageRow
import com.pickledgames.stardewvalleyguide.today.TodayGift
import com.pickledgames.stardewvalleyguide.today.TodayItemRef
import com.pickledgames.stardewvalleyguide.today.TodaySnapshot
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Today's screen over fixed states (ASV-134): its actions, the Forage toggle's TalkBack value, and the loading rule. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class TodayScreenTest {

    /** Outermost, for the one case that builds Today over a database (ASV-346); the others never open it. */
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<String>()
    private var nextDays = 0
    private val toggled = mutableListOf<String>()

    private fun show(initial: TodayUiState): () -> TodayUiState {
        var state by mutableStateOf(initial)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                TodayContent(
                    state = state,
                    onNextDay = { nextDays++ },
                    onOpenVillager = { opened += "villager:$it" },
                    onOpenItem = { opened += "item:$it" },
                    onOpenCrops = { opened += "crops" },
                    onOpenFishing = { opened += "fishing" },
                    onToggleForageExpanded = { state = state.copy(isForageExpanded = !state.isForageExpanded) },
                    onToggleForage = { toggled += it },
                )
            }
        }
        return { state }
    }

    @Test
    fun nextDayCallsTheActionOnce() {
        show(loaded())
        compose.onNodeWithText(TodayStrings.NEXT_DAY).assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(1, nextDays)
    }

    @Test
    fun nextDayIsDisabledWhileOneRuns() {
        show(loaded().copy(isAdvancing = true))
        compose.onNodeWithText(TodayStrings.NEXT_DAY).assertIsNotEnabled().performClick()
        assertEquals(0, nextDays)
    }

    @Test
    fun forageRowTogglesAndReadsItsValue() {
        val state = show(loaded())
        val forage = compose.onNodeWithTag(TodayTags.FORAGE)
        forage.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, TodayStrings.COLLAPSED))
        compose.onNodeWithTag(TodayTags.forageItem(DAFFODIL)).assertDoesNotExist()

        forage.performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(true, state().isForageExpanded)
        forage.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, TodayStrings.EXPANDED))
        compose.onNodeWithTag(TodayTags.forageItem(DAFFODIL)).assertExists()

        forage.performClick()
        compose.waitForIdle()
        assertEquals(false, state().isForageExpanded)
        forage.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, TodayStrings.COLLAPSED))
        compose.onNodeWithTag(TodayTags.forageItem(DAFFODIL)).assertDoesNotExist()
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun forageBoxTogglesWithoutOpening() {
        show(loaded().copy(isForageExpanded = true))
        // The box is the row's first child: the row's side padding, then a 44 dp box.
        val boxCentre = (StardewSpace.xs + 22.dp)
        compose.onNodeWithTag(TodayTags.forageItem(DAFFODIL)).performScrollTo().performTouchInput {
            click(Offset(boxCentre.toPx(), centerY))
        }
        compose.waitForIdle()
        assertEquals(listOf(DAFFODIL), toggled)
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun forageRowBodyOpensItsItem() {
        show(loaded().copy(isForageExpanded = true))
        compose.onNodeWithTag(TodayTags.forageItem(DAFFODIL)).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("item:$DAFFODIL"), opened)
        assertEquals(emptyList<String>(), toggled)
    }

    @Test
    fun villagerRowOpensTheVillager() {
        show(loaded())
        compose.onNodeWithTag(TodayTags.birthday("Alex")).performClick()
        compose.onNodeWithTag(TodayTags.gift("(O)201")).performClick()
        compose.onNodeWithContentDescription("${TodayStrings.CROPS}, 8").performScrollTo().performClick()
        compose.onNodeWithContentDescription("${TodayStrings.FISH}, 20").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("villager:Alex", "item:(O)201", "crops", "fishing"), opened)
    }

    @Test
    fun giftRowsSayWhetherTheyAreInSeason() {
        show(loaded())
        compose.onNodeWithContentDescription("Complete Breakfast, Alex loves it · in season").assertExists()
        compose.onNodeWithContentDescription("Salmon Dinner, Alex loves it").assertExists()
    }

    /** The view model's first state, before the farm emits: a blank date, no snapshot, no load running. */
    @Test
    fun beforeTheFarmEmitsBirthdaysShowLoading() {
        show(TodayUiState())
        compose.onNodeWithTag(TodayTags.LOADING).assertExists()
        compose.onNodeWithTag(TodayTags.NO_BIRTHDAYS).assertDoesNotExist()
        compose.onNodeWithTag(TodayTags.DATE).assertDoesNotExist()
        compose.onNodeWithText(TodayStrings.NEXT_DAY).assertIsNotEnabled()
    }

    @Test
    fun aLoadedDayWithNobodyShowsNoBirthdays() {
        show(loaded().copy(birthdayRows = emptyList(), birthdays = emptyList()))
        compose.onNodeWithTag(TodayTags.NO_BIRTHDAYS).assertExists()
        compose.onNodeWithTag(TodayTags.LOADING).assertDoesNotExist()
    }

    @Test
    fun aDayThatFailedSaysSo() {
        show(loaded().copy(snapshot = null, birthdayRows = emptyList(), dayFailed = true))
        compose.onNodeWithContentDescription(TodayStrings.LOAD_FAILED).assertExists()
        compose.onNodeWithTag(TodayTags.NO_BIRTHDAYS).assertDoesNotExist()
    }

    /** PR #82 review: each failure row has its own tag. */
    @Test
    fun birthdaysAndInSeasonFailuresHaveTheirOwnTags() {
        show(loaded().copy(snapshot = null, birthdayRows = emptyList(), dayFailed = true, inSeasonFailed = true, inSeasonLoaded = false))
        compose.onNodeWithTag(TodayTags.BIRTHDAYS_LOAD_FAILED).assertExists()
        compose.onNodeWithTag(TodayTags.IN_SEASON_LOAD_FAILED).assertExists()
    }

    @Test
    fun onlyTheDayFailingTagsBirthdaysOnly() {
        show(loaded().copy(snapshot = null, birthdayRows = emptyList(), dayFailed = true))
        compose.onNodeWithTag(TodayTags.BIRTHDAYS_LOAD_FAILED).assertExists()
        compose.onNodeWithTag(TodayTags.IN_SEASON_LOAD_FAILED).assertDoesNotExist()
    }

    /** PR #82 review: no count is drawn before the in-season tables are read. */
    @Test
    fun countsAreHiddenUntilInSeasonLoads() {
        show(loaded().copy(inSeasonLoaded = false))
        compose.onNodeWithContentDescription(TodayStrings.CROPS).assertExists()
        compose.onNodeWithContentDescription(TodayStrings.FISH).assertExists()
        compose.onNodeWithTag(TodayTags.FORAGE).assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(TodayStrings.FORAGE)))
        compose.onNodeWithContentDescription("${TodayStrings.CROPS}, 8").assertDoesNotExist()
    }

    @Test
    fun countsShowOnceInSeasonLoads() {
        show(loaded())
        compose.onNodeWithContentDescription("${TodayStrings.CROPS}, 8").assertExists()
        compose.onNodeWithTag(TodayTags.FORAGE).assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("${TodayStrings.FORAGE}, 2")))
    }

    /**
     * ASV-346: the shell's first open. Today's view model is built in that first composition and its farm has not
     * emitted yet (its state's name is blank), but the shell read the farm name before its first frame, so Today's bar
     * shows the farm line in its first composed frame. On the old code (TodayRoute not passing the shell's name) the
     * bar reads just "Today" in that frame and the line appears a frame later.
     */
    @Test
    fun onTheShellsFirstOpen_theBarShowsTheFarmLine_inItsFirstFrame() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val preferences = context.getSharedPreferences("today-screen-test", Context.MODE_PRIVATE)
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        val sunny = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, sunny).commit()
        todayPreferences(context).edit().clear().commit()
        val composer = FeedbackComposer(
            object : FeedbackEnvironment {
                override fun startActivity(intent: Intent) = Unit
                override fun copyToClipboard(text: String) = Unit
            },
        ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
        val environment = ShellEnvironment(GuideDataTestFiles.guideData(), store, composer, MutableStateFlow("Sunny Farm"))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val navigator = ShellNavigator(rememberNavController())
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    TodayRoute(navigator)
                }
            }
        }
        compose.onNodeWithContentDescription("${TodayStrings.TODAY}, Sunny Farm").assertExists()
        compose.onNodeWithContentDescription(TodayStrings.TODAY).assertDoesNotExist()
    }

    private fun loaded(): TodayUiState {
        val date = FarmDate.of(FarmContext(day = 13, season = Season.SUMMER))
        val alex = TodayBirthday(
            villagerId = "Alex",
            name = "Alex",
            lovedGifts = listOf(
                TodayGift(TodayItemRef("(O)201", "Complete Breakfast"), inSeason = true),
                TodayGift(TodayItemRef("(O)212", "Salmon Dinner"), inSeason = false),
            ),
            canGiftToday = true,
        )
        return TodayUiState(
            farmName = "Hazel Farm",
            dateText = TodayStrings.dateText(date),
            birthdays = listOf("Alex"),
            birthdayRows = listOf(alex),
            cropCount = 8,
            fishCount = 20,
            inSeasonLoaded = true,
            forage = listOf(TodayForageRow(DAFFODIL, "Daffodil", isDone = false), TodayForageRow("(O)16", "Wild Horseradish")),
            snapshot = TodaySnapshot(date, 900, emptyList()),
        )
    }

    private companion object {
        const val DAFFODIL = "(O)18"
    }
}
