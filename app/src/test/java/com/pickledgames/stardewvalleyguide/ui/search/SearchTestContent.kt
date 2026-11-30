package com.pickledgames.stardewvalleyguide.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.CoreSearchEntities
import com.pickledgames.stardewvalleyguide.search.SearchEngine
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import kotlinx.coroutines.runBlocking

/** The shipped tables' search content, read once for every test in a run. */
internal object SearchTestContent {
    val guideData by lazy { GuideDataTestFiles.guideData() }

    val engine: SearchEngine by lazy {
        runBlocking {
            val content = CoreSearchEntities(guideData)
            SearchEngine(content.searchEntities(), content.synonyms())
        }
    }

    /** Item id -> `spriteKey`, as the host's sprite lookup gives it. */
    private val spriteKeys: Map<String, String> by lazy {
        runBlocking { guideData.items().rows.mapNotNull { row -> row.spriteKey?.let { row.id to it } }.toMap() }
    }

    /** iOS AppShell's list `sprite`: the item's sprite by id, else the asset named after the row. */
    fun sprite(itemId: String?, title: String): String? = if (itemId != null) spriteKeys[itemId] else title

    fun state(query: String): SearchState {
        val results = engine.search(query)
        return if (results.isEmpty) SearchState.NoMatch(query) else SearchState.Results(results)
    }
}

/** The field over its results on the backdrop, laid out as a hub's search slot lays them out. */
@Composable
internal fun SearchScreenForTest(
    query: String,
    state: SearchState,
    onQueryChange: (String) -> Unit = {},
    onFocused: () -> Unit = {},
    onOpen: (SearchEntity) -> Unit = {},
) {
    StardewBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            GlobalSearchField(
                query = query,
                onQueryChange = onQueryChange,
                onFocused = onFocused,
                modifier = Modifier.padding(start = StardewSpace.m, end = StardewSpace.m, top = StardewSpace.s, bottom = StardewSpace.s),
            )
            SearchResults(state, onOpen = onOpen, sprite = SearchTestContent::sprite)
        }
    }
}
