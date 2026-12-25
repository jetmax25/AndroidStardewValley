package com.pickledgames.stardewvalleyguide.ui.assistant

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.assistant.AssistantEngine
import com.pickledgames.stardewvalleyguide.assistant.AssistantLink
import com.pickledgames.stardewvalleyguide.ui.calendar.CalendarDaySheetHandle
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.closesKeyboardOnDrag
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import kotlinx.coroutines.launch

/** The chat's tags. */
object AssistantTags {
    const val ROOT = "assistant_chat_root"
    const val MESSAGES = "assistant_messages"
    const val FIELD = "assistant_field"
    const val SEND = "assistant_send"
    const val CLOSE = "assistant_close"
    fun bubble(index: Int) = "assistant_message_$index"
}

/**
 * The chat in a sheet of half and full height (iOS's medium and large page sheet, D5). The sheet's own content is
 * always of full height, so the composer is kept on screen by giving the chat only the height the sheet shows. The
 * keyboard takes the sheet to full height.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssistantSheet(
    model: AssistantViewModel,
    engine: AssistantEngine,
    onClose: () -> Unit,
    onOpenLink: (AssistantLink) -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(),
) {
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = StardewTheme.colors.surfaceScreen,
        // Drawn in the content: Material's slot words its TalkBack actions in the device's language, not the app's.
        dragHandle = null,
        contentWindowInsets = { WindowInsets.navigationBars.union(WindowInsets.ime) },
    ) {
        val keyboard = WindowInsets.isImeVisible
        LaunchedEffect(keyboard) { if (keyboard) sheetState.expand() }
        val statusBars = WindowInsets.statusBars
        Box(Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.layout { measurable, constraints ->
                    // Null before the sheet has its anchors.
                    val offset = runCatching { sheetState.requireOffset() }.getOrNull()?.toInt() ?: 0
                    // At full height the sheet runs under the status bar: the handle stays below it.
                    val top = (statusBars.getTop(this) - offset).coerceAtLeast(0)
                    val height = (constraints.maxHeight - offset - top).coerceIn(0, constraints.maxHeight)
                    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, top) }
                },
            ) {
                CalendarDaySheetHandle(sheetState, scope) {
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() }
                }
                AssistantScreen(model, engine, onClose, onOpenLink, Modifier.weight(1f))
            }
        }
    }
}

/**
 * The chat (iOS `AssistantChatView` and its controller's bar): the title with "Close", the conversation over the art,
 * and the draft with "Send". Each new reply is said once to the screen reader through [announce].
 */
@Composable
fun AssistantScreen(
    model: AssistantViewModel,
    engine: AssistantEngine,
    onClose: () -> Unit,
    onOpenLink: (AssistantLink) -> Unit,
    modifier: Modifier = Modifier,
    announce: (View, String) -> Unit = { view, text ->
        @Suppress("DEPRECATION")
        view.announceForAccessibility(text)
    },
) {
    val view = LocalView.current
    LaunchedEffect(model.announcement) {
        model.announcement?.let {
            announce(view, it)
            model.announced()
        }
    }
    LaunchedEffect(engine) { model.resume(engine) }

    Column(
        modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .stardewBackground()
            .testTag(AssistantTags.ROOT),
    ) {
        TitleBar(onClose)
        Conversation(model, engine.displayName, onOpenLink, Modifier.weight(1f).fillMaxWidth())
        Composer(model, onSend = { model.send(engine) })
    }
}

@Composable
private fun TitleBar(onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = StardewSpace.s)) {
        Box(Modifier.align(Alignment.End)) {
            TextAction(AssistantStrings.CLOSE, onClose, Modifier.testTag(AssistantTags.CLOSE))
        }
        StardewBarTitle(AssistantStrings.TITLE)
    }
}

@Composable
private fun TextAction(title: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = StardewNamedSize.Button.minimumHeight, minHeight = StardewNamedSize.Button.minimumHeight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = StardewSpace.s),
    ) {
        Text(title, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.tint))
    }
}

