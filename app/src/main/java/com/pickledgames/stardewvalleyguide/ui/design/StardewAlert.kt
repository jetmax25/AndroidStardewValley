package com.pickledgames.stardewvalleyguide.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/**
 * One button of a [StardewAlert]: [title] is already translated, [isCancel] draws it bold (iOS's `.cancel`, put it
 * last). [onClick] closes the alert itself: the alert stays up as long as its caller composes it.
 */
class StardewAlertAction(
    val title: String,
    val isCancel: Boolean = false,
    val testTag: String? = null,
    val onClick: () -> Unit,
)

/**
 * The app's alert (iOS `.alert`, BACKLOG 15.7): an opaque `surfaceOnArt` card over a scrim, [title] (bold, a heading)
 * and [message] centred, an optional [content] (a field), then [actions] stacked full width under hairlines, each at
 * least 48 dp and with no ripple (D3).
 *
 * - A tap outside the card does nothing, as iOS's alert. Only a button, or system Back ([onDismissRequest], as each
 *   Android alert did before this component), closes it.
 * - TalkBack: the card's pane title is [title]; [title] and [message] are one stop, so both are read together.
 * - The card keeps clear of the system bars and the keyboard, and scrolls as a whole when it is taller than what is
 *   left (large text, landscape).
 * - It holds no state: the caller says when it is up, and saves that so it survives rotation.
 *
 * [modifier] applies to the card (for a test tag). Needs a [StardewTheme].
 */
@Composable
fun StardewAlert(
    title: String,
    actions: List<StardewAlertAction>,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    content: (@Composable () -> Unit)? = null,
) {
    // Back handed to the activity (not the dialog's window) closes the alert too, never the screen under it.
    BackHandler(onBack = onDismissRequest)
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // The alert draws its own scrim: the window's dim would darken twice.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        val colors = StardewTheme.colors
        val buttonStyle = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.tint, shadow = null)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(SCRIM)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .safeDrawingPadding()
                    .padding(StardewSpace.xl)
                    .widthIn(max = ALERT_WIDTH)
                    .fillMaxWidth()
                    .then(modifier)
                    .semantics { paneTitle = title }
                    .clip(RoundedCornerShape(StardewRadius.card))
                    .background(colors.surfaceOnArt)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = StardewSpace.l, vertical = 20.dp),
                ) {
                    Text(
                        title,
                        style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (message != null) {
                        Text(
                            message,
                            style = StardewTheme.textStyle(StardewTextRole.Body),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                if (content != null) {
                    Box(Modifier.fillMaxWidth().padding(start = StardewSpace.l, end = StardewSpace.l, bottom = StardewSpace.l)) {
                        content()
                    }
                }
                actions.forEach { action ->
                    HorizontalDivider(thickness = (1f / LocalDensity.current.density).dp, color = colors.separator)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = BUTTON_MINIMUM_HEIGHT)
                            .then(if (action.testTag == null) Modifier else Modifier.testTag(action.testTag))
                            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = action.onClick)
                            .padding(horizontal = StardewSpace.l, vertical = 11.dp),
                    ) {
                        Text(
                            action.title,
                            style = if (action.isCancel) buttonStyle.copy(fontWeight = FontWeight.Bold) else buttonStyle,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** Behind the card (Material's scrim: black at 32%). */
private val SCRIM = Color.Black.copy(alpha = 0.32f)

/** iOS's alert width (270 pt), the card's widest. */
private val ALERT_WIDTH = 270.dp

/** Android's minimum touch target. */
private val BUTTON_MINIMUM_HEIGHT = 48.dp
