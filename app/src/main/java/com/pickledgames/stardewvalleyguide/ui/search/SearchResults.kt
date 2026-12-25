package com.pickledgames.stardewvalleyguide.ui.search

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.SearchState
import com.pickledgames.stardewvalleyguide.search.SearchStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewMessage
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble
import com.pickledgames.stardewvalleyguide.ui.design.closesKeyboardOnDrag
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.villagers.ProvideVillagerArt
import com.pickledgames.stardewvalleyguide.ui.villagers.rememberVillagerArt

/**
 * The results under the global search field for a [SearchState]: the prompt before anything is typed, the
 * no-match message, or a `sign` plank per kind (its plural, sticking to the top while its rows scroll) over a
 * glass row per result. It sits on the host's backdrop; the field is [GlobalSearchField].
 *
 * Every row draws the art frame, blank when there is no art, so the titles line up: [sprite] names the art
 * (an iOS asset name or `spriteKey`) for an entity's item id and title, or null for the blank frame. iOS
 * passes the item's sprite by id, and with no id the asset named after the title (a villager's portrait, a
 * bundle's picture); a villager result with no portrait (a content pack's villager) draws the initials avatar instead
 * (ASV-410, iOS `villagerAwareSprite`). Each row has the arrow, since every result opens a screen ([onOpen]), and reads
 * "title, subtitle, kind" to TalkBack. New results put the list back at its top; a drag hides the keyboard.
 *
 * iOS source (at `034ccf35`): `Packages/SearchFeature/Sources/SearchFeature/SearchResultsViewController.swift`.
 */
@Composable
fun SearchResults(
    state: SearchState,
    onOpen: (SearchEntity) -> Unit,
    modifier: Modifier = Modifier,
    sprite: (itemId: String?, title: String) -> String? = { _, _ -> null },
    contentPadding: PaddingValues = PaddingValues(),
) {
    when (state) {
        SearchState.Prompt -> Message(SearchStrings.PROMPT, SearchStrings.PROMPT_DETAIL, modifier, contentPadding)
        is SearchState.NoMatch ->
            Message(SearchStrings.noResults(state.query), SearchStrings.NO_MATCH_DETAIL, modifier, contentPadding)
        is SearchState.Results -> ResultList(state, onOpen, sprite, modifier, contentPadding)
    }
}

/** The results' tags. */
internal object SearchResultsTags {
    /** The prompt or "No results" message, in the list's place. */
    const val MESSAGE = "search.message"
}

/** iOS `contentUnavailableConfiguration` (`stardewMessage`): centred in the list's place. */
@Composable
private fun Message(title: String, detail: String, modifier: Modifier, contentPadding: PaddingValues) {
    // Nothing to scroll, but iOS draws the message in its table, whose drag closes the keyboard all the same.
    val drags = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .testTag(SearchResultsTags.MESSAGE)
            .closesKeyboardOnDrag(drags)
            .scrollable(rememberScrollableState { 0f }, Orientation.Vertical, interactionSource = drags)
            .padding(contentPadding),
    ) {
        StardewMessage(title, detail = detail)
    }
}

@Composable
private fun ResultList(
    state: SearchState.Results,
    onOpen: (SearchEntity) -> Unit,
    sprite: (itemId: String?, title: String) -> String?,
    modifier: Modifier,
    contentPadding: PaddingValues,
) {
    val listState = rememberLazyListState()
    // ASV-410 (iOS `villagerAwareSprite`): a result with no item id whose title is a villager the index lists (merged
    // with the farm's packs, ASV-409) and has no portrait draws the initials avatar.
    val villagerArt = rememberVillagerArt(
        remember(state) { state.results.groups.filter { it.kind == SearchKind.VILLAGER }.flatMap { it.entities }.map { it.title } },
    )
    // iOS `render`: new results start at the top. Keyed on the state, so the same results keep the place.
    LaunchedEffect(state) { listState.scrollToItem(0) }
    LazyColumn(
        state = listState,
        contentPadding = contentPadding.clearOfAskBubble(),
        modifier = modifier.fillMaxSize().closesKeyboardOnDrag(listState.interactionSource),
    ) {
        state.results.groups.forEach { group ->
            // A plain table's section header: it sticks to the top while its rows scroll.
            stickyHeader(key = "search.plank.${group.kind.rawValue}") {
                StardewPlank(StardewPlankForm.Plain(SearchStrings.title(group.kind)))
            }
            group.entities.forEach { entity ->
                item(key = "search.row.${entity.id}") {
                    // An item id never gets initials (iOS `guard id == nil`).
                    ProvideVillagerArt(villagerArt.takeIf { entity.itemId == null }) {
                        ResultRow(entity, sprite(entity.itemId, entity.title), onOpen = { onOpen(entity) })
                    }
                }
            }
        }
    }
}

/**
 * A glass row with the art frame, the title, the subtitle when there is one, and the arrow. The wrapper is the
 * TalkBack stop, so the row can add its kind to what [StardewRow] reads ("Pufferfish, Fish, Item").
 */
@Composable
private fun ResultRow(entity: SearchEntity, art: String?, onOpen: () -> Unit) {
    val label = SearchStrings.rowLabel(entity)
    Box(
        Modifier
            .stardewRowInset()
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { onOpen(); true }
            },
    ) {
        StardewRow(
            title = entity.shownTitle,
            subtitle = entity.shownSubtitle,
            sprite = art,
            showsSprite = true,
            accessory = StardewRowAccessory.Opens,
            onOpen = onOpen,
        )
    }
}
