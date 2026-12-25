package com.pickledgames.stardewvalleyguide.ui.more

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pickledgames.stardewvalleyguide.feedback.FeedbackAlertHost
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.more.MoreModel
import com.pickledgames.stardewvalleyguide.more.MoreRow
import com.pickledgames.stardewvalleyguide.more.MoreSection
import com.pickledgames.stardewvalleyguide.more.MoreState
import com.pickledgames.stardewvalleyguide.more.MoreStrings
import com.pickledgames.stardewvalleyguide.more.MoreTags
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeaderFooter
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.scaledSize
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import kotlinx.coroutines.flow.flowOf
import com.pickledgames.stardewvalleyguide.ui.design.askBubblePadding

/*
 * The More screen (ASV-518). iOS source (`034ccf35`): `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift`
 * (`makeMoreScreen`) and `Packages/MoreFeature/Sources/MoreFeature/MoreViewController.swift` (the SVG-182 restyle, the
 * toggle row, the Contact footer, the font mark). ASV-516's [MoreModel] says what is on it; this file only draws it.
 * ASV-519 adds the Privacy row's tap and its "Privacy Options Unavailable" alert (`MoreViewController.swift:314-315,
 * 420-434`).
 */

/**
 * The More screen: the bar "More" (no farm line, no Report: More is not an iOS `ReportableScreen`) over the Stardew
 * backdrop, then one list, `more_root`: per section a plank with its title, its glass rows, then its footer. iOS's
 * grouped table: the planks scroll with their rows, none sticks. [feedback]'s "Email Not Available" alert is hosted
 * here, so a Contact row on a device with no mail app shows it.
 *
 * - A row draws the model's accessory: [StardewRowAccessory.LeavesApp] the external mark and the hint "Opens outside
 *   the app"; [StardewRowAccessory.InPlace] and [StardewRowAccessory.None] no mark; a `None` row is not a button.
 * - The Sound row is a glass toggle row ([SoundToggleRow]); a flip calls [MoreModel.setSoundEffects].
 * - The font in use carries a check mark at its row's end, read as `selected`; a tap selects the font, and the host's
 *   theme redraws every row in it at once.
 * - The Contact footer never hyphenates, so the address never gains a hyphen it does not have ([ContactFooter]).
 * - The Privacy row presents the host's form over this screen's `Activity` ([MoreModel.presentPrivacyOptions]); an
 *   error shows [PrivacyAlert].
 *
 * [model] is null while the host still builds it (the pack attributions are read first): the bar and the backdrop draw
 * at once and only the list waits (sprint 6a LANES rule 6, header-only loading).
 */
@Composable
fun MoreScreen(model: MoreModel?, feedback: FeedbackComposer, modifier: Modifier = Modifier) {
    val state by remember(model) { model?.state ?: flowOf(null) }.collectAsState(initial = null)
    val activity = LocalActivity.current
    val listState = rememberLazyListState()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(MoreStrings.TITLE, Modifier.padding(vertical = StardewSpace.s))
            // The list waits for the model's first state, so a saved scroll position is restored onto its rows.
            val shown = state
            if (model != null && shown != null) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag(MoreTags.ROOT),
                    contentPadding = askBubblePadding(),
                ) {
                    moreSections(shown, model, activity)
                }
            }
        }
    }
    FeedbackAlertHost(feedback)
    if (model != null && state?.privacyError == true) PrivacyAlert(onDismiss = model::dismissPrivacyError)
}

/** Every section of [state]: its plank, its rows, then its footer. The Privacy row presents over [activity]. */
private fun LazyListScope.moreSections(state: MoreState, model: MoreModel, activity: Activity?) {
    for ((section, rows) in state.sections) {
        item(key = "more.plank.${section.name}") { StardewPlank(StardewPlankForm.Plain(model.header(section))) }
        for (row in rows) {
            item(key = "more.row.${row.testTag}") {
                when (section) {
                    MoreSection.SOUND -> SoundToggleRow(
                        isOn = state.isMuted == false,
                        onChange = model::setSoundEffects,
                        modifier = Modifier.stardewRowInset().testTag(row.testTag),
                    )
                    MoreSection.PRIVACY -> MoreRowView(row) { activity?.let(model::presentPrivacyOptions) }
                    else -> MoreRowView(row) { model.select(row) }
                }
            }
        }
        item(key = "more.footer.${section.name}") {
            if (section == MoreSection.CONTACT) ContactFooter(model.footer(section)) else StardewHeaderFooter(model.footer(section))
        }
    }
}

/**
 * One glass row: its title, second line and accessory, tagged with iOS's identifier. A row with an action is a button
 * whose tap is [onSelect]; a [StardewRowAccessory.None] row has no tap. A marked row (the font in use) draws the check
 * mark at its end, as iOS's `selectedMark` in the cell's accessory slot, and is `selected` to TalkBack.
 */
