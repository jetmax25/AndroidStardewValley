package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.villagers.VillagerRomanceFilter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-168: the Villagers grid ([VillagersGrid]) over the shipped `Villagers.json` (34 villagers, 12 of them
 * marriageable): Romance as the one pill row, Sort in the sheet, the search, the no-matches row's way out, and a
 * tap opening the villager drawn there. Tall enough that every tile is composed. Mirrors iOS
 * `VillagersDisplayOptionsTests` at `034ccf35`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h2400dp-xhdpi")
class VillagersGridScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val rows: List<VillagerRow> = runBlocking { GuideDataTestFiles.guideData().villagers().rows }
    private lateinit var preferences: SharedPreferences
    private lateinit var store: ListDisplayOptionsStore
    private val opened = mutableListOf<String>()

    /** Bumped to recreate the screen: a new composition reads the store again, as a new screen does. */
    private var generation by mutableIntStateOf(0)

    @Before
    fun setUp() {
        preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = ListDisplayOptionsStore(preferences)
    }

    private fun show(villagers: List<VillagerRow> = rows) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                key(generation) {
                    VillagersGrid(villagers, store, onOpenVillager = { opened += it })
                }
            }
        }
        compose.waitForIdle()
    }

    /** The tiles' names, top to bottom, left to right. */
    private fun tiles(): List<String> =
        compose.onAllNodesWithTag(VillagersGridMetric.TILE_TAG).fetchSemanticsNodes().map {
            it.config[SemanticsProperties.ContentDescription].single()
        }

    /** An inline pill of the header (never the sheet's), by its words. */
    private fun pill(words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
            hasAnyAncestor(hasContentDescription(VillagersGridStrings.ROMANCE)),
    )

    private fun searchField() = compose.onNode(hasSetTextAction())

    private fun noMatchesRow() = compose.onNodeWithText(StardewComponentStrings.NO_MATCHES)

    @Test
    fun aNewList_showsAll34Villagers_inGameOrder_withRomanceAllAsTheOnePillRow() {
        show()

        val tiles = tiles()
        assertEquals(34, tiles.size)
        assertEquals(rows.map { it.name }.toSet(), tiles.toSet())
        // In-game order is the birthday calendar: Kent (Spring 4) first, as iOS.
        assertEquals("Kent", tiles.first())
        pill("All").assertIsSelected()
        pill("Romanceable").assertIsNotSelected()
        // Romance is a pill row, so it never counts: the button reads plain "Sort & filter".
        assertNull(
            compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.StateDescription),
        )
        searchField().assert(hasContentDescription(VillagersGridStrings.SEARCH_PLACEHOLDER))
    }

    @Test
    fun romanceable_shows12_savesTheChoice_andSurvivesRecreatingTheScreen() {
        show()

        pill("Romanceable").performClick()
        compose.waitForIdle()

        assertEquals(12, tiles().size)
        assertEquals(rows.filter { it.marriageable }.map { it.name }.toSet(), tiles().toSet())
        assertEquals("romanceable", store.options(VillagersGridMetric.LIST_ID).extras[VillagerRomanceFilter.EXTRA_KEY])

        compose.runOnIdle { generation++ }
        compose.waitForIdle()

        assertEquals(12, tiles().size)
        pill("Romanceable").assertIsSelected()

        pill("All").performClick()
        compose.waitForIdle()
        assertEquals(34, tiles().size)
        assertEquals("all", store.options(VillagersGridMetric.LIST_ID).extras[VillagerRomanceFilter.EXTRA_KEY])
    }

    @Test
    fun aRomanceChoiceSavedBefore_showsAsTheSelectedPill() {
        preferences.edit()
            .putString(VillagersGridMetric.LIST_ID, """{"sort":"alphabetical","showCompleted":true,"extras":{"romance":"romanceable"}}""")
            .commit()
        show()

        pill("Romanceable").assertIsSelected()
        assertEquals(listOf("Abigail", "Alex", "Elliott"), tiles().take(3))
        assertEquals(12, tiles().size)
    }

    @Test
    fun searchAbi_showsAbigailOnly() {
        show()

        searchField().performTextInput("abi")
        compose.waitForIdle()

        assertEquals(listOf("Abigail"), tiles())
    }

    @Test
    fun aSearchWithNoMatch_showsTheNoMatchesRow_andItsTapClearsTheSearch() {
        show()

        searchField().performTextInput("zzzz")
        compose.waitForIdle()
        assertEquals(emptyList<String>(), tiles())
        noMatchesRow().assertIsDisplayed()

        noMatchesRow().performClick()
        compose.waitForIdle()

        assertEquals("", searchField().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertEquals(34, tiles().size)
        noMatchesRow().assertDoesNotExist()
    }

    @Test
    fun noMatchesWithAnEmptyField_setsRomanceBackToAll() {
        val noSpouses = rows.filterNot { it.marriageable }
        show(noSpouses)
        pill("Romanceable").performClick()
        compose.waitForIdle()
        noMatchesRow().assertIsDisplayed()

        noMatchesRow().performClick()
        compose.waitForIdle()

        assertNull(store.options(VillagersGridMetric.LIST_ID).extras[VillagerRomanceFilter.EXTRA_KEY])
        assertEquals(noSpouses.size, tiles().size)
        pill("All").assertIsSelected()
    }

    @Test
    fun sortIsInTheSheet_andAToZPutsAbigailFirst_countingOne() {
        show()

        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).performClick()
        compose.waitForIdle()
        val sheet = hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG))
        // The sheet holds Sort only: Romance is the pill row.
        compose.onNode(hasContentDescription(ListDisplayOptionsMenu.ALPHABETICAL_TITLE) and sheet).performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(ListSort.ALPHABETICAL, store.options(VillagersGridMetric.LIST_ID).sort)
        assertEquals(
            "1",
            compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.StateDescription),
        )
        assertEquals(0, compose.onAllNodes(hasContentDescription("Romanceable") and sheet).fetchSemanticsNodes().size)
        assertEquals("Abigail", tiles().first())
    }

    @Test
    fun aTileIsOneButtonNamedByItsVillager_andATapOpensTheVillagerDrawnThere() {
        show()
        pill("Romanceable").performClick()
        compose.waitForIdle()
        val first = tiles().first()

        compose.onAllNodesWithTag(VillagersGridMetric.TILE_TAG)[0]
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()

        assertEquals(listOf(first), opened)
    }

    @Test
    fun everyVillager_hasItsQuickInfoArt() {
        for (row in rows) {
            assertNotNull(row.name, SpriteResolver.find(context, VillagersGridMetric.quickInfoArt(row.name)))
        }
    }
}
