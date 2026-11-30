package com.pickledgames.stardewvalleyguide.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.pickledgames.stardewvalleyguide.search.SearchStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewColors
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewSearchField
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/**
 * The global search field on the hubs: the [StardewSearchField] with the placeholder "Search items, villagers,
 * bundles" (no autocorrection or capitalisation, which the field already sets), and, once there is text, a
 * "Clear" button at its trailing end that empties it (TalkBack: "Clear search"). Taking focus calls [onFocused],
 * where the host calls `SearchViewModel.prepare()`, so the index is built before the first key.
 *
 * The host owns [query] and hands each change to `SearchViewModel.update`; Clear is an [onQueryChange] to "".
 *
 * iOS source (at `034ccf35`): `Packages/SearchFeature/Sources/SearchFeature/SearchFeature.swift`
 * (`makeSearchController`: the placeholder, `autocapitalizationType = .none`, `autocorrectionType = .no`, the
 * clear button as the field's right view) and `SearchResultsViewController.swift` (`clearButton`,
 * `willPresentSearchController` → `prepare()`).
 */
@Composable
fun GlobalSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StardewSearchField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = SearchStrings.PLACEHOLDER,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) onFocused() },
        // In the field, once it has text (iOS `rightView`, hidden while empty). The slot is always given, so the
        // text field keeps one place in the layout when Clear comes and goes.
        trailing = {
            if (query.isNotEmpty()) ClearButton(onClick = { onQueryChange("") })
        },
    )
}

/**
 * iOS `clearButton`: a word, not the system's 20 pt icon, with 44 to hit, in the bar's [StardewColors.tint] (iOS
 * `searchBar.tintColor`). No Material ripple (D3, as every Stardew control).
 */
@Composable
private fun ClearButton(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = MINIMUM_SIDE, minHeight = MINIMUM_SIDE)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .clearAndSetSemantics {
                contentDescription = SearchStrings.CLEAR_SEARCH
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(horizontal = StardewSpace.s),
    ) {
        Text(
            SearchStrings.CLEAR,
            style = StardewTheme.textStyle(StardewTextStyle.Body).copy(color = StardewTheme.colors.tint),
        )
    }
}

/** The hit target, never smaller (iOS: `max(button.frame.height, 44)`). */
private val MINIMUM_SIDE = StardewNamedSize.Button.minimumHeight
