package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertTrue
import androidx.compose.runtime.produceState
import com.pickledgames.stardewvalleyguide.villagers.BirthdaysModel
import kotlinx.coroutines.flow.first
import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-172: Birthdays ([BirthdaysScreen]) over the shipped `Villagers.json` and a real [FarmStore]: it opens on the farm's
 * season, the arrows name and step to the neighbouring season (wrapping), a birthday is a button named for its villager
 * that opens them, the rows follow list `birthdays`' sort, and a search with no match shows the no-matches row, whose
 * tap clears the search. Mirrors iOS `BirthdaysCalendarTests` / `BirthdaysDisplayOptionsTests` at `034ccf35`. Tall
 * enough that every row is composed.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h2000dp-xhdpi")
class BirthdaysScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("birthdays-screen-test", Context.MODE_PRIVATE),
        Dispatchers.Unconfined,
    )
    private lateinit var listOptions: ListDisplayOptionsStore
    private val opened = mutableListOf<String>()

    /** Whether the screen is composed; [closeScreen] takes it away first. */
    private var composed by mutableStateOf(true)

    @Before
    fun setUp() {
        context.getSharedPreferences("birthdays-screen-test", Context.MODE_PRIVATE).edit().clear().commit()
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
    }

    /**
     * Waits for the art to finish decoding, then disposes the screen (and its `FarmStore` collectors) before [RoomTestDb]
     * drains Room's thread and closes the database (A15). A face still decoding when the screen goes away leaves
     * [StardewArtCache] busy for the rest of the JVM, and every later screenshot test that waits on it times out
     * (`AppNotIdleException`).
     */
    @After
    fun closeScreen() {
        compose.waitUntil(ART_TIMEOUT_MS) { StardewArtCache.isIdle }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    private fun show() {
        // The art decodes off the main thread (StardewArtCache): waits for idle include it.
        compose.registerIdlingResource(artIdle)
        val deps = VillagersDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { 0 },
            openItem = {},
        )
        setScreen {
            StardewTheme(darkTheme = false, language = "en") {
                BirthdaysScreen(deps, onOpenVillager = { opened += it })
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag(BirthdaysMetric.dayTag(1)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun farmAt(season: Season) = runBlocking {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        farmStore.updateContext(id, FarmContext(season = season, day = 3))
    }

    private fun seasonTitle() = compose.onNodeWithTag(BirthdaysMetric.SEASON_TITLE_TAG)

    /** The list's rows, top to bottom, as TalkBack reads them ("Kent, Spring 4"). */
    private fun rows(): List<String> =
        compose.onAllNodesWithTag(BirthdaysMetric.ROW_TAG).fetchSemanticsNodes().map {
            it.config[SemanticsProperties.ContentDescription].single()
        }

    private fun searchField() = compose.onNode(hasSetTextAction())

    private fun noMatchesRow() = compose.onNodeWithText(StardewComponentStrings.NO_MATCHES)

    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    /** ASV-693 E2: a restore draws the header alone until the birthdays are read again; the scroll comes back with them. */
    @Test
    @Config(qualifiers = "w410dp-h400dp-xhdpi")
    fun theScrollSurvivesARestoreWhoseRowsArriveLate() {
        val loaded = runBlocking { BirthdaysModel.follow(guideData).first() }
        var gate = CompletableDeferred<Unit>().apply { complete(Unit) }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val model by produceState<BirthdaysModel?>(null) {
                gate.await()
                value = loaded
            }
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    Birthdays(model, Season.SPRING, {}, listOptions, {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(6)
        compose.waitForIdle()
        fun top() = rows().map { it to compose.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot.top }
        val before = top()
        assertTrue("no rows", before.isNotEmpty())

        gate = CompletableDeferred()
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertTrue("the rows were not held back", rows().isEmpty())
        compose.runOnIdle { gate.complete(Unit) }
        compose.waitForIdle()

        assertEquals(before, top())
    }

    @Test
    fun opensOnTheFarmsSeason_fallForAFarmInFall() {
        farmAt(Season.FALL)
        show()

        seasonTitle().assert(hasContentDescription("Fall"))
        compose.onNodeWithContentDescription("Fall 13, Abigail's birthday").assertIsDisplayed()
        assertEquals("Penny, Fall 2", rows().first())
    }

    @Test
    fun withNoFarm_opensOnSpring_andTheBarShowsTheFarmLine() {
        show()

        seasonTitle().assert(hasContentDescription("Spring"))
        compose.onNodeWithContentDescription("${BirthdaysStrings.TITLE}, Unnamed Farm").assertIsDisplayed()
        searchField().assert(hasContentDescription(BirthdaysStrings.SEARCH_PLACEHOLDER))
    }

    @Test
    fun theLeftArrowFromSpring_namesWinter_andShowsWinter_andTheRightArrowWrapsBack() {
        farmAt(Season.SPRING)
        show()

        val previous = compose.onNodeWithTag(BirthdaysMetric.PREVIOUS_TAG)
        previous.assert(hasContentDescription(BirthdaysStrings.PREVIOUS_SEASON) and hasStateDescription("Winter") and isButton)
        compose.onNodeWithTag(BirthdaysMetric.NEXT_TAG).assert(hasStateDescription("Summer"))

        previous.performClick()
        compose.waitForIdle()

        seasonTitle().assert(hasContentDescription("Winter"))
        compose.onNodeWithContentDescription("Winter 1, Krobus's birthday").assertIsDisplayed()
        assertEquals("Krobus, Winter 1", rows().first())
        // From Winter: Previous names Fall, Next wraps to Spring.
        previous.assert(hasStateDescription("Fall"))
        compose.onNodeWithTag(BirthdaysMetric.NEXT_TAG).assert(hasStateDescription("Spring")).performClick()
        compose.waitForIdle()
        seasonTitle().assert(hasContentDescription("Spring"))
    }

    @Test
    fun aBirthdaysContentDescription_namesTheVillager_andATapOpensThem_whileAPlainDayIsNotAButton() {
        show()

        val kent = compose.onNodeWithTag(BirthdaysMetric.dayTag(4))
        kent.assert(hasContentDescription("Spring 4, Kent's birthday") and isButton)
        compose.onNodeWithTag(BirthdaysMetric.dayTag(5))
            .assert(hasContentDescription("Spring 5"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))

        kent.performClick()
        compose.onNodeWithContentDescription("Haley, Spring 14").performClick()

        assertEquals(listOf("Kent", "Haley"), opened)
    }

    /** ASV-689 (BACKLOG 15.28): a sideways swipe across a birthday row is not a tap. */
    @Test
    fun aSwipeOnABirthdayRow_opensNoVillager() {
        show()

        compose.onNodeWithContentDescription("Kent, Spring 4").performScrollTo().performTouchInput {
            down(center)
            moveBy(Offset(width * 0.25f, 0f))
            up()
        }
        compose.waitForIdle()

        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun theRows_areTheSeasonsBirthdays_inGameByDay() {
        show()
        assertEquals(
            listOf(
                "Kent, Spring 4", "Lewis, Spring 7", "Vincent, Spring 10", "Haley, Spring 14",
                "Pam, Spring 18", "Shane, Spring 20", "Pierre, Spring 26", "Emily, Spring 27",
            ),
            rows(),
        )
    }

    @Test
    fun aToZSavedForListBirthdays_sortsTheRowsByName() {
        listOptions.save(listOptions.options(BirthdaysMetric.LIST_ID).copy(sort = ListSort.ALPHABETICAL), BirthdaysMetric.LIST_ID)
        show()

        assertEquals(
            listOf("Emily", "Haley", "Kent", "Lewis", "Pam", "Pierre", "Shane", "Vincent"),
            rows().map { it.substringBefore(",") },
        )
    }

    @Test
    fun aSearchWithNoMatch_showsTheNoMatchesRow_andItsTapClearsTheSearch_keepingTheSeason() {
        show()
        compose.onNodeWithTag(BirthdaysMetric.NEXT_TAG).performClick()
        compose.waitForIdle()

        searchField().performTextInput("zzzz")
        compose.waitForIdle()
        assertEquals(emptyList<String>(), rows())
        noMatchesRow().assertIsDisplayed()
        // The calendar is never filtered.
        compose.onNodeWithContentDescription("Summer 13, Alex's birthday").assertIsDisplayed()

        noMatchesRow().performClick()
        compose.waitForIdle()

        assertEquals("", searchField().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        noMatchesRow().assertDoesNotExist()
        seasonTitle().assert(hasContentDescription("Summer"))
        assertEquals("Jas, Summer 4", rows().first())
    }

    @Test
    fun aSearch_narrowsTheRowsByName() {
        show()

        searchField().performTextInput("ha")
        compose.waitForIdle()

        assertEquals(listOf("Haley, Spring 14", "Shane, Spring 20"), rows())
    }

    private companion object {
        const val ART_TIMEOUT_MS = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