@Composable
private fun MoreRowView(row: MoreRow, onSelect: () -> Unit) {
    Box(Modifier.stardewRowInset(), contentAlignment = Alignment.CenterEnd) {
        StardewRow(
            title = row.title,
            subtitle = row.subtitle,
            accessory = row.accessory,
            onOpen = if (row.accessory.isAction) onSelect else null,
            modifier = Modifier
                .testTag(row.testTag)
                .semantics { if (row.isMarked) selected = true },
        )
        if (row.isMarked) {
            // Decorative: the row says "selected". iOS: the `checkmark` symbol in the text colour at `title2`'s size.
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = StardewTheme.colors.textPrimary,
                modifier = Modifier
                    .padding(end = StardewRowMetric.paddingHorizontal)
                    .size(scaledSize(StardewNamedSize.Row.arrowSide, maximum = StardewNamedSize.Row.arrowSideMaximum)),
            )
        }
    }
}

/**
 * iOS's toggle row (`StardewToggleRowCell`, SVG-484): the row surface, "Sound effects" in `rowTitle`, then the switch in
 * the accessory slot, its on track [com.pickledgames.stardewvalleyguide.ui.design.StardewColors.controlOn]. The switch
 * is the row's one TalkBack stop, a switch named "Sound effects" (`more_sound_effects`); the row
 * (`more_sound_effects_row`, the [modifier]'s tag) adds none. A tap anywhere on it flips it, calling [onChange] with
 * the new state. Drawn here rather than with `StardewSwitch`, whose card is not the row glass every More row sits on
 * (ticket Decisions); the switch's colours are `StardewSwitch`'s.
 */
@Composable
private fun SoundToggleRow(isOn: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = StardewTheme.colors
    Box(modifier.padding(vertical = StardewRowMetric.gap / 2)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewRowMetric.spacing),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = StardewRowMetric.minimumSide)
                .background(colors.surfaceRow)
                .testTag(MoreTags.SOUND_EFFECTS)
                .toggleable(
                    value = isOn,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Switch,
                    onValueChange = onChange,
                )
                .padding(horizontal = StardewRowMetric.paddingHorizontal, vertical = StardewRowMetric.paddingVertical),
        ) {
            Text(
                MoreStrings.SOUND_EFFECTS,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle),
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = isOn,
                // The row is the control: the switch only draws, so TalkBack has one stop.
                onCheckedChange = null,
                // Material keeps the full-size thumb only for content with a non-zero intrinsic size.
                thumbContent = { Spacer(Modifier.size(SwitchDefaults.IconSize)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.textOnFill,
                    checkedTrackColor = colors.controlOn,
                    checkedBorderColor = Color.Transparent,
                    checkedIconColor = Color.Transparent,
                    uncheckedThumbColor = colors.textOnFill,
                    uncheckedTrackColor = colors.controlOff,
                    uncheckedBorderColor = Color.Transparent,
                    uncheckedIconColor = Color.Transparent,
                ),
            )
        }
    }
}

/**
 * The Contact footer: [StardewHeaderFooter]'s plate, text, role and colour, with hyphenation off and simple line
 * breaking, so `pickledgamesinc@gmail.com` may break where it must but never gains a hyphen (iOS SVG-184 fix round:
 * "gmail.-com" at the largest sizes; `MoreViewController.swift` `viewForFooterInSection`).
 */
@Composable
private fun ContactFooter(text: String) {
    val colors = StardewTheme.colors
    Text(
        text = text,
        style = StardewTheme.textStyle(StardewTextStyle.Footnote)
            .copy(color = colors.textSecondary, hyphens = Hyphens.None, lineBreak = LineBreak.Simple),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = StardewSpace.l, vertical = StardewSpace.hairline)
            .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.plate))
            .padding(StardewSpace.m)
            .testTag(MoreScreenMetric.CONTACT_FOOTER_TAG),
    )
}

/**
 * iOS's privacy error alert (`MoreViewController.swift:426-431`) drawn as [FeedbackAlertHost] draws "Email Not
 * Available": a [MoreScreenMetric.ALERT_WIDTH] card, the bold title "Privacy Options Unavailable", the message, then one
 * full-width "OK" under a hairline, which (as a tap outside or Back) calls [onDismiss].
 */
@Composable
private fun PrivacyAlert(onDismiss: () -> Unit) {
    val colors = StardewTheme.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .testTag(MoreScreenMetric.PRIVACY_ALERT_TAG)
                .semantics { paneTitle = MoreStrings.PRIVACY_UNAVAILABLE_TITLE }
                .width(MoreScreenMetric.ALERT_WIDTH)
                .clip(RoundedCornerShape(StardewRadius.card))
                .background(colors.surfaceCard),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    MoreStrings.PRIVACY_UNAVAILABLE_TITLE,
                    style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    MoreStrings.PRIVACY_UNAVAILABLE_MESSAGE,
                    style = StardewTheme.textStyle(StardewTextRole.Body),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
            }
            HorizontalDivider(thickness = (1f / LocalDensity.current.density).dp, color = colors.separator)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onDismiss)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    MoreStrings.OK,
                    style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.tint, shadow = null, fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The screen's own tags (the rows carry the model's, iOS's identifiers) and the alert's width. */
object MoreScreenMetric {
    /** The Contact footer, the one with the address. */
    const val CONTACT_FOOTER_TAG: String = "more_contact_footer"

    /** The "Privacy Options Unavailable" alert. */
    const val PRIVACY_ALERT_TAG: String = "more_privacy_alert"

    /** iOS's alert width (270 pt), as "Email Not Available"'s. */
    val ALERT_WIDTH = 270.dp
}
