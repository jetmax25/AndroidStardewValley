package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.first

/**
 * Whether a [StardewTextField] has taken its focus on open. Call it where the field's dialog or screen is composed,
 * **outside** any `Dialog` (a dialog's own saved state is lost on rotation), and pass it to `focusOnOpen`.
 */
@Composable
fun rememberStardewFocusOnOpen(): MutableState<Boolean> = rememberSaveable { mutableStateOf(false) }

/**
 * The app's one-line text field (BACKLOG 15.31): the text in `body` on a `fillButton` box at least 44 dp tall, a tap
 * anywhere in the box focusing it.
 *
 * - [value] is the caller's text and [onValueChange] gets every edit of it; filters and limits stay with the caller. A
 *   value the caller keeps as it was leaves the field as it was.
 * - The cursor stays where the player puts it. When the caller sets another text (a − / + step, a prefill), the cursor
 *   goes to its end (BACKLOG 15.32).
 * - [focusOnOpen] (from [rememberStardewFocusOnOpen]; null for none) focuses the field, and so brings up the keyboard,
 *   the first time only: not again after rotation or a return (BACKLOG 11.2.1).
 * - [placeholder] shows while the text is empty, in [placeholderColor]; [name] is what TalkBack calls the field.
 * - [minimumWidth] widens the box; give it `fillMaxWidth` in [modifier] to take the row.
 */
@Composable
fun StardewTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    name: String = placeholder,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    textColor: Color = StardewTheme.colors.textOnFill,
    placeholderColor: Color = textColor,
    minimumWidth: Dp = Dp.Unspecified,
    focusOnOpen: MutableState<Boolean>? = null,
) {
    val style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = textColor)
    val fill = StardewTheme.colors.fillButton
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(value, TextRange(value.length)))
    }
    // Runs only when the caller's text changes: a text the field does not already hold was set from outside.
    val callers = remember(value) {
        if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
        value
    }
    // An edit the caller did not take shows the caller's text again.
    val shown = if (field.text == callers) field else field.copy(text = callers)
    SideEffect { if (shown != field) field = shown }

    val requester = remember { FocusRequester() }
    if (focusOnOpen != null) {
        val windowInfo = LocalWindowInfo.current
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            if (focusOnOpen.value) return@LaunchedEffect
            requester.requestFocus()
            focusOnOpen.value = true
            // A dialog's window is not focused yet on its first frame, and only a focused window shows the keyboard.
            snapshotFlow { windowInfo.isWindowFocused }.first { it }
            keyboard?.show()
        }
    }

    BasicTextField(
        value = shown,
        onValueChange = { new ->
            val edited = new.text != field.text
            field = new
            if (edited) onValueChange(new.text)
        },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(textColor),
        keyboardOptions = keyboardOptions,
        modifier = modifier
            .focusRequester(requester)
            .semantics { contentDescription = name },
        decorationBox = { inner ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .defaultMinSize(minWidth = minimumWidth, minHeight = StardewRowMetric.minimumSide)
                    .background(fill, RoundedCornerShape(StardewRadius.field))
                    .padding(horizontal = StardewSpace.s),
            ) {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = placeholderColor), maxLines = 1)
                inner()
            }
        },
    )
}
