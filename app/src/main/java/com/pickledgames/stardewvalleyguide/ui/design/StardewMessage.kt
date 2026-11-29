package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign

/**
 * A screen's message in place of a list (iOS `UIContentUnavailableConfiguration.stardewMessage`):
 * Search's prompt and its no-match, a list's empty state. [title] in the theme face at `title3`,
 * then an optional [detail] at `body`, both in [StardewColors.textPrimary] (iOS `textColor`),
 * centred and wrapping. No tap, no surface of its own: it sits on the screen's backdrop. One
 * TalkBack stop that reads the title, then the detail.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewFontBindings.swift` (`stardewMessage`).
 */
@Composable
fun StardewMessage(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = listOfNotNull(title, detail).joinToString(". ") }
            .padding(StardewSpace.l),
    ) {
        Text(title, style = StardewTheme.textStyle(StardewTextStyle.Title3), textAlign = TextAlign.Center)
        if (detail != null) {
            Text(detail, style = StardewTheme.textStyle(StardewTextStyle.Body), textAlign = TextAlign.Center)
        }
    }
}