@Composable
private fun Conversation(
    model: AssistantViewModel,
    engineName: String,
    onOpenLink: (AssistantLink) -> Unit,
    modifier: Modifier,
) {
    val list = rememberLazyListState()
    val greeting = AssistantMessage(fromUser = false, text = AssistantStrings.greeting(engineName))
    val count = model.messages.size
    LaunchedEffect(count, model.sending) {
        // The newest line's end (iOS `scrollTo(last, anchor: .bottom)`).
        if (count > 0) list.animateScrollToItem(count + if (model.sending) 1 else 0, Int.MAX_VALUE / 2)
    }
    LazyColumn(
        // iOS's chat is a SwiftUI `ScrollView`: a drag on the messages closes the keyboard, the sheet stays.
        modifier = modifier.testTag(AssistantTags.MESSAGES).closesKeyboardOnDrag(list.interactionSource),
        state = list,
        contentPadding = PaddingValues(StardewSpace.l),
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
    ) {
        item(key = "greeting") { MessageRow(greeting, onOpenLink, Modifier.testTag(AssistantTags.bubble(0))) }
        // By position: a conversation only grows, and chunk ids (so citations and links) are not unique.
        itemsIndexed(model.messages, key = { index, _ -> index }) { index, message ->
            MessageRow(message, onOpenLink, Modifier.testTag(AssistantTags.bubble(index + 1)))
        }
        if (model.sending) {
            item(key = "thinking") {
                Row(
                    Modifier
                        .background(StardewTheme.colors.surfaceCard, RoundedCornerShape(StardewRadius.card))
                        .padding(StardewSpace.m),
                    horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = StardewTheme.colors.tint, strokeWidth = 2.dp)
                    Text(AssistantStrings.THINKING, style = StardewTheme.textStyle(StardewTextRole.Body))
                }
            }
        }
    }
}

/** What a bubble sits on (iOS `bubbleFill`): the user's blue, an error's red, or a reply's glass. */
@Composable
internal fun bubbleFill(message: AssistantMessage): Color = when {
    message.fromUser -> StardewTheme.colors.messageUser
    message.isError -> StardewTheme.colors.messageError
    else -> StardewTheme.colors.surfaceCard
}

@Composable
private fun MessageRow(message: AssistantMessage, onOpenLink: (AssistantLink) -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
        Box(
            Modifier
                .align(if (message.fromUser) Alignment.End else Alignment.Start)
                .background(bubbleFill(message), RoundedCornerShape(StardewRadius.card))
                .padding(StardewSpace.m),
        ) {
            Text(message.text, style = StardewTheme.textStyle(StardewTextRole.Body))
        }
        if (message.links.isNotEmpty()) {
            Chip(AssistantStrings.OPEN_IN_APP)
            message.links.forEach { link -> StardewButton(link.label, onClick = { onOpenLink(link) }) }
        }
        if (message.citations.isNotEmpty()) Chip(message.citations.joinToString(" · "))
    }
}

/** A line on its own small glass. */
@Composable
private fun Chip(text: String) {
    Text(
        text,
        style = StardewTheme.textStyle(StardewTextRole.Body),
        modifier = Modifier
            .background(StardewTheme.colors.surfaceCard, RoundedCornerShape(StardewRadius.card))
            .padding(horizontal = StardewSpace.m, vertical = StardewSpace.xxs),
    )
}

@Composable
private fun Composer(model: AssistantViewModel, onSend: () -> Unit) {
    val colors = StardewTheme.colors
    val style = StardewTheme.textStyle(StardewTextRole.Body)
    val enabled = !model.sending && model.draft.isNotBlank()
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceRow)
            .padding(StardewSpace.l),
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = model.draft,
            onValueChange = model::edit,
            // Read-only, not disabled, while an answer comes: the keyboard stays up.
            readOnly = model.sending,
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(colors.textPrimary),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Send,
            ),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier.weight(1f).testTag(AssistantTags.FIELD),
            decorationBox = { field ->
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                        .background(colors.fillButton, RoundedCornerShape(StardewRadius.plate))
                        .padding(horizontal = StardewSpace.m, vertical = StardewSpace.xxs),
                ) {
                    // The question is one line, as iOS's field (`AssistantChatView.swift`). The placeholder wraps, so
                    // that its words are whole in every language (ASV-705), and keeps its room while the player
                    // types, so the field never changes height.
                    Text(
                        AssistantStrings.PLACEHOLDER,
                        style = style,
                        modifier = Modifier
                            .alpha(if (model.draft.isEmpty()) 1f else 0f)
                            .then(if (model.draft.isEmpty()) Modifier else Modifier.clearAndSetSemantics {}),
                    )
                    field()
                }
            },
        )
        Row(
            Modifier
                .testTag(AssistantTags.SEND)
                .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                .alpha(if (enabled) 1f else StardewNamedSize.Button.DISABLED_TEXT_ALPHA)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onSend,
                ),
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, tint = colors.tint)
            Text(AssistantStrings.SEND, style = style.copy(color = colors.tint))
        }
    }
}
