package com.pickledgames.stardewvalleyguide.ui.search

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.SearchState
import com.pickledgames.stardewvalleyguide.search.SearchStrings
import com.pickledgames.stardewvalleyguide.search.SearchViewModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The search results screen and the global field (ASV-142), against iOS `SearchResultsViewController` and
 * `SearchFeatureFactory` at `034ccf35`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SearchResultsTest {

    @get:Rule
    val compose = createComposeRule()

    /** iOS `SearchResultsViewController.title(of:)` (`SearchResultsViewController.swift:152-172`), in `GDSearchKind` order. */
    @Test
    fun kindTitlesAreTheIosList() {
        val ios = listOf(
            "Items", "Villagers", "Bundles", "Recipes", "Museum", "Monsters", "Festivals", "Machines", "Animals",
            "Crafting", "Buildings & upgrades", "Quests", "Secret notes", "Skills", "Shops", "Achievements",
            "Heart events",
        )
        assertEquals(17, SearchKind.entries.size)
        assertEquals(ios, SearchKind.entries.map(SearchStrings::title))
    }

    /** iOS `singular(of:)` (`SearchResultsViewController.swift:174-194`). */
    @Test
    fun kindSingularsAreTheIosList() {
        val ios = listOf(
            "Item", "Villager", "Bundle", "Recipe", "Museum", "Monster", "Festival", "Machine", "Animal",
            "Crafting recipe", "Building or upgrade", "Quest", "Secret note", "Skill", "Shop", "Achievement",
            "Heart event",
        )
        assertEquals(ios, SearchKind.entries.map(SearchStrings::singular))
    }

    @Test
    fun pufferfishRowReadsTitleSubtitleAndKind() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                SearchResults(SearchTestContent.state("pufferfish"), onOpen = {})
            }
        }
        compose.onNodeWithContentDescription("Pufferfish, Fish, Item").assertExists()
    }

    @Test
    fun aRowWithoutSubtitleReadsTitleAndKind() {
        val entity = SearchEntity("villager:Abigail", SearchKind.VILLAGER, "Abigail", null, emptyList(), null)
        assertEquals("Abigail, Villager", SearchStrings.rowLabel(entity))
    }

    @Test
    fun aRowIsOneButtonThatOpensItsEntity() {
        val opened = mutableListOf<String>()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                SearchResults(SearchTestContent.state("pufferfish"), onOpen = { opened += it.id })
            }
        }
        val row = compose.onNodeWithContentDescription("Pufferfish, Fish, Item")
        assertEquals(
            androidx.compose.ui.semantics.Role.Button,
            row.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role),
        )
        row.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("item:(O)128", opened.single())
    }

    @Test
    fun eachKindHasItsPluralPlank() {
        val state = SearchTestContent.state("pufferfish") as SearchState.Results
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { SearchResults(state, onOpen = {}) }
        }
        state.results.groups.forEach { compose.onNodeWithContentDescription(SearchStrings.title(it.kind)).assertExists() }
    }

    @Test
    fun promptAndNoMatchSayTheIosMessages() {
        var state by mutableStateOf<SearchState>(SearchState.Prompt)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { SearchResults(state, onOpen = {}) }
        }
        compose.onNodeWithContentDescription("Search the guide. Find items, villagers, bundles, recipes and museum entries.")
            .assertExists()
        state = SearchState.NoMatch("zzqq")
        compose.onNodeWithContentDescription("No results for “zzqq”. Check the spelling, or try fewer letters.")
            .assertExists()
    }

    @Test
    fun clearShowsOnlyWithTextAndEmptiesIt() {
        var query = ""
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                var text by remember { mutableStateOf("") }
                GlobalSearchField(text, onQueryChange = { text = it; query = it }, onFocused = {})
            }
        }
        compose.onAllNodesWithContentDescription(SearchStrings.CLEAR_SEARCH).assertCountEquals(0)
        compose.onNode(hasSetTextAction()).performTextInput("puffer")
        assertEquals("puffer", query)
        compose.onNodeWithContentDescription(SearchStrings.CLEAR_SEARCH).performClick()
        assertEquals("", query)
        compose.onAllNodesWithContentDescription(SearchStrings.CLEAR_SEARCH).assertCountEquals(0)
        compose.onNodeWithText(SearchStrings.PLACEHOLDER).assertExists()
    }

    @Test
    fun takingFocusPreparesAndTheFieldHasThePlaceholder() {
        var focused = 0
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                GlobalSearchField("", onQueryChange = {}, onFocused = { focused += 1 })
            }
        }
        compose.onNodeWithText(SearchStrings.PLACEHOLDER).assertExists()
        compose.onNode(hasSetTextAction()).requestFocus()
        compose.waitForIdle()
        assertEquals(1, focused)
    }

    @Test
    fun theViewModelDrivesTheScreen() {
        val viewModel = SearchViewModel(SearchTestContent.guideData)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                var text by remember { mutableStateOf("") }
                val state by viewModel.state.collectAsState()
                SearchScreenForTest(text, state, onQueryChange = { text = it; viewModel.update(it) })
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("pufferfish")
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription("Pufferfish, Fish, Item").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(SearchStrings.CLEAR_SEARCH).performClick()
        compose.waitForIdle()
        assertTrue(viewModel.state.value is SearchState.Prompt)
    }
}
