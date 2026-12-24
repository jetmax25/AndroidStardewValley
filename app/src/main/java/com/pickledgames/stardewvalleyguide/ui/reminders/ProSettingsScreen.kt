package com.pickledgames.stardewvalleyguide.ui.reminders

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import android.Manifest
import android.content.Context
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.reminders.ProSettingsModel
import com.pickledgames.stardewvalleyguide.reminders.ReminderCategory
import com.pickledgames.stardewvalleyguide.reminders.ReminderPreferences
import com.pickledgames.stardewvalleyguide.reminders.ReminderRefreshes
import com.pickledgames.stardewvalleyguide.reminders.SystemNotificationAccess
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewProGate
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import java.util.Date
import java.util.TimeZone
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/*
 * The Pro settings screen (ASV-623). iOS source (`034ccf35`):
 * `Packages/MoreFeature/Sources/MoreFeature/ProSettingsView.swift`, less its iCloud section (decision D5).
 */

/** The screen's words, translated on each read. */
object ProSettingsStrings {
    val TITLE: String get() = tr("Pro settings")
    val REMINDERS: String get() = tr("Reminders")
    val DENIED_NOTE: String get() = tr("Notifications are off: allow them in Settings")
    val TIME_NAME: String get() = tr("Reminder time")
    fun time(text: String): String = trc("MoreFeature", "Time: %@", text)
}

/** iOS's accessibility identifiers, used as test tags. */
object ProSettingsTags {
    const val ROOT: String = "pro_settings_root"
    const val REMINDERS: String = "pro_settings_reminders"
    const val NOTE: String = "pro_settings_note"
    const val TIME: String = "pro_settings_time"
    const val TIME_MINUS: String = "pro_settings_time_minus"
    const val TIME_PLUS: String = "pro_settings_time_plus"
    fun category(category: ReminderCategory): String = "pro_settings_reminder_${category.raw}"
}

/** The side of the time's − and + buttons. */
private val STEP_BUTTON_SIDE = 48.dp

/** Holds the screen's model in its back-stack entry, so a refusal outlives a tab switch or a rotation (A22). */
private class ProSettingsModelHolder(context: Context, store: FarmStore) : ViewModel() {
    val model = ProSettingsModel(
            ReminderPreferences.create(context),
            ProEntitlement.get(context).isPro,
            SystemNotificationAccess(context),
    ) { ReminderRefreshes.run(context, store) }
}

/** The screen over the app's settings, entitlement and farms ([store]). */
@Composable
fun ProSettingsRoute(store: FarmStore, onShowPaywall: () -> Unit) {
    val context = LocalContext.current.applicationContext
    // The holder is remembered once per screen: a destroyed entry's ViewModels cannot be read while it animates out (A14).
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val holder = remember(store, owner) {
        val factory = viewModelFactory { initializer { ProSettingsModelHolder(context, store) } }
        ViewModelProvider.create(owner, factory)[ProSettingsModelHolder::class]
    }
    ProSettingsScreen(holder.model, onShowPaywall)
}

/**
 * The bar "Pro settings", then the "Reminders" plank over the gated rows: the switch, the note after a refusal and,
 * while the reminders are on, the time and one switch per category. The only place the notification permission is asked
 * for, and only when the player turns the switch on.
 */
@Composable
fun ProSettingsScreen(model: ProSettingsModel, onShowPaywall: () -> Unit, modifier: Modifier = Modifier) {
    val state by model.state.collectAsState()
    val isPro by model.isPro.collectAsState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        model.onPermissionResult(granted)
    }
    LifecycleResumeEffect(model) {
        model.resume()
        onPauseOrDispose {}
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ProSettingsStrings.TITLE, Modifier.padding(vertical = StardewSpace.s))
            Column(
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
                    modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag(ProSettingsTags.ROOT)
                            .verticalScroll(rememberScrollState()).clearOfAskBubble()
                            .padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
            ) {
                StardewPlank(StardewPlankForm.Plain(ProSettingsStrings.REMINDERS))
                StardewProGate(isPro, ProSettingsStrings.REMINDERS, onShowPaywall) {
                    Column {
                        StardewSwitch(
                                ProSettingsStrings.REMINDERS,
                                checked = state.settings.isEnabled,
                                onCheckedChange = { isOn ->
                                    if (!isOn) model.turnOff()
                                    else if (model.turnOn()) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier.testTag(ProSettingsTags.REMINDERS),
                        )
                        if (state.showsDeniedNote) {
                            StardewRow(
                                    ProSettingsStrings.DENIED_NOTE,
                                    accessory = StardewRowAccessory.None,
                                    modifier = Modifier.testTag(ProSettingsTags.NOTE),
                            )
                        }
                        if (state.settings.isEnabled) {
                            TimeCard(state.settings.minutesAfterMidnight, model::stepTime)
                            for (category in ReminderCategory.entries) {
                                StardewSwitch(
                                        category.title,
                                        checked = state.settings.isOn(category),
                                        onCheckedChange = { model.setCategory(category, it) },
                                        modifier = Modifier.testTag(ProSettingsTags.category(category)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** [minutes] after midnight in the device's short time format. */
internal fun reminderTimeText(context: Context, minutes: Int): String {
    val format = DateFormat.getTimeFormat(context)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(minutes * 60_000L))
}

/**
 * "Time: 7:00 PM", then − and +. One TalkBack stop named "Reminder time", adjusted a step at a time (iOS's adjustable
 * card); the buttons are for touch only. The semantic range runs one step past each end so both ends can wrap.
 */
@Composable
private fun TimeCard(minutes: Int, onStep: (Int) -> Unit) {
    val context = LocalContext.current
    val text = reminderTimeText(context, minutes)
    val index = minutes / ProSettingsModel.TIME_STEP
    val steps = 24 * 60 / ProSettingsModel.TIME_STEP
    StardewCard(
            Modifier
                    .padding(vertical = StardewSpace.xs)
                    .testTag(ProSettingsTags.TIME)
                    .semantics(mergeDescendants = true) {
                        contentDescription = ProSettingsStrings.TIME_NAME
                        stateDescription = text
                        progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), -1f..steps.toFloat(), steps)
                        setProgress { target ->
                            if (target > index) onStep(1) else if (target < index) onStep(-1)
                            true
                        }
                    },
    ) {
        Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        ) {
            Text(
                    ProSettingsStrings.time(text),
                    style = StardewTheme.textStyle(StardewTextRole.RowTitle),
                    modifier = Modifier.weight(1f).clearAndSetSemantics {},
            )
            TimeButton("−", ProSettingsTags.TIME_MINUS) { onStep(-1) }
            TimeButton("+", ProSettingsTags.TIME_PLUS) { onStep(1) }
        }
    }
}

@Composable
private fun TimeButton(sign: String, tag: String, onClick: () -> Unit) {
    Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                    .size(STEP_BUTTON_SIDE)
                    .testTag(tag)
                    .semantics { hideFromAccessibility() }
                    .background(StardewTheme.colors.fillButton, RoundedCornerShape(StardewRadius.field))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        Text(sign, style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = StardewTheme.colors.textOnFill))
    }
}
