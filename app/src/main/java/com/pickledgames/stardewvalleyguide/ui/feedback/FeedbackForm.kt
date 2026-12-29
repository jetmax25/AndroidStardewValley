package com.pickledgames.stardewvalleyguide.ui.feedback

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDependencies
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackFormModel
import com.pickledgames.stardewvalleyguide.feedback.FeedbackHost
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.feedback.FeedbackSender
import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewAlert
import com.pickledgames.stardewvalleyguide.ui.design.StardewAlertAction
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.closesKeyboardOnDrag
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.notes.NotesMenuPicker
import com.pickledgames.stardewvalleyguide.usage.UsageLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The form's words, translated when read. */
object FeedbackStrings {
    val TITLE: String get() = tr("Send Feedback")
    val KIND: String get() = tr("Kind of feedback")
    val EMAIL: String get() = tr("Email (optional)")
    val EMAIL_NOTE: String get() = tr("Only if you'd like a reply.")
    val INCLUDED: String get() = tr("What's sent")
    val SEND: String get() = tr("Send")
    val SENDING: String get() = tr("Sending…")
    val TRY_AGAIN: String get() = tr("Try Again")
    val CLOSE: String get() = tr("Close")
    val SENT: String get() = tr("Thank you! Your feedback was sent.")
    val KEEP_REFERENCE: String get() = tr("Keep the reference if you may want this feedback deleted later.")
    val DISCARD_TITLE: String get() = tr("Discard your feedback?")
    val DISCARD: String get() = tr("Discard")
    val KEEP_WRITING: String get() = tr("Keep Writing")

    fun reference(reference: String): String = tr("Reference: %@", reference)

    /** One line for each thing the submission carries. */
    fun included(reportedItem: String?, isTracking: Boolean, device: FeedbackDiagnostics): List<String> = listOfNotNull(
        tr("Your message, and your email if you add one"),
        reportedItem?.let { tr("What you're reporting: %@", it) },
        tr("All your farms: names, types, dates, settings, progress, player names and game IDs, notes and to-dos"),
        if (isTracking) {
            tr("Which features you used since the app started, how often and when")
        } else {
            tr("That feature tracking is off")
        },
        tr("App %@, Android %@, %@, and your language", device.appVersion, device.osVersion, device.deviceModel),
    )
}

/** iOS's accessibility identifiers, used as test tags. */
object FeedbackTags {
    const val ROOT = "feedback_root"
    const val CLOSE = "feedback.close"
    const val KIND = "feedback.kind"
    const val MESSAGE = "feedback.message"
    const val EMAIL = "feedback.email"
    const val INCLUDED = "feedback.included"
    const val PROBLEM = "feedback.problem"
    const val SEND = "feedback.send"
    const val SENT = "feedback.sent"
    const val DISCARD_ALERT = "feedback.discard"
}

/** The form's dependencies in [app], over [store]: nothing here holds an activity. */
fun feedbackDependencies(sender: FeedbackSender, usageLog: UsageLog?, store: FarmStore) = FeedbackDependencies(
    sender = sender,
    diagnostics = FeedbackDiagnostics::current,
    language = { L10n.language },
    usage = { usageLog?.snapshot() },
    farmData = { store.exportFarmData().let { withContext(Dispatchers.Default) { it.compressed() } } },
)

/**
 * Draws [composer]'s form over the shell while one is open: a full-screen window, as iOS's sheet. Close and Back ask
 * first when something is written. Placed once, by the activity.
 */
@Composable
fun FeedbackFormHost(composer: FeedbackComposer, store: FarmStore) {
    val app = LocalContext.current.applicationContext as? FeedbackHost ?: return
    val dependencies = remember(app, store) { feedbackDependencies(app.feedbackSender(), app.usageLog, store) }
    FeedbackFormHost(composer, dependencies)
}

@Composable
fun FeedbackFormHost(composer: FeedbackComposer, dependencies: FeedbackDependencies) {
    val request = composer.request ?: return
    val model = viewModel(key = "feedback") { FeedbackFormModel(createSavedStateHandle()) }
    // Before the first frame, so a form never shows what the last one held. Does nothing when it is already open.
    model.open(request)
    DisposableEffect(composer, model) {
        val unsent = { model.hasUnsentText }
        composer.hasUnsentText = unsent
        onDispose { if (composer.hasUnsentText === unsent) composer.hasUnsentText = { false } }
    }
    // Closed by the button, by Back or by a link: what was written goes with it.
    val close = {
        model.reset()
        composer.close()
    }
    var asksToDiscard by rememberSaveable(request.id) { mutableStateOf(false) }
    val tryToClose = { if (model.hasUnsentText) asksToDiscard = true else close() }
    val shell = LocalActivity.current?.window
    Dialog(
        onDismissRequest = tryToClose,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            // The status bar's icons as the shell under it has them: both draw the same backdrop there.
            if (window != null && shell != null) {
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
                    WindowCompat.getInsetsController(shell, shell.decorView).isAppearanceLightStatusBars
            }
        }
        FeedbackForm(model, dependencies, onClose = tryToClose)
    }
    // Sent meanwhile: nothing is left to discard.
    if (asksToDiscard && model.hasUnsentText) {
        StardewAlert(
            title = FeedbackStrings.DISCARD_TITLE,
            actions = listOf(
                StardewAlertAction(FeedbackStrings.DISCARD, onClick = close),
                StardewAlertAction(FeedbackStrings.KEEP_WRITING, isCancel = true) { asksToDiscard = false },
            ),
            onDismissRequest = { asksToDiscard = false },
            modifier = Modifier.testTag(FeedbackTags.DISCARD_ALERT),
        )
    }
}

