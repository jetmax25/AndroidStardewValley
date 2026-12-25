package com.pickledgames.stardewvalleyguide.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/** The Ask bubble's measures (iOS `ShellHostViewController`, GUIDELINES "Ask bubble maximum size"). */
object AskBubbleMetric {
    const val TAG = "assistant_chat_bubble"
    val minimumSize = 56.dp
    val maximumHeight = 56.dp

    /** From the screen's trailing edge, and above the tab strip and any banner. */
    val trailing = StardewSpace.l
    val bottom = StardewSpace.m

    /** The largest font scale the bubble follows (iOS stops at its largest non-accessibility text size, 23/17). */
    const val MAXIMUM_FONT_SCALE = 1.35f
}

/**
 * The floating "Ask" button, the one door to the chat (iOS `makeAssistantBubble`). Its words stop growing at
 * [AskBubbleMetric.MAXIMUM_FONT_SCALE] and it never passes 56 dp of height; it is as wide as its word, as iOS's button
 * is (no width constraint there but the 56 pt minimum; ASV-705: "Preguntar" was cut at 120 dp). A screen reader calls
 * it "Open guide assistant".
 */
@Composable
fun AskBubble(onClick: () -> Unit, modifier: Modifier = Modifier, onLabelLayout: (TextLayoutResult) -> Unit = {}) {
    val colors = StardewTheme.colors
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(AskBubbleMetric.MAXIMUM_FONT_SCALE))
    val label = AssistantStrings.OPEN_ASSISTANT
    CompositionLocalProvider(LocalDensity provides capped) {
        Row(
            modifier
                .testTag(AskBubbleMetric.TAG)
                .sizeIn(
                    minWidth = AskBubbleMetric.minimumSize,
                    minHeight = AskBubbleMetric.minimumSize,
                    maxHeight = AskBubbleMetric.maximumHeight,
                )
                .shadow(6.dp, StardewRadius.capsuleShape)
                .background(colors.assistant, StardewRadius.capsuleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                // The clickable above gives the node its role and click; this names it.
                .clearAndSetSemantics { contentDescription = label }
                .padding(horizontal = StardewSpace.m),
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ChatBubbles, contentDescription = null, tint = colors.textOnFill, modifier = Modifier.size(22.dp))
            Text(
                AssistantStrings.ASK,
                style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textOnFill),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = onLabelLayout,
            )
        }
    }
}

/** Two speech bubbles (iOS `bubble.left.and.bubble.right.fill`; the core icon set has none). */
private val ChatBubbles: ImageVector = ImageVector.Builder("ChatBubbles", 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(2f, 3f)
        lineTo(16f, 3f)
        lineTo(16f, 13f)
        lineTo(7f, 13f)
        lineTo(2f, 17f)
        close()
        moveTo(18f, 8f)
        lineTo(22f, 8f)
        lineTo(22f, 21f)
        lineTo(18f, 18f)
        lineTo(8f, 18f)
        lineTo(8f, 15f)
        lineTo(18f, 15f)
        close()
    }
}.build()
