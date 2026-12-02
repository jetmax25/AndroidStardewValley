package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.Choice
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.Companion.COMPLETED_SECTION_KEY
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.Section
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
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-177: the Sort & filter sheet (iOS `StardewFilterSheet`), opened from `StardewSortAndFilterButton(menu)`. A pill
 * in the sheet saves a saved list's entry and writes nothing in session mode; the button counts sheet sections off
 * their default; the sheet is pills only, with no Done or close button and no switch.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w420dp-h1400dp-xhdpi")
class StardewFilterSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var preferences: SharedPreferences
    private lateinit var store: ListDisplayOptionsStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = ListDisplayOptionsStore(preferences)
    }

    private fun romanceSection(menu: ListDisplayOptionsMenu): Section {
        val romanceable = menu.options.value.extras["romance"] == "romanceable"
        return Section(
            title = "Romance",
            choices = listOf(
                Choice("All", isOn = !romanceable, isDefault = true) { menu.update { it.withExtra("romance", null) } },
                Choice("Romanceable", isOn = romanceable) { menu.update { it.withExtra("romance", "romanceable") } },
            ),
        )
    }

    private fun savedMenu() = ListDisplayOptionsMenu.saved(
        listId = LIST_ID,
        store = store,
        extraSections = { listOf(romanceSection(it)) },
    )

    private fun show(menu: ListDisplayOptionsMenu, pills: List<String> = emptyList()) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewSortAndFilterButton(menu, pills = pills)
            }
        }
    }

    private fun openSheet() {
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).performClick()
        compose.waitForIdle()
        compose.onNode(hasTestTag(StardewFilterSheetMetric.TEST_TAG)).assertIsDisplayed()
    }

    /** A pill of the open sheet, by the words it shows. */
    private fun sheetPill(words: String) =
        compose.onNode(hasContentDescription(words) and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)))

    private fun badge(): String? =
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun savedList_choosingAPillInTheSheet_savesTheEntry() {
        val menu = savedMenu()
        show(menu)
        openSheet()
        assertNull(preferences.getString(LIST_ID, null))

        sheetPill(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).performScrollTo().performClick()
        compose.waitForIdle()

        assertFalse(store.options(LIST_ID).showCompleted)
        sheetPill(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).assertIsSelected()
        sheetPill(ListDisplayOptionsMenu.SHOW_COMPLETED_TITLE).assertIsNotSelected()

        sheetPill("Romanceable").performScrollTo().performClick()
        sheetPill(ListDisplayOptionsMenu.ALPHABETICAL_TITLE).performScrollTo().performClick()
        compose.waitForIdle()
        val saved = store.options(LIST_ID)
        assertEquals(ListSort.ALPHABETICAL, saved.sort)
        assertEquals("romanceable", saved.extras["romance"])
        assertEquals(saved, menu.options.value)
    }

    @Test
    fun sessionOnly_choosingAPillInTheSheet_changesTheOptionsAndWritesNothing() {
        val menu = ListDisplayOptionsMenu.sessionOnly(extraSections = { listOf(romanceSection(it)) })
        show(menu)
        openSheet()

        sheetPill(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).performScrollTo().performClick()
        sheetPill("Romanceable").performScrollTo().performClick()
        compose.waitForIdle()

        assertFalse(menu.options.value.showCompleted)
        assertEquals("romanceable", menu.options.value.extras["romance"])
        sheetPill(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).assertIsSelected()
        assertTrue(preferences.all.isEmpty())
    }

    @Test
    fun badge_countsSheetSectionsOffTheirDefault() {
        val menu = savedMenu()
        show(menu)
        assertNull(badge())

        openSheet()
        sheetPill(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).performScrollTo().performClick()
        sheetPill("Romanceable").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("2", badge())

        // Back to the default: that section no longer counts.
        sheetPill("All").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("1", badge())
    }

    @Test
    fun badge_neverCountsAPillRow() {
        val menu = savedMenu()
        menu.update { it.copy(showCompleted = false) }
        show(menu, pills = listOf(COMPLETED_SECTION_KEY))
        // "Completed" is off its default but shown inline, so the sheet has nothing changed.
        assertNull(badge())

        openSheet()
        // The sheet holds Sort and Romance only.
        sheetPill(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).assertDoesNotExist()
        sheetPill("Romanceable").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("1", badge())
    }

    @Test
    fun sheet_isPillsUnderHeadings_withNoDoneButtonNoSwitchAndTheMenusWords() {
        show(savedMenu())
        openSheet()
        val inSheet = hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG))

        // One heading per section: Sort, Completed, Romance.
        compose.onAllNodes(isHeading() and inSheet).assertCountEquals(3)
        listOf(ListDisplayOptionsMenu.SORT_TITLE, ListDisplayOptionsMenu.COMPLETED_TITLE, "Romance").forEach {
            compose.onNode(isHeading() and hasText(it) and inSheet).assertExists()
        }

        // Every control in the sheet is a pill: a button with a selected state. No switch, no Done or close.
        val controls = compose.onAllNodes(hasClickAction() and inSheet).fetchSemanticsNodes()
        assertEquals(6, controls.size)
        controls.forEach { node ->
            assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
            assertTrue(node.config.getOrNull(SemanticsProperties.Selected) != null)
        }
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).assertCountEquals(0)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)).assertCountEquals(0)
        listOf("Done", "Close", "Cancel").forEach {
            compose.onAllNodes(hasText(it) or hasContentDescription(it)).assertCountEquals(0)
        }

        // The menu's words, not the pill row's: "Hide completed", never "Missing".
        sheetPill(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).assert(hasClickAction())
        compose.onAllNodesWithContentDescription(ListDisplayOptionsMenu.MISSING_PILL_TITLE).assertCountEquals(0)
        sheetPill(ListDisplayOptionsMenu.InGameSort.STANDARD.title).assertExists()
    }

    /**
     * ASV-331: with the sheet open, a session-only filter the feature keeps outside the menu (Crafting's "Learned only"
     * shape) changes in the model, which calls `menu.refresh()`: the sheet's section and the count redraw at once,
     * though no saved option changed. Before the signal the sheet redrew on the saved options only.
     */
    @Test
    fun openSheet_redrawsAtOnce_whenTheModelChangesASessionFilter() {
        var learnedOnly = false
        val menu = ListDisplayOptionsMenu.saved(
            listId = LIST_ID,
            store = store,
            extraSections = { menu ->
                listOf(
                    Section(
                        title = "Learned",
                        choices = listOf(
                            Choice("Any", isOn = !learnedOnly, isDefault = true) { learnedOnly = false; menu.refresh() },
                            Choice("Learned only", isOn = learnedOnly) { learnedOnly = true; menu.refresh() },
                        ),
                    ),
                )
            },
        )
        show(menu)
        openSheet()
        sheetPill("Any").performScrollTo().assertIsSelected()
        sheetPill("Learned only").assertIsNotSelected()

        // The model changes the filter (not a tap in the sheet), then signals.
        compose.runOnIdle {
            learnedOnly = true
            menu.refresh()
        }
        compose.waitForIdle()

        sheetPill("Learned only").performScrollTo().assertIsSelected()
        sheetPill("Any").assertIsNotSelected()
        assertEquals("1", badge())
        assertNull("a session filter writes nothing", preferences.getString(LIST_ID, null))
    }

    private companion object {
        const val LIST_ID = "villagers"
    }
}