/** The form's page: the bar with Close, then the fields and what is sent, or the thanks once it is. */
@Composable
fun FeedbackForm(model: FeedbackFormModel, dependencies: FeedbackDependencies, onClose: () -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(model.phase == FeedbackFormModel.Phase.SENT) { scroll.scrollTo(0) }
    Box(
        Modifier
            .fillMaxSize()
            .stardewBackground()
            .testTag(FeedbackTags.ROOT)
            .semantics { paneTitle = FeedbackStrings.TITLE },
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CloseButton(onClose, Modifier.align(Alignment.End))
            StardewBarTitle(FeedbackStrings.TITLE)
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .closesKeyboardOnDrag(scroll.interactionSource)
                    .verticalScroll(scroll)
                    .padding(horizontal = StardewSpace.l, vertical = StardewSpace.m),
            ) {
                val sent = model.sentReference
                if (sent != null) Sent(sent) else Fields(model, dependencies)
            }
        }
    }
}

@Composable
private fun Fields(model: FeedbackFormModel, dependencies: FeedbackDependencies) {
    val sending = model.phase == FeedbackFormModel.Phase.SENDING
    StardewCard {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            Box(Modifier.testTag(FeedbackTags.KIND)) {
                NotesMenuPicker(
                    title = FeedbackStrings.KIND,
                    value = tr(model.kind.title),
                    choices = FeedbackKind.entries.map { it to tr(it.title) },
                    onChoose = { if (!sending) model.kind = it },
                )
            }
            model.reportedItem?.let { Words(it) }
        }
    }
    StardewCard {
        Field(
            value = model.message,
            onValueChange = { model.message = it },
            title = tr(model.kind.prompt),
            enabled = !sending,
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            minLines = MESSAGE_LINES,
            modifier = Modifier.testTag(FeedbackTags.MESSAGE),
        )
    }
    StardewCard {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            Field(
                value = model.email,
                onValueChange = { model.email = it },
                title = FeedbackStrings.EMAIL,
                enabled = !sending,
                keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email),
                minLines = 1,
                modifier = Modifier.testTag(FeedbackTags.EMAIL),
            )
            Words(FeedbackStrings.EMAIL_NOTE)
        }
    }
    StardewPlank(StardewPlankForm.Plain(FeedbackStrings.INCLUDED))
    StardewCard(Modifier.testTag(FeedbackTags.INCLUDED)) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            FeedbackStrings.included(model.reportedItem, dependencies.usage() != null, dependencies.diagnostics())
                .forEach { Words(it) }
        }
    }
    model.problem?.let {
        StardewCard(Modifier.testTag(FeedbackTags.PROBLEM).semantics { liveRegion = LiveRegionMode.Polite }) { Words(it) }
    }
    StardewButton(
        title = when (model.phase) {
            FeedbackFormModel.Phase.SENDING -> FeedbackStrings.SENDING
            FeedbackFormModel.Phase.FAILED -> FeedbackStrings.TRY_AGAIN
            else -> FeedbackStrings.SEND
        },
        onClick = { model.send(dependencies) },
        enabled = model.canSend,
        modifier = Modifier.testTag(FeedbackTags.SEND),
    )
}

@Composable
private fun Sent(reference: String) {
    StardewCard(Modifier.testTag(FeedbackTags.SENT).semantics { liveRegion = LiveRegionMode.Polite }) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            Text(
                FeedbackStrings.SENT,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle),
                modifier = Modifier.semantics { heading() },
            )
            SelectionContainer { Words(FeedbackStrings.reference(reference)) }
            Words(FeedbackStrings.KEEP_REFERENCE)
        }
    }
}

@Composable
private fun Words(text: String) {
    Text(
        text,
        style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    title: String,
    enabled: Boolean,
    keyboard: KeyboardOptions,
    minLines: Int,
    modifier: Modifier,
) {
    val colors = StardewTheme.colors
    val style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textPrimary)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = minLines == 1,
        minLines = minLines,
        textStyle = style,
        cursorBrush = SolidColor(colors.textPrimary),
        keyboardOptions = keyboard,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = title },
        decorationBox = { field ->
            Box(
                contentAlignment = if (minLines == 1) Alignment.CenterStart else Alignment.TopStart,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight),
            ) {
                if (value.isEmpty()) Text(title, style = style.copy(color = colors.textSecondary))
                field()
            }
        },
    )
}

@Composable
private fun CloseButton(onClick: () -> Unit, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .testTag(FeedbackTags.CLOSE)
            .defaultMinSize(minWidth = StardewNamedSize.Button.minimumHeight, minHeight = StardewNamedSize.Button.minimumHeight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = StardewSpace.m),
    ) {
        Text(
            FeedbackStrings.CLOSE,
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.tint),
        )
    }
}

/** iOS `.lineLimit(5...)`. */
private const val MESSAGE_LINES = 5
