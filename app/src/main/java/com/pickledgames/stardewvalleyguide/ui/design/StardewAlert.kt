package com.pickledgames.stardewvalleyguide.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/** How many deep links the shell has taken, saved with it (ASV-687). Null where none closes an alert. */
val LocalDeepLinkCount = staticCompositionLocalOf<IntState?> { null }

/**
 * For an alert or a prompt: whether a deep link has arrived since it opened, and then [close]s it, so the caller draws
 * nothing. The count at opening is saved with the caller's page, so a link that arrived while the page was not composed
 * (left behind, or still loading after the activity was re-created) is answered when the page next composes it.
 */
@Composable
fun closedByDeepLink(close: () -> Unit): Boolean {
    val links = LocalDeepLinkCount.current ?: return false
    val openedAt = rememberSaveable { links.intValue }
    if (links.intValue == openedAt) return false
    val currentClose by rememberUpdatedState(close)
    LaunchedEffect(Unit) { currentClose() }
    return true
}

/**
 * One button of a [StardewAlert]: [title] is already translated, [isCancel] marks iOS's `.cancel`: drawn bold and
 * placed by the alert (leading of two side by side, else last), wherever it stands in the list. [onClick] closes the
 * alert itself: the alert stays up as long as its caller composes it.
 */
class StardewAlertAction(
    val title: String,
    val isCancel: Boolean = false,
    val testTag: String? = null,
    val onClick: () -> Unit,
)

/**
 * The app's alert (iOS `.alert`, BACKLOG 15.7): an opaque `surfaceOnArt` card over a scrim, [title] (bold, a heading)
 * and [message] centred, an optional [content] (a field), then [actions] under hairlines, each at least 48 dp and with
 * no ripple (D3). Two actions sit side by side, the cancel one leading, as iOS's alert; they stack when a title does not
 * fit half the card. One, three or more stack, in the order given with the cancel one last.
 *
 * - A tap outside the card does nothing, as iOS's alert. A button closes it, and so do system Back and a deep link
 *   ([onDismissRequest] for both). A link reaches it through [closedByDeepLink], so the caller's saved flag is
 *   cleared even when its page is composed only later.
 * - TalkBack: the card's pane title is [title]; [title] and [message] are one stop, so both are read together.
 * - The card keeps clear of the system bars and the keyboard, and scrolls as a whole when it is taller than what is
 *   left (large text, landscape).
 * - The caller says when it is up, and saves that so it survives rotation; the alert itself saves only the count of
 *   deep links it opened at ([closedByDeepLink]) and its scroll offset.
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
    if (closedByDeepLink(onDismissRequest)) return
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
                AlertActions(actions)
            }
        }
    }
}

/**
 * The alert's buttons under hairlines. Exactly two sit in one row, the cancel one leading, a hairline between them, as
 * iOS's alert. Otherwise, or when a title does not fit its half of the card (long German, large text), they stack full
 * width with the cancel one last.
 */
@Composable
private fun AlertActions(actions: List<StardewAlertAction>) {
    val colors = StardewTheme.colors
    val style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.tint, shadow = null)
    val cancelStyle = style.copy(fontWeight = FontWeight.Bold)
    val hairline = (1f / LocalDensity.current.density).dp
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val half = with(LocalDensity.current) { (constraints.maxWidth - hairline.toPx()) / 2 - (StardewSpace.l * 2).toPx() }
        val sideBySide = actions.size == 2 && actions.all { action ->
            val measured = measurer.measure(action.title, if (action.isCancel) cancelStyle else style, softWrap = false)
            measured.size.width <= half
        }
        Column {
            if (sideBySide) {
                HorizontalDivider(thickness = hairline, color = colors.separator)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    actions.sortedByDescending { it.isCancel }.forEachIndexed { index, action ->
                        if (index > 0) VerticalDivider(thickness = hairline, color = colors.separator)
                        AlertButton(action, if (action.isCancel) cancelStyle else style, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            } else {
                actions.sortedBy { it.isCancel }.forEach { action ->
                    HorizontalDivider(thickness = hairline, color = colors.separator)
                    AlertButton(action, if (action.isCancel) cancelStyle else style, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** One button: its centred title, at least 48 dp, no ripple. */
@Composable
private fun AlertButton(action: StardewAlertAction, style: TextStyle, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minHeight = BUTTON_MINIMUM_HEIGHT)
            .then(if (action.testTag == null) Modifier else Modifier.testTag(action.testTag))
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = action.onClick)
            .padding(horizontal = StardewSpace.l, vertical = 11.dp),
    ) {
        Text(action.title, style = style, textAlign = TextAlign.Center)
    }
}

/** Behind the card (Material's scrim: black at 32%). */
private val SCRIM = Color.Black.copy(alpha = 0.32f)

/** iOS's alert width (270 pt), the card's widest. */
private val ALERT_WIDTH = 270.dp

/** Android's minimum touch target. */
private val BUTTON_MINIMUM_HEIGHT = 48.dp
